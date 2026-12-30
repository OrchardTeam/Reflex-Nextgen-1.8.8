package net.caffeinemc.mods.sodium.client.util.collections;


public interface WriteQueue<E> {
    void ensureCapacity(int numElements);

    void enqueue(E e);
}
