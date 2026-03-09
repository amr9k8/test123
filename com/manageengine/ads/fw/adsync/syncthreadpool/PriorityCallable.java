package com.manageengine.ads.fw.adsync.syncthreadpool;

import java.util.concurrent.Callable;

public interface PriorityCallable<T> extends Callable<T> {
   int getPriority();
}
