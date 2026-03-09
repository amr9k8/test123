package com.manageengine.ads.fw.integration;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.MessageFormat;
import java.util.Locale;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class IntegrationErrorHandler implements IntegrationConstants {
   public static final String CONNECT_EXCEPTION = "00000010";
   public static final String UNKNOWN_HOST_EXCEPTION = "00000020";
   public static final String FILE_NOT_FOUND_EXCEPTION = "00000030";
   public static final String MALFORMED_URL_EXCEPTION = "00000040";
   public static final String SSL_HANDSHAKE_EXCEPTION = "00000050";

   private static JSONObject getFormattedStatus(String severity, String statusMsg, String errorCode) {
      JSONObject props = new JSONObject();

      try {
         props.put("SEVERITY", severity);
         props.put("STATUS_MESSAGE", statusMsg);
         props.put("ERROR_CODE", errorCode);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return props;
   }

   public static JSONObject getErrorObject(String errorCode) {
      try {
         if (errorCode.equals("00000010")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.connect_refused", "00000010");
         }

         if (errorCode.equals("00000020")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.unknown_host", "00000020");
         }

         if (errorCode.equals("00000030")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.context", "00000030");
         }

         if (errorCode.equals("00000040")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.url_error", "00000040");
         }

         if (errorCode.equals("00000050")) {
            return getFormattedStatus(
               "ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.unsupported_protocol", "00000050"
            );
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return null;
   }

   public static String getStatusMessage(String errorCode, ADSResourceBundle resourceBundle) {
      return getStatusMessage(null, errorCode, resourceBundle);
   }

   public static String getStatusMessage(HttpServletRequest request, String status, ADSResourceBundle resourceBundle) {
      String statusMessage = "";

      try {
         JSONObject sstatus = new JSONObject(status);
         String statusCode = sstatus.optString("ERROR_CODE", null);
         if (statusCode.equalsIgnoreCase("00000001")) {
            statusMessage = "ads.admin.integration_settings.sync_now.no_product_configured";
         } else if (statusCode.equalsIgnoreCase("00000002")) {
            statusMessage = "ads.admin.integration_settings.sync_now.service_unavailable";
         } else if (statusCode.equalsIgnoreCase("00000003")) {
            statusMessage = MessageFormat.format(
               resourceBundle.getString("ads.admin.integration_settings.sync_now.hskey_auth_failed"), CommonUtil.getParentAppDisplayName()
            );
         } else if (statusCode.equalsIgnoreCase("00000004")) {
            statusMessage = "ads.admin.integration_settings.sync_now.no_user_found";
         } else if (statusCode.equalsIgnoreCase("00000005")) {
            statusMessage = "ads.admin.integration_settings.sync_now.no_domain_access";
         } else if (statusCode.equalsIgnoreCase("00000006")) {
            statusMessage = MessageFormat.format(
               resourceBundle.getString("ads.admin.integration_settings.sync_now.api_not_found"), CommonUtil.getParentAppDisplayName()
            );
         } else if (statusCode.equalsIgnoreCase("00000007")) {
            statusMessage = "ads.admin.integration_settings.sync_now.invalid_params";
         } else if (statusCode.equalsIgnoreCase("00000008")) {
            statusMessage = "ads.admin.integration_settings.sync_now.user_not_authorized";
         } else if (statusCode.equalsIgnoreCase("00000009")) {
            statusMessage = "ads.admin.integration_settings.sync_now.api_not_authorized";
         } else if (statusCode.equalsIgnoreCase("00000010")) {
            statusMessage = "ads.admin.integration_settings.sync_now.domain_not_found";
         } else if (statusCode.equalsIgnoreCase("00000011")) {
            statusMessage = MessageFormat.format(
               resourceBundle.getString("ads.admin.integration_settings.sync_now.connection_problem"), CommonUtil.getParentAppDisplayName()
            );
         } else {
            statusMessage = MessageFormat.format(
               resourceBundle.getString("ads.admin.integration_settings.sync_now.unexpected_error"),
               CommonUtil.getParentAppSupportEmail(request != null ? request.getLocale() : Locale.ENGLISH)
            );
         }
      } catch (Exception var6) {
         statusMessage = MessageFormat.format(
            resourceBundle.getString("ads.admin.integration_settings.sync_now.connection_problem"), CommonUtil.getParentAppDisplayName()
         );
      }

      return resourceBundle.getString(statusMessage);
   }
}
