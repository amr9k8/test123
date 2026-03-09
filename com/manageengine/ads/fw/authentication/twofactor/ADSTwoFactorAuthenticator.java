package com.manageengine.ads.fw.authentication.twofactor;

import com.manageengine.ads.fw.authentication.ADSAuthenticator;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class ADSTwoFactorAuthenticator extends ADSAuthenticator {
   public static Hashtable<Map<String, String>, JSONObject> codeHash = new Hashtable<>();

   public JSONObject getEnrollmentDetails(HttpServletRequest request) throws Exception {
      return new JSONObject();
   }

   public JSONObject sendSecretCode(HttpServletRequest request, HttpServletResponse response, String enrollmentKey) {
      return new JSONObject();
   }

   public static String generateVerificationCode() {
      String verificationCode = null;

      try {
         String tfaCodeLength = CommonUtil.getProductParamValue("TFA_CODE_LENGTH");
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         int codeLength = tfaCodeLength != null ? Integer.parseInt(tfaCodeLength) : 6;
         verificationCode = StrUtil.generateUniqueCode(codeLength, rb.getString("ads.common.verification.code"), StringUtil.SecureRandomDRBGType.CTR_DRBG);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return verificationCode;
   }

   public abstract JSONObject validate(HttpServletRequest var1, HttpServletResponse var2, JSONObject var3) throws Exception;

   public static JSONObject getKey(String userName, String domainName) throws Exception {
      Map<String, String> map = new HashMap<>();
      map.put(userName, domainName);
      return codeHash.get(map);
   }

   public static void putKey(String userName, String domainName, String key, String value, String modeName) throws Exception {
      JSONObject json = new JSONObject();
      json.put("KEY", key);
      json.put("VALUE", value);
      json.put("MODE_NAME", modeName);
      json.put("TIME", System.currentTimeMillis());
      Map<String, String> map = new HashMap<>();
      map.put(userName, domainName);
      codeHash.put(map, json);
   }

   public static Boolean isValidKey(String userName, String domainName, String key) throws JSONException {
      Map<String, String> map = new HashMap<>();
      map.put(userName, domainName);
      JSONObject json = codeHash.get(map);
      if (json != null) {
         String userKey = json.optString("KEY", null);
         if (userKey.equalsIgnoreCase(key)) {
            Long currentTime = System.currentTimeMillis();
            Long userTime = (Long)json.get("TIME");
            if (currentTime - userTime < 120000L) {
               return Boolean.TRUE;
            }
         }
      }

      return Boolean.FALSE;
   }

   public static String getExistingValidKey(String userName, String domainName, String modeName) throws JSONException {
      Map<String, String> map = new HashMap<>();
      map.put(userName, domainName);
      JSONObject json = codeHash.get(map);
      if (json != null) {
         String userKey = json.optString("KEY", null);
         String existingModeName = json.optString("MODE_NAME", null);
         Long currentTime = System.currentTimeMillis();
         Long userTime = (Long)json.get("TIME");
         if (currentTime - userTime < 120000L && modeName.equalsIgnoreCase(existingModeName)) {
            return userKey;
         }
      }

      return "";
   }

   public static boolean isSkipped(String loginName, String domainName, JSONObject modeDetails, Boolean isAdmin) throws JSONException {
      boolean disableSkipTFA = "true".equalsIgnoreCase(CommonUtil.getProductParamValue("DISABLE_SKIP_TFA"));
      boolean isTFASkipped = modeDetails.has("IS_SKIPPED") && modeDetails.getBoolean("IS_SKIPPED");
      return isTFASkipped
            && isAdmin
            && ADSTwoFactorHandler.isForceTFAEnabled()
            && !disableSkipTFA
            && !ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName).has("IS_ENROLLED")
         ? Boolean.TRUE
         : Boolean.FALSE;
   }

   public static void updateTwoFactorAudit(
      HttpServletRequest request, String loginName, String domainName, String modeName, Boolean isSuccess, String statusMessage
   ) {
      try {
         String logonAuditClass = CommonUtil.getProductParamValue("TWO_FACTOR_AUDIT_CLASS");
         ADSTwoFactorAuditInterface logonClass = (ADSTwoFactorAuditInterface)(logonAuditClass != null
            ? (ADSTwoFactorAuditInterface)Class.forName(logonAuditClass).newInstance()
            : new ADSTwoFactorAuthenticatorImpl());
         logonClass.updateAuditDetails(request, loginName, domainName, modeName, isSuccess, statusMessage);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void updateTwoFactorConfigAudit(HttpServletRequest request, String loginName, String domainName, JSONObject auditDetails) {
      try {
         String configAuditClass = CommonUtil.getProductParamValue("TWO_FACTOR_CONFIG_AUDIT_CLASS");
         ADSTwoFactorAuditInterface auditClass = (ADSTwoFactorAuditInterface)(configAuditClass != null
            ? (ADSTwoFactorAuditInterface)Class.forName(configAuditClass).newInstance()
            : new ADSTwoFactorAuthenticatorImpl());
         auditClass.updateConfigAuditDetails(request, loginName, domainName, auditDetails);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static boolean isEnrollmentNeeded(String loginName, String domainName, boolean isSelfEnrollment) {
      JSONObject userDetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
      boolean isEnrolled = userDetails.optBoolean("IS_ENROLLED");
      return isSelfEnrollment || !isEnrolled;
   }
}
