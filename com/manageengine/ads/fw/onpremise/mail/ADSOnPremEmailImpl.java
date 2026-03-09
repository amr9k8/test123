package com.manageengine.ads.fw.onpremise.mail;

import com.manageengine.ads.fw.common.adapter.ADSEmailAdapter;

public abstract class ADSOnPremEmailImpl implements ADSEmailAdapter {
   @Override
   public void sendMail(String[] toAddress, String[] ccAddress, String subject, String bodyContent) {
   }

   @Override
   public void sendMail() {
   }

   @Override
   public boolean sendSyncMail() {
      return false;
   }
}
