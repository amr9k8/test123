package com.manageengine.idmf.fw.mail;

import java.util.HashMap;
import java.util.List;
import org.json.JSONObject;

public interface IDMMailerInterface {
   String getFromAddress();

   String getCurrentUserEmail();

   String getEmailBody();

   String getEmailBodyText();

   String getEmailBodyHTML();

   List<String> getToAddresses();

   List<String> getCcAddresses();

   HashMap<String, String> getHTTPHeaders();

   List<HashMap<String, Object>> getMacroMap(IDMMailerInfo var1);

   boolean sendMail(IDMMailerInfo var1);

   boolean sendMail(IDMMailerInfo var1, JSONObject var2);

   boolean sendSyncMail(IDMMailerInfo var1, JSONObject var2);
}
