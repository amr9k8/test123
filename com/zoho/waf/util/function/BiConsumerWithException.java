package com.zoho.waf.util.function;

@FunctionalInterface
public interface BiConsumerWithException<T, U> extends CheckedBiConsumer<T, U, Exception> {
}
