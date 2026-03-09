package com.manageengine.idmf.fw.iamapps.server.passwordSync;

import org.json.JSONObject;

public interface PasswordSynchronizer {
   boolean authenticate(JSONObject var1) throws Exception;

   void resetPassword(JSONObject var1) throws Exception;

   void changePassword(JSONObject var1) throws Exception;

   void unlockUser(JSONObject var1) throws Exception;

   boolean connectAccount(JSONObject var1) throws Exception;

   JSONObject getUserDetails(JSONObject var1) throws Exception;

   void setProxySettings() throws Exception;

   Object getStatus();
}
