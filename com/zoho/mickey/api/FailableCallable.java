package com.zoho.mickey.api;

public interface FailableCallable<R, T extends Throwable> {
   R call() throws T;
}
