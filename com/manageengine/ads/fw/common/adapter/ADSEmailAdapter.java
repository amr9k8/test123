package com.manageengine.ads.fw.common.adapter;

public interface ADSEmailAdapter {
   void sendMail(String[] var1, String[] var2, String var3, String var4);

   void sendMail();

   boolean sendSyncMail();
}
