package com.zoho.waf.util.function;

@FunctionalInterface
public interface CheckedSupplier<R, X extends Throwable> {
   R get() throws X;
}
