package com.manageengine.ads.fw.common.javax.util;

@FunctionalInterface
public interface ThrowingConsumer<T, E extends Throwable> {
   void accept(T var1) throws E;
}
