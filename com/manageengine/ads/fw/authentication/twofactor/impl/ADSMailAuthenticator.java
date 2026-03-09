package com.manageengine.ads.fw.authentication.twofactor.impl;

import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorConstants;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FormatUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSMailAuthenticator extends ADSTwoFactorAuthenticator {
   public boolean authenticate() throws LoginException {
      logger.log(Level.FINE, "ADSMailAuthenticator authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName});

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
   public JSONObject getEnrollmentDetails(HttpServletRequest request) throws Exception {
      JSONObject details = new JSONObject();

      try {
         HttpSession session = request.getSession();
         boolean isSelfEnrollment = false;
         String loginName = null;
         String domainName = null;
         String mailId = "";
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            isSelfEnrollment = true;
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         JSONObject userDetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName, "TFA_MAIL_AUTHENTICATOR");
         new String();
         if (!isSelfEnrollment && userDetails.has("IS_ENROLLED") && userDetails.getBoolean("IS_ENROLLED")) {
            String var23 = userDetails.optString("ATTRIBUTE_VALUE", null);
            details.put("AUTH_SECRET_KEY", var23);
            JSONObject mailJson = sentCodeToMail(request, loginName, domainName, "TFA_MAIL_AUTHENTICATOR", var23);
            var23 = mailJson.optString("CONFIRM_CODE", null);
            Boolean isSuccess = (Boolean)mailJson.get("IS_SUCCESS");
            details.put("IS_SUCCESS", isSuccess);
            putKey(loginName, domainName, var23, new String(), "TFA_MAIL_AUTHENTICATOR");
         } else {
            if (!domainName.equals(ADSAuthenticatorUtil.ADS_AUTHENTICATION)) {
               JSONObject prop = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_MAIL_AUTHENTICATOR");
               StringTokenizer props = new StringTokenizer(prop.optString("AD_ATTRIBUTES"), ",");
               ArrayList attributeList = new ArrayList();

               while (props.hasMoreTokens()) {
                  attributeList.add(props.nextToken());
               }

               String searchString = "(&(objectClass=user)(objectCategory=person)(sAMAccountName=" + loginName + "))";
               Properties domainDetails = ADSDomainHandler.getDomainCredentialValues(domainName);
               ArrayList list = ADSNativeHandler.getObjectsWithOutListener(
                  domainDetails, (String)domainDetails.get("DEFAULT_NAMING_CONTEXT"), attributeList, searchString
               );
               if (list != null && list.size() > 0) {
                  Properties p = (Properties)list.get(0);

                  for (int i = 0; i < attributeList.size(); i++) {
                     ArrayList values = (ArrayList)p.get(attributeList.get(i));
                     if (values != null && values.size() > 0) {
                        mailId = (String)values.get(0);
                        break;
                     }
                  }
               }
            } else {
               mailId = "";
               JSONObject adminMailDetails = ADSTwoFactorAuthenticatorUtil.getAdminMailDetails(loginName, domainName);
               if (adminMailDetails.optBoolean("FORCE_TFA_DEFAULT_ADMIN_MAIL_TEXT_FIELD")) {
                  mailId = userDetails.optString("ATTRIBUTE_VALUE", "");
                  if (mailId.equals("")) {
                     mailId = adminMailDetails.optString("MAIL_IDS", "").split(",")[0];
                  }

                  details.put("ADMIN_MAIL_IDS", adminMailDetails.optString("MAIL_IDS", ""));
               }
            }

            details.put("AUTH_SECRET_KEY", mailId);
         }

         details.put("IS_SELF_ENROLLMENT", isSelfEnrollment);
      } catch (Exception var19) {
         logger.log(Level.INFO, "", (Throwable)var19);
      }

      return details;
   }

   public static JSONObject sentCodeToMail(HttpServletRequest request, String loginName, String domainName, String modeName, String mailId) throws Exception {
      JSONObject json = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String ranNumber = generateVerificationCode();
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put("logonName", loginName);
         keyPairValue.put("confirmCode", ranNumber);
         keyPairValue.put("userName", loginName);
         keyPairValue.put("mail", mailId);
         JSONObject tfaProperties = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_MAIL_AUTHENTICATOR");
         String mailSub = tfaProperties.optString("SUBJECT", null);
         String mailMessage = tfaProperties.optString("MESSAGE", null);
         String priority = tfaProperties.optString("PRIORITY", null);
         mailMessage = FormatUtil.getNameFormats(domainName, mailMessage, loginName, "sAMAccountName", keyPairValue);
         mailSub = FormatUtil.getNameFormats(domainName, mailSub, loginName, "sAMAccountName", keyPairValue);
         JSONObject map = new JSONObject();
         map.put("SUBJECT", mailSub);
         map.put("TO_ADDRESSES", mailId);
         map.put("MESSAGE", mailMessage);
         map.put("PRIORITY", getMailPriority(Long.parseLong(priority)));
         map.put("ENABLE_HTML_FORMAT", true);
         MailAction.sendMail(map);
         json.put("MESSAGE", rb.getString("ads.login.twofactor.email_code_sent_successfully"));
         json.put("IS_SUCCESS", Boolean.TRUE);
         json.put("MAIL_ID", mailId);
         json.put("CONFIRM_CODE", ranNumber);
      } catch (Exception var14) {
         json.put("MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_send_secret_code"));
         json.put("IS_SUCCESS", Boolean.FALSE);
         json.put("MAIL_ID", mailId);
         json.put("CONFIRM_CODE", "");
         logger.log(Level.INFO, "", (Throwable)var14);
      }

      return json;
   }

   public static String getMailPriority(Long mailPriority) {
      if (mailPriority.equals(ADSTwoFactorConstants.HIGH_PRIORITY_MAIL)) {
         return "High";
      } else {
         return mailPriority.equals(ADSTwoFactorConstants.LOW_PRIORITY_MAIL) ? "Low" : "Medium";
      }
   }

   @Override
   public JSONObject validate(HttpServletRequest request, HttpServletResponse response, JSONObject modeDetails) throws Exception {
      JSONObject json = new JSONObject();
      Boolean isValidCode = Boolean.FALSE;
      Boolean isAdmin = Boolean.FALSE;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         HttpSession session = request.getSession();
         String loginName = null;
         String domainName = null;
         String statusMessage = null;
         boolean isSelfEnrollment = false;
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            isSelfEnrollment = true;
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         boolean isEnrollmentNeeded = ADSTwoFactorAuthenticator.isEnrollmentNeeded(loginName, domainName, isSelfEnrollment);
         if (request.getSession().getAttribute("isAdmin") != null && (Boolean)request.getSession().getAttribute("isAdmin")) {
            isAdmin = Boolean.TRUE;
         }

         if (isSkipped(loginName, domainName, modeDetails, isAdmin)) {
            session.setAttribute("TFA_SUCCESS", true);
            json.put("IS_VALID", Boolean.TRUE);
            return json;
         }

         String confirmCode = modeDetails.optString("SECRET_KEY", null);
         Boolean trustedBrowser = modeDetails.getBoolean("TRUSTED_BROWSER");
         String secretKey = null;
         if (isEnrollmentNeeded) {
            secretKey = modeDetails.optString("AUTH_SECRET_KEY", null);
         }

         isValidCode = isValidKey(loginName, domainName, confirmCode);
         if (isValidCode) {
            statusMessage = "ads.login.twofactor.success";
            if (isSelfEnrollment) {
               ADSTwoFactorHandler.deleteAllTrustedBrowsers(loginName, domainName);
            }

            session.setAttribute("TFA_SUCCESS", true);
            if (isEnrollmentNeeded) {
               ADSTwoFactorHandler.enrollUserDetails(loginName, domainName, "TFA_MAIL_AUTHENTICATOR", true, secretKey);
            }

            if (trustedBrowser) {
               ADSTwoFactorAuthenticatorUtil.addCookie(request, response, loginName, domainName, "TFA_MAIL_AUTHENTICATOR");
            }
         } else {
            statusMessage = "ads.login.twofactor.invalid_secret_key";
            json.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.invalid_secret_key"));
         }

         updateTwoFactorAudit(request, loginName, domainName, "TFA_MAIL_AUTHENTICATOR", isValidCode, statusMessage);
      } catch (Exception var17) {
         logger.log(Level.INFO, "", (Throwable)var17);
         json.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_verify_secret_code"));
      }

      json.put("IS_VALID", isValidCode);
      return json;
   }

   @Override
   public JSONObject sendSecretCode(HttpServletRequest request, HttpServletResponse response, String mailId) {
      JSONObject details = new JSONObject();

      try {
         HttpSession session = request.getSession();
         String loginName = null;
         String domainName = null;
         boolean isSelfEnrollment = false;
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            isSelfEnrollment = true;
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         JSONObject userDetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
         if (!isSelfEnrollment && userDetails.has("PAMMODULE_NAME") && userDetails.optBoolean("IS_ENROLLED")) {
            if (!userDetails.optString("PAMMODULE_NAME").equalsIgnoreCase("TFA_MAIL_AUTHENTICATOR")) {
               details.put("IS_SUCCESS", false);
               return details;
            }

            mailId = userDetails.optString("ATTRIBUTE_VALUE", null);
         } else {
            JSONObject adminMailDetails = ADSTwoFactorAuthenticatorUtil.getAdminMailDetails(loginName, domainName);
            if (adminMailDetails.optBoolean("FORCE_TFA_DEFAULT_ADMIN_MAIL_TEXT_FIELD")) {
               boolean isAdminMailId = Arrays.asList(adminMailDetails.optString("MAIL_IDS", "").split(",")).contains(mailId);
               if (!isAdminMailId) {
                  details.put("IS_SUCCESS", false);
                  return details;
               }
            }
         }

         JSONObject mailJson = sentCodeToMail(request, loginName, domainName, "TFA_MAIL_AUTHENTICATOR", mailId);
         String key = mailJson.optString("CONFIRM_CODE", null);
         details.put("IS_SUCCESS", mailJson.get("IS_SUCCESS"));
         details.put("MESSAGE", mailJson.get("MESSAGE"));
         details.put("MAIL_ID", mailJson.get("MAIL_ID"));
         putKey(loginName, domainName, key, new String(), "TFA_MAIL_AUTHENTICATOR");
      } catch (Exception var12) {
         logger.log(Level.INFO, "", (Throwable)var12);
      }

      return details;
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
            Long timeLimit = 120000L;
            JSONObject tfaProperties = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_MAIL_AUTHENTICATOR");
            String configuredLimit = tfaProperties.optString("MAIL_AUTH_TIMELIMIT", null);
            if (!StrUtil.isEmpty(configuredLimit)) {
               timeLimit = Long.parseLong(configuredLimit);
            }

            if (currentTime - userTime < timeLimit) {
               return Boolean.TRUE;
            }
         }
      }

      return Boolean.FALSE;
   }
}
