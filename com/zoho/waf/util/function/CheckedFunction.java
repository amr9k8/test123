package com.zoho.waf.util.function;

@FunctionalInterface
public interface CheckedFunction<T, R> extends FunctionWithException<T, R, Exception> {
   @Override
   R apply(T var1) throws Exception;
}
