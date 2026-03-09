package com.manageengine.ads.fw.mobile.pushnotification;

import org.json.JSONObject;

public interface PNServiceProviderInterface {
   String sendSingleMsgNotification(JSONObject var1, JSONObject var2, int var3, String var4) throws Exception;

   String sendPerDeviceMsgNotification(JSONObject var1, int var2, String var3) throws Exception;
}
