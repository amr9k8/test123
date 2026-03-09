package com.manageengine.ads.fw.common.javax.util;

@FunctionalInterface
public interface ThrowingRunnable<E extends Throwable> {
   void run() throws E;
}
