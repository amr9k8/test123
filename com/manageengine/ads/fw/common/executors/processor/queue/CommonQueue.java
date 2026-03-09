package com.manageengine.ads.fw.common.executors.processor.queue;

public interface CommonQueue<E> {
   void add(E var1) throws Exception;

   void put(E var1) throws Exception;
}
