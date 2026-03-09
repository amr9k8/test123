package com.manageengine.ads.fw.mail;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class MailThread extends Thread {
   private static Logger out = Logger.getLogger("ADSLogger");
   private JSONObject mailProps = null;
   private JSONObject serverProps = null;

   public MailThread(JSONObject mailProps, JSONObject serverProps) {
      this.mailProps = mailProps;
      this.serverProps = serverProps;
   }

   @Override
   public void run() {
      try {
         String toAddress = this.mailProps.optString("TO_ADDRESSES", null);
         if (toAddress != null) {
            String[] to = toAddress.split(",");

            for (int i = 0; i < to.length; i++) {
               this.mailProps.put("TO_ADDRESSES", toAddress);
               MailAction.sendMail(this.mailProps, this.serverProps);
            }
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }
   }
}
