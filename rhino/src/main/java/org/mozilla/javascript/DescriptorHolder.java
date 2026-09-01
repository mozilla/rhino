package org.mozilla.javascript;

class DescriptorHolder<U extends PropHolder<U>, O extends SlotMapOwner<U>> {
    final SlotDescriptor<?, U, O> descriptor;
    final short offset;
    final short flatOffset;
    final short next;

    DescriptorHolder(
            SlotDescriptor<?, U, O> descriptor, short offset, short flatOffset, short next) {
        this.descriptor = descriptor;
        this.offset = offset;
        this.flatOffset = flatOffset;
        this.next = next;
    }

    short nextOffset() {
        return (short) (offset + descriptor.requiredStorage());
    }

    SlotDescriptor<?, U, O> getDescriptor() {
        return descriptor;
    }

    int getOffset() {
        return offset;
    }

    int getFlatOffset() {
        return flatOffset;
    }

    DescriptorHolder<U, O> getNext(DescriptorHolder<U, O>[] map) {
        return next == -1 ? null : map[this.next];
    }

    DescriptorHolder<U, O> getOrderedNext(CompactDescriptorMap<U, O> map) {
        int pos = flatOffset + 1;
        DescriptorHolder<U, O> holder = null;
        while (pos < map.flatDescs.length && (holder = map.flatDescs[pos]) == null) {
            pos++;
        }
        if (pos == map.flatDescs.length) return null;
        return holder;
    }

    // We need methods to:
    // 1. Replace the descriptor?
    DescriptorHolder<U, O> withNext(short next) {
        return new DescriptorHolder<>(descriptor, offset, flatOffset, next);
    }
}
