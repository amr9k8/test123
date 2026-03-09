package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.persistence.DataAccess;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.adssp.server.admin.SecondaryAttributesHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mail.MailServerHandler;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.securelink.SendSecureLink;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class VCMailAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(VCMailAuthenticator.class.getName());

   public static void getVCProps(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject json = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
      Long forceSecMail = json.getLong("FORCE_SEC_MAIL");
      Long enSecMail = json.getLong("ENABLE_SEC_MAIL");
      JSONArray colNames = new JSONArray();
      colNames.put("MAIL_FORMAT").put("EMAIL_DOMAIN_RESTRICT_TYPE").put("SEC_MAIL_MAX_LIMIT");
      JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
      String mailFormat = colValues.optString("MAIL_FORMAT", null);
      responseObject.put("FORCE_SEC_MAIL", forceSecMail);
      responseObject.put("ENABLE_SEC_MAIL", enSecMail);
      responseObject.put("EMAIL_DOMAIN_RESTRICT_TYPE", colValues.getInt("EMAIL_DOMAIN_RESTRICT_TYPE"));
      responseObject.put("SEC_MAIL_MAX_LIMIT", colValues.optInt("SEC_MAIL_MAX_LIMIT"));
      if (mailFormat != null) {
         if (mailFormat.contains(",") && requestObject.optBoolean("IS_NATIVE_APP") && !requestObject.optBoolean("IS_MULTIPLE_MFA_SUPPORTED")) {
            String[] mobileFormatArray = mailFormat.split(",");
            mailFormat = mobileFormatArray[0];
         }

         responseObject.put("MAIL_FORMAT", mailFormat);
      }
   }

   public static boolean isSecondaryMailRegistered(Long loginId) {
      try {
         return UserUtil.getMailMobileData(loginId, "MAIL", false).length() > 0;
      } catch (Exception var2) {
         var2.printStackTrace();
         return false;
      }
   }

   public static String verifyVCRegistration(Long loginId, Long policyId, String domainName, String logonName) {
      String enrollStatus = "FALSE";

      try {
         JSONObject json = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
         boolean isSecMailEnabled = json.get("ENABLE_SEC_MAIL").equals("1");
         boolean secMailForced = json.get("FORCE_SEC_MAIL").equals("1") && isSecMailEnabled;
         Properties properties = SecondaryAttributesHandler.getNotificationAttributes(logonName, domainName, "MAIL");
         ArrayList adMailList = new ArrayList();
         Boolean isADDomain = CommonUtil.isADDomain(domainName);
         if (properties.get("MAIL_IDS") != null) {
            adMailList = (ArrayList)properties.get("MAIL_IDS");
         }

         if (properties.size() != 0 && isADDomain) {
            ArrayList allMailIdList = new ArrayList();
            ArrayList mailAttr = SecondaryAttributesHandler.getAttributes(domainName, "MAIL");

            for (int i = 0; i < mailAttr.size(); i++) {
               ArrayList mailList = (ArrayList)properties.get(mailAttr.get(i));
               if (mailList != null) {
                  allMailIdList.addAll(mailList);
               }
            }

            String mailIds = String.join(",", allMailIdList);
            DomainHandler.updateDomainUserDetails(mailIds, logonName, domainName, "E_MAIL");
         } else if (isADDomain) {
            DomainHandler.updateDomainUserDetails("-", logonName, domainName, "E_MAIL");
         }

         JSONArray secMail = UserUtil.getMailMobileData(loginId, "MAIL", false);
         boolean isPrimaryMailRegistered = !adMailList.isEmpty();
         boolean isSecondaryMailRegistered = secMail != null && secMail.length() > 0;
         if (isPrimaryMailRegistered || isSecondaryMailRegistered) {
            enrollStatus = "TRUE";
            if (secMailForced && !isSecondaryMailRegistered) {
               enrollStatus = "PARTIAL";
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return enrollStatus;
   }

   public static boolean remove(Long loginId, String mailToBeRemoved) {
      try {
         if (mailToBeRemoved != null && mailToBeRemoved.length() > 0) {
            UserUtil.removeMailMobData(loginId, "MAIL", new String[]{mailToBeRemoved}, false);
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public void load(Long loginId, String domainName, String loginName, Long policyId, JSONObject requestObject, JSONObject responseObject) {
      try {
         getVCProps(policyId, requestObject, responseObject);
         Properties primaryValues = SecondaryAttributesHandler.getNotificationAttributes(loginName, domainName, "MAIL");
         List primaryList = (ArrayList)primaryValues.get("MAIL_IDS");
         responseObject.put("PRIMARY_MAIL", primaryList);
         JSONArray secMail = UserUtil.getMailMobileData(loginId, "MAIL", false);

         for (int i = 0; i < secMail.length(); i++) {
            JSONObject mailDet = secMail.getJSONObject(i);
            mailDet.put("ENROLLED_TIME", TimeZoneUtil.getTimeInCustomFormat(mailDet.optLong("ENROLLED_TIME"), loginId, (Locale)requestObject.get("LOCALE")));
         }

         responseObject.put("SECONDARY_MAIL", secMail);
         if (responseObject.optInt("SEC_MAIL_MAX_LIMIT") != -1 && secMail.length() >= responseObject.optInt("SEC_MAIL_MAX_LIMIT")) {
            responseObject.put("ENABLE_SEC_MAIL", 0);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public void getMailAddresses(Long loginId, String domainName, String loginName, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONObject tmpObject = new JSONObject();
      this.load(loginId, domainName, loginName, policyId, requestObject, tmpObject);
      String showPartially = AdvancedPolicyHandler.getRequiredPCValue(enrollmentToken.getPolicyId(), "SHOW_IDENTITY_PARTIALLY", "SSPSecurity");
      int isDefValEnabled = Integer.parseInt(AdvancedPolicyHandler.getRequiredPCValue(enrollmentToken.getPolicyId(), "SHOW_SELECT_MAIL_MOB", "SSPSecurity"));
      JSONArray primaryMail = tmpObject.optJSONArray("PRIMARY_MAIL");
      JSONArray secondaryMail = tmpObject.optJSONArray("SECONDARY_MAIL");
      JSONArray mailAddresses = new JSONArray();
      List<String> tmpList = new ArrayList<>();
      JSONObject indexVsMail = new JSONObject();
      int index = 0;
      if (secondaryMail != null) {
         if (isDefValEnabled == 1) {
            mailAddresses.put(
               new JSONObject()
                  .put("CLIENT_VALUE", ResourceBundleMgr.getInstance().getBundle(requestObject).getString("adssp.reset_unlock.accounts.ver_code.select_mail"))
                  .put("SERVER_VALUE", "-1")
            );
         }

         for (int i = 0; i < secondaryMail.length(); i++) {
            String mailId = secondaryMail.getJSONObject(i).optString("REGISTERED_CONTACT_VALUE", null);
            if (StringUtil.isValidEmailID(mailId) && !tmpList.contains(mailId)) {
               mailAddresses.put(
                  new JSONObject()
                     .put("CLIENT_VALUE", showPartially.equals("1") ? StringUtil.getPartialMailID(mailId) : mailId)
                     .put("SERVER_VALUE", Integer.toString(index))
               );
               indexVsMail.put(Integer.toString(index++), mailId);
               tmpList.add(mailId.toLowerCase());
            }
         }
      }

      if (primaryMail != null) {
         for (int ix = 0; ix < primaryMail.length(); ix++) {
            String mailId = primaryMail.optString(ix);
            if (StringUtil.isValidEmailID(mailId) && !tmpList.contains(mailId.toLowerCase())) {
               mailAddresses.put(
                  new JSONObject()
                     .put("CLIENT_VALUE", showPartially.equals("1") ? StringUtil.getPartialMailID(mailId) : mailId)
                     .put("SERVER_VALUE", Integer.toString(index))
               );
               indexVsMail.put(Integer.toString(index++), mailId);
               tmpList.add(mailId.toLowerCase());
            }
         }
      }

      mfaProps.put("INDEX_VS_MAIL", indexVsMail);
      responseObject.put("MAIL_ADDRESSES", mailAddresses);
   }

   public static boolean isMailFormatAllowed(Long policyId, String mailAddress) {
      String mailFormat = AdvancedPolicyHandler.getRequiredPCValue(policyId, "MAIL_FORMAT", "SSPSecurity");
      int emailDomainRestrictType = Integer.valueOf(AdvancedPolicyHandler.getRequiredPCValue(policyId, "EMAIL_DOMAIN_RESTRICT_TYPE", "SSPSecurity"));
      boolean isValidMailFormat = false;
      if (mailFormat != null && !mailFormat.equals("")) {
         String[] formats = mailFormat.toLowerCase().split(",");
         int domainIndex = mailAddress.indexOf("@");
         String splitStr = mailAddress.split("@")[1];
         if (Arrays.asList(formats).contains(splitStr.toLowerCase())) {
            isValidMailFormat = true;
         }

         if (isValidMailFormat && emailDomainRestrictType == 2 || !isValidMailFormat && emailDomainRestrictType == 1) {
            return false;
         }
      }

      return true;
   }

   public void validate(Long policyId, String loginName, String domainName, String objectGuid, JSONObject requestObject, JSONObject responseObject) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
      String status = "failure";
      String message = "adssp.reset_unlock.accounts.status.unable_send_code";
      Long sendCount = 0L;
      String mailAddress = requestObject.optString("otherMailAddress");
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (mailAddress != null && !mailAddress.isEmpty()) {
         if (MFAUtil.isSecMailMobileLimitExceeds(policyId, UserUtil.getLoginId(loginName, domainName), "MAIL", requestObject)) {
            status = "failure";
            message = MessageFormat.format(rb.getString("adssp.mfa.enrollment.sec_mail_max_limit_exceed"), requestObject.optString("SEC_MAIL_MAX_LIMIT", "5"));
         } else if (!StringUtil.isValidEmailID(mailAddress)) {
            status = "failure";
            message = "adssp.application.invalid_email";
         } else if (!isMailFormatAllowed(policyId, mailAddress)) {
            status = "failure";
            message = "adssp.mfa.enrollment.mail_domain.restricted";
         } else if (!requestObject.optBoolean("GENERATE_OTP") && session.getAttribute("MAIL_VC_OTP") != null) {
            if (requestObject.optBoolean("VALIDATE_OTP") || session.getAttribute("MAIL_VC_OTP") != null) {
               String otp = (String)session.getAttribute("MAIL_VC_OTP");
               String mail = (String)session.getAttribute("MAIL_VC_OTP_FOR");
               int badAttemptsCount = session.getAttribute("EMAIL_VC_BAD_ATTEMPTS_COUNT") != null
                  ? (Integer)session.getAttribute("EMAIL_VC_BAD_ATTEMPTS_COUNT")
                  : 0;
               String otpToBeValidated = requestObject.optString("ENTERED_OTP", "");
               if (badAttemptsCount < 100) {
                  if (!otp.equalsIgnoreCase(otpToBeValidated) || !mail.equalsIgnoreCase(mailAddress)) {
                     session.setAttribute("EMAIL_VC_BAD_ATTEMPTS_COUNT", badAttemptsCount + 1);
                     status = "adssp.common.text.failure";
                     message = "ads.installation.mdm.pushmanager_settings.enter_valid_otp";
                     AuditAPI.forwardLog(
                        loginName,
                        domainName,
                        TimeZoneUtil.getPresentDateTime(requestObject, null),
                        rb.getString("adssp.admin.policies.policy_config.apc_enrollment"),
                        rb.getString(message)
                     );
                  } else if (!UserUtil.isDuplicateContactRegistrationAllowed(policyId, "MAIL") && UserUtil.isContactAlreadyExists(mail, "MAIL")) {
                     status = "adssp.common.text.failure";
                     message = "adssp_domain_user_enrollment_ver_code_duplicate_email_id";
                     AuditAPI.forwardLog(
                        loginName,
                        domainName,
                        TimeZoneUtil.getPresentDateTime(requestObject, null),
                        rb.getString("adssp.admin.policies.policy_config.apc_enrollment"),
                        rb.getString(message)
                     );
                  } else {
                     status = "success";
                     message = rb.getString("adssp.common.text.success");
                  }
               } else {
                  status = "failure";
                  message = "adssp.domain_user.enrollment.error.otp_maximum_invalid_attempts";
               }
            }
         } else {
            Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null
                  && Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT")) >= 0L
               ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT"))
               : 5L;
            if (session.getAttribute("MAIL_VC_OTP") == null && session.getAttribute("MAIL_SEND_COUNT") == null) {
               session.setAttribute("MAIL_SEND_COUNT", 0L);
            } else {
               sendCount = (Long)session.getAttribute("MAIL_SEND_COUNT");
            }

            Boolean isSendAllowed = resendLimit > sendCount;
            if (session.getAttribute("MAIL_RESEND_TIMER") != null && (Long)session.getAttribute("MAIL_RESEND_TIMER") > System.currentTimeMillis()) {
               message = MessageFormat.format(
                  rb.getString("adssp.reset_unlock.accounts.status_msg.resend_wait"),
                  MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MILLISECONDS", 30000L) / 1000L
               );
            } else if (isSendAllowed) {
               String otp = MFAConfigurationHandler.generateVerificationCode(policyId, ResourceBundleMgr.getInstance().getBundle(requestObject));
               session.setAttribute("MAIL_VC_OTP", otp);
               session.setAttribute("MAIL_VC_OTP_FOR", mailAddress);
               ArrayList mailList = new ArrayList();
               mailList.add(mailAddress);
               JSONObject mailSettings = MailHandler.getMailSettings();
               boolean enableHtmlFormat = mailSettings.optBoolean("ENABLE_HTML_FORMAT");
               Properties map = new Properties();
               map.put("mail", mailList);
               map.put("nId", Long.toString(4L));
               map.put("subject", rb.getString("adssp.selfService.enrollment.vc_mail_otp.subject"));
               if (enableHtmlFormat) {
                  map.put("mailText", MessageFormat.format(rb.getString("adssp.selfService.enrollment.vc_mail_otp.content_html"), otp));
               } else {
                  map.put("mailText", MessageFormat.format(rb.getString("adssp.selfService.enrollment.vc_mail_otp.content"), otp));
               }

               map.put("samAccountName", loginName);
               if (CommonUtil.isADDomain(domainName)) {
                  map.put("objectGUID", objectGuid);
               }

               map.put("domainName", domainName);
               map.put("policyId", policyId);
               message = PolicyNotifications.sendVCMailNotification(map);
               if (!"adssp.common.text.mail_sent_success".equalsIgnoreCase(message)) {
                  message = "adssp.common.text.unable_send_notification";
                  status = "adssp.common.text.failure";
               } else {
                  status = "adssp.common.text.mail_sent_success";
                  sendCount = (Long)session.getAttribute("MAIL_SEND_COUNT") + 1L;
                  session.setAttribute("MAIL_SEND_COUNT", sendCount);
                  session.setAttribute(
                     "MAIL_RESEND_TIMER", System.currentTimeMillis() + MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MILLISECONDS", 30000L)
                  );
               }
            } else {
               status = "adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded";
            }
         }
      } else {
         status = "failure";
         message = "adssp.reset_unlock.accounts.status.unable_send_code";
      }

      responseObject.put("STATUS", status);
      responseObject.put("MESSAGE", message);
   }

   public void register(Long loginId, String mailAddress, boolean isVerified) throws Exception {
      if (mailAddress != null && mailAddress.length() > 0) {
         UserUtil.setMailMobileData(
            loginId, "MAIL", new JSONArray().put(new JSONObject().put("REGISTERED_CONTACT_VALUE", mailAddress).put("IS_VERIFIED", isVerified))
         );
      }
   }

   public void validateMFA(Long loginId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONObject mfaClientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
      Long sendCount = 0L;
      Long captchaBitValueForCH = MFAUtil.getDefaultCaptchaBitValues().getLong("CHOOSE_VERIFICATION_PAGE");
      Long captchaBitValueForVC = MFAUtil.getDefaultCaptchaBitValues().getLong("VC_AUTHENTICATOR_PAGE");
      String status = "failure";
      String message = "adssp.reset_unlock.accounts.status.unable_send_code";
      String confirmCode = "";
      String selectedIndex = requestObject.optString("SELECTED_INDEX");
      int badAttemptsCount = mfaProps.has("EMAIL_VC_BAD_ATTEMPTS_COUNT") ? mfaProps.getInt("EMAIL_VC_BAD_ATTEMPTS_COUNT") : 0;
      String operation = mfaProps.optString("OPERATION");
      if (requestObject.optBoolean("GENERATE_OTP") || mfaProps.optString("MAIL_VC_OTP_FOR").isEmpty()) {
         String prevLoad = (String)session.getAttribute("PERSIST_LOAD");
         boolean skipCaptcha = prevLoad != null && prevLoad.equals("authenticators/choose-authenticator");
         JSONObject indexVsMailAddresses = mfaProps.optJSONObject("INDEX_VS_MAIL");
         String mailAddress = indexVsMailAddresses != null ? indexVsMailAddresses.optString(selectedIndex) : "";
         if (!mfaProps.optString("MAIL_VC_OTP_FOR").isEmpty()) {
            mailAddress = mfaProps.optString("MAIL_VC_OTP_FOR");
            skipCaptcha = true;
         } else if (!mfaProps.has("MAIL_SEND_COUNT")) {
            mfaProps.put("MAIL_SEND_COUNT", 0);
         }

         sendCount = mfaProps.optLong("MAIL_SEND_COUNT");
         if (!requestObject.optBoolean("RESEND_OTP")
            && !skipCaptcha
            && (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForCH) == 0L
            && !SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            message = responseObject.optString("eSTATUS");
         } else {
            responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForVC) == 0L);
            Hashtable keyPairValue = new Hashtable();
            keyPairValue.put("emailAddress", mailAddress);
            ArrayList nIds = new ArrayList();
            if (mfaClientProps.has("VC_MAIL_NOTIFICATION_ID")) {
               nIds.add(mfaClientProps.optLong("VC_MAIL_NOTIFICATION_ID"));
            } else {
               nIds.add(operation.equalsIgnoreCase("reset") ? 4L : 34L);
            }

            if (mfaProps.has("MAIL_RESEND_TIMER") && mfaProps.optLong("MAIL_RESEND_TIMER") > System.currentTimeMillis()) {
               status = "failure";
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
               message = MessageFormat.format(
                  rb.getString("adssp.reset_unlock.accounts.status_msg.resend_wait"),
                  MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MILLISECONDS", 30000L) / 1000L
               );
            } else if (MFAUtil.isSendLimit(sendCount)) {
               String secureLinkModule = operation.equalsIgnoreCase("reset") ? "RP_MAIL_SECURE_LINK" : "UA_MAIL_SECURE_LINK";
               JSONObject flagValues = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
               if (!mfaProps.optBoolean("IS_FROM_TFA") && flagValues.optString(secureLinkModule).equals("1")) {
                  String agent = requestObject.optString("USER_AGENT");
                  requestObject.put("emailAddress", mailAddress);
                  throw new ADSSPException("SECURE_LINK");
               }

               confirmCode = MFAConfigurationHandler.generateVerificationCode(policyId, ResourceBundleMgr.getInstance().getBundle(requestObject));
               mfaProps.put("MAIL_VC_OTP_FOR", mailAddress);
               keyPairValue.put("confirmCode", confirmCode);
               message = PolicyNotifications.sendNotification(
                  mfaProps.optString("DOMAIN_NAME", null), mfaProps.optString("DOMAIN_USER_NAME", null), mfaProps.getLong("POLICY_ID"), nIds, keyPairValue
               );
               if (message != null && message.equalsIgnoreCase("adssp.common.text.mail_sent_success")) {
                  mfaProps.put("MAIL_VC_OTP", confirmCode);
                  status = "adssp.common.text.success";
                  sendCount = mfaProps.optLong("MAIL_SEND_COUNT") + 1L;
                  mfaProps.put("MAIL_RESEND_TIMER", System.currentTimeMillis() + MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MILLISECONDS", 30000L));
                  mfaProps.put("MAIL_SEND_COUNT", sendCount);
               } else {
                  message = "adssp.reset_unlock.accounts.status.unable_send_code";
                  mfaProps.put("IS_MSG_SENT", false);
                  status = "failure";
               }
            } else {
               status = "failure";
               message = "adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded";
            }
         }
      } else if (mfaProps.optString("MAIL_VC_OTP").length() > 0) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForVC) == 0L && !SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            message = responseObject.optString("eSTATUS");
         } else if (badAttemptsCount < 100) {
            String otp = mfaProps.optString("MAIL_VC_OTP");
            String otpToBeValidated = requestObject.optString("ENTERED_OTP");
            boolean isValidOTP = otp.equalsIgnoreCase(otpToBeValidated);
            if (!isValidOTP) {
               message = "adssp.reset_unlock.accounts.status_msg.enter_valid_ver_code";
               if (mfaProps.optBoolean("IS_FROM_TFA")) {
                  mfaProps.put("EMAIL_VC_BAD_ATTEMPTS_COUNT", badAttemptsCount + 1);
               }
            } else {
               status = "success";
               message = "adssp.common.text.success";
            }
         } else {
            status = "failure";
            message = "adssp.login.tfa.error.otp_maximum_invalid_attempts";
         }
      }

      responseObject.put("STATUS", status);
      responseObject.put("MESSAGE", message);
   }

   public static void sendSecureLink(JSONObject requestObject) throws Exception {
      String statusMsg = "adssp.common.text.link_sent_fail";
      String status = "FAILURE";

      try {
         ArrayList nIds = new ArrayList();
         Hashtable keyPairValue = new Hashtable();
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         if (mfaProps.has("CLIENT_AUTH_CERT")) {
            mfaProps.remove("CLIENT_AUTH_CERT");
         }

         JSONObject mfaClientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
         String operation = mfaClientProps.optString("OPERATION", null);
         Boolean isVpnSecureLink = requestObject.optString("MFA_MODULE").equalsIgnoreCase("RADIUS");
         if (isVpnSecureLink) {
            nIds.add(36L);
         } else {
            nIds.add(operation.equalsIgnoreCase("reset") ? 4L : 34L);
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         JSONObject secureLinkProps = new JSONObject();
         secureLinkProps.put("LOGIN_ID", enrollmentToken.getLoginId());
         secureLinkProps.put("OPERATION", mfaClientProps.optString("OPERATION", null));
         if (!StringUtil.isEmpty(requestObject.optString("mfa_transaction_id"))) {
            secureLinkProps.put("mfa_transaction_id", requestObject.optString("mfa_transaction_id"));
         } else {
            secureLinkProps.put("PSS_PROPS", session.getAttribute("PSS_PROPS"));
            secureLinkProps.put("MFA_PROPS", mfaProps);
            secureLinkProps.put("MFA_STATUS", session.getAttribute("MFA_STATUS"));
            secureLinkProps.put("MFA_CLIENT_PROPS", session.getAttribute("MFA_CLIENT_PROPS"));
         }

         String lastLookupTableName = MFAAudit.getLastLookupTableNameFromMetatable("SSPAuthenticatorAudit");
         if (StringUtil.isEmpty(lastLookupTableName)) {
            secureLinkProps.put("IS_META_TABLE_EXISTS", false);
            secureLinkProps.put("LAST_LOOKUP_TABLE_TIME", System.currentTimeMillis());
         } else {
            secureLinkProps.put("IS_META_TABLE_EXISTS", true);
            secureLinkProps.put("LAST_LOOKUP_TABLE_TIME", lastLookupTableName.substring(lastLookupTableName.lastIndexOf("_") + 1));
         }

         secureLinkProps.put("MFA_ACCESS_AUDIT_ID", session.getAttribute("MFA_ACCESS_AUDIT_ID"));
         secureLinkProps.put("IS_AUDIT_INITIATED", session.getAttribute("IS_AUDIT_INITIATED"));
         secureLinkProps.put("MFA_INIT_EVENT_DATA", (JSONObject)session.getAttribute("MFA_INIT_EVENT_DATA"));
         String secureLink = SendSecureLink.getSecureLink(secureLinkProps);
         keyPairValue.put("emailAddress", requestObject.optString("emailAddress", null));
         keyPairValue.put("secureLink", secureLink);
         keyPairValue.put("linkExpireTime", (long)SendSecureLink.getSecureLinkExpireTime() + "");
         String linkStatus = PolicyNotifications.sendNotification(
            enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), enrollmentToken.getPolicyId(), nIds, keyPairValue
         );
         String authName = !StringUtil.isEmpty(requestObject.optString("mfa_transaction_id")) ? "-" : "adssp.configuration.mfa.email_heading";
         String successMsg = !StringUtil.isEmpty(requestObject.optString("mfa_transaction_id"))
            ? "adssp.report.audit.secure_link_vpn.audit_message"
            : "adssp.report.audit.secure_link.audit_message";
         if ("adssp.common.text.mail_sent_success".equals(linkStatus)) {
            String statusDisp = operation.equalsIgnoreCase("reset")
               ? rb.getString("adssp.common.text.link_sent_success")
               : rb.getString("adssp.common.text.link_sent_ua_success");
            String showPartially = AdvancedPolicyHandler.getRequiredPCValue(enrollmentToken.getPolicyId(), "SHOW_IDENTITY_PARTIALLY", "SSPSecurity");
            String mailId = (String)keyPairValue.get("emailAddress");
            String displayValue = showPartially.equals("1") ? StringUtil.getPartialMailID(mailId) : mailId;
            statusMsg = statusDisp.replace("{0}", displayValue);
            status = "SUCCESS";
            MFAAudit.addMFAAccessAuthenticatorAudit(MFAConfigurationHandler.MAIL_VERIFICATION_ID, authName, 1, successMsg);
         } else {
            if (requestObject.optBoolean("IS_NATIVE_APP", false)) {
               statusMsg = rb.getString(statusMsg);
            }

            MFAAudit.addMFAAccessAuthenticatorAudit(MFAConfigurationHandler.MAIL_VERIFICATION_ID, authName, 3, statusMsg);
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      }

      MFAController.setMFAClientResponse("MFA_STATUS", status, statusMsg, requestObject, true);
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      try {
         return verifyVCRegistration(loginId, policyId, domainName, loginName);
      } catch (Exception var8) {
         var8.printStackTrace();
         return "FALSE";
      }
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeId, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");

      try {
         DerivedColumn userIDColumn = MFAUtil.getDerivedColumnForDisenrollment(domainName, users, loginId);
         int queryConstant = isIN ? 8 : 9;
         Criteria criteria = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "LOGIN_ID"), userIDColumn, queryConstant);
         criteria = criteria.and(Column.getColumn("SSPVerificationCodeEnrollment", "CONTACT_MODE"), "MAIL", 0);
         DataAccess.delete(criteria);
         EnrollmentHandler.removeRegistered(userIDColumn, MFAConfigurationHandler.MAIL_VERIFICATION_ID, isIN);

         for (int i = 0; i < users.length; i++) {
            if ((4L & usersEnrollmentType.optLong(users[i])) == 4L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  1,
                  "adssp.common.text.success"
               );
            }
         }

         logger.log(Level.INFO, "VCMailAuthenticator DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var12) {
         Exception e = var12;

         for (int ix = 0; ix < users.length; ix++) {
            if ((4L & usersEnrollmentType.optLong(users[ix])) == 4L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  3,
                  e.getMessage()
               );
            }
         }

         throw e;
      }
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String attributeAction = requestObject.optString("ACTION");
      boolean isEdit = requestObject.optBoolean("IS_EDIT");
      Long verificationId = enrollmentToken.getCurrentAuthId();
      if (session.getAttribute("DISABLED_AUTH_LIST") != null) {
         JSONArray disabledAuthList = (JSONArray)session.getAttribute("DISABLED_AUTH_LIST");
         Boolean isDisabledAuth = disabledAuthList.toList().contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
         if (isDisabledAuth) {
            throw new ADSSPException("CHOOSE_VERIFY");
         }
      }

      if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
         if (remove(enrollmentToken.getLoginId(), requestObject.optString("otherMailAddress", null))) {
            JSONObject contactDetails = UserUtil.getMailMobileData(enrollmentToken.getLoginId(), false);
            Properties primaryValues = SecondaryAttributesHandler.getNotificationAttributes(
               enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), "MAIL"
            );
            List primaryList = (ArrayList)primaryValues.get("MAIL_IDS");
            responseObject.put("ENROLLMENT_REMOVAL_NOT_ALLOWED", !contactDetails.optString("EMAIL_ADDRESSES", "").equalsIgnoreCase("") || primaryList != null);
            responseObject.put("sSTATUS", "Success");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.MAIL_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("SUCCESS");
         }

         MFAAudit.addMFAEnrollmentLog(
            requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.MAIL_VERIFICATION_ID, 3, "adssp.common.text.failure"
         );
         responseObject.put("eSTATUS", "Failure");
      } else if (requestObject.has("otherMailAddress")) {
         JSONObject result = new JSONObject();
         this.validate(
            enrollmentToken.getPolicyId(),
            enrollmentToken.getLoginName(),
            enrollmentToken.getDomainName(),
            enrollmentToken.getObjectGUID(),
            requestObject,
            result
         );
         if (result.optString("STATUS", null).equalsIgnoreCase("adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded")) {
            AuditAPI.notifyDeliveryReport(
               enrollmentToken.getLoginName(),
               enrollmentToken.getDomainName(),
               enrollmentToken.getObjectGUID(),
               "adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton",
               "adssp.reports.audit_report.notification_delivery_report.category.enduser",
               "adssp.reports.audit_report.notification_delivery_report.mail",
               "adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded",
               requestObject.optString("otherMailAddress")
            );
         }

         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            this.register(enrollmentToken.getLoginId(), requestObject.optString("otherMailAddress", null), true);
            responseObject.put("sSTATUS", "SUCCESS");
            session.removeAttribute("MAIL_VC_OTP");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.MAIL_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            session.removeAttribute("EMAIL_VC_BAD_ATTEMPTS_COUNT");
            throw new ADSSPException("REGISTRATION_SUCCESS");
         }

         if (!result.optString("STATUS", null).equalsIgnoreCase("adssp.common.text.mail_sent_success")
            && !result.optString("STATUS", null).equalsIgnoreCase("adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded")) {
            responseObject.put("eSTATUS", result.optString("MESSAGE", null));
            Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
               ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
               : true;
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_ENROLLMENT",
               "Enroll",
               MFAConfigurationHandler.MAIL_VERIFICATION_ID,
               "ads.installation.mdm.pushmanager_settings.enter_valid_otp".equalsIgnoreCase(result.optString("MESSAGE")) ? (isModuleEnabled ? 2 : 6) : 3,
               result.optString("MESSAGE", "adssp.common.text.failure")
            );
            if (result.optString("MESSAGE", null).equalsIgnoreCase("adssp.common.text.unable_send_notification")) {
               throw new ADSSPException("CHOOSE_VERIFY");
            }

            if (result.optString("MESSAGE").equalsIgnoreCase("adssp.domain_user.enrollment.error.otp_maximum_invalid_attempts")) {
               throw new ADSSPException("VC_OTP_ATTEMPT_THRESHOLD_REACHED");
            }

            if (result.optString("MESSAGE").equalsIgnoreCase("ads.installation.mdm.pushmanager_settings.enter_valid_otp") && isModuleEnabled) {
               requestObject.put("AUTH_ID", MFAConfigurationHandler.MAIL_VERIFICATION_ID);
               JSONObject blockDetails = MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), false, requestObject);
               if (blockDetails.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
                  throw new ADSSPException("adssp.security.que.rp.ua.page.account.blocked");
               }
            }
         } else {
            responseObject.put("sSTATUS", result.optString("STATUS", null));
         }
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
               .optString("VERIFICATION_ENROLL_COMPONENT", null)
         );
         this.load(
            enrollmentToken.getLoginId(),
            enrollmentToken.getDomainName(),
            enrollmentToken.getLoginName(),
            enrollmentToken.getPolicyId(),
            requestObject,
            responseObject
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         responseObject.put(
            "AUTH_DISPLAY_NAME",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
               .optString("AUTHENTICATOR_DISPLAY_NAME", null)
         );
         responseObject.put("VERIFICATION_CODE_LENGTH", MFAConfigurationHandler.getVerificationCodeLength(enrollmentToken.getPolicyId()));
      }

      Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT")) : 5L;
      Long limitRemaining = resendLimit
         - (session.getAttribute("MAIL_VC_OTP") == null && session.getAttribute("MAIL_SEND_COUNT") == null ? 0L : (Long)session.getAttribute("MAIL_SEND_COUNT"));
      if (resendLimit != 0L && limitRemaining > 0L) {
         responseObject.put("ENABLE_RESEND", true);
         responseObject.put("RESEND_LIMIT", limitRemaining);
         responseObject.put("RESEND_TIMER", MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MINUTES", 30L) + 1L);
      } else {
         responseObject.put("ENABLE_RESEND", false);
         responseObject.put("RESEND_LIMIT", 0L);
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      boolean isSkipChooseRecipient = mfaProps.optBoolean("SKIP_CHOOSE_RECIPIENT", false);
      requestObject.put("LOGIN_ID", enrollmentToken.getLoginId());
      if (mfaProps.has("DISABLED_AUTH_LIST")) {
         JSONArray disabledAuthList = (JSONArray)mfaProps.get("DISABLED_AUTH_LIST");
         Boolean isDisabledAuth = disabledAuthList.toList().contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
         if (isDisabledAuth) {
            throw new ADSSPException("CHOOSE_VERIFY");
         }
      }

      if (isSkipChooseRecipient && mfaProps.optString("MAIL_VC_OTP_FOR").isEmpty()) {
         String mailId = this.getPriorityMailMobAttribute(
            enrollmentToken.getPolicyId(), enrollmentToken.getLoginId(), enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), "MAIL"
         );
         mfaProps.put("MAIL_VC_OTP_FOR", mailId);
         requestObject.put("GENERATE_OTP", true);
      }

      if (!requestObject.has("SELECTED_INDEX") && !requestObject.optBoolean("GENERATE_OTP") && !requestObject.has("VALIDATE_OTP")) {
         this.getMailAddresses(
            enrollmentToken.getLoginId(),
            enrollmentToken.getDomainName(),
            enrollmentToken.getLoginName(),
            enrollmentToken.getPolicyId(),
            requestObject,
            responseObject
         );
      } else if (!MailHandler.isMailConfigured()) {
         responseObject.put("eSTATUS", "adssp.reset_unlock.accounts.status.unable_send_code");
      } else {
         JSONObject result = new JSONObject();
         this.validateMFA(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, result);
         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            mfaProps.put("VERIFIED_MAIL", mfaProps.get("MAIL_VC_OTP_FOR"));
            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.MAIL_VERIFICATION_ID, "adssp.configuration.mfa.email_heading", 1, "adssp.common.text.success"
            );
            mfaProps.remove("EMAIL_VC_BAD_ATTEMPTS_COUNT");
            throw new ADSSPException("VERIFICATION_SUCCESS");
         }

         if (result.optString("MESSAGE", null).equalsIgnoreCase("adssp.common.text.mail_sent_success")) {
            responseObject.put("sSTATUS", result.optString("MESSAGE", null));
            if (requestObject.optBoolean("RESEND_OTP")) {
               responseObject.put("sSTATUS", result.optString("MESSAGE", null));
               responseObject.put("status", "SUCCESS");
            }
         } else {
            String tfaAuditStatus = result.optString("MESSAGE", null);
            if (tfaAuditStatus.equalsIgnoreCase("adssp.reset_unlock.accounts.status_msg.enter_valid_ver_code")) {
               tfaAuditStatus = "adssp.login.tfa.audit_invalid_verification_code";
            }

            if (requestObject.optBoolean("IS_MOBILE")) {
               this.getMailAddresses(
                  enrollmentToken.getLoginId(),
                  enrollmentToken.getDomainName(),
                  enrollmentToken.getLoginName(),
                  enrollmentToken.getPolicyId(),
                  requestObject,
                  responseObject
               );
            }

            if (!tfaAuditStatus.equalsIgnoreCase("adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded")
               && !tfaAuditStatus.equalsIgnoreCase("adssp.reset_unlock.accounts.captcha.enter_img_text")
               && !tfaAuditStatus.equalsIgnoreCase("adssp.reset_unlock.accounts.status.unable_send_code")) {
               Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
                  ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
                  : true;
               Boolean isVPNBackupVCEnabled = MFAUtil.isBackupVerificationEnabledForVPN(
                  session, mfaProps.optBoolean("IS_BACKUP_VC_CONFIGURED"), requestObject.optString("mfa_code")
               );
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                  "adssp.configuration.mfa.email_heading",
                  tfaAuditStatus.equalsIgnoreCase("adssp.login.tfa.audit_invalid_verification_code") ? (isModuleEnabled ? 2 : 6) : 3,
                  tfaAuditStatus
               );
               if (isModuleEnabled && !isVPNBackupVCEnabled && tfaAuditStatus.equalsIgnoreCase("adssp.login.tfa.audit_invalid_verification_code")) {
                  MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), false, requestObject);
               }
            } else if (!tfaAuditStatus.equalsIgnoreCase("adssp.reset_unlock.accounts.status.unable_send_code")
               && !tfaAuditStatus.equalsIgnoreCase("adssp.reset_unlock.accounts.captcha.enter_img_text")) {
               String actionName = mfaProps.optString("OPERATION").equalsIgnoreCase("TWOFACTOR")
                  ? "adssp.reports.audit_report.notification_delivery_report.vc_login"
                  : "adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton";
               AuditAPI.notifyDeliveryReport(
                  enrollmentToken.getLoginName(),
                  enrollmentToken.getDomainName(),
                  enrollmentToken.getObjectGUID(),
                  actionName,
                  "adssp.reports.audit_report.notification_delivery_report.category.enduser",
                  "adssp.reports.audit_report.notification_delivery_report.mail",
                  tfaAuditStatus,
                  mfaProps.optString("MAIL_VC_OTP_FOR", null)
               );
            }

            responseObject.put("eSTATUS", result.optString("MESSAGE", null));
            if (result.optString("MESSAGE").equalsIgnoreCase("adssp.login.tfa.error.otp_maximum_invalid_attempts")) {
               throw new ADSSPException("VC_OTP_ATTEMPT_THRESHOLD_REACHED");
            }

            if (result.optString("MESSAGE", null).equalsIgnoreCase("adssp.reset_unlock.accounts.status.unable_send_code")
               && !requestObject.optBoolean("RESEND_OTP")) {
               mfaProps.remove("MAIL_VC_OTP_FOR");
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                  "adssp.configuration.mfa.email_heading",
                  3,
                  result.optString("MESSAGE", "adssp.common.text.failure")
               );
               if (mfaProps.optBoolean("SKIP_CHOOSE_RECIPIENT")) {
                  if (mfaProps.optBoolean("CHOOSE_VERIFICATION")) {
                     throw new ADSSPException("CHOOSE_VERIFY");
                  }

                  throw new ADSSPException("adssp.reset_unlock.accounts.status.unable_send_code");
               }
            }
         }
      }

      if (requestObject.optBoolean("init")
         || !requestObject.has("SELECTED_INDEX") && !requestObject.has("VALIDATE_OTP")
         || requestObject.optBoolean("IS_MOBILE")) {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
      }

      if (isSkipChooseRecipient && requestObject.optBoolean("IS_NATIVE_APP")) {
         responseObject.put("LOAD", "VerifyCode");
      }

      if (mfaProps.has("MAIL_VC_OTP_FOR") && (!mfaProps.has("IS_MSG_SENT") || !mfaProps.getBoolean("IS_MSG_SENT"))) {
         String showPartially = AdvancedPolicyHandler.getRequiredPCValue(enrollmentToken.getPolicyId(), "SHOW_IDENTITY_PARTIALLY", "SSPSecurity");
         responseObject.put(
            "CHOSEN_MAIL_ADDRESS",
            showPartially.equals("1") ? StringUtil.getPartialMailID(mfaProps.optString("MAIL_VC_OTP_FOR")) : mfaProps.optString("MAIL_VC_OTP_FOR")
         );
      }

      Long captchaBitValueForCH = MFAUtil.getDefaultCaptchaBitValues().getLong("CHOOSE_VERIFICATION_PAGE");
      Long captchaBitValueForVC = MFAUtil.getDefaultCaptchaBitValues().getLong("VC_AUTHENTICATOR_PAGE");
      responseObject.put("CAPTCHA_CH", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForCH) == 0L);
      responseObject.put("CAPTCHA_UV", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForVC) == 0L);
      Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT")) : 5L;
      Boolean isresendTimer = mfaProps.has("MAIL_RESEND_TIMER") && mfaProps.optLong("MAIL_RESEND_TIMER") > System.currentTimeMillis();
      Long limitRemaining = resendLimit - mfaProps.optLong("MAIL_SEND_COUNT") + 1L;
      if (resendLimit != 0L && limitRemaining > 0L) {
         responseObject.put("ENABLE_RESEND", true);
         responseObject.put("RESEND_LIMIT", limitRemaining);
         responseObject.put("RESEND_TIMER", MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MINUTES", 30L) + 1L);
         responseObject.put("SHOW_RESEND", true);
      } else {
         responseObject.put("ENABLE_RESEND", false);
         responseObject.put("RESEND_LIMIT", 0L);
         responseObject.put("SHOW_RESEND", false);
      }

      if (requestObject.has("RESEND_OTP")) {
         responseObject.put("RESEND_OTP", "true");
      }

      responseObject.put("VERIFICATION_CODE_LENGTH", MFAConfigurationHandler.getVerificationCodeLength(enrollmentToken.getPolicyId()));
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject mailServerDetails = MailServerHandler.getMailSettings();
      responseObject.put("IS_MAIL_CONFIGURED", mailServerDetails.optString("SERVER_NAME").length() > 0);
      String[] notIds = new String[0];
      String policyName = PolicyHandler.getPolicyName(policyId);
      if ("SystemPolicy".equals(policyName)) {
         notIds = new String[]{Long.toString(22L)};
      } else if (PolicyHandler.isLocalUserPolicyID(policyId)) {
         notIds = new String[]{Long.toString(24L)};
      } else {
         notIds = new String[]{
            Long.toString(4L), Long.toString(34L), Long.toString(22L), Long.toString(24L), Long.toString(26L), Long.toString(28L), Long.toString(30L)
         };
      }

      JSONObject notificationDetails = MFAUtil.getPolNotVals(policyId, notIds);
      JSONArray mail = new JSONArray();
      if ("SystemPolicy".equals(policyName)) {
         mail.put(notificationDetails.getJSONObject(Long.toString(22L)));
      } else if (PolicyHandler.isLocalUserPolicyID(policyId)) {
         mail.put(notificationDetails.getJSONObject(Long.toString(24L)));
      } else {
         mail.put(notificationDetails.getJSONObject(Long.toString(4L)));
         mail.put(notificationDetails.getJSONObject(Long.toString(34L)));
         mail.put(notificationDetails.getJSONObject(Long.toString(22L)));
         mail.put(notificationDetails.getJSONObject(Long.toString(24L)));
         mail.put(notificationDetails.getJSONObject(Long.toString(26L)));
         mail.put(notificationDetails.getJSONObject(Long.toString(28L)));
         mail.put(notificationDetails.getJSONObject(Long.toString(30L)));
      }

      responseObject.put("MAIL_PROPS", mail);
      JSONObject vcDetails = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
      responseObject.put("VC_PROPS", vcDetails);
      responseObject.put("CUSTOM_FIELDS", ReportAttributeHandler.getInstance().getFieldList());
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      this.load(
         enrollmentToken.getLoginId(),
         enrollmentToken.getDomainName(),
         enrollmentToken.getLoginName(),
         enrollmentToken.getPolicyId(),
         requestObject,
         responseObject
      );
   }

   public static boolean isAbleToRemove(EnrollmentToken enrollmentToken) throws Exception {
      JSONObject json = MFAAdvancedConfigHandler.getModuleFlagValues(enrollmentToken.getPolicyId(), "VERIFICATION_CODE");
      JSONArray mailData = UserUtil.getMailMobileData(enrollmentToken.getLoginId(), "MAIL", false);
      boolean secMailForced = json.get("FORCE_SEC_MAIL").equals("1") && json.get("ENABLE_SEC_MAIL").equals("1");
      if (secMailForced) {
         return mailData.length() > 1;
      } else {
         Properties properties = SecondaryAttributesHandler.getNotificationAttributes(enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), "MAIL");
         ArrayList adMailList = new ArrayList();
         if (properties.get("MAIL_IDS") != null) {
            adMailList = (ArrayList)properties.get("MAIL_IDS");
         }

         return adMailList.size() > 0 || mailData.length() > 1;
      }
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject tmpObject = new JSONObject();
      tmpObject.put("RP_MAIL_SECURE_LINK", requestObject.get("RP_MAIL_SECURE_LINK"));
      tmpObject.put("UA_MAIL_SECURE_LINK", requestObject.get("UA_MAIL_SECURE_LINK"));
      MFAAdvancedConfigHandler.setModuleValues(policyId, tmpObject, "VERIFICATION_CODE");
      JSONArray mailInfo = new JSONArray(requestObject.optString("MAIL_INFO"));
      JSONObject det = new JSONObject();
      String policyName = PolicyHandler.getPolicyName(policyId);
      if ("SystemPolicy".equals(policyName)) {
         det.put(Long.toString(22L), mailInfo.optJSONObject(0));
         det.put("NOTIFICATION_IDS", new String[]{Long.toString(22L)});
      } else if (PolicyHandler.isLocalUserPolicyID(policyId)) {
         det.put(Long.toString(24L), mailInfo.optJSONObject(0));
         det.put("NOTIFICATION_IDS", new String[]{Long.toString(24L)});
      } else {
         det.put(Long.toString(4L), mailInfo.optJSONObject(0));
         det.put(Long.toString(34L), mailInfo.optJSONObject(1));
         det.put(Long.toString(22L), mailInfo.optJSONObject(2));
         det.put(Long.toString(24L), mailInfo.optJSONObject(3));
         det.put(Long.toString(26L), mailInfo.optJSONObject(4));
         det.put(Long.toString(28L), mailInfo.optJSONObject(5));
         det.put(Long.toString(30L), mailInfo.optJSONObject(6));
         det.put(
            "NOTIFICATION_IDS",
            new String[]{
               Long.toString(4L), Long.toString(34L), Long.toString(22L), Long.toString(24L), Long.toString(26L), Long.toString(28L), Long.toString(30L)
            }
         );
      }

      MFAUtil.setPolNotVals(policyId, det);
      return true;
   }

   @Override
   public void removeConfiguration(Long policyId, Long authId) throws Exception {
      throw new Exception("INVALID_AUTH_ID");
   }

   public String getPrimaryMailValue(String loginName, String domainName) {
      String mailId = "";
      Properties primaryProperties = SecondaryAttributesHandler.getNotificationAttributes(loginName, domainName, "MAIL");
      if (primaryProperties.get("MAIL_IDS") != null) {
         ArrayList adMailList = (ArrayList)primaryProperties.get("MAIL_IDS");
         if (!adMailList.isEmpty()) {
            mailId = (String)adMailList.get(0);
         }
      }

      return mailId;
   }

   @Override
   public void handleBack(JSONObject requestObject, String operation) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (operation.equals("MFA")) {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         Boolean isSkipChooseRecipient = mfaProps.optBoolean("SKIP_CHOOSE_RECIPIENT", false);
         JSONArray disabledAuthList = mfaProps.has("DISABLED_AUTH_LIST") ? (JSONArray)mfaProps.get("DISABLED_AUTH_LIST") : new JSONArray();
         if (!MFAUtil.isSendLimit(mfaProps.optLong("MAIL_SEND_COUNT", 0L))) {
            if (!disabledAuthList.toList().contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)) {
               disabledAuthList.put(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
            }

            mfaProps.put("DISABLED_AUTH_LIST", disabledAuthList);
         }

         mfaProps.remove("MAIL_VC_OTP_FOR");
         mfaProps.remove("MAIL_VC_OTP");
         mfaProps.remove("MAIL_RESEND_TIMER");
         if (requestObject.optBoolean("REVERT_BACK")
            && (isSkipChooseRecipient || disabledAuthList.toList().contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID))) {
            throw new ADSSPException("CHOOSE_VERIFY");
         }
      } else if (operation.equals("ENROLLMENT")) {
         session.removeAttribute("MAIL_VC_OTP_FOR");
         session.removeAttribute("MAIL_VC_OTP");
         session.removeAttribute("MAIL_RESEND_TIMER");
         Long sendCount = session.getAttribute("MAIL_SEND_COUNT") != null ? (Long)session.getAttribute("MAIL_SEND_COUNT") : 0L;
         Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null
               && Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT")) >= 0L
            ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT"))
            : 5L;
         Boolean isSendAllowed = resendLimit > sendCount;
         if (sendCount != null && !isSendAllowed) {
            JSONArray disabledAuthListx = session.getAttribute("DISABLED_AUTH_LIST") != null
               ? (JSONArray)session.getAttribute("DISABLED_AUTH_LIST")
               : new JSONArray();
            if (!disabledAuthListx.toList().contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)) {
               disabledAuthListx.put(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
            }

            session.setAttribute("DISABLED_AUTH_LIST", disabledAuthListx);
         }
      }
   }

   @Override
   public Boolean isBackAllowedNow(JSONObject requestObject, JSONObject responseObject, Integer optionAuthCount, Integer noOfFactors, String operation) throws Exception {
      Boolean allowBackOption = false;
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (operation.equals("MFA")) {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         Boolean chooseVerification = mfaProps.optBoolean("CHOOSE_VERIFICATION", false);
         Boolean isSkipChooseRecipient = mfaProps.optBoolean("SKIP_CHOOSE_RECIPIENT", false);
         JSONArray disabledAuthList = mfaProps.has("DISABLED_AUTH_LIST") ? (JSONArray)mfaProps.get("DISABLED_AUTH_LIST") : new JSONArray();
         Integer availableUnverifiedAuthCount = optionAuthCount - disabledAuthList.length();
         Boolean isSendLimtExceeds = !MFAUtil.isSendLimit(mfaProps.optLong("MAIL_SEND_COUNT", 0L));
         responseObject.put("ENABLE_RESEND", !isSendLimtExceeds);
         responseObject.put("SKIP_CHOOSE_RECIPIENT", isSkipChooseRecipient);
         if (chooseVerification && noOfFactors < availableUnverifiedAuthCount) {
            allowBackOption = true;
         } else if (mfaProps.has("MAIL_VC_OTP_FOR")) {
            allowBackOption = !isSkipChooseRecipient && !isSendLimtExceeds;
         }
      } else if (operation.equals("ENROLLMENT")) {
         allowBackOption = MultiFactAuthenticatorInterface.super.isBackAllowedNow(requestObject, responseObject, optionAuthCount, noOfFactors, operation);
      }

      return allowBackOption;
   }

   public String getPriorityMailMobAttribute(Long policyId, Long loginId, String loginName, String domainName, String type) {
      String mailId = "";
      int adMailMobNoPriority = Integer.parseInt(AdvancedPolicyHandler.getRequiredPCValue(policyId, "AD_EMAIL_MOBILE_PRIORITY", "SSPSecurity"));
      if (adMailMobNoPriority == 1) {
         mailId = this.getPrimaryMailValue(loginName, domainName);
      }

      if (StringUtil.isEmpty(mailId)) {
         JSONArray secMail = UserUtil.getMailMobileData(loginId, type, false);
         if (!secMail.isEmpty()) {
            mailId = secMail.getJSONObject(0).getString("REGISTERED_CONTACT_VALUE");
         }

         if (StringUtil.isEmpty(mailId)) {
            mailId = this.getPrimaryMailValue(loginName, domainName);
         }
      }

      return mailId;
   }

   public static boolean isSecondaryMailEnrollmentAllowed(Long policyID) {
      try {
         JSONObject json = MFAAdvancedConfigHandler.getModuleFlagValues(policyID, "VERIFICATION_CODE");
         return json.get("ENABLE_SEC_MAIL").equals("1");
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "VCMailAuthenticator - isSecondaryMailEnrollmentAllowed ::: " + var2.getMessage());
         return false;
      }
   }
}
