package com.manageengine.ads.fw.common.incident;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface IncidentManagementOperationInterface {
   void clearCache() throws Exception;

   JSONObject getCommonIncidentData(HttpServletRequest var1, ADSResourceBundle var2) throws Exception;

   void updateToolConnectionStatus(Boolean var1) throws Exception;
}
