package com.manageengine.ads.fw.common.javax.util;

@FunctionalInterface
public interface ThrowingCallable<R, E extends Throwable> {
   R call() throws E;
}
