package com.manageengine.ads.fw.onpremise.audit;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface AuditInterface {
   void updateAuditDetails(String var1, HttpServletRequest var2, JSONObject var3);
}
