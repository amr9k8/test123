package com.manageengine.ads.fw.roboupdate.manual.process;

public interface ADSPPMProcessInterface {
   void init(int var1);

   void setHeader(String var1);

   void updateProgressBar(String var1);

   void updateProgressBar(int var1, String var2, String var3);

   void setCompleted();
}
