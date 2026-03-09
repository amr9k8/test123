package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ExposedAPIErrorHandlerImpl implements ExposedAPIErrorHandler {
   public static final String INVALID_PARAMETERS = "CE001";
   public static final String SERVER_ERROR = "CE002";
   public static final String INVALID_AUTHENTICATION = "CE003";
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public JSONObject getErrorResponse(String code, String description) {
      JSONObject error = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         error.put("ERROR", code);
         error.put("ERROR_DESCRIPTION", rb.getString(description));
      } catch (Exception var5) {
         logger.log(Level.INFO, "Unable to format error response for given code. ", (Throwable)var5);
      }

      return error;
   }

   @Override
   public JSONObject getErrorResponse(String code) {
      String description = null;
      switch (code) {
         case "CE001":
            description = "ads.restapi.common.error.invalid_parameters";
            break;
         case "CE002":
            description = "ads.restapi.common.error.server_error";
            break;
         case "CE003":
            description = "ads.restapi.common.error.invalid_authentication";
            break;
         default:
            return null;
      }

      return this.getErrorResponse(code, description);
   }
}
