package com.manageengine.idmf.fw.directory;

import org.json.JSONObject;

public interface IDMCloudDirectory {
   JSONObject createToken(JSONObject var1);

   void updateToken(JSONObject var1);

   JSONObject getAuthenticationProperties() throws Exception;
}
