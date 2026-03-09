package com.manageengine.ads.fw.onpremise.wrapper;

public interface WrapperPreProcessor {
   boolean canRestart();

   boolean canStop();

   void preRestart();

   void preStop();
}
