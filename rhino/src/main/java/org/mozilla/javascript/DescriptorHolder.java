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

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((descriptor == null) ? 0 : descriptor.hashCode());
        result = prime * result + offset;
        result = prime * result + flatOffset;
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        DescriptorHolder other = (DescriptorHolder) obj;
        if (descriptor == null) {
            if (other.descriptor != null)
                return false;
        } else if (!descriptor.equals(other.descriptor))
            return false;
        if (offset != other.offset)
            return false;
        if (flatOffset != other.flatOffset)
            return false;
        return true;
    }

}
