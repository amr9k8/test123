package com.manageengine.ads.fw.common.compliance.analyzer.util;

import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceAnalyzerUtil {
   public static void initializeResultStatus(JSONObject status) throws JSONException {
      status.put(
         "SUCCESS",
         new JSONObject()
            .put("STATUS", ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getDisplayText())
            .put("VALUE", "ads.statuscode.displaytext.settings.enabled")
      );
      status.put(
         "FAILED",
         new JSONObject()
            .put("STATUS", ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getDisplayText())
            .put("VALUE", "ads.statuscode.displaytext.settings.disabled")
      );
      status.put(
         "UNABLE_VERIFY",
         new JSONObject()
            .put("STATUS", ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getDisplayText())
            .put("VALUE", "ads.statuscode.displaytext.settings.info")
      );
   }
}
