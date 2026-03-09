package com.manageengine.adssp.server.mfa.authenticators;

import com.manageengine.adssp.server.db.util.DBUtil;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public interface MultiFactAuthenticatorInterface {
   void getConfiguration(Long var1, Long var2, JSONObject var3, JSONObject var4) throws Exception;

   boolean setConfiguration(Long var1, JSONObject var2, JSONObject var3) throws Exception;

   default void removeConfiguration(Long configId, Long authId) throws Exception {
      DBUtil.delete("SSPAuthConfigVsPolicies", new String[]{"CONFIG_ID", "AUTH_ID"}, new Long[]{configId, authId}, new int[]{0, 0}, new boolean[]{true});
   }

   String isEnrolled(Long var1, Long var2, Long var3, String var4, String var5, JSONObject var6);

   void doEnrollmentAction(JSONObject var1, JSONObject var2) throws Exception;

   void doAuthenticate(JSONObject var1, JSONObject var2) throws Exception;

   void loadListViewData(JSONObject var1, JSONObject var2) throws Exception;

   void disEnroll(String var1, String[] var2, boolean var3, Long var4, Long var5, JSONObject var6) throws Exception;

   default void handleBack(JSONObject requestObject, String operation) throws Exception {
   }

   default Boolean isBackAllowedNow(JSONObject requestObject, JSONObject responseObject, Integer optionAuthCount, Integer noOfFactors, String operation) throws Exception {
      Boolean allowBackOption = false;
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (operation.equals("MFA")) {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         if (mfaProps.optBoolean("CHOOSE_VERIFICATION")) {
            JSONArray disabledAuthList = mfaProps.has("DISABLED_AUTH_LIST") ? (JSONArray)mfaProps.get("DISABLED_AUTH_LIST") : new JSONArray();
            Integer availableUnverifiedAuthCount = optionAuthCount - disabledAuthList.length();
            if (mfaProps.optInt("MFA_NO_OF_FACTORS") < availableUnverifiedAuthCount) {
               allowBackOption = true;
            }
         }
      } else if (operation.equals("ENROLLMENT")) {
         if (session.getAttribute("DISABLED_AUTH_LIST") != null) {
            JSONArray disabledAuthList = (JSONArray)session.getAttribute("DISABLED_AUTH_LIST");
            Integer remainAuthCount = optionAuthCount - disabledAuthList.length();
            if (noOfFactors < remainAuthCount) {
               allowBackOption = true;
            }
         } else if (session.getAttribute("CHOOSE_VERIFICATION") != null) {
            allowBackOption = true;
         }
      }

      return allowBackOption;
   }
}
