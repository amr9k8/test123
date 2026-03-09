package com.manageengine.ads.fw.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSErrorHandler {
   public static String errorMessage;
   private static Logger out = Logger.getLogger("ADSLogger");
   private static final String ERROR_CODE_TABLE = "ADSErrorCodes";
   public static final String POWERSHELL_ERROR = "00001";
   public static final String INVALID_CREDENTIAL = "00002";
   public static final String ENABLE_API = "00003";
   public static final String NETWORK_ERROR = "00004";
   public static final String PROXY_ERROR = "00005";
   public static final String INVALID_DOMAIN = "00006";
   public static final String INVALID_USER_OR_PASS = "00007";
   public static final String ACCESS_DENIED = "00008";
   public static final String INTERNAL_SERVER_ERROR = "00009";
   public static final String CERTIFICATE_NOT_FOUND = "00010";
   public static final String INSTALLED_CERTIFICATE_NEEDED_RESTART = "00011";
   public static final String SERVER_UNREACHABLE = "00012";
   public static final String UNKNOWN_USER = "00013";
   public static final String UNKNOWN_EMAIL = "00014";
   public static final String INVALID_PASSWORD = "00015";
   public static final String DISABLED_USER = "00016";
   public static final String PORT_OUT_OF_RANGE = "00017";
   public static final String INVALID_PORT = "00018";
   public static final String INVALID_SCHEMA = "00019";
   public static final String DOMAIN_NOT_VERIFIED = "00020";
   public static final String INVALID_API = "00021";
   public static final String INVALID_API_KEY = "00022";
   public static final String IP_RESTRICTION = "00023";
   public static final String INVALID_HEADER = "00024";
   public static final String OPERATION_NOT_ALLOWED = "00025";
   public static final String INVALID_CLASS_PATH = "00026";
   public static final String INVALID_TOKEN = "00027";
   public static final String PWD_CHANGE_SUCCESS = "00028";
   public static final String INVALID_SECURITY_TOKEN = "00029";
   public static final String ENABLE_GOOGLE_API = "00030";
   public static final String INVALID_CLIENT_ID_SECRET = "00031";
   public static final String O365_POWERSHELL_ERROR = "00032";
   public static final String INVALID_HOST_PORT = "00033";
   public static final String INVALID_SID = "00034";
   public static final String INVALID_SERVICE_NAME = "00035";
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
   public static final String INVALID_CERTIFICATE = "00000013";
   public static final String SERVER_RUNNING = "00000000";
   public static final String CONNECT_EXCEPTION = "00000100";
   public static final String UNKNOWN_HOST_EXCEPTION = "00000200";
   public static final String FILE_NOT_FOUND_EXCEPTION = "00000300";
   public static final String MALFORMED_URL_EXCEPTION = "00000400";
   public static final String SOCKET_EXCEPTION = "00000500";
   public static final String NOT_INTEGRATED = "00000600";
   public static final String INVALID_USER_ACCOUNT = "00001000";
   public static final String ACCOUNT_LOCKED_BAD_LOGIN = "00002000";
   public static final String INVALID_ACCOUNT_CREDENTIALS = "00003000";
   public static final String USER_NOT_SUPER_ADMIN = "00004000";
   public static final String SERVER_NOT_OPERATIONAL = "00005000";
   public static final String USER_ACC_DISABLED = "00006000";
   public static final String USER_ACC_DEACTIVATED = "00007000";
   public static final String USER_ACC_LOCKED = "00008000";
   public static final String PASSWORD_STRENGTH_FAILS = "00010000";
   public static final String PASSWORD_SAME = "00020000";
   public static final String PASSWORD_CHANGE_RESTRICTED = "00030000";
   public static final String PASSWORD_ENTERED_INCORRECT = "00040000";
   public static final String PASSWORD_MATCHES_OLD_PASSWORD = "00050000";

   public static String getFormattedError(String errorCode) {
      JSONObject formattedError = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSErrorCodes", "ERROR_CODE"), Long.parseLong(errorCode), 0, false);
         DataObject dataobject = CommonUtil.getCachedPersistence().get("ADSErrorCodes", c);
         Row r = dataobject.getFirstRow("ADSErrorCodes");
         formattedError.put("ERROR_CODE", r.get("ERROR_CODE"));
         formattedError.put("ERROR_KEY", r.get("ERROR_KEY"));
         formattedError.put("SEVERITY", r.get("SEVERITY"));
         formattedError.put("DISPLAY_TEXT", r.get("DISPLAY_TEXT"));
         formattedError.put("TEXT_KEY", r.get("TEXT_KEY"));
      } catch (DataAccessException var5) {
         out.log(Level.INFO, "Invalid Error Code");
         var5.printStackTrace();
      } catch (JSONException var6) {
         out.log(Level.INFO, "Invalid Error Code");
         var6.printStackTrace();
      }

      return formattedError.toString();
   }

   protected static JSONObject getFormattedStatus(String severity, String statusMsg, String errorCode) {
      JSONObject status = new JSONObject();

      try {
         status.put("SEVERITY", severity);
         status.put("STATUS_MESSAGE", statusMsg);
         status.put("ERROR_CODE", errorCode);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return status;
   }

   public static JSONObject getErrorObject(String errorCode) {
      if (errorCode.equals("00000000")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.success", "ads.admin.integration_settings.message.server_up_running", errorCode);
      } else if (errorCode.equals("00000600")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.product_not_integrated", errorCode);
      } else if (errorCode.equals("00000100")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.connect_refused", errorCode);
      } else if (errorCode.equals("00000200")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.unknown_host", errorCode);
      } else if (errorCode.equals("00000300")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.context", errorCode);
      } else if (errorCode.equals("00000400")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.url_error", errorCode);
      } else if (errorCode.equals("00000012")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.unsupported_protocol", errorCode);
      } else if (errorCode.equals("00000500")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.socket_exception", errorCode);
      } else if (errorCode.equals("00000001")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.no_product_configured", errorCode);
      } else if (errorCode.equals("00000002")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.service_unavailable", errorCode);
      } else if (errorCode.equals("00000003")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.hskey_auth_failed", errorCode);
      } else if (errorCode.equals("00000004")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.no_user_found", errorCode);
      } else if (errorCode.equals("00000005")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.no_domain_access", errorCode);
      } else if (errorCode.equals("00000006")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.api_not_found", errorCode);
      } else if (errorCode.equals("00000007")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.invalid_params", errorCode);
      } else if (errorCode.equals("00000008")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.user_not_authorized", errorCode);
      } else if (errorCode.equals("00000009")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.api_not_authorized", errorCode);
      } else if (errorCode.equals("00000010")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.domain_not_found", errorCode);
      } else if (errorCode.equals("00000011")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.restapi.error.connection_timed_out", errorCode);
      } else if (errorCode.equals("00001000")) {
         return getFormattedStatus(
            "ads.admin.integration_settings.severity.severe", "ads.login.authentication_error_no_such_account_configured_for_the_user", errorCode
         );
      } else if (errorCode.equals("00002000")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.login.common.error.acc_has_locked", errorCode);
      } else if (errorCode.equals("00003000")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.login.common.error.invalid_login", errorCode);
      } else if (errorCode.equals("00004000")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.authentication.error.user_not_super_admin", errorCode);
      } else if (errorCode.equals("00007")) {
         return getFormattedStatus(
            "ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.authentication_required", errorCode
         );
      } else if (errorCode.equals("00010000")) {
         return getFormattedStatus(
            "ads.admin.personalize.message.change_password.severity.severe", "ads.admin.personalize.message.password_strength.fail", errorCode
         );
      } else if (errorCode.equals("00020000")) {
         return getFormattedStatus(
            "ads.admin.personalize.message.change_password.severity.severe", "ads.admin.personalize.message.fail.old_pwd.new_pwd.not_same", errorCode
         );
      } else if (errorCode.equals("00030000")) {
         return getFormattedStatus(
            "ads.admin.personalize.message.change_password.severity.severe", "ads.admin.personalize.message.change_password.restricted", errorCode
         );
      } else if (errorCode.equals("00040000")) {
         return getFormattedStatus(
            "ads.admin.personalize.message.change_password.severity.severe", "ads.admin.forcepasswordreset.confirm_password.password_error", errorCode
         );
      } else if (errorCode.equals("00000013")) {
         return getFormattedStatus("ads.admin.personalize.message.change_password.severity.severe", "ads.saml.config.error.certificate_invalid", errorCode);
      } else if (errorCode.equals("00005000")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.error.native.servers_not_operational", errorCode);
      } else if (errorCode.equals("00006000")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.acc_disabled", errorCode);
      } else if (errorCode.equals("00007000")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.acc_deactivated", errorCode);
      } else if (errorCode.equals("00008000")) {
         return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.acc_locked", errorCode);
      } else {
         return errorCode.equals("00050000")
            ? getFormattedStatus(
               "ads.admin.personalize.message.change_password.severity.severe",
               "ads.admin.forcepasswordreset.pswdstrength.password_reuse_prohibited",
               errorCode
            )
            : null;
      }
   }
}
