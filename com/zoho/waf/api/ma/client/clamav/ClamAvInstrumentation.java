package com.zoho.waf.api.ma.client.clamav;

public abstract class ClamAvInstrumentation {
   protected abstract void startClamAVConnectionCall();

   protected abstract void completeClamAVConnectionCallExp(Exception var1);

   protected abstract void completeClamAVConnectionCall();

   protected abstract void startClamAVCall();

   protected abstract void completeClamAVCall(boolean var1);
}
