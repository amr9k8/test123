package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.common.api.RestAPIErrorHandler;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RestAPIErrorHandlerImpl implements RestAPIErrorHandler {
   public static final String COMMUNICATION_FAILED = "ads.admin.logonsettings.status.communicationfailed";
   public static final String COMPONENT_UNAVAILABLE = "ads.admin.logonsettings.status.unavailable";
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String NO_PRODUCT_CONFIGURED = "00000001";
   public static final String SERVICE_UNAVILABLE = "00000002";
   public static final String HSKEY_AUTH_FAILED = "00000003";
   public static final String NO_USER_FOUND = "00000004";
   public static final String NO_DOMAIN_ACCESS = "00000005";
   public static final String API_NOT_FOUND = "00000006";
   public static final String INVALID_PARAMS = "00000007";
   public static final String USER_NOT_AUTH = "00000008";
   public static final String API_NOT_AUTH = "00000009";
   public static final String DOMAIN_NOT_FOUND = "00000010";
   public static final String CONNECTION_TIMED_OUT = "00000011";
   public static final String SSL_HANDSHAKE_EXCEPTION = "00000012";
   public static final String USER_IS_DISABLED = "00000013";
   public static final String URL_RESTRICTED_FOR_DEMO = "00000014";
   public static final String ORG_NOT_FOUND = "00000015";
   public static final String ORG_NOT_INITIALIZED = "00000016";
   public static final String REQUEST_METHOD_NOT_ALLOWED = "00000017";
   public static final String ACCESS_TOKEN_INVALID = "00000018";
   public static final String REFRESH_INTERVAL_CHANGED = "00000019";
   public static final String CONNECTION_ERROR = "00000020";

   public Properties getFormattedStatus(String severity, String statusMsg, String errorCode) {
      Properties props = new Properties();

      try {
         props.put("SEVERITY", severity);
         props.put("STATUS_MESSAGE", statusMsg);
         props.put("eSTATUS", statusMsg);
         props.put("ERROR_CODE", errorCode);
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return props;
   }

   @Override
   public Properties getErrorProperties(String errorCode) {
      return this.getErrorProperties(errorCode, null);
   }

   @Override
   public Properties getErrorProperties(String errorCode, Properties params) {
      if (errorCode.equals("00000001")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.no_product_configured", "00000001");
      } else if (errorCode.equals("00000002")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.service_unavailable", "00000002");
      } else if (errorCode.equals("00000003")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.hskey_auth_failed", "00000003");
      } else if (errorCode.equals("00000004")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.no_user_found", "00000004");
      } else if (errorCode.equals("00000005")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.no_domain_access", "00000005");
      } else if (errorCode.equals("00000006")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.api_not_found", "00000006");
      } else if (errorCode.equals("00000007")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.invalid_params", "00000007");
      } else if (errorCode.equals("00000008")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.user_not_authorized", "00000008");
      } else if (errorCode.equals("00000009")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.api_not_authorized", "00000009");
      } else if (errorCode.equals("00000010")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.domain_not_found", "00000010");
      } else if (errorCode.equals("00000011")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.connection_timed_out", "00000011");
      } else if (errorCode.equals("00000012")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.ssl_handshake_exception", "00000012");
      } else if (errorCode.equals("00000013")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.user_is_disabled", "00000013");
      } else if (errorCode.equals("00000014")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.url_restricted_for_demo", "00000014");
      } else if (errorCode.equals("00000015")) {
         return this.getFormattedStatus("SEVERE", "ads.error.organization.not.configured", "00000015");
      } else if (errorCode.equals("00000016")) {
         return this.getFormattedStatus("SEVERE", "ads.error.organization.not.initialized", "00000016");
      } else if (errorCode.equals("00000017")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.http_method_not_allowed", "00000017");
      } else if (errorCode.equals("00000018")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.access_token_invalid", "00000018");
      } else if (errorCode.equals("00000019")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.refresh_interval_changed", "00000019");
      } else {
         return errorCode.equals("00000020") ? this.getFormattedStatus("SEVERE", "ads.restapi.error.connection_error", "00000020") : null;
      }
   }
}
