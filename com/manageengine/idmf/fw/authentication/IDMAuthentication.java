package com.manageengine.idmf.fw.authentication;

import org.json.JSONArray;
import org.json.JSONObject;

public interface IDMAuthentication {
   String getTagName() throws Exception;

   void constructDirectoryInfo(JSONArray var1, String var2);

   JSONObject getUserDirectories(long var1, String var3);

   JSONObject getDirectoryInfo(Long var1);

   String requestAuthorization(JSONObject var1);

   JSONObject handleAuthorization(JSONObject var1);

   boolean verifyAuthenticatedDirectoryUser(Long var1, String var2, String var3, JSONObject var4);

   boolean verifyAuthenticatedUser(String var1, String var2, JSONObject var3);

   JSONObject getAuthenticationProperties() throws Exception;

   boolean authenticate(String var1, String var2, Long var3, String var4, String var5) throws Exception;
}
