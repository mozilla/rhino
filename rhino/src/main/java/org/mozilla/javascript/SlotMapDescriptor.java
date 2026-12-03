package org.mozilla.javascript;

import java.util.ArrayList;
import java.util.List;

public class SlotMapDescriptor<T extends PropHolder<T>, O extends SlotMapOwner<T>> {

    private final List<SlotDescriptor<?, T, O>> slots;
    private final int[] attributes;
    private final CompactDescriptorMap<T, O> descriptors;

    private SlotMapDescriptor(List<SlotDescriptor<?, T, O>> slots, int[] attributes) {
        this.slots = slots;
        this.attributes = attributes;
        var builder = new CompactDescriptorMap.Builder<T, O>();
        for (var slot : slots) {
            builder = builder.withDescriptor(slot);
        }
        this.descriptors = builder.build();
    }

    SlotMap<T> buildMap(VarScope scope, O owner) {
        return SlotMapOwner.createSlotMap(scope, descriptors, owner);
    }

    public void installMap(VarScope scope, O owner) {
        owner.setMap(buildMap(scope, owner));
    }

    public static class Builder<T extends PropHolder<T>, O extends SlotMapOwner<T>> {
        List<SlotDescriptor<?, T, O>> slots = new ArrayList<>();
        List<Integer> attributes = new ArrayList<>();

        public Builder() {}

        public Builder(SlotDescriptor<?, T, O> descriptor, int attributes) {
            slots.add(descriptor);
            this.attributes.add(attributes);
        }

        private Builder(SlotMapDescriptor<T, O> old) {
            slots = new ArrayList<>(old.slots);
            attributes = new ArrayList<>(old.attributes.length * 2);
            for (int i = 0; i < old.attributes.length; i++) {
                attributes.add(old.attributes[i]);
            }
        }

        public static <T extends PropHolder<T>, O extends SlotMapOwner<T>>
                Builder<T, O> startingWith(SlotDescriptor<?, T, O> descriptor, int attributes) {
            return new Builder<>(descriptor, attributes);
        }

        public static <T extends PropHolder<T>, O extends SlotMapOwner<T>> Builder<T, O> extending(
                SlotMapDescriptor<T, O> start) {
            return new Builder<>(start);
        }

        public Builder<T, O> withSlot(SlotDescriptor<?, T, O> descriptor, int attributes) {
            slots.add(descriptor);
            this.attributes.add(attributes);
            return this;
        }

        public SlotMapDescriptor<T, O> build() {
            return new SlotMapDescriptor<>(
                    List.copyOf(slots), attributes.stream().mapToInt(v -> v).toArray());
        }
    }
}
