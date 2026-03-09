package com.manageengine.adssp.server.api;

import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthConstants;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSSPAPIUtil implements AuthConstants, PSSConstants {
   public static String[] tabArray = new String[]{"Enrollment", "ChangePwd", "UnAvailable"};
   public static String[] urlArray = new String[]{
      "EnrollmentAPI?operation=enrollment", "ChangePasswordAPI?operation=changePassword", "AuthenticationAPI?operation=error"
   };

   public static JSONObject getStatusObject(String message, String severity, String type, String source) throws JSONException {
      JSONObject status = new JSONObject();
      if (message != null && !message.equals("")) {
         status.put("TYPE", type);
         status.put("SOURCE", source);
         status.put("DISPLAY_MESSAGE", message);
         status.put("SEVERITY", severity);
      }

      return status;
   }

   public static Properties getFormattedStatus(String errorCode) {
      Properties statusProp = new Properties();

      try {
         if (errorCode.equals("00001007")) {
            statusProp.put("STATUS", getStatusArray(getStatusObject("adssp.common.error.not_authorized", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECOTRY")));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return statusProp;
   }

   public static JSONArray getStatusArray(JSONObject status) {
      JSONArray statusArray = new JSONArray();
      statusArray.put(status);
      return statusArray;
   }
}
