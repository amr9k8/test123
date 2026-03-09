package com.manageengine.ads.fw.authentication.twofactor;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface ADSTwoFactorAuditInterface {
   void updateAuditDetails(HttpServletRequest var1, String var2, String var3, String var4, Boolean var5, String var6);

   void updateConfigAuditDetails(HttpServletRequest var1, String var2, String var3, JSONObject var4);
}
