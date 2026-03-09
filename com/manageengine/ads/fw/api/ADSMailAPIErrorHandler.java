package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSMailAPIErrorHandler extends ExposedAPIErrorHandlerImpl {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final String INVALID_FROM_MAIL_ID = "MS001";
   public static final String INVALID_ADMIN_MAIL_ID = "MS002";
   public static final String INVALID_ADDRESS = "MS003";
   public static final String INVALID_SETTINGS = "MS004";
   public static final String SERVER_DOWN = "MS005";
   public static final String INCORRECT_AUTHENTICATION = "MS006";
   public static final String UNRECOGNIZED_SSL = "MS007";
   public static final String INVALID_DOMAIN = "MS008";
   public static final String HAS_ZOHOCORP_DOMAIN = "MS009";
   public static final String INVALID_SERVER_OR_PORT = "MS010";
   public static final String AUTHENTICATION_REQUIRED = "MS011";
   public static final String TLS_ENABLED = "MS012";
   public static final String INVALID_CONNECTION_TYPE = "MS013";
   public static final String INVALID_PORT = "MS014";

   @Override
   public JSONObject getErrorResponse(String code) {
      return this.getFormattedStatus(code, "");
   }

   public JSONObject getFormattedStatus(String code, String description) {
      JSONObject error = super.getErrorResponse(code);
      if (error != null) {
         return error;
      } else {
         ADSResourceBundle rb = null;

         try {
            rb = I18N.getInstance().getBundle();
            description = rb.getString(description);
         } catch (Exception var7) {
            logger.log(Level.INFO, "Unable to get resource bundle. ", (Throwable)var7);
            return super.getErrorResponse(code, description);
         }

         description = description + " ";
         switch (code) {
            case "MS001":
               description = rb.getString("ads.restapi.mailapi.error.invalid_from_mail_id");
               break;
            case "MS002":
               description = rb.getString("ads.restapi.mailapi.error.invalid_admin_mail_id");
               break;
            case "MS003":
               description = description + rb.getString("ads.restapi.mailapi.error.invalid_address");
               break;
            case "MS004":
               description = description + rb.getString("ads.restapi.mailapi.error.invalid_settings");
               break;
            case "MS005":
               description = description + rb.getString("ads.restapi.mailapi.error.server_down");
               break;
            case "MS006":
               description = description + rb.getString("ads.restapi.mailapi.error.incorrect_authentication");
               break;
            case "MS007":
               description = description + rb.getString("ads.restapi.mailapi.error.unrecognized_ssl");
               break;
            case "MS008":
               description = description + rb.getString("ads.restapi.mailapi.error.invalid_domain");
               break;
            case "MS009":
               description = description + rb.getString("ads.restapi.mailapi.error.has_zohocorp_domain");
               break;
            case "MS010":
               description = description + rb.getString("ads.restapi.mailapi.error.invalid_server_or_port");
               break;
            case "MS011":
               description = description + rb.getString("ads.restapi.mailapi.error.authentication_required");
               break;
            case "MS012":
               description = description + rb.getString("ads.restapi.mailapi.error.tls_enabled");
               break;
            case "MS013":
               description = rb.getString("ads.restapi.mailapi.error.invalid_connection_type");
               break;
            case "MS014":
               description = rb.getString("ads.restapi.mailapi.error.invalid_port");
         }

         return super.getErrorResponse(code, description);
      }
   }

   public static String getErrorCode(String message, ADSResourceBundle rb) {
      if (message.equalsIgnoreCase(rb.getString("ads.admin.server_settings.mail_settings_excep.invalid_mail"))) {
         return "MS003";
      } else if (message.equalsIgnoreCase(rb.getString("ads.admin.server_settings.mail_settings_excep.cannot_connect"))) {
         return "MS004";
      } else if (message.equalsIgnoreCase(rb.getString("ads.admin.server_settings.mail_settings_excep.network_failure"))) {
         return "MS005";
      } else if (message.equalsIgnoreCase(rb.getString("ads.admin.server_settings.mail_settings_excep.auth_mismatch"))) {
         return "MS006";
      } else if (message.equalsIgnoreCase(rb.getString("ads.admin.server_settings.mail_settings_excep.unrecog_ssl"))) {
         return "MS007";
      } else if (message.equalsIgnoreCase(rb.getString("ads.admin.server_settings.mail_settings_excep.invalid_domain"))) {
         return "MS008";
      } else if (message.equalsIgnoreCase(rb.getString("ads.admin.mail_properties.mail_props_excep.contains_zohocorp"))) {
         return "MS009";
      } else if (message.equalsIgnoreCase(rb.getString("ads.admin.server_settings.mail_settings_excep.unknown_excep"))) {
         return "MS010";
      } else if (message.equalsIgnoreCase(rb.getString("ads.common.error.invalid_credential"))) {
         return "MS011";
      } else {
         return message.equalsIgnoreCase(rb.getString("ads.admin.server_settings.not_trusted_smtp_cert")) ? "MS012" : "CE002";
      }
   }
}
