package com.manageengine.ads.fw.common.security;

import org.json.JSONObject;

public interface ADSAsymmetricEnDecrypt {
   void init(JSONObject var1) throws Exception;

   String encrypt(String var1, String var2);

   String decrypt(String var1, String var2);

   JSONObject createAsymmetricKeys();
}
