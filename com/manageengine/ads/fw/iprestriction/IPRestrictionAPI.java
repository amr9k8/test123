package com.manageengine.ads.fw.iprestriction;

import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.audit.AuditInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ResourceBundle;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class IPRestrictionAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile IPRestrictionAPI instance = null;
   private static AuditInterface auditInterface = null;

   public static IPRestrictionAPI getInstance() {
      if (instance == null) {
         synchronized (IPRestrictionAPI.class) {
            if (instance == null) {
               instance = new IPRestrictionAPI();
            }
         }
      }

      return instance;
   }

   private IPRestrictionAPI() {
   }

   public String getAllSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();
      result.put("IS_PARENT_PRODUCT", CommonUtil.isParentProduct());
      result.put("PRODUCT_LIST_DETAILS", IPRestrictionHandler.getIntegProductSettings());
      CommonUtil.setResponseJSON(response, result.toString());
      return null;
   }

   public String getSettings(HttpServletRequest request, HttpServletResponse response) {
      CommonUtil.setResponseJSON(response, IPRestrictionHandler.getSettings().toString());
      return null;
   }

   public String saveSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject ipDetails = new JSONObject(request.getParameter("ipDetails") != null ? request.getParameter("ipDetails") : new JSONObject().toString());

      try {
         if (!IPRestrictionHandler.isSameClientIp(request.getRemoteAddr(), ipDetails)) {
            if (ipDetails.has("CHECK_USERIP")) {
               ipDetails.remove("CHECK_USERIP");
            }

            JSONObject responseStatus = IPRestrictionHandler.saveSettings(ipDetails);
            CommonUtil.setResponseJSON(response, responseStatus.toString());
            if (auditInterface == null) {
               auditInterface = ADSObjectBuilder.getInstance().getAuditImpl();
            }

            ResourceBundle rb = I18N.getInstance().getBundle();
            String message = "ads.admin.logonsettings.ip_restriction.updated";
            if (!ipDetails.has("IS_ALLOWED_IPS") && ipDetails.has("IS_ENABLED")) {
               message = ipDetails.getBoolean("IS_ENABLED")
                  ? "ads.admin.logonsettings.ip_restriction.enabled"
                  : "ads.admin.logonsettings.ip_restriction.disabled";
            }

            JSONObject auditDetails = new JSONObject();
            auditDetails.put("AUDIT_NAME", "SaveIpRestrictionSetting");
            auditDetails.put("AUDIT_MESSAGE", rb.getString(message));
            auditDetails.put("STATUS", responseStatus);
            auditInterface.updateAuditDetails("IP_RESTRICTION", request, auditDetails);
         }
      } catch (Exception var8) {
         JSONObject result = new JSONObject();
         result.put("eSTATUS", var8.getMessage());
         CommonUtil.setResponseJSON(response, result.toString());
      }

      return null;
   }
}
