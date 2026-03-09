package com.zoho.mickey.api;

public interface FailableRunnable<T extends Throwable> {
   void run() throws T;
}
