package com.manageengine.ads.fw.authentication.twofactor.impl;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSBackupVerificationCode extends ADSTwoFactorAuthenticator {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static Integer maxBVCCodes = 5;
   public static Integer maxBVCLength = 12;

   public boolean authenticate() throws LoginException {
      logger.log(
         Level.FINE, "ADSBackupVerificationCode() authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName}
      );

      try {
         HttpSession session = this.request.getSession();
         boolean isTFASuccess = session.getAttribute("TFA_SUCCESS") != null ? (Boolean)session.getAttribute("TFA_SUCCESS") : false;
         if (isTFASuccess) {
            session.removeAttribute("TFA_SUCCESS");
            return true;
         } else {
            throw new LoginException("ads.login.twofactor.invalid_secret_key");
         }
      } catch (Exception var3) {
         throw new LoginException(var3.getMessage());
      }
   }

   @Override
   public JSONObject validate(HttpServletRequest request, HttpServletResponse response, JSONObject modeDetails) throws Exception {
      JSONObject result = new JSONObject();
      Boolean isValidCode = Boolean.FALSE;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String confirmCode = modeDetails.optString("SECRET_KEY", null);
         confirmCode = confirmCode.replaceAll(" ", "");
         Boolean trustedBrowser = modeDetails.getBoolean("TRUSTED_BROWSER");
         HttpSession session = request.getSession();
         String loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
         String domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         String statusMessage = null;
         isValidCode = verifyCode(loginName, domainName, confirmCode);
         if (isValidCode) {
            statusMessage = "ads.login.twofactor.success";
            session.setAttribute("TFA_SUCCESS", true);
            if (trustedBrowser) {
               ADSTwoFactorAuthenticatorUtil.addCookie(request, response, loginName, domainName, "TFA_BACKUP_VERIFICATION_CODE_AUTHENTICATOR");
            }
         } else {
            statusMessage = "ads.login.twofactor.invalid_backup_code";
            result.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.invalid_backup_code"));
         }

         updateTwoFactorAudit(request, loginName, domainName, "TFA_BACKUP_VERIFICATION_CODE_AUTHENTICATOR", isValidCode, statusMessage);
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
         result.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_verify_secret_code"));
      }

      result.put("IS_VALID", isValidCode);
      return result;
   }

   public static boolean verifyCode(String loginName, String domainName, String code) {
      boolean isValidCode = Boolean.FALSE;

      try {
         String tableName = "ADSTFABackupVerificationCode";
         Long enrollmentID = ADSTwoFactorHandler.getBackupVerificationCodeEnrollmentID(loginName, domainName);
         Criteria cr = new Criteria(Column.getColumn(tableName, "ENROLLMENT_ID"), enrollmentID, 0, false);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, cr);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows(tableName);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String verCode = (String)r.get("VERIFICATION_CODE");
               if (code.equals(verCode)) {
                  isValidCode = true;
                  CommonUtil.getPersistence().delete(r);
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "", (Throwable)var11);
      }

      return isValidCode;
   }

   public static JSONObject getEnrollmentDetails(HttpServletRequest request, String loginName, String domainName) {
      JSONObject verificationCodeDetails = new JSONObject();
      new JSONArray();

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         JSONArray verificationCodes;
         if (ADSTwoFactorHandler.isBackupVerificationCodeConfigured(loginName, domainName)
            && ADSTwoFactorHandler.isBackupVerificationCodeAccessible(loginName, domainName)) {
            verificationCodes = getBackupVerificationCodes(loginName, domainName);
         } else {
            verificationCodes = generateBackupVerificationCodes(loginName, domainName);
         }

         String generatedTime = ADSTwoFactorHandler.getBackupVerificationCodeGeneratedTime(request, loginName, domainName);
         verificationCodeDetails.put("VERIFICATION_CODE", verificationCodes);
         verificationCodeDetails.put("GENERATED_TIME", generatedTime);
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return verificationCodeDetails;
   }

   public static JSONArray formatBackupVerificationCodes(JSONArray verificationCodes) {
      try {
         for (int i = 0; i < verificationCodes.length(); i++) {
            String code = verificationCodes.optString(i, null);
            String res = "";

            for (int k = 0; k < code.length() / 4; k++) {
               res = res + code.substring(k * 4, k * 4 + 4) + " ";
            }

            if (code.length() % 4 != 0) {
               res = res + code.substring(code.length() - code.length() % 4, code.length());
            }

            verificationCodes.put(i, res);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return verificationCodes;
   }

   public static JSONArray getBackupVerificationCodes(String loginName, String domainName) {
      JSONArray verificationCodes = new JSONArray();

      try {
         String tableName = "ADSTFABackupVerificationCode";
         Long enrollmentID = ADSTwoFactorHandler.getBackupVerificationCodeEnrollmentID(loginName, domainName);
         Criteria cr = new Criteria(Column.getColumn(tableName, "ENROLLMENT_ID"), enrollmentID, 0, false);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, cr);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows(tableName);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String verCode = (String)r.get("VERIFICATION_CODE");
               verificationCodes.put(verCode);
            }
         }

         verificationCodes = formatBackupVerificationCodes(verificationCodes);
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
      }

      return verificationCodes;
   }

   public static JSONObject generateBackupVerificationCodeDetails(HttpServletRequest request, String loginName, String domainName) {
      JSONObject verificationCodeDetails = new JSONObject();
      new JSONArray();

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         JSONArray verificationCodes = generateBackupVerificationCodes(loginName, domainName);
         String generatedTime = ADSTwoFactorHandler.getBackupVerificationCodeGeneratedTime(request, loginName, domainName);
         verificationCodeDetails.put("VERIFICATION_CODE", verificationCodes);
         verificationCodeDetails.put("GENERATED_TIME", generatedTime);
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return verificationCodeDetails;
   }

   public static JSONArray generateBackupVerificationCodes(String loginName, String domainName) {
      JSONArray codeList = new JSONArray();

      try {
         Row row = null;
         String currentTime = Long.valueOf(System.currentTimeMillis()).toString();
         Criteria cr = new Criteria(Column.getColumn("ADSTFABVCUserEnrollement", "LOGIN_NAME"), loginName, 0, false);
         cr = cr.and(new Criteria(Column.getColumn("ADSTFABVCUserEnrollement", "DOMAIN_NAME"), domainName, 0, false));
         DataObject dObj = CommonUtil.getPersistence().get("ADSTFABVCUserEnrollement", cr);
         if (!dObj.isEmpty()) {
            row = dObj.getFirstRow("ADSTFABVCUserEnrollement");
            row.set("GENERATED_TIME", currentTime);
            dObj.updateRow(row);
         } else {
            row = new Row("ADSTFABVCUserEnrollement");
            row.set("LOGIN_NAME", loginName);
            row.set("DOMAIN_NAME", domainName);
            row.set("GENERATED_TIME", currentTime);
            dObj.addRow(row);
         }

         CommonUtil.getPersistence().update(dObj);
         Long enrollmentID = ADSTwoFactorHandler.getBackupVerificationCodeEnrollmentID(loginName, domainName);
         if (ADSTwoFactorHandler.isBackupVerificationCodeAccessible(loginName, domainName)) {
            CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSTFABackupVerificationCode", "ENROLLMENT_ID"), enrollmentID, 0));
         }

         cr = new Criteria(Column.getColumn("ADSTFABackupVerificationCode", "ENROLLMENT_ID"), enrollmentID, 0, false);
         dObj = CommonUtil.getPersistence().get("ADSTFABackupVerificationCode", cr);

         for (int i = 0; i < maxBVCCodes; i++) {
            String verCode = StrUtil.generateUniqueCode(maxBVCLength, "abcdefghijklmnopqrstuvwxyz0123456789", StringUtil.SecureRandomDRBGType.CTR_DRBG);
            row = new Row("ADSTFABackupVerificationCode");
            row.set("ENROLLMENT_ID", enrollmentID);
            row.set("VERIFICATION_CODE", verCode);
            dObj.addRow(row);
            codeList.put(verCode);
         }

         CommonUtil.getPersistence().update(dObj);
         codeList = formatBackupVerificationCodes(codeList);
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
      }

      return codeList;
   }
}
