package com.manageengine.ads.fw.util.queue;

public interface Messenger<T> {
   boolean storeMessage(T var1);

   T getMessage();

   void shutdown();

   int size();

   boolean isEmpty();
}
