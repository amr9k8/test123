package com.manageengine.ads.fw.agent.passwordmanager;

import org.json.JSONObject;

public interface PasswordManager {
   void passwordReset(String var1, String var2, String var3, JSONObject var4);

   Boolean isValidUser(String var1, String var2, JSONObject var3);

   boolean isPwdPolicyEnabled(String var1);

   boolean isHIBPEnabled();
}
