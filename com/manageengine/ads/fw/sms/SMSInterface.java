package com.manageengine.ads.fw.sms;

import org.json.JSONObject;

public interface SMSInterface {
   JSONObject getSMSServerSettings();

   void setSMSServerSettings(JSONObject var1) throws Exception;
}
