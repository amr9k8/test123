package com.manageengine.ads.startup.process;

public interface OutputProcesser {
   boolean processOutput(String var1);

   boolean processError(String var1);

   void endStringReached();

   void terminated();
}
