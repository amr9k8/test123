package com.manageengine.ads.fw.mail;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import org.json.JSONObject;

public interface MailInterface {
   JSONObject getMailServerSettings();

   void setMailServerSettings(JSONObject var1, boolean... var2) throws Exception;

   void sendMail(JSONObject var1, JSONObject var2, ADSResourceBundle var3, boolean... var4) throws Exception;

   void sendBulkMailMsg(JSONObject var1, JSONObject var2, boolean var3) throws Exception;

   Boolean sendMailWithRetry(JSONObject var1, JSONObject var2, ADSResourceBundle var3);
}
