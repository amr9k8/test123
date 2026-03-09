package com.manageengine.ads.fw.common.executors.processor;

public interface QueueProcessor<E> extends Runnable {
   void preInvoke();

   void postInvoke();

   void stop() throws InterruptedException;

   Thread start();

   boolean isCompleted();

   void waitForCompletion() throws InterruptedException;

   int getCurrentRunningThreads();

   void process(E var1) throws Exception;

   void stopIfQueueIsEmpty();

   boolean processStatus();
}
