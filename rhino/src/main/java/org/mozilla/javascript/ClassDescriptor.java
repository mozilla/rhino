package org.mozilla.javascript;

import static org.mozilla.javascript.BuiltInDescriptor.builtInDesc;
import static org.mozilla.javascript.ScriptableObject.DONTENUM;
import static org.mozilla.javascript.ScriptableObject.PERMANENT;
import static org.mozilla.javascript.ScriptableObject.READONLY;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import org.mozilla.javascript.ScriptableObject.LambdaGetterFunction;
import org.mozilla.javascript.ScriptableObject.LambdaSetterFunction;

/**
 * A descriptor for a constructor and its prototype methods which can then be used to build a real
 * constructor function and prototype during standard object initialisation. This should be built by
 * creating a {@link Builder} and using the methods there to declare the required methods. This
 * should normally be done once during static initialisation of a class and then utilised when
 * initialising within a scope.
 *
 * <p>For example:
 *
 * <pre>
 * final class NativeBoolean extends ScriptableObject {
 *   private static final String CLASS_NAME = "Boolean";
 *
 *   private static final ClassDescriptor DESCRIPTOR;
 *
 *   static {
 *       DESCRIPTOR =
 *               new ClassDescriptor.Builder(
 *                               CLASS_NAME,
 *                               1,
 *                               NativeBoolean::js_constructorFunc,
 *                               NativeBoolean::js_constructor)
 *                       .withMethod(PROTO, "toString", 0, NativeBoolean::js_toString)
 *                       .withMethod(PROTO, "toSource", 0, NativeBoolean::js_toSource)
 *                       .withMethod(PROTO, "valueOf", 0, NativeBoolean::js_valueOf)
 *                       .build();
 *
 *   static void init(VarScope scope, boolean sealed) {
 *       // Boolean is an unusual object in that the prototype is itself a Boolean
 *       var constructor = DESCRIPTOR.buildConstructor(scope, new NativeBoolean(false), sealed);
 *   }
 * </pre>
 *
 * Properties can be defined using the {@link Builder#withProp(Destination, String,
 * LambdaGetterFunction, LambdaSetterFunction, int)} and the others with similar names. These either
 * take lambda getter and setter functions which will be converted into function objects at the
 * point the context is initialised, or take {@link ValueCreator}s which can populate a value
 * descriptor.
 *
 * <p>Convenience methods are provided to create aliases of properties ({@link
 * Builder#aliss(String)}) and simple values which are truly independent of the context ({@link
 * Builder#value(Object)}), along with variants that also accept attribute flags. More complex cases
 * can be handled by methods similar to {@link NativeArray#makeUnscopables(Context, VarScope,
 * ScriptableObject)}.
 */
public class ClassDescriptor<T extends ScriptableObject> {

    /**
     * Holds the information required to turn a function descriptor into a property on an object or
     * scope.
     */
    private static class FuncPropDesc<T extends ScriptableObject> {
        private final Object name;
        private final JSDescriptor<JSFunction> funcDesc;
        private final int attributes;
        private final int stdAttrs;

        FuncPropDesc(Object name, JSDescriptor<JSFunction> funcDesc, int attributes, int stdAttrs) {
            this.name = name;
            this.funcDesc = funcDesc;
            this.attributes = attributes;
            this.stdAttrs = stdAttrs;
        }

        CompactSlot.Descriptor<?, Scriptable, T> makeSlotDescriptor() {
            return new SimpleDescriptor<>(name, 0, (short) attributes);
        }
    }

    private abstract static class PropDesc<T extends ScriptableObject> {
        final Object name;
        final int attributes;

        PropDesc(Object name, int attributes) {
            this.name = name;
            this.attributes = attributes;
        }

        abstract void makeProp(Context cx, VarScope scope, ScriptableObject object);

        abstract CompactSlot.Descriptor<?, Scriptable, T> makeSlotDescriptor();
    }

    private static class LambdaGetSetPropDesc<T extends ScriptableObject> extends PropDesc<T> {
        private final ScriptableObject.LambdaGetterFunction getter;
        private final ScriptableObject.LambdaSetterFunction setter;

        LambdaGetSetPropDesc(
                Object name,
                ScriptableObject.LambdaGetterFunction getter,
                ScriptableObject.LambdaSetterFunction setter,
                int attributes) {
            super(name, attributes);
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        void makeProp(Context cx, VarScope scope, ScriptableObject obj) {
            if (name instanceof String) {
                obj.defineProperty(cx, scope, (String) name, getter, setter, attributes);
            } else {
                obj.defineProperty(cx, scope, (SymbolKey) name, getter, setter, attributes);
            }
        }

        CompactSlot.Descriptor<?, Scriptable, T> makeSlotDescriptor() {
            return new LambdaAccessorDescriptor<>(name, 0, getter, setter, (short) attributes);
        }
    }

    private static class BuiltInPropDesc<T extends ScriptableObject> extends PropDesc<T> {
        private final BuiltInDescriptor<T> desc;

        BuiltInPropDesc(Object name, BuiltInDescriptor.Getter<T> getter, int attributes) {
            super(name, attributes);
            desc = builtInDesc(name, getter, attributes);
        }

        BuiltInPropDesc(
                Object name,
                BuiltInDescriptor.Getter<T> getter,
                BuiltInDescriptor.Setter<T> setter,
                int attributes) {
            super(name, attributes);
            desc = builtInDesc(name, getter, setter, attributes);
        }

        BuiltInPropDesc(
                Object name,
                BuiltInDescriptor.Getter<T> getter,
                BuiltInDescriptor.Setter<T> setter,
                BuiltInDescriptor.AttributeSetter<T> attrUpdater,
                int attributes) {
            super(name, attributes);
            desc = builtInDesc(name, getter, setter, attrUpdater, attributes);
        }

        BuiltInPropDesc(
                Object name,
                BuiltInDescriptor.Getter<T> getter,
                BuiltInDescriptor.Setter<T> setter,
                BuiltInDescriptor.AttributeSetter<T> attrUpdater,
                BuiltInDescriptor.PropDescriptionSetter<T> propDescSetter,
                int attributes) {
            super(name, attributes);
            desc = builtInDesc(name, getter, setter, attrUpdater, propDescSetter, attributes);
        }

        @Override
        @SuppressWarnings("unchecked")
        void makeProp(Context cx, VarScope scope, ScriptableObject obj) {
            obj.getMap().add(obj, desc.createSlot(null, (T) obj, attributes));
        }

        CompactSlot.Descriptor<?, Scriptable, T> makeSlotDescriptor() {
            return desc;
        }
    }

    public interface ValueCreator {
        PropertyDescriptor apply(Context cx, VarScope scope, ScriptableObject obj);
    }

    private static class CreateValuePropDesc<T extends ScriptableObject> extends PropDesc<T> {
        private final ValueCreator creator;

        CreateValuePropDesc(Object name, ValueCreator creator) {
            super(name, 0);
            this.creator = creator;
        }

        @Override
        void makeProp(Context cx, VarScope scope, ScriptableObject obj) {
            if (name instanceof String) {
                obj.defineOwnProperty(cx, name, creator.apply(cx, scope, obj), false);
            } else {
                obj.defineOwnProperty(cx, name, creator.apply(cx, scope, obj), false);
            }
        }

        CompactSlot.Descriptor<?, Scriptable, T> makeSlotDescriptor() {
            return null;
        }
    }

    private final FuncPropDesc<JSFunction> ctorDesc;
    private final List<FuncPropDesc<JSFunction>> ctorDescs;
    private final List<PropDesc<JSFunction>> ctorProps;
    private final List<FuncPropDesc<T>> protoDescs;
    private final List<PropDesc<T>> protoProps;
    private final CompactDescriptorMap<Scriptable, JSFunction> ctorMap;
    private final CompactDescriptorMap<Scriptable, T> protoMap;

    private ClassDescriptor(
            FuncPropDesc<JSFunction> ctorDesc,
            List<FuncPropDesc<JSFunction>> ctorDescs,
            List<PropDesc<JSFunction>> ctorProps,
            List<FuncPropDesc<T>> protoDescs,
            List<PropDesc<T>> protoProps,
            CompactDescriptorMap<Scriptable, JSFunction> ctorMap,
            CompactDescriptorMap<Scriptable, T> protoMap) {
        this.ctorDesc = ctorDesc;
        this.ctorDescs = ctorDescs;
        this.ctorProps = ctorProps;
        this.protoDescs = protoDescs;
        this.protoProps = protoProps;
        this.ctorMap = ctorMap;
        this.protoMap = protoMap;
    }

    /** Build a constructor from this descriptor. */
    public JSFunction buildConstructor(
            Context cx, VarScope scope, ScriptableObject proto, boolean sealed) {
        return buildConstructor(cx, scope, proto, sealed, (c, s) -> {});
    }

    public ScriptableObject populateGlobal(
            Context cx, VarScope scope, ScriptableObject global, boolean sealed) {
        var objProto = ScriptableObject.getObjectPrototype(scope);
        global.setPrototype(objProto);
        ScriptableObject.defineProperty(
                scope, ctorDesc.name.toString(), global, ctorDesc.attributes);
        for (var e : ctorDescs) {
            var f = new JSFunction(scope, e.funcDesc, null, Undefined.instance, null);
            f.setStandardPropertyAttributes(e.stdAttrs);
            if (e.name instanceof String) {
                global.put((String) e.name, global, f);
                global.setAttributes((String) e.name, e.attributes);
            } else {
                global.put((SymbolKey) e.name, global, f); // , e.attributes);
                global.setAttributes((SymbolKey) e.name, e.attributes);
            }
        }

        for (var p : ctorProps) {
            p.makeProp(cx, scope, global);
        }
        if (sealed) {
            global.sealObject();
        }
        return global;
    }

    /**
     * Build a constructor from this descriptor. The customStep will be called just before the
     * objects would be sealed.
     */
    public JSFunction buildConstructor(
            Context cx,
            VarScope scope,
            ScriptableObject proto,
            boolean sealed,
            BiConsumer<Context, JSFunction> customStep) {
        var ctor = new JSFunction(scope, ctorDesc.funcDesc, null, Undefined.instance, null);

        if (proto != null) {
            ctor.setPrototypeProperty(proto);
            ctor.setPrototypePropertyAttributes(ctorDesc.stdAttrs);
            proto.put("constructor", proto, ctor);
        }

        if (ctorDesc.name instanceof String) {
            ScriptableObject.defineProperty(
                    scope, (String) ctorDesc.name, ctor, ctorDesc.attributes);
        } else {
            ScriptableObject.defineProperty(
                    scope, (SymbolKey) ctorDesc.name, ctor, ctorDesc.attributes);
        }

        for (var e : ctorDescs) {
            var f = new JSFunction(scope, e.funcDesc, null, Undefined.instance, null);
            f.setStandardPropertyAttributes(e.stdAttrs);
            if (e.name instanceof String) {
                ctor.put((String) e.name, ctor, f);
                ctor.setAttributes((String) e.name, e.attributes);
            } else {
                ctor.put((SymbolKey) e.name, ctor, f); // , e.attributes);
                ctor.setAttributes((SymbolKey) e.name, e.attributes);
            }
        }

        for (var p : ctorProps) {
            p.makeProp(cx, scope, ctor);
        }

        if (proto != null) {
            var objProto = ScriptableObject.getObjectPrototype(scope);
            if (proto != objProto) {
                proto.setPrototype(objProto);
            }
            proto.setAttributes("constructor", DONTENUM);
            for (var e : protoDescs) {
                var f = new JSFunction(scope, e.funcDesc, null, Undefined.instance, null);
                f.setStandardPropertyAttributes(e.stdAttrs);
                if (e.name instanceof String) {
                    proto.put((String) e.name, proto, f);
                    proto.setAttributes((String) e.name, e.attributes);
                } else {
                    proto.put((SymbolKey) e.name, proto, f);
                    proto.setAttributes((SymbolKey) e.name, e.attributes);
                }
            }
            for (var p : protoProps) {
                p.makeProp(cx, scope, proto);
            }
        }

        customStep.accept(cx, ctor);
        if (sealed) {
            ctor.sealObject();
            if (proto != null) {
                proto.sealObject();
            }
        }
        return ctor;
    }

    public JSDescriptor<JSFunction> findProtoDesc(Object name) {
        for (var d : protoDescs) {
            if (name.equals(d.name)) {
                return d.funcDesc;
            }
        }
        return null;
    }

    public JSDescriptor<JSFunction> findCtorDesc(Object name) {
        for (var d : ctorDescs) {
            if (name.equals(d.name)) {
                return d.funcDesc;
            }
        }
        return null;
    }

    public JSDescriptor<JSFunction> ctorDesc() {
        return ctorDesc.funcDesc;
    }

    /**
     * Enum indicating the destination for an operation. CTOR indicates the constructor, and PROTO
     * indicates the proto.
     */
    public enum Destination {
        CTOR {
            @Override
            public Props<JSFunction> get(Builder<?> builder) {
                return builder.ctorProps;
            }
        },
        PROTO {
            @Override
            public Props<?> get(Builder<?> builder) {
                return builder.protoProps;
            }
        };

        public abstract Props<?> get(Builder<?> builder);
    }

    private static class Props<O extends ScriptableObject> {
        final List<FuncPropDesc<O>> funcs = new ArrayList<>();
        final List<PropDesc<O>> props = new ArrayList<>();
        final CompactDescriptorMap.Builder<Scriptable, O> map;
        final int attrs;

        Props(int attrs) {
            this.attrs = attrs;
            map = new CompactDescriptorMap.Builder<>();
        }

        void addFunction(FuncPropDesc<O> func) {
            funcs.add(func);
            map.withDescriptor(func.makeSlotDescriptor());
        }

        void addProp(PropDesc<O> prop) {
            props.add(prop);
            map.withDescriptor(prop.makeSlotDescriptor());
        }
    }

    /**
     * A builder for creating class descriptors. Usually created during static initialisation
     * methods can be added before finally calling {@link Builder#build()} to create the final
     * descriptor.
     */
    public static class Builder<P extends ScriptableObject> {
        private final JSDescriptor<JSFunction> ctor;
        private final Props<JSFunction> ctorProps;
        private final Props<P> protoProps;
        private final Object name;

        public Builder(String name) {
            this.name = name;
            this.ctor = null;
            this.ctorProps = new Props<>(DONTENUM);
            this.protoProps = new Props<>(DONTENUM | READONLY | PERMANENT);
        }

        public Builder(SymbolKey name) {
            this.name = name;
            this.ctor = null;
            this.ctorProps = new Props<>(DONTENUM);
            this.protoProps = new Props<>(DONTENUM | READONLY | PERMANENT);
        }

        /**
         * Create a builder for a constructor with the standard attributes for a built in EcmaScript
         * class that can only be called as a constructor.
         *
         * @param name the constructor's name
         * @param length the constructor's length property
         * @param ctor should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>}
         */
        public Builder(String name, int length, BuiltInJSCodeExec<JSFunction> ctor) {
            this.name = name;
            this.ctor = buildDescriptor(name, length, JSCode.NOT_CALLABLE, buildOptJSCode(ctor));
            this.ctorProps = new Props<>(DONTENUM);
            this.protoProps = new Props<>(DONTENUM | READONLY | PERMANENT);
        }

        public Builder(SymbolKey name, int length, BuiltInJSCodeExec<JSFunction> ctor) {
            this.name = name;
            this.ctor = buildDescriptor(name, length, JSCode.NOT_CALLABLE, buildOptJSCode(ctor));
            this.ctorProps = new Props<>(DONTENUM);
            this.protoProps = new Props<>(DONTENUM | READONLY | PERMANENT);
        }

        /**
         * Create a builder for a constructor with non-standard attributes that can only be called
         * as a constructor.
         *
         * @param name the constructor's name
         * @param length the constructor's length property
         * @param ctor should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>}
         * @param ctorAttrs the attributes for the constructor property in its owning scope
         * @param protoAttrs the attributes for the constructor's prototype property
         */
        public Builder(
                String name,
                int length,
                BuiltInJSCodeExec<JSFunction> ctor,
                int ctorAttrs,
                int protoAttrs) {
            this.name = name;
            this.ctor = buildDescriptor(name, length, buildOptJSCode(ctor));
            this.ctorProps = new Props<>(ctorAttrs);
            this.protoProps = new Props<>(protoAttrs);
        }

        /**
         * Create a builder for a constructor with the standard attributes for a built in EcmaScript
         * class that can be called as either a constructor of as a functio., which may have
         * different behaviours.
         *
         * @param name the constructor's name
         * @param length the constructor's length property
         * @param call should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>}. This is what will be executed if the constructor is used as
         *     a normal function.
         * @param construct should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>} This is what will be executed if the constructor is used as a
         *     constructor.
         */
        public Builder(
                String name,
                int length,
                BuiltInJSCodeExec<JSFunction> call,
                BuiltInJSCodeExec<JSFunction> construct) {
            this(name, length, call, construct, DONTENUM, READONLY | DONTENUM | PERMANENT);
        }

        public Builder(
                SymbolKey name,
                int length,
                BuiltInJSCodeExec<JSFunction> call,
                BuiltInJSCodeExec<JSFunction> construct) {
            this(name, length, call, construct, DONTENUM, READONLY | DONTENUM | PERMANENT);
        }

        public Builder(
                SymbolKey name,
                String ctorName,
                int length,
                BuiltInJSCodeExec<JSFunction> call,
                BuiltInJSCodeExec<JSFunction> construct) {
            this(
                    name,
                    ctorName,
                    length,
                    call,
                    construct,
                    DONTENUM,
                    READONLY | DONTENUM | PERMANENT);
        }

        /**
         * Create a builder for a constructor with the standard attributes that can be called as
         * either a constructor of as a functio., which may have different behaviours.
         *
         * @param name the constructor's name
         * @param length the constructor's length property
         * @param call should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>}. This is what will be executed if the constructor is used as
         *     a normal function.
         * @param construct should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>} This is what will be executed if the constructor is used as a
         *     constructor.
         * @param ctorAttrs the attributes for the constructor property in its owning scope
         * @param protoAttrs the attributes for the constructor's prototype property
         */
        public Builder(
                String name,
                int length,
                BuiltInJSCodeExec<JSFunction> call,
                BuiltInJSCodeExec<JSFunction> construct,
                int ctorAttrs,
                int protoAttrs) {
            this.name = name;
            this.ctor =
                    buildDescriptor(name, length, buildOptJSCode(call), buildOptJSCode(construct));
            this.ctorProps = new Props<>(ctorAttrs);
            this.protoProps = new Props<>(protoAttrs);
        }

        public Builder(
                SymbolKey name,
                int length,
                BuiltInJSCodeExec<JSFunction> call,
                BuiltInJSCodeExec<JSFunction> construct,
                int ctorAttrs,
                int protoAttrs) {
            this.name = name;
            this.ctor =
                    buildDescriptor(name, length, buildOptJSCode(call), buildOptJSCode(construct));
            this.ctorProps = new Props<>(ctorAttrs);
            this.protoProps = new Props<>(protoAttrs);
        }

        public Builder(
                SymbolKey name,
                String ctorName,
                int length,
                BuiltInJSCodeExec<JSFunction> call,
                BuiltInJSCodeExec<JSFunction> construct,
                int ctorAttrs,
                int protoAttrs) {
            this.name = name;
            this.ctor =
                    buildDescriptor(
                            ctorName, length, buildOptJSCode(call), buildOptJSCode(construct));
            this.ctorProps = new Props<>(ctorAttrs);
            this.protoProps = new Props<>(protoAttrs);
        }

        /**
         * Adds a method on the constructor with the standard property attributes for a method on a
         * built in constructor.
         *
         * @param name the method's name. The symbol will be used as the method's key in the owning
         *     scope, and text of that symbol will be used as the method's name.
         * @param length the method's length property
         * @param code should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>}. This is what will be executed when the method is called.
         * @return this {@link Builder}
         */
        public Builder<P> withMethod(
                Destination dest, SymbolKey name, int length, BuiltInJSCodeExec<JSFunction> code) {
            return withMethod(dest, name, length, code, DONTENUM, DONTENUM | READONLY);
        }

        /**
         * Adds a method on the constructor with the custom property attributes.
         *
         * @param name the method's name. The symbol will be used as the method's key in the owning
         *     scope, and text of that symbol will be used as the method's name.
         * @param length the method's length property
         * @param code should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>}. This is what will be executed when the method is called.
         * @param attributes the attributes for the method's property on the constructor
         * @param stdAttrs the attributes for the method's standard properties
         * @return this {@link Builder}
         */
        public Builder<P> withMethod(
                Destination dest,
                SymbolKey name,
                int length,
                BuiltInJSCodeExec<JSFunction> code,
                int attributes,
                int stdAttrs) {
            return withMethodInt(
                    dest, name, "[" + name.getName() + "]", length, code, attributes, stdAttrs);
        }

        /**
         * Adds a method on the constructor with the standard property attributes for a method on a
         * built in constructor.
         *
         * @param name the method's name.
         * @param length the method's length property
         * @param code should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>}. This is what will be executed when the method is called.
         * @return this {@link Builder}
         */
        public Builder<P> withMethod(
                Destination dest, String name, int length, BuiltInJSCodeExec<JSFunction> code) {
            return withMethod(dest, name, length, code, DONTENUM, DONTENUM | READONLY);
        }

        /**
         * Adds a method on the constructor with the custom property attributes.
         *
         * @param name the method's name.
         * @param length the method's length property
         * @param code should usually be a static method reference that can be cast as a {@link
         *     JSCodeExec<JSFunction>}. This is what will be executed when the method is called.
         * @param attributes the attributes for the method's property on the constructor
         * @param stdAttrs the attributes for the method's standard properties
         * @return this {@link Builder}
         */
        public Builder<P> withMethod(
                Destination dest,
                String name,
                int length,
                BuiltInJSCodeExec<JSFunction> code,
                int attributes,
                int stdAttrs) {
            return withMethodInt(dest, name, name, length, code, attributes, stdAttrs);
        }

        private Builder<P> withMethodInt(
                Destination dest,
                Object name,
                String descName,
                int length,
                BuiltInJSCodeExec<JSFunction> code,
                int attributes,
                int stdAttrs) {
            var props =
                    switch (dest) {
                        case CTOR -> this.ctorProps;
                        case PROTO -> this.protoProps;
                    };
            props.addFunction(
                    new FuncPropDesc<>(
                            name,
                            buildDescriptor(name, length, buildOptJSCode(code)),
                            attributes,
                            stdAttrs));
            return this;
        }

        /**
         * Adds an accessor based property to the constructor or prototype with custom property
         * attributes.
         *
         * @param dest destination for this property
         * @param name the property's name.
         * @param getter should usually be a static method reference that can be cast as a {@link
         *     LambdaSetterFunction}. This is what will be executed when the property is set..
         * @param attributes the attributes for the property on the prototype
         * @return this {@link Builder}
         */
        public Builder<P> withProp(
                Destination dest,
                String name,
                LambdaGetterFunction getter,
                LambdaSetterFunction setter,
                int attributes) {
            var props =
                    switch (dest) {
                        case CTOR -> this.ctorProps;
                        case PROTO -> this.protoProps;
                    };
            props.addProp(new LambdaGetSetPropDesc<>(name, getter, setter, attributes));
            return this;
        }

        /**
         * Version of {@link #withProp(Destination, String, LambdaGetterFunction,
         * LambdaSetterFunction, int)} that takes a {@link SymbolKey} as the name.
         */
        public Builder<P> withProp(
                Destination dest,
                SymbolKey name,
                LambdaGetterFunction getter,
                LambdaSetterFunction setter,
                int attributes) {
            var props =
                    switch (dest) {
                        case CTOR -> this.ctorProps;
                        case PROTO -> this.protoProps;
                    };
            props.addProp(new LambdaGetSetPropDesc<>(name, getter, setter, attributes));
            return this;
        }

        public Builder<P> withProp(
                Destination dest,
                String name,
                BuiltInDescriptor.Getter<?> getter,
                BuiltInDescriptor.Setter<?> setter,
                int attributes) {
            var props =
                    switch (dest) {
                        case CTOR -> this.ctorProps;
                        case PROTO -> this.protoProps;
                    };
            props.addProp(new BuiltInPropDesc(name, getter, setter, attributes));
            return this;
        }

        public Builder<P> withProp(
                Destination dest,
                SymbolKey name,
                BuiltInDescriptor.Getter<?> getter,
                BuiltInDescriptor.Setter<?> setter,
                int attributes) {
            var props =
                    switch (dest) {
                        case CTOR -> this.ctorProps;
                        case PROTO -> this.protoProps;
                    };
            props.addProp(new BuiltInPropDesc(name, getter, setter, attributes));
            return this;
        }

        /**
         * Version of {@link #withProp(Destination, String, LambdaGetterFunction,
         * LambdaSetterFunction, int)} that takes a {@link ValueCreator} rather than a getter and
         * setter.
         */
        public Builder<P> withProp(Destination dest, String name, ValueCreator creator) {
            dest.get(this).props.add(new CreateValuePropDesc<>(name, creator));
            return this;
        }

        /**
         * Version of {@link #withProp(Destination, SymbolKey, LambdaGetterFunction,
         * LambdaSetterFunction, int)} that takes a {@link ValueCreator} rather than a getter and
         * setter.
         */
        public Builder<P> withProp(Destination dest, SymbolKey name, ValueCreator creator) {
            dest.get(this).props.add(new CreateValuePropDesc<>(name, creator));
            return this;
        }

        /**
         * Convenience method to create an alias of the orignally named slot with the specified
         * attributes.
         */
        public static ValueCreator alias(String original, int attributes) {
            return (cx, scope, obj) ->
                    new PropertyDescriptor(obj.get(original, obj), attributes, true);
        }

        /** Convenience method to create an alias of the orignally named slot. */
        public static ValueCreator aliss(String original) {
            return alias(original, DONTENUM | READONLY | PERMANENT);
        }

        /**
         * Convenience method to create a slot with the specified value and attributes. This should
         * only be used for simply values such as strings, symbols, and numbers which remain truly
         * constant between contexts.
         */
        public static ValueCreator value(Object value, int attributes) {
            return (c, s, o) -> new PropertyDescriptor(value, attributes, true);
        }

        /**
         * Convenience method to create a slot with the specified value. This should only be used
         * for simply values such as strings, symbols, and numbers which remain truly constant
         * between contexts.
         */
        public static ValueCreator value(Object value) {
            return value(value, DONTENUM | READONLY | PERMANENT);
        }

        @SuppressWarnings("unchecked")
        private JSCode<JSFunction> buildOptJSCode(BuiltInJSCodeExec<JSFunction> code) {
            return new BuiltInJSCode(code, (JSCodeResume<JSFunction>) JSCodeResume.NULL_RESUMABLE);
        }

        private JSDescriptor<JSFunction> buildDescriptor(
                Object id, int length, JSCode<JSFunction> code) {
            return buildDescriptor(id, length, code, null);
        }

        private JSDescriptor<JSFunction> buildDescriptor(
                Object id, int length, JSCode<JSFunction> call, JSCode<JSFunction> construct) {
            String name =
                    id instanceof String ? (String) id : ("[" + ((SymbolKey) id).getName() + "]");
            var builder = new JSDescriptor.Builder<JSFunction>();
            builder.code = identityBuilder(call);
            builder.constructor = identityBuilder(construct);
            builder.name = name;
            builder.arity = length;
            // Built in functions do not default `thisObj` or perform
            // `toObject` on it unless specified, so we'll mark them as strict.
            builder.isStrict = true;
            builder.paramCount = length;
            var paramNames = new String[length];
            Arrays.fill(paramNames, "");
            builder.paramAndVarNames = paramNames;
            builder.paramIsConst = new boolean[length];
            builder.paramIsLet = new boolean[length];
            builder.paramAndVarCount = length;
            builder.sourceCodeProvider = BuiltInSourceCodeProvider.INSTANCE;
            builder.sourceStart = 0;
            builder.sourceEnd = 0;

            builder.hasPrototype = true;
            return builder.build(desc -> {});
        }

        public ClassDescriptor<P> build() {
            var ctorMap = new CompactDescriptorMap.Builder<Scriptable, JSFunction>();
            var ctorIter = ctorProps.map.build().iterator();
            while (ctorIter.hasNext()) {
                ctorMap.withDescriptor(ctorIter.next());
            }
            var protoMap = new CompactDescriptorMap.Builder<Scriptable, P>();
            var protoIter = protoProps.map.build().iterator();
            while (protoIter.hasNext()) {
                protoMap.withDescriptor(protoIter.next());
            }

            return new ClassDescriptor<P>(
                    new FuncPropDesc<JSFunction>(name, ctor, ctorProps.attrs, protoProps.attrs),
                    List.copyOf(ctorProps.funcs),
                    List.copyOf(ctorProps.props),
                    List.copyOf(protoProps.funcs),
                    List.copyOf(protoProps.props),
                    ctorMap.build(),
                    protoMap.build());
        }
    }

    static boolean isBuiltIn(JSCode<?> code) {
        return code instanceof BuiltInJSCode;
    }

    private static class BuiltInJSCode extends JSCode<JSFunction> implements Serializable {

        private static final long serialVersionUID = -346984669839537590L;

        private final JSCodeExec<JSFunction> exec;
        private final JSCodeResume<JSFunction> resume;

        private BuiltInJSCode(JSCodeExec<JSFunction> exec, JSCodeResume<JSFunction> resume) {
            this.exec = exec;
            this.resume = resume;
        }

        @Override
        public Object execute(
                Context cx,
                JSFunction executableObject,
                Object newTarget,
                VarScope scope,
                Object thisObj,
                Object[] args) {
            return exec.execute(cx, executableObject, newTarget, scope, thisObj, args);
        }

        @Override
        public Object resume(
                Context cx,
                JSFunction executableObject,
                Object state,
                VarScope scope,
                int operation,
                Object value) {
            return resume.resume(cx, executableObject, state, scope, operation, value);
        }

        @Serial
        private void readObject(ObjectInputStream stream)
                throws IOException, ClassNotFoundException {
            Context.checkDeserializationEnabled();
            stream.defaultReadObject();
        }

        @Serial
        private void writeObject(ObjectOutputStream stream) throws IOException {
            Context.checkSerializationEnabled();
            stream.defaultWriteObject();
        }

        @Serial
        private void readObjectNoData() throws InvalidObjectException {
            throw new InvalidObjectException("Missing serialized Rhino object data");
        }
    }

    public static BuiltInJSCodeExec<JSFunction> typeError() {
        return (c, f, nt, s, thisObj, args) -> {
            throw ScriptRuntime.typeErrorById("msg.only.from.new", f.getFunctionName());
        };
    }

    public interface BuiltInJSCodeExec<U extends ScriptOrFn<U>>
            extends JSCodeExec<U>, Serializable {}

    public interface BuiltInJSCodeResume<U extends ScriptOrFn<U>>
            extends JSCodeExec<U>, Serializable {}

    private static JSCode.Builder<JSFunction> identityBuilder(JSCode<JSFunction> code) {
        return new JSCode.Builder<JSFunction>() {
            @Override
            public JSCode<JSFunction> build() {
                return code;
            }
        };
    }
}
