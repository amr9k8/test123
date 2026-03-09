package com.manageengine.ads.fw.common.incident;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.text.MessageFormat;
import org.json.JSONArray;
import org.json.JSONObject;

public class ServiceDeskPlusUtil {
   public static String delimiter = "^&*@#";

   public static String getSDPMandatoryErrorMessage(JSONObject messageObj, String templateName, String toolName, Boolean isMessageNeedsToBeResolved) {
      JSONArray missingFields = messageObj.optJSONArray("fields");
      if (missingFields != null) {
         String fields = missingFields.join(",");
         fields = fields.replaceAll("\"", "");
         if (isMessageNeedsToBeResolved) {
            ADSResourceBundle rb = IncidentManagementUtil.getResourceBundle(UserHandler.getUserId());
            return MessageFormat.format(
               rb.getString(IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.SDP_MANDATORYFIELD_MESSAGE.getMessage()),
               fields,
               templateName,
               rb.getString(toolName)
            );
         } else {
            return IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.SDP_MANDATORYFIELD_MESSAGE.getMessage()
               + delimiter
               + fields
               + delimiter
               + templateName
               + delimiter
               + toolName;
         }
      } else {
         return "";
      }
   }

   public static String getRequestTemplateErrorMessage(JSONObject messageObj, Boolean isMessageNeedsToBeResolved) {
      String fieldName = messageObj.optString("field");
      if (fieldName == null || !fieldName.equals("template")) {
         return "";
      } else if (isMessageNeedsToBeResolved) {
         ADSResourceBundle rb = IncidentManagementUtil.getResourceBundle(UserHandler.getUserId());
         return rb.getString(IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.SDP_TEMPLATE_ERROR_MESSAGE.getMessage());
      } else {
         return IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.SDP_TEMPLATE_ERROR_MESSAGE.getMessage();
      }
   }
}
