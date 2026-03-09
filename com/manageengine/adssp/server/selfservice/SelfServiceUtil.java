package com.manageengine.adssp.server.selfservice;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeError;
import com.adventnet.sym.adsm.common.server.security.PasswordGenerator;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthConstants;
import com.manageengine.ads.fw.sso.cookie.SSOutHandler;
import com.manageengine.adssp.server.admin.SecondaryAttributesHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.domain.DomainConstants;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceConstants;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceResult;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SelfServiceUtil implements AuthConstants, PasswordSelfServiceConstants {
   private static Logger logger = Logger.getLogger(SelfServiceUtil.class.getName());

   public static boolean validateCaptcha(JSONObject requestObject, JSONObject responseObject) {
      boolean isValid = true;

      try {
         if (requestObject.optBoolean("IS_NATIVE_APP", false) || LicenseUtil.isFreeToolModule()) {
            return isValid;
         }

         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         String hipId = requestObject.optString("DIGEST");
         String hip = (String)session.getAttribute("SIMPLE_CAPCHA_SESSION_KEY");
         session.removeAttribute("SIMPLE_CAPCHA_SESSION_KEY");
         if (hip == null || !hip.equalsIgnoreCase(hipId)) {
            isValid = false;
            responseObject.put("eSTATUS", "adssp.reset_unlock.accounts.captcha.enter_img_text");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in validateCaptcha method :: " + var6.getMessage(), (Throwable)var6);
      }

      return isValid;
   }

   public static Boolean isUserActionRestricted(HttpSession authenticatedUserSession, String normalizedReqURI, JSONObject errorDetails) {
      Boolean isForceEnrollment = (Boolean)authenticatedUserSession.getAttribute("FORCE_ENROLLMENT");
      EnrollmentToken productEnrollmentToken = (EnrollmentToken)authenticatedUserSession.getAttribute("ENROLLMENT_TOKEN");
      String isForceUpdate = (String)authenticatedUserSession.getAttribute("FORCE_UPDATE");

      try {
         if (isForceEnrollment != null && isForceEnrollment && productEnrollmentToken != null && !productEnrollmentToken.isEnrolled()) {
            if (!productEnrollmentToken.isAbleToEnroll()) {
               errorDetails.put("errorMessage", "adssp.domain_user.enrollment.other_features.error_2");
            } else {
               errorDetails.put("errorMessage", "adssp.domain_user.enrollment.other_features.error");
            }

            return !normalizedReqURI.equals("/ServletAPI/selfservice/enrollment");
         }

         if (isForceUpdate != null && isForceUpdate.equalsIgnoreCase("true") && !normalizedReqURI.equalsIgnoreCase("/ServletAPI/selfservice/getListViewData")) {
            errorDetails.put("errorMessage", "adssp.domain_user.self_update.other_features.error");
            return !normalizedReqURI.equals("/ServletAPI/selfservice/updateLayoutDetails");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in isUserActionRestricted method :: " + var7.getMessage(), (Throwable)var7);
      }

      return false;
   }

   public static void addAudit(JSONObject requestObject, Long loginId, String action, Integer status, String errorMSG) {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         Long userId = loginId != null ? UserUtil.getUserId(loginId) : null;
         String userName = null;
         String domainName = null;
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         if (userId == null) {
            if (session.getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
               loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
               userId = UserUtil.getUserId(loginId);
            } else {
               JSONObject pssProps = (JSONObject)session.getAttribute("PSS_PROPS");
               if (pssProps != null) {
                  userName = pssProps.optString("DOMAIN_USER_NAME");
                  domainName = pssProps.optString("DOMAIN_NAME");
               } else {
                  userName = requestObject.optString("LOGIN_NAME");
                  domainName = requestObject.optString("DOMAIN_NAME");
               }

               if (userName != null && domainName != null) {
                  userId = UserUtil.getUserId(userName, domainName);
               }
            }
         }

         String accessMode = getSSPAccessMode(requestObject);
         String ipAddress = requestObject.optString("IP_ADDRESS");
         String host = requestObject.optString("HOST");
         Hashtable tempArray = new Hashtable();
         if (requestObject.opt("UPDATED_ATTRIBUTES") != null) {
            JSONArray updatedAttr = requestObject.optJSONArray("UPDATED_ATTRIBUTES");

            for (int i = 0; i < updatedAttr.length(); i++) {
               JSONObject tempObj = new JSONObject();
               JSONObject jsonObj = updatedAttr.getJSONObject(i);
               tempObj.put("DISP_NAME", rb.getString(jsonObj.optString("DISP_NAME", null)));
               tempObj.put("LDAP_NAME", jsonObj.optString("LDAP_NAME", null));
               tempObj.put("VALUE", jsonObj.optString("VALUE", null));
               tempArray.put(i, tempObj);
            }
         }

         AuditAPI.getInstance().addAuditLog(loginId, userId, action, System.currentTimeMillis(), host, ipAddress, tempArray, status, errorMSG, accessMode);
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in addAudit method :: " + var18.getMessage(), (Throwable)var18);
      }
   }

   public static String getSSPAccessMode(JSONObject requestObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject pssProps = (JSONObject)session.getAttribute("PSS_PROPS");
      if (requestObject.optBoolean("IS_NATIVE_APP", false)) {
         return requestObject.optString("MOBILE_PROVIDER");
      } else if (requestObject.optBoolean("IS_MOBILE", false)) {
         return "MApp";
      } else if (pssProps == null) {
         if (requestObject.optString("OS").equalsIgnoreCase("Windows")) {
            return "Windows";
         } else if (requestObject.optString("OS").equalsIgnoreCase("Linux")) {
            return "Linux";
         } else {
            return requestObject.optString("OS").equalsIgnoreCase("macOS") ? "MAC" : "WebPage";
         }
      } else {
         String isGina = pssProps.optString("IS_GINA", null);
         String userAgent = requestObject.optString("USER_AGENT", "");
         Boolean isMac = userAgent.toLowerCase().contains("macintosh");
         Boolean isLinux = userAgent.toLowerCase().contains("linux");
         if (isGina != null && (isGina.equalsIgnoreCase("yes") || isGina.equalsIgnoreCase("true"))) {
            if (isMac) {
               return "MAC";
            } else {
               return isLinux ? "Linux" : "GINA";
            }
         } else {
            return "WebPage";
         }
      }
   }

   public static void removeSecureValues(JSONObject responseObj) {
      String[] secureParams = new String[]{"OBJECT_GUID", "USER_DN", "OBJECT_SID", "VERIFICATION_CODE"};

      for (int index = 0; index < secureParams.length; index++) {
         responseObj.remove(secureParams[index]);
      }
   }

   public static JSONObject getPasswordProperties(String loginName, String domainName, long policyId, JSONObject requestObject) throws Exception {
      return getPasswordProperties(loginName, domainName, policyId, requestObject, false);
   }

   public static JSONObject getPasswordProperties(String loginName, String domainName, long policyId, JSONObject requestObject, Boolean isChangePwd) throws Exception {
      JSONObject PwdProperties = new JSONObject();
      JSONArray colNames = new JSONArray();
      colNames.put("PASSWORD_STRENGTH");
      colNames.put("ENFORCE_PWD_HIS");
      colNames.put("ONLY_PWD_EXPIRED");
      colNames.put("HIDE_OLD_PWD");
      colNames.put("PREVENT_COPY_PASTE");
      JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
      String pwdStrCh = colValues.optString("PASSWORD_STRENGTH", null);
      Boolean preventCopyPaste = colValues.optString("PREVENT_COPY_PASTE", null).equals("1");
      JSONObject fields = new JSONObject();
      String forcedLevel = PPEHandler.getPasswordPolicy(policyId, fields);
      if (!isChangePwd) {
         String enPwdHis = (String)colValues.get("ENFORCE_PWD_HIS");
         String onlyPwdExp = (String)colValues.get("ONLY_PWD_EXPIRED");
         String hideOldPwd = (String)colValues.get("HIDE_OLD_PWD");
         Boolean isUserPwdExp = onlyPwdExp.equals("1") ? UserUtil.isUserPasswordExpired(loginName, domainName) : false;
         String sid = UserUtil.getSID(domainName, loginName);
         if (sid == null) {
            String errMsg = !ADHandler.CheckServerStatus(domainName, new Long(1L))
               ? "adssp.error.native.domainutil.servers_not_operational"
               : "adssp.reset_unlock.accounts.rp_ua.error_incomplete_data";
            throw new ADSSPException(errMsg);
         }

         Boolean isUserCantCP = ADHandler.checkCantChangePassword(domainName, 1L, sid);
         Boolean isPwdNevExp = ADHandler.checkPasswordNeverExpires(domainName, 1L, sid);
         Long minPwdAge = 0L;

         try {
            String pso = UserUtil.getReqUserAttribute(loginName, domainName, "PSO_RESULTANT");
            boolean hasPSO = pso != null && !pso.equals("") && !pso.equals("-");
            Hashtable psoProp = DomainHandler.getPSOProp(domainName, pso, new String[]{"MIN_PWD_AGE", "PWD_COMPLEXITY", "MIN_PWD_LENGTH"});
            if (hasPSO && psoProp.containsKey("MIN_PWD_AGE")) {
               minPwdAge = (Long)psoProp.get("MIN_PWD_AGE");
               minPwdAge = minPwdAge != -1L ? minPwdAge / -864000000000L : 0L;
            } else {
               Properties resetPolicy = ADHandler.getPasswordPolicy(domainName, 1L);
               minPwdAge = !resetPolicy.isEmpty() ? Long.parseLong((String)resetPolicy.get("minPwdAge")) : 0L;
            }
         } catch (Exception var25) {
            logger.log(Level.SEVERE, "Exception in getPasswordProperties method :: " + var25.getMessage(), (Throwable)var25);
         }

         PwdProperties.put("ENFORCE_PWD_HIS", enPwdHis);
         PwdProperties.put("ONLY_PWD_EXPIRED", onlyPwdExp);
         PwdProperties.put("HIDE_OLD_PWD", hideOldPwd);
         PwdProperties.put("USER_PWD_EXPIRED", isUserPwdExp);
         PwdProperties.put("USER_CANT_CP", isUserCantCP);
         PwdProperties.put("PWD_NEVER_EXPIRED", isPwdNevExp);
         PwdProperties.put("MIN_PWD_AGE", minPwdAge);
      }

      PwdProperties.put("PASSWORD_STRENGTH", pwdStrCh);
      PwdProperties.put("FORCED_LEVEL", forcedLevel);
      PwdProperties.put("PREVENT_COPY_PASTE", preventCopyPaste);
      PwdProperties.put("PASSWORD_STRENGTHENER", fields);
      setDictWord(PwdProperties, fields, requestObject);
      setCustomText(PwdProperties, policyId, requestObject);
      setPwdStrengthener(PwdProperties, fields, requestObject);
      return PwdProperties;
   }

   private static void setDictWord(JSONObject pwdProp, JSONObject pwdPolicy, JSONObject requestObject) throws Exception {
      String appVersion = requestObject.optString("APP_VERSION", null);
      if (requestObject.optBoolean("IS_NATIVE_APP", false) && appVersion != null) {
         Long version = MobileUtil.convertVersionToLong(appVersion);
         if (version >= 121L) {
            pwdProp.put("DICT_WORDS", PPEHandler.getDictWords(pwdPolicy, false));
         }
      }
   }

   private static void setCustomText(JSONObject pwdProp, long policyId, JSONObject requestObject) throws Exception {
      String clientAgent = "WEB";
      String uri = requestObject.optString("REQUEST_URI");
      if (requestObject.optBoolean("IS_MOBILE")
         || requestObject.optBoolean("IS_NATIVE_APP")
         || uri.contains("/m/")
         || uri.contains("/mAuthorization")
         || uri.contains("/mSelfChangePassword")
         || uri.contains("/mPasswordSelfService")) {
         clientAgent = "MOB";
      }

      JSONObject custom_text = new JSONObject();
      PPEHandler.getCustomMsgText(policyId, clientAgent, custom_text, ResourceBundleMgr.getInstance().getBundle(requestObject));
      if (custom_text.length() != 0) {
         try {
            Iterator keys = custom_text.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               custom_text.put(key, custom_text.optString(key).replaceAll("%count%", "{0}"));
            }
         } catch (Exception var9) {
            logger.log(Level.SEVERE, "Exception in setCustomText method :: " + var9.getMessage(), (Throwable)var9);
         }

         pwdProp.put("CUSTOM_TEXT", custom_text);
      }
   }

   private static void setPwdStrengthener(JSONObject pwdProp, JSONObject pwdPolicy, JSONObject requestObject) throws Exception {
      int CUSTOM_LEVEL_BIT = 1;
      String force = pwdPolicy.optString("FORCE_LEVEL_Custom", null);
      if (requestObject.optBoolean("IS_NATIVE_APP", false)) {
         int enabledForceLevelBit = Integer.valueOf(force);
         pwdPolicy.put("FORCE_LEVEL_Custom", String.valueOf(enabledForceLevelBit & CUSTOM_LEVEL_BIT));
      }

      pwdProp.put("PASSWORD_STRENGTHENER", pwdPolicy);
   }

   public static String getPwdPolicy(JSONObject requestObject, String loginName, String domainName) {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         String basePath = session.getServletContext().getRealPath("/");
         String fileName = DomainUtil.getDomainTableName(domainName) + "_PasswordPolicy.html";
         String filePath = basePath + "html" + File.separator + fileName;
         String psoString = FileUtil.getFileContent(filePath, "");
         String pso = UserUtil.getReqUserAttribute(loginName, domainName, "PSO_RESULTANT");
         Properties defaultPPEProperties = JSONUtil.getProperties(DomainHandler.getPolicies(domainName, 1L));
         if (pso != null && !pso.equals("") && !pso.equals("-")) {
            defaultPPEProperties = DomainHandler.getPSOProp(domainName, pso);
         }

         return constructDefaultPPEMsg(psoString, defaultPPEProperties, rb);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getPwdPolicy method :: " + var11.getMessage(), (Throwable)var11);
         return "";
      }
   }

   public static String constructDefaultPPEMsg(String message, Properties defaultPPEProperties, ADSSPResourceBundle rb) {
      StringBuffer messageBuffer = new StringBuffer();
      Pattern defaultPPEPattern = Pattern.compile("\\$\\{([^\\}]+)\\}", 32);
      Matcher defaultPPEMatcher = defaultPPEPattern.matcher(message);
      int policyNameIndex = 0;

      while (defaultPPEMatcher.find() && policyNameIndex < 7) {
         String groupString = defaultPPEMatcher.group(1);
         String policyName = DomainConstants.PWD_POLICY_ATTRIB_LIST[policyNameIndex];
         policyNameIndex++;
         String policyValue = (String)defaultPPEProperties.get(policyName);
         if (policyValue == null || policyValue.length() == 0) {
            Pattern valuePattern = Pattern.compile("<li.*?>(.*?)</li>", 32);
            Matcher valueMatcher = valuePattern.matcher(message);
            StringBuffer valueBuffer = new StringBuffer();
            if (valueMatcher.find()) {
               valueMatcher.group(0);
               valueMatcher.appendReplacement(valueBuffer, "");
               valueMatcher.appendTail(valueBuffer);
               message = valueBuffer.toString();
               defaultPPEMatcher = defaultPPEPattern.matcher(message);
               continue;
            }
         }

         if ("pwdProperties".equals(policyName)) {
            policyValue = (Integer.parseInt(policyValue) & 1) == 0
               ? rb.getString("adssp.admin.common.text_lower.disabled")
               : rb.getString("adssp.admin.common.text_lower.enabled");
         }

         Matcher policyValueMatcher = defaultPPEPattern.matcher(policyValue);
         StringBuffer policyValueBuffer = new StringBuffer();

         Boolean isChangePolicyValue;
         for (isChangePolicyValue = false; policyValueMatcher.find(); isChangePolicyValue = true) {
            String policyValuePlainText = rb.getString(policyValueMatcher.group(1));
            policyValueMatcher.appendReplacement(policyValueBuffer, policyValuePlainText);
         }

         policyValueMatcher.appendTail(policyValueBuffer);
         policyValue = isChangePolicyValue ? policyValueBuffer.toString() : policyValue;
         groupString = MessageFormat.format(rb.getString(groupString), policyValue);
         defaultPPEMatcher.appendReplacement(messageBuffer, groupString);
      }

      defaultPPEMatcher.appendTail(messageBuffer);
      return messageBuffer.toString();
   }

   public static String sendAutoGenPwd(JSONObject requestObject, JSONObject pssProps, JSONObject responseObject) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      String status = "error";

      try {
         String userName = pssProps.optString("DOMAIN_USER_NAME", null);
         Long policyId = pssProps.getLong("POLICY_ID");
         String domainName = pssProps.optString("DOMAIN_NAME", null);
         ArrayList attrList = new ArrayList();
         boolean isMailAvail = false;
         boolean isSMSAvail = false;
         boolean isPNAvail = false;
         new JSONObject();
         JSONObject json = PolicyNotifications.getNotificationDetails(policyId, PolicyNotifications.RESET_PASSWORD_MAIL, "ENABLED");
         Long isMailEnabled = (Long)json.get("ENABLED");
         json = PolicyNotifications.getNotificationDetails(policyId, PolicyNotifications.RESET_PASSWORD_SMS, "ENABLED");
         Long isSMSEnabled = (Long)json.get("ENABLED");
         json = PolicyNotifications.getNotificationDetails(policyId, 10L, "ENABLED");
         Long isPNEnabled = (Long)json.get("ENABLED");
         Properties mailMobProp = SecondaryAttributesHandler.getNotificationAttributes(userName, domainName, (String)null);
         if (isMailEnabled.equals(1L)) {
            ArrayList otherMail = (ArrayList)mailMobProp.get("MAIL_IDS");
            if (otherMail != null && otherMail.size() > 0) {
               isMailAvail = true;
            }
         }

         if (isSMSEnabled.equals(1L)) {
            ArrayList otherMobile = (ArrayList)mailMobProp.get("MOBILE_NUMBERS");
            if (otherMobile != null && otherMobile.size() > 0) {
               isSMSAvail = true;
            }
         }

         if (isPNEnabled.equals(1L)) {
            isPNAvail = true;
         }

         if (attrList.size() != 0) {
            Properties p = UserUtil.getObjValList(userName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attrList);
            if (p.get("mail") != null) {
               isMailAvail = true;
            }

            if (p.get("mobile") != null || p.get("otherMobile") != null) {
               isSMSAvail = true;
            }
         }

         if (isPNAvail || isMailAvail || isSMSAvail || pssProps.has("SEND_VIA") && pssProps.get("SEND_VIA") != null) {
            String password = PasswordGenerator.generatePassword(policyId, userName, domainName);
            requestObject.put("AD", "enable");
            JSONObject statusMsg = PasswordSelfServiceResult.resetPassword(pssProps, requestObject, responseObject, password);
            String sendVia = pssProps.optString("SEND_VIA");
            String msg = sendVia != null
               ? "adssp.reset_unlock.accounts.reset_result.reset_pwd_send_to_choosen_address"
               : "adssp.reset_unlock.accounts.reset_result.reset_pwd_send_to_default_address";
            JSONArray msgArray = (JSONArray)statusMsg.get("STATUS");
            JSONObject sMsg = msgArray.getJSONObject(0);
            JSONObject adMsg = sMsg.getJSONObject(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"));
            JSONObject notifyStatus = statusMsg.getJSONObject("notifyStatus");
            if (adMsg.has("sSTATUS")) {
               adMsg.put("DISPLAY_MESSAGE", msg);
               responseObject.put("DISPLAY_MESSAGE", msg);
            }

            sMsg.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
            msgArray.put(0, sMsg);
            statusMsg.put("STATUS", msgArray);
            responseObject.put("STATUS", statusMsg);
            String mailStatus = notifyStatus.has("MAIL") ? (String)notifyStatus.get("MAIL") : "error";
            String SMSStatus = notifyStatus.has("SMS") ? (String)notifyStatus.get("SMS") : "error";
            String pushStatus = notifyStatus.has("PushNotification") ? (String)notifyStatus.get("PushNotification") : "error";
            if (mailStatus.equalsIgnoreCase("adssp.common.text.mail_sent_success")
               || SMSStatus.equalsIgnoreCase("adssp.common.text.smssent")
               || pushStatus.equalsIgnoreCase("success")) {
               status = "success";
            }

            if (responseObject.optString("status", null).equalsIgnoreCase("error")) {
               status = "error";
            }
         }
      } catch (Exception var29) {
         logger.log(Level.SEVERE, "Exception in sendAutoGenPwd method :: " + var29.getMessage(), (Throwable)var29);
      }

      return status;
   }

   public static JSONArray getMatchedAccountsList(JSONArray hostList, ADSSPResourceBundle rb) {
      JSONArray accountsList = new JSONArray();

      try {
         if (hostList != null && hostList.length() > 0) {
            for (int i = 0; i < hostList.length(); i++) {
               JSONObject hostDetails = hostList.getJSONObject(i);
               JSONObject clientObject = new JSONObject();
               JSONObject hostDisplayDetails = new JSONObject();
               hostDisplayDetails.put("USERNAME", hostDetails.optString("USERNAME"));
               hostDisplayDetails.put("APPLICATION_NAME", hostDetails.optString("APPLICATION_NAME"));
               hostDisplayDetails.put("PROVIDER_NAME", rb.getString(hostDetails.optString("PROVIDER_NAME")));
               clientObject.put("CLIENT_VALUE", hostDisplayDetails);
               clientObject.put("SERVER_VALUE", hostDetails.get("APP_CONFIG_ID"));
               accountsList.put(clientObject);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getMatchedAccountsList method :: " + var7.getMessage(), (Throwable)var7);
      }

      return accountsList;
   }

   public static boolean checkAuthorization(Long[] ids, long[] id) {
      for (int i = 0; i < id.length; i++) {
         for (int j = 0; j < ids.length; j++) {
            if (id[i] == -1L || ids[j] == id[i]) {
               return true;
            }
         }
      }

      return false;
   }

   public static boolean checkAuthorization(Long[] ids, long id) {
      return checkAuthorization(ids, new long[]{id});
   }

   public static boolean getModifyStatus(boolean checkStatus, Long[] ids, long id, String type) {
      return checkStatus && !checkAuthorization(ids, id);
   }

   public static Properties getSingleUserErrorMessage(
      String domainName, String userName, String samAccountName, String containerName, NativeError errHdlr, String statusMessage
   ) {
      Properties statusProps = new Properties();
      ArrayList<Hashtable> messageList = new ArrayList<>();
      new ArrayList();
      String errorSeverity = null;
      if (!errHdlr.getErrorMessage(domainName).isEmpty()) {
         ArrayList<Hashtable> var14 = errHdlr.getErrorList(domainName);
         errorSeverity = errHdlr.getSeverityLevel(domainName);
         if (errorSeverity != null) {
            statusProps.setProperty("CREATION_STATUS", errorSeverity);
         }

         statusProps.put("CREATION_MESSAGE", var14);
         statusProps.setProperty("CREATION_IMAGE", "/images/error_icon.gif");
         statusProps.setProperty("CREATION_MESSAGE_STYLE", "redtxtbold");
         return statusProps;
      } else if (!errHdlr.getErrorMessage(containerName).isEmpty()) {
         ArrayList<Hashtable> var13 = errHdlr.getErrorList(containerName);
         errorSeverity = errHdlr.getSeverityLevel(containerName);
         if (errorSeverity != null) {
            statusProps.setProperty("CREATION_STATUS", errorSeverity);
         }

         statusProps.put("CREATION_MESSAGE", var13);
         statusProps.setProperty("CREATION_IMAGE", "/images/error_icon.gif");
         statusProps.setProperty("CREATION_MESSAGE_STYLE", "redtxtbold");
         return statusProps;
      } else {
         if (!errHdlr.getErrorMessage(userName).isEmpty()) {
            ArrayList<Hashtable> errorList = errHdlr.getErrorList(userName);
            errorSeverity = errHdlr.getSeverityLevel(userName);
            if (errorSeverity != null && errorSeverity.equals("SEVERE")) {
               statusProps.setProperty("CREATION_STATUS", errorSeverity);
               statusProps.put("CREATION_MESSAGE", errorList);
               statusProps.setProperty("CREATION_IMAGE", "/images/error_icon.gif");
               statusProps.setProperty("CREATION_MESSAGE_STYLE", "redtxtbold");
               return statusProps;
            }

            if (!errorList.isEmpty()) {
               for (Hashtable hashtable : errorList) {
                  messageList.add(hashtable);
               }
            }
         }

         if (!userName.equals(samAccountName) && !errHdlr.getErrorMessage(samAccountName).isEmpty()) {
            ArrayList<Hashtable> var12 = errHdlr.getErrorList(samAccountName);
            errorSeverity = errHdlr.getSeverityLevel(samAccountName);
            if (errorSeverity != null && errorSeverity.equals("SEVERE")) {
               statusProps.setProperty("CREATION_STATUS", errorSeverity);
               statusProps.put("CREATION_MESSAGE", var12);
               statusProps.setProperty("CREATION_IMAGE", "/images/error_icon.gif");
               statusProps.setProperty("CREATION_MESSAGE_STYLE", "redtxtbold");
               return statusProps;
            }

            if (!var12.isEmpty()) {
               for (Hashtable hashtable : var12) {
                  messageList.add(hashtable);
               }
            }
         }

         if (messageList.size() > 0) {
            statusProps.setProperty("CREATION_STATUS", "WARNING");
            statusProps.setProperty("STATUS_MESSAGE", statusMessage);
            statusProps.put("CREATION_MESSAGE", messageList);
            statusProps.setProperty("CREATION_IMAGE", "/images/alert.gif");
            statusProps.setProperty("CREATION_MESSAGE_STYLE", "greentxtbold");
            return statusProps;
         } else {
            statusProps.setProperty("CREATION_STATUS", "SUCCESS");
            statusProps.setProperty("STATUS_MESSAGE", statusMessage);
            statusProps.setProperty("CREATION_MESSAGE_STYLE", "greentxtbold");
            return statusProps;
         }
      }
   }

   public static String getCustomizedError(String statusMessage) {
      String errorMessage = null;
      String var2 = statusMessage.toLowerCase();
      switch (var2) {
         case "adssp.error.native.useradmin.set_attribute":
            errorMessage = "adssp.error.native.self_update.constraint_violation";
            break;
         case "adssp.error.native.no_reset_priviledge":
         case "adssp.error.native.domain_settgs_credential_incorrect":
            errorMessage = "adssp.custom.error.text.reset_pwd_failed";
            break;
         case "adssp.error.native.minimum_password_age_set":
            errorMessage = "adssp.custom.error.text.reset_min_pwd_age_set";
            break;
         case "adssp.error.native.nosuch_object_on_the_server":
            errorMessage = "adssp.custom.error.text.nosuch_object_on_the_server";
            break;
         case "specified_network_password_not_correct":
            errorMessage = "adssp.custom.error.text.specified_network_password_not_correct";
            break;
         case "user_cannot_change_password_flag_on_ad":
            errorMessage = "adssp.custom.error.text.user_cannot_change_pwd";
            break;
         case "adssp.error.native.change_password_policy":
            errorMessage = "adssp.custom.error.text.change_password_policy";
            break;
         case "adssp.error.native.change_pwd_min_pwd_age_set":
            errorMessage = "adssp.custom.error.text.change_min_pwd_age_set";
            break;
         case "adssp.native.err.old_pwd_wrong_or_domainsettings_wrong":
            errorMessage = "adssp.custom.error.text.domain_admin_credentials_incorrect";
            break;
         case "adssp.error.native.domainutil.servers_not_operational":
            errorMessage = "adssp.custom.error.text.servers_not_operational";
            break;
         case "adssp.error.native.referenced_acc_locked_out":
            errorMessage = "adssp.login.common.error.referenced_acc_has_locked";
            break;
         case "adssp.error.native.no_unlock_priviledge":
            errorMessage = "adssp.custom.error.text.no_unlock_priviledge";
            break;
         default:
            errorMessage = statusMessage;
      }

      return errorMessage;
   }

   public static void getUserDisclaimerDetails(JSONObject responseObject) throws Exception {
      JSONObject disclaimerSettings = ADSSPPersUtil.getUserDisclaimerSettings();
      responseObject.put("LOAD", "user-disclaimer");
      responseObject.put("USER_DISCLAIMER_TITLE", disclaimerSettings.optString("USER_DISCLAIMER_TITLE"));
      responseObject.put("USER_DISCLAIMER_CONTENT", disclaimerSettings.optString("USER_DISCLAIMER_CONTENT"));
      responseObject.put("USER_DISCLAIMER_CHKBOX_CONTENT", disclaimerSettings.optString("USER_DISCLAIMER_CHKBOX_CONTENT"));
      responseObject.put("USER_DISCLAIMER_AGREE_CHKBOX", disclaimerSettings.optBoolean("USER_DISCLAIMER_AGREE_CHKBOX"));
      responseObject.put("IS_SSO_ENABLED", SSOutHandler.isSSOutEnabled());
   }

   public static void addTFAFailureLog(
      JSONObject requestObject, String operation, String loginName, String domainName, String auditType, String auditMessage, int status
   ) {
      try {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         if (operation.equalsIgnoreCase("TWOFACTOR")) {
            if (MFAUtil.hasSystemMFASession(session)) {
               auditType = MFAUtil.getSystemMFAAuditType(session);
            } else if ("adsspnpsextension".equals(requestObject.optString("USER_AGENT"))) {
               auditType = "adssp.reports.audit_report.user_attempts.type_vpn_login_text";
            }

            AuditAPI.getInstance()
               .addUserAttemptsAuditLog(
                  requestObject.optString("IP_ADDRESS", null),
                  getSSPAccessMode(requestObject),
                  loginName,
                  domainName,
                  auditType,
                  auditMessage,
                  status,
                  (Long)session.getAttribute("POLICY_ID")
               );
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in addTFAFailureLog method :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static void checkMobileSiteUnsupportedAuths(EnrollmentToken enrollmentToken, int noOfFactors) throws Exception {
      Set<Long> enrolledAuths = enrollmentToken.getEnrolledAuths();
      List<Long> mandatoryAuths = enrollmentToken.getMandatoryAuths();
      List<Long> unsupportedAuths = new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MOBILE_METHODS));
      enrolledAuths.removeAll(unsupportedAuths);
      if (!enrolledAuths.isEmpty() && enrolledAuths.size() >= noOfFactors) {
         for (Long authId : unsupportedAuths) {
            if (mandatoryAuths.contains(authId)) {
               throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
            }
         }

         for (Long authIdx : mandatoryAuths) {
            if (!enrolledAuths.contains(authIdx)) {
               throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
            }
         }
      } else {
         throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
      }
   }

   public static void checkMobileAppUnsupportedAuths(EnrollmentToken enrollmentToken, JSONObject requestObject, JSONObject mfaClientProps, int noOfFactors) throws Exception {
      Set<Long> enrolledAuths = enrollmentToken.getEnrolledAuths();
      List<Long> unsupportedAuths = new ArrayList<>(MFAConfigurationHandler.getUnSupportedMobileAppMethods(requestObject, enrollmentToken));
      List<Long> mandatoryAuths = enrollmentToken.getMandatoryAuths();
      List<Long> optionalAuths = enrollmentToken.getOptionalEnrolledAuths();
      enrolledAuths.removeAll(unsupportedAuths);
      if (!enrolledAuths.isEmpty() && enrolledAuths.size() >= noOfFactors) {
         for (Long authId : unsupportedAuths) {
            if (mandatoryAuths.contains(authId)) {
               requestObject.put("eSTATUS", "adssp.login.common.error.partially_enrolled_unsupported_authenticator");
               requestObject.put("LOAD", "N/A");
               throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
            }
         }

         for (Long authIdx : mandatoryAuths) {
            if (!enrolledAuths.contains(authIdx)) {
               requestObject.put("eSTATUS", "adssp.login.common.error.partially_enrolled_unsupported_authenticator");
               requestObject.put("LOAD", "N/A");
               throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
            }
         }

         mandatoryAuths.removeAll(unsupportedAuths);
         optionalAuths.removeAll(unsupportedAuths);
         mfaClientProps.put("MANDATORY_AUTHS", mandatoryAuths);
         mfaClientProps.put("OPTIONAL_AUTHS", optionalAuths);
      } else {
         throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
      }
   }

   public static void addPwdSyncAudit(Long loginId, Long userId, String action, JSONObject nonADStatus, JSONObject requestObject) throws Exception {
      String host = requestObject.optString("HOST");
      String ip = requestObject.optString("IP_ADDRESS");
      String accessMode = requestObject.optString("ACCESS_MODE");
      addPwdSyncAudit(loginId, userId, action, host, ip, accessMode, nonADStatus);
   }

   public static void addPwdSyncAudit(Long loginId, Long userId, String action, String host, String ip, String accessMode, JSONObject nonADStatus) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      if (nonADStatus != null && nonADStatus.length() > 0) {
         Iterator it = nonADStatus.keys();

         while (it.hasNext()) {
            String cId = it.next().toString();
            JSONObject pwdSyncStatus = nonADStatus.getJSONObject(cId);
            Integer syncStatus = 0;
            String msg;
            if (pwdSyncStatus.has("sSTATUS")) {
               syncStatus = 1;
               msg = (String)pwdSyncStatus.get("sSTATUS");
            } else {
               if (!pwdSyncStatus.has("eSTATUS")) {
                  continue;
               }

               msg = (String)pwdSyncStatus.get("eSTATUS");
            }

            String hostName = (String)pwdSyncStatus.get("HOST_NAME");
            AuditAPI.getInstance()
               .addAuditLog(
                  loginId, userId, action, System.currentTimeMillis(), host, ip, new Hashtable(), syncStatus, hostName + " - " + rb.getString(msg), accessMode
               );
         }
      }
   }

   public static void appendNonADSuccessHosts(JSONObject nonADStatus, StringBuffer successHosts) {
      try {
         if (nonADStatus != null && nonADStatus.length() > 0) {
            Iterator it = nonADStatus.keys();

            while (it.hasNext()) {
               String cId = it.next().toString();
               JSONObject pwdSyncStatus = nonADStatus.getJSONObject(cId);
               if (pwdSyncStatus.has("sSTATUS")) {
                  String hostName = pwdSyncStatus.optString("HOST_NAME", cId);
                  if (successHosts.length() > 0) {
                     successHosts.append(",");
                  }

                  successHosts.append(hostName);
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in appendNonADSuccessHosts method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void appendNonADFailureHosts(JSONObject nonADStatus, StringBuffer failureHosts) {
      try {
         if (nonADStatus != null && nonADStatus.length() > 0) {
            Iterator it = nonADStatus.keys();

            while (it.hasNext()) {
               String cId = it.next().toString();
               JSONObject pwdSyncStatus = nonADStatus.getJSONObject(cId);
               if (failureHosts.length() > 0) {
                  failureHosts.append(",");
               }

               if (pwdSyncStatus.has("eSTATUS")) {
                  failureHosts.append(pwdSyncStatus.optString("HOST_NAME", cId));
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in appendNonADFailureHosts method :: " + var5.getMessage(), (Throwable)var5);
      }
   }
}
