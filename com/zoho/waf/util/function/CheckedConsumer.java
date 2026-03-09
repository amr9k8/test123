package com.zoho.waf.util.function;

@FunctionalInterface
public interface CheckedConsumer<T, X extends Exception> {
   void accept(T var1) throws X;
}
