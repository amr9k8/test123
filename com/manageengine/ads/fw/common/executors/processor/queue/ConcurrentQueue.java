package com.manageengine.ads.fw.common.executors.processor.queue;

public interface ConcurrentQueue<E> extends CommonQueue<E> {
   void lock();

   void unlock();

   int size();

   boolean remove(E var1) throws IllegalArgumentException;

   int getDefaultMaxSize();

   void releaseAll();

   E get(long var1) throws InterruptedException;

   E get(boolean var1) throws InterruptedException;

   E get() throws InterruptedException;

   boolean contains(E var1);
}
