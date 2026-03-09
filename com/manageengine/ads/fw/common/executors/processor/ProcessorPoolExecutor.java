package com.manageengine.ads.fw.common.executors.processor;

public interface ProcessorPoolExecutor {
   void addProcessor() throws IllegalAccessException;

   void waitForCompletion() throws InterruptedException;

   void shutdown() throws InterruptedException;

   void forceShutdown() throws InterruptedException;

   long getCurrentProcessors();

   long getMaxProcessors();

   void setMaxProcessors(long var1);
}
