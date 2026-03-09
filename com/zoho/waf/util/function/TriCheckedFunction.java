package com.zoho.waf.util.function;

@FunctionalInterface
public interface TriCheckedFunction<T, U, V, R, X extends Throwable> {
   R apply(T var1, U var2, V var3) throws X;
}
