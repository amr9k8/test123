package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.persistence.DataAccess;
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
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.sms.SMSHandler;
import com.manageengine.adssp.server.usermanagement.profile.ProfileBuilder;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class VCMobileAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(VCMobileAuthenticator.class.getName());

   public static void getVCProps(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject json = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
      Long forceSecMobile = json.getLong("FORCE_SEC_MOBILE");
      Long enSecMobile = json.getLong("ENABLE_SEC_MOBILE");
      JSONArray colNames = new JSONArray();
      colNames.put("MOBILE_FORMAT").put("MOBILE_FORMAT_RESTRICT_TYPE").put("SEC_MOBILE_MAX_LIMIT");
      JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
      String mobileFormat = colValues.optString("MOBILE_FORMAT", null);
      responseObject.put("FORCE_SEC_MOBILE", forceSecMobile);
      responseObject.put("ENABLE_SEC_MOBILE", enSecMobile);
      responseObject.put("MOBILE_FORMAT_RESTRICT_TYPE", colValues.getInt("MOBILE_FORMAT_RESTRICT_TYPE"));
      responseObject.put("SEC_MOBILE_MAX_LIMIT", colValues.optInt("SEC_MOBILE_MAX_LIMIT"));
      if (mobileFormat != null) {
         if (mobileFormat.contains(",") && requestObject.optBoolean("IS_NATIVE_APP") && !requestObject.optBoolean("IS_MULTIPLE_MFA_SUPPORTED")) {
            String[] mobileFormatArray = mobileFormat.split(",");
            mobileFormat = mobileFormatArray[0];
         }

         responseObject.put("MOBILE_FORMAT", mobileFormat);
      }
   }

   public static boolean isSecondaryMobileRegistered(Long loginId) {
      try {
         return UserUtil.getMailMobileData(loginId, "MOBILE", false).length() > 0;
      } catch (Exception var2) {
         var2.printStackTrace();
         return false;
      }
   }

   public static String verifyVCRegistration(Long loginId, Long policyId, String domainName, String logonName) {
      String enrollStatus = "FALSE";

      try {
         JSONObject json = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
         boolean isSecMobEnabled = json.get("ENABLE_SEC_MOBILE").equals("1");
         boolean secMobForced = json.get("FORCE_SEC_MOBILE").equals("1") && isSecMobEnabled;
         Properties properties = SecondaryAttributesHandler.getNotificationAttributes(logonName, domainName, "MOBILE");
         ArrayList adMobList = new ArrayList();
         Boolean isADDomain = CommonUtil.isADDomain(domainName);
         if (properties.get("MOBILE_NUMBERS") != null) {
            adMobList = (ArrayList)properties.get("MOBILE_NUMBERS");
         }

         if (properties.size() != 0 && isADDomain) {
            ArrayList allMobileIdList = new ArrayList();
            ArrayList mobileAttr = SecondaryAttributesHandler.getAttributes(domainName, "MOBILE");

            for (int i = 0; i < mobileAttr.size(); i++) {
               ArrayList mobileList = (ArrayList)properties.get(mobileAttr.get(i));
               if (mobileList != null) {
                  allMobileIdList.addAll(mobileList);
               }
            }

            String mobileIds = String.join(",", allMobileIdList);
            DomainHandler.updateDomainUserDetails(mobileIds, logonName, domainName, "MOBILE_NUMBER");
         } else if (isADDomain) {
            DomainHandler.updateDomainUserDetails("-", logonName, domainName, "MOBILE_NUMBER");
         }

         JSONArray secMob = UserUtil.getMailMobileData(loginId, "MOBILE", false);
         boolean isPrimaryMobileRegistered = !adMobList.isEmpty();
         boolean isSecondaryMobileRegistered = secMob != null && secMob.length() > 0;
         if (isPrimaryMobileRegistered || isSecondaryMobileRegistered) {
            enrollStatus = "TRUE";
            if (secMobForced && !isSecondaryMobileRegistered) {
               enrollStatus = "PARTIAL";
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return enrollStatus;
   }

   public static boolean remove(Long loginId, String mobileToBeRemoved) {
      try {
         if (mobileToBeRemoved != null && mobileToBeRemoved.length() > 0) {
            UserUtil.removeMailMobData(loginId, "MOBILE", new String[]{mobileToBeRemoved}, false);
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
         Properties primaryValues = SecondaryAttributesHandler.getNotificationAttributes(loginName, domainName, "MOBILE");
         List primaryList = (ArrayList)primaryValues.get("MOBILE_NUMBERS");
         responseObject.put("PRIMARY_MOBILE", primaryList);
         JSONArray secMobile = UserUtil.getMailMobileData(loginId, "MOBILE", false);

         for (int i = 0; i < secMobile.length(); i++) {
            JSONObject mobDet = secMobile.getJSONObject(i);
            mobDet.put("ENROLLED_TIME", TimeZoneUtil.getTimeInCustomFormat(mobDet.optLong("ENROLLED_TIME", 0L), loginId, (Locale)requestObject.get("LOCALE")));
         }

         responseObject.put("SECONDARY_MOBILE", secMobile);
         if (responseObject.optInt("SEC_MOBILE_MAX_LIMIT") != -1 && secMobile.length() >= responseObject.optInt("SEC_MOBILE_MAX_LIMIT")) {
            responseObject.put("ENABLE_SEC_MOBILE", 0);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public void getMobileNumbers(Long loginId, String domainName, String loginName, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONObject tmpObject = new JSONObject();
      this.load(loginId, domainName, loginName, policyId, requestObject, tmpObject);
      String showPartially = AdvancedPolicyHandler.getRequiredPCValue(enrollmentToken.getPolicyId(), "SHOW_IDENTITY_PARTIALLY", "SSPSecurity");
      int isDefValEnabled = Integer.parseInt(AdvancedPolicyHandler.getRequiredPCValue(enrollmentToken.getPolicyId(), "SHOW_SELECT_MAIL_MOB", "SSPSecurity"));
      JSONArray primaryMobile = tmpObject.optJSONArray("PRIMARY_MOBILE");
      JSONArray secondaryMobile = tmpObject.optJSONArray("SECONDARY_MOBILE");
      JSONArray mobileNumbers = new JSONArray();
      List<String> tmpList = new ArrayList<>();
      JSONObject indexVsMobile = new JSONObject();
      int index = 0;
      if (isDefValEnabled == 1) {
         mobileNumbers.put(
            new JSONObject()
               .put("CLIENT_VALUE", ResourceBundleMgr.getInstance().getBundle(requestObject).getString("adssp.reset_unlock.accounts.ver_code.select_mob"))
               .put("SERVER_VALUE", "-1")
         );
      }

      if (secondaryMobile != null) {
         for (int i = 0; i < secondaryMobile.length(); i++) {
            String mobileNumber = secondaryMobile.getJSONObject(i).optString("REGISTERED_CONTACT_VALUE", null);
            if (mobileNumber.length() > 0 && !tmpList.contains(mobileNumber.toLowerCase())) {
               mobileNumbers.put(
                  new JSONObject()
                     .put("CLIENT_VALUE", showPartially.equals("1") ? StringUtil.getPartialMobNo(mobileNumber) : mobileNumber)
                     .put("SERVER_VALUE", Integer.toString(index))
               );
               indexVsMobile.put(Integer.toString(index++), mobileNumber);
               tmpList.add(mobileNumber.toLowerCase());
            }
         }
      }

      if (primaryMobile != null) {
         for (int ix = 0; ix < primaryMobile.length(); ix++) {
            String mobileNumber = primaryMobile.getString(ix);
            if (mobileNumber.length() > 0 && !tmpList.contains(mobileNumber.toLowerCase())) {
               mobileNumbers.put(
                  new JSONObject()
                     .put("CLIENT_VALUE", showPartially.equals("1") ? StringUtil.getPartialMobNo(mobileNumber) : mobileNumber)
                     .put("SERVER_VALUE", Integer.toString(index))
               );
               indexVsMobile.put(Integer.toString(index++), mobileNumber);
               tmpList.add(mobileNumber.toLowerCase());
            }
         }
      }

      mfaProps.put("INDEX_VS_MOBILE", indexVsMobile);
      responseObject.put("MOBILE_NUMBERS", mobileNumbers);
   }

   public static boolean isMobileFormatAllowed(Long policyId, String mobileNumber) {
      String mobileFormat = AdvancedPolicyHandler.getRequiredPCValue(policyId, "MOBILE_FORMAT", "SSPSecurity");
      int mobileFormatRestrictType = Integer.valueOf(AdvancedPolicyHandler.getRequiredPCValue(policyId, "MOBILE_FORMAT_RESTRICT_TYPE", "SSPSecurity"));
      boolean isValidMobileFormat = false;
      if (mobileFormat != null && !mobileFormat.equals("")) {
         String[] formats = mobileFormat.split(",");
         int i = 0;

         while (true) {
            if (i < formats.length) {
               String formatRegex = formats[i].replace("x", "\\d").replace("+", "\\+").replace("(", "\\(").replace(")", "\\)");
               formatRegex = formatRegex.trim().replaceAll("  +", " ");
               Pattern pattern = Pattern.compile(formatRegex);
               Matcher matcher = pattern.matcher(mobileNumber);
               mobileNumber = mobileNumber.trim().replaceAll("  +", " ");
               if (mobileNumber == "" || formats[i].trim().replaceAll("  +", " ").length() != mobileNumber.length() || !matcher.find()) {
                  i++;
                  continue;
               }

               isValidMobileFormat = true;
            }

            if (isValidMobileFormat && mobileFormatRestrictType == 2 || !isValidMobileFormat && mobileFormatRestrictType == 1) {
               return false;
            }
            break;
         }
      }

      return true;
   }

   public void validate(Long policyId, String loginName, String domainName, String objectGuid, JSONObject requestObject, JSONObject responseObject) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
      String status = "failure";
      String message = "adssp.common.text.failure";
      Long sendCount = 0L;
      String mobileNumber = requestObject.optString("otherMobileNumber");
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (mobileNumber != null && mobileNumber.length() != 0) {
         if (MFAUtil.isSecMailMobileLimitExceeds(policyId, UserUtil.getLoginId(loginName, domainName), "MOBILE", requestObject)) {
            status = "failure";
            message = MessageFormat.format(
               rb.getString("adssp.mfa.enrollment.sec_mobile_max_limit_exceed"), requestObject.optString("SEC_MOBILE_MAX_LIMIT", "5")
            );
         } else if (!ProfileBuilder.isValidMobileNumber(mobileNumber)) {
            status = "failure";
            message = "adssp.reports.ste_delivery_rep_invalid_mobile_number";
         } else if (!isMobileFormatAllowed(policyId, mobileNumber)) {
            status = "failure";
            message = "adssp.mfa.enrollment.mobile_format.restricted";
         } else if (!requestObject.optBoolean("GENERATE_OTP") && session.getAttribute("MOBILE_VC_OTP") != null) {
            if (requestObject.optBoolean("VALIDATE_OTP") || session.getAttribute("MOBILE_VC_OTP") != null) {
               String otp = (String)session.getAttribute("MOBILE_VC_OTP");
               String mobile = (String)session.getAttribute("MOBILE_VC_OTP_FOR");
               String otpToBeValidated = requestObject.optString("ENTERED_OTP", "");
               int badAttemptsCount = session.getAttribute("MOBILE_VC_BAD_ATTEMPTS_COUNT") != null
                  ? (Integer)session.getAttribute("MOBILE_VC_BAD_ATTEMPTS_COUNT")
                  : 0;
               if (badAttemptsCount < 100) {
                  if (!otp.equalsIgnoreCase(otpToBeValidated) || !mobile.equalsIgnoreCase(mobileNumber)) {
                     session.setAttribute("MOBILE_VC_BAD_ATTEMPTS_COUNT", badAttemptsCount + 1);
                     status = "adssp.common.text.failure";
                     message = "ads.installation.mdm.pushmanager_settings.enter_valid_otp";
                     AuditAPI.forwardLog(
                        loginName,
                        domainName,
                        TimeZoneUtil.getPresentDateTime(requestObject, null),
                        rb.getString("adssp.admin.policies.policy_config.apc_enrollment"),
                        rb.getString(message)
                     );
                  } else if (!UserUtil.isDuplicateContactRegistrationAllowed(policyId, "MOBILE") && UserUtil.isContactAlreadyExists(mobile, "MOBILE")) {
                     status = "adssp.common.text.failure";
                     message = "adssp_domain_user_enrollment_ver_code_duplicate_mob_num";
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
            if (session.getAttribute("MOBILE_VC_OTP") == null && session.getAttribute("SMS_SEND_COUNT") == null) {
               session.setAttribute("SMS_SEND_COUNT", 0L);
            } else {
               sendCount = (Long)session.getAttribute("SMS_SEND_COUNT");
            }

            Boolean isSendAllowed = resendLimit > sendCount;
            if (session.getAttribute("SMS_RESEND_TIMER") != null && (Long)session.getAttribute("SMS_RESEND_TIMER") > System.currentTimeMillis()) {
               status = "failure";
               message = MessageFormat.format(
                  rb.getString("adssp.reset_unlock.accounts.status_msg.resend_wait"),
                  MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MILLISECONDS", 30000L) / 1000L
               );
            } else if (isSendAllowed) {
               String otp = MFAConfigurationHandler.generateVerificationCode(policyId, ResourceBundleMgr.getInstance().getBundle(requestObject));
               session.setAttribute("MOBILE_VC_OTP", otp);
               session.setAttribute("MOBILE_VC_OTP_FOR", mobileNumber);
               ArrayList mobileList = new ArrayList();
               mobileList.add(mobileNumber);
               Properties map = new Properties();
               map.put("mobNumber", mobileList);
               map.put("nId", Long.toString(5L));
               map.put("mailText", MessageFormat.format(rb.getString("adssp.selfService.enrollment.vc_sms_otp.content"), otp));
               map.put("IS_OTP", true);
               map.put("samAccountName", loginName);
               if (CommonUtil.isADDomain(domainName)) {
                  map.put("objectGUID", objectGuid);
               }

               map.put("domainName", domainName);
               message = PolicyNotifications.sendSMSNotification(map);
               if (!message.equalsIgnoreCase("adssp.common.text.smssent")) {
                  message = "adssp.common.text.unable_send_notification";
                  status = "adssp.common.text.failure";
               } else {
                  status = "adssp.common.text.sms_sent_success";
                  sendCount = (Long)session.getAttribute("SMS_SEND_COUNT") + 1L;
                  session.setAttribute("SMS_SEND_COUNT", sendCount);
                  session.setAttribute(
                     "SMS_RESEND_TIMER", System.currentTimeMillis() + MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MILLISECONDS", 30000L)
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

   public void register(Long loginId, String mobileNumber, boolean isVerified) throws Exception {
      if (mobileNumber != null && mobileNumber.length() > 0) {
         UserUtil.setMailMobileData(
            loginId, "MOBILE", new JSONArray().put(new JSONObject().put("REGISTERED_CONTACT_VALUE", mobileNumber).put("IS_VERIFIED", isVerified))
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
      int badAttemptsCount = mfaProps.has("MOBILE_VC_BAD_ATTEMPTS_COUNT") ? mfaProps.getInt("MOBILE_VC_BAD_ATTEMPTS_COUNT") : 0;
      String operation = mfaProps.optString("OPERATION");
      String selectedIndex = requestObject.optString("SELECTED_INDEX");
      if (requestObject.optBoolean("GENERATE_OTP") || mfaProps.optString("MOBILE_VC_OTP_FOR").isEmpty()) {
         String prevLoad = (String)session.getAttribute("PERSIST_LOAD");
         boolean skipCaptcha = prevLoad != null && prevLoad.equals("authenticators/choose-authenticator");
         JSONObject indexVsMobileNumber = mfaProps.optJSONObject("INDEX_VS_MOBILE");
         String mobileNumber = indexVsMobileNumber != null ? indexVsMobileNumber.optString(selectedIndex) : "";
         if (!mfaProps.optString("MOBILE_VC_OTP_FOR").isEmpty()) {
            mobileNumber = mfaProps.optString("MOBILE_VC_OTP_FOR");
            skipCaptcha = true;
         } else if (!mfaProps.has("SMS_SEND_COUNT")) {
            mfaProps.put("SMS_SEND_COUNT", 0);
         }

         sendCount = mfaProps.optLong("SMS_SEND_COUNT");
         if (!requestObject.optBoolean("RESEND_OTP")
            && !skipCaptcha
            && (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForCH) == 0L
            && !SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            message = responseObject.optString("eSTATUS");
         } else {
            Hashtable keyPairValue = new Hashtable();
            keyPairValue.put("mobileNumber", mobileNumber);
            ArrayList nIds = new ArrayList();
            if (mfaClientProps.has("VC_SMS_NOTIFICATION_ID")) {
               nIds.add(mfaClientProps.optLong("VC_SMS_NOTIFICATION_ID"));
            } else {
               nIds.add(operation.equalsIgnoreCase("reset") ? 5L : 35L);
            }

            confirmCode = MFAConfigurationHandler.generateVerificationCode(policyId, ResourceBundleMgr.getInstance().getBundle(requestObject));
            if (mfaProps.has("SMS_RESEND_TIMER") && mfaProps.optLong("SMS_RESEND_TIMER") > System.currentTimeMillis()) {
               status = "failure";
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
               message = MessageFormat.format(
                  rb.getString("adssp.reset_unlock.accounts.status_msg.resend_wait"),
                  MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MILLISECONDS", 30000L) / 1000L
               );
            } else if (MFAUtil.isSendLimit(sendCount)) {
               mfaProps.put("MOBILE_VC_OTP_FOR", mobileNumber);
               keyPairValue.put("confirmCode", confirmCode);
               message = PolicyNotifications.sendNotification(
                  mfaProps.optString("DOMAIN_NAME", null), mfaProps.optString("DOMAIN_USER_NAME", null), mfaProps.getLong("POLICY_ID"), nIds, keyPairValue
               );
               if (message != null && message.equalsIgnoreCase("adssp.common.text.smssent")) {
                  mfaProps.put("MOBILE_VC_OTP", confirmCode);
                  status = "adssp.common.text.success";
                  sendCount = mfaProps.optLong("SMS_SEND_COUNT") + 1L;
                  mfaProps.put("SMS_SEND_COUNT", sendCount);
                  mfaProps.put("SMS_RESEND_TIMER", System.currentTimeMillis() + MFAUtil.getResendLimitTimeFrame().optLong("RESEND_LIMIT_MILLISECONDS", 30000L));
               } else {
                  message = "adssp.reset_unlock.accounts.status.unable_send_code";
                  mfaProps.put("IS_MSG_SENT", false);
               }
            } else {
               status = "failure";
               message = "adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded";
            }
         }
      } else if (!mfaProps.optString("MOBILE_VC_OTP").isEmpty()) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForVC) == 0L && !SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            message = responseObject.optString("eSTATUS");
         } else if (badAttemptsCount < 100) {
            String otp = mfaProps.optString("MOBILE_VC_OTP");
            String otpToBeValidated = requestObject.optString("ENTERED_OTP");
            boolean isValidOTP = otp.equalsIgnoreCase(otpToBeValidated);
            if (!isValidOTP) {
               message = "adssp.reset_unlock.accounts.status_msg.enter_valid_ver_code";
               if (mfaProps.optBoolean("IS_FROM_TFA")) {
                  mfaProps.put("MOBILE_VC_BAD_ATTEMPTS_COUNT", badAttemptsCount + 1);
               }
            } else {
               status = "SUCCESS";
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
         criteria = criteria.and(Column.getColumn("SSPVerificationCodeEnrollment", "CONTACT_MODE"), "MOBILE", 0);
         DataAccess.delete(criteria);
         EnrollmentHandler.removeRegistered(userIDColumn, MFAConfigurationHandler.SMS_VERIFICATION_ID, isIN);

         for (int i = 0; i < users.length; i++) {
            if ((8L & usersEnrollmentType.optLong(users[i])) == 8L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.SMS_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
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

         logger.log(Level.INFO, "VCMobileAuthenticator DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var12) {
         Exception e = var12;

         for (int ix = 0; ix < users.length; ix++) {
            if ((8L & usersEnrollmentType.optLong(users[ix])) == 8L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.SMS_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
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
         Boolean isDisabledAuth = disabledAuthList.toList().contains(MFAConfigurationHandler.SMS_VERIFICATION_ID);
         if (isDisabledAuth) {
            throw new ADSSPException("CHOOSE_VERIFY");
         }
      }

      if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
         if (remove(enrollmentToken.getLoginId(), StringUtil.decodeURIComponent(requestObject.optString("otherMobileNumber", null)))) {
            JSONObject contactDetails = UserUtil.getMailMobileData(enrollmentToken.getLoginId(), false);
            Properties primaryValues = SecondaryAttributesHandler.getNotificationAttributes(
               enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), "MOBILE"
            );
            List primaryList = (ArrayList)primaryValues.get("MOBILE_NUMBERS");
            responseObject.put("ENROLLMENT_REMOVAL_NOT_ALLOWED", !contactDetails.optString("MOBILE_NUMBERS", "").equalsIgnoreCase("") || primaryList != null);
            responseObject.put("sSTATUS", "Success");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.SMS_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("SUCCESS");
         }

         MFAAudit.addMFAEnrollmentLog(
            requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.SMS_VERIFICATION_ID, 3, "adssp.common.text.failure"
         );
         responseObject.put("eSTATUS", "Failure");
      } else if (requestObject.has("otherMobileNumber")) {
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
               "adssp.reports.audit_report.notification_delivery_report.sms",
               "adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded",
               requestObject.optString("otherMobileNumber")
            );
         }

         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            this.register(enrollmentToken.getLoginId(), requestObject.getString("otherMobileNumber").trim().replaceAll("  +", " "), true);
            responseObject.put("sSTATUS", "SUCCESS");
            session.removeAttribute("MOBILE_VC_OTP");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.SMS_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            session.removeAttribute("MOBILE_VC_BAD_ATTEMPTS_COUNT");
            throw new ADSSPException("REGISTRATION_SUCCESS");
         }

         if (!result.optString("STATUS", null).equalsIgnoreCase("adssp.common.text.sms_sent_success")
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
               MFAConfigurationHandler.SMS_VERIFICATION_ID,
               "ads.installation.mdm.pushmanager_settings.enter_valid_otp".equalsIgnoreCase(result.optString("MESSAGE")) ? (isModuleEnabled ? 2 : 6) : 3,
               requestObject.optString("eSTATUS", "adssp.common.text.failure")
            );
            if (result.optString("MESSAGE", null).equalsIgnoreCase("adssp.common.text.unable_send_notification")) {
               throw new ADSSPException("CHOOSE_VERIFY");
            }

            if (result.optString("MESSAGE").equalsIgnoreCase("adssp.domain_user.enrollment.error.otp_maximum_invalid_attempts")) {
               throw new ADSSPException("VC_OTP_ATTEMPT_THRESHOLD_REACHED");
            }

            if (result.optString("MESSAGE").equalsIgnoreCase("ads.installation.mdm.pushmanager_settings.enter_valid_otp") && isModuleEnabled) {
               requestObject.put("AUTH_ID", MFAConfigurationHandler.SMS_VERIFICATION_ID);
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
               .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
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
               .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         responseObject.put(
            "AUTH_DISPLAY_NAME",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
               .optString("AUTHENTICATOR_DISPLAY_NAME", null)
         );
         responseObject.put("VERIFICATION_CODE_LENGTH", MFAConfigurationHandler.getVerificationCodeLength(enrollmentToken.getPolicyId()));
      }

      Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT")) : 5L;
      Long limitRemaining = resendLimit
         - (session.getAttribute("MOBILE_VC_OTP") == null && session.getAttribute("SMS_SEND_COUNT") == null ? 0L : (Long)session.getAttribute("SMS_SEND_COUNT"));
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
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));
      if (mfaProps.has("DISABLED_AUTH_LIST")) {
         JSONArray disabledAuthList = (JSONArray)mfaProps.get("DISABLED_AUTH_LIST");
         Boolean isDisabledAuth = disabledAuthList.toList().contains(MFAConfigurationHandler.SMS_VERIFICATION_ID);
         if (isDisabledAuth) {
            throw new ADSSPException("CHOOSE_VERIFY");
         }
      }

      if (isSkipChooseRecipient && mfaProps.optString("MOBILE_VC_OTP_FOR").isEmpty()) {
         String mobileNum = "";
         int adMailMobNoPriority = Integer.parseInt(
            AdvancedPolicyHandler.getRequiredPCValue(enrollmentToken.getPolicyId(), "AD_EMAIL_MOBILE_PRIORITY", "SSPSecurity")
         );
         if (adMailMobNoPriority == 1) {
            mobileNum = this.getPrimaryMobileValue(enrollmentToken.getLoginName(), enrollmentToken.getDomainName());
         }

         if (StringUtil.isEmpty(mobileNum)) {
            JSONArray secMob = UserUtil.getMailMobileData(enrollmentToken.getLoginId(), "MOBILE", false);
            if (secMob.length() > 0) {
               mobileNum = secMob.getJSONObject(0).getString("REGISTERED_CONTACT_VALUE");
            }

            if (StringUtil.isEmpty(mobileNum)) {
               mobileNum = this.getPrimaryMobileValue(enrollmentToken.getLoginName(), enrollmentToken.getDomainName());
            }
         }

         mfaProps.put("MOBILE_VC_OTP_FOR", mobileNum);
         requestObject.put("GENERATE_OTP", true);
      }

      if (!requestObject.has("SELECTED_INDEX") && !requestObject.optBoolean("GENERATE_OTP") && !requestObject.has("VALIDATE_OTP")) {
         this.getMobileNumbers(
            enrollmentToken.getLoginId(),
            enrollmentToken.getDomainName(),
            enrollmentToken.getLoginName(),
            enrollmentToken.getPolicyId(),
            requestObject,
            responseObject
         );
      } else if (!SMSHandler.isSMSConfigured()) {
         responseObject.put("eSTATUS", "adssp.reset_unlock.accounts.status.unable_send_code");
      } else {
         JSONObject result = new JSONObject();
         this.validateMFA(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, result);
         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            mfaProps.put("VERIFIED_MOBILE", mfaProps.get("MOBILE_VC_OTP_FOR"));
            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.SMS_VERIFICATION_ID, "adssp.configuration.mfa.sms_heading", 1, "adssp.common.text.success"
            );
            mfaProps.remove("MOBILE_VC_BAD_ATTEMPTS_COUNT");
            throw new ADSSPException("VERIFICATION_SUCCESS");
         }

         if (result.optString("MESSAGE", null).equalsIgnoreCase("adssp.common.text.smssent")) {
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
               this.getMobileNumbers(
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
                  MFAConfigurationHandler.SMS_VERIFICATION_ID, "adssp.configuration.mfa.sms_heading", isModuleEnabled ? 2 : 6, tfaAuditStatus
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
                  "adssp.reports.audit_report.notification_delivery_report.sms",
                  tfaAuditStatus,
                  mfaProps.optString("MOBILE_VC_OTP_FOR", null)
               );
            }

            responseObject.put("eSTATUS", result.optString("MESSAGE", null));
            if (result.optString("MESSAGE").equalsIgnoreCase("adssp.login.tfa.error.otp_maximum_invalid_attempts")) {
               throw new ADSSPException("VC_OTP_ATTEMPT_THRESHOLD_REACHED");
            }

            if (result.optString("MESSAGE", null).equalsIgnoreCase("adssp.reset_unlock.accounts.status.unable_send_code")
               && !requestObject.optBoolean("RESEND_OTP")) {
               mfaProps.remove("MOBILE_VC_OTP_FOR");
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.SMS_VERIFICATION_ID,
                  "adssp.configuration.mfa.sms_heading",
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
               .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
      }

      if (isSkipChooseRecipient && requestObject.optBoolean("IS_NATIVE_APP")) {
         responseObject.put("LOAD", "VerifyCode");
      }

      if (mfaProps.has("MOBILE_VC_OTP_FOR") && (!mfaProps.has("IS_MSG_SENT") || !mfaProps.getBoolean("IS_MSG_SENT"))) {
         String showPartially = AdvancedPolicyHandler.getRequiredPCValue(enrollmentToken.getPolicyId(), "SHOW_IDENTITY_PARTIALLY", "SSPSecurity");
         responseObject.put(
            "CHOSEN_MOBILE_NUMBER",
            showPartially.equals("1") ? StringUtil.getPartialMobNo(mfaProps.optString("MOBILE_VC_OTP_FOR")) : mfaProps.optString("MOBILE_VC_OTP_FOR")
         );
      }

      Long captchaBitValueForCH = MFAUtil.getDefaultCaptchaBitValues().getLong("CHOOSE_VERIFICATION_PAGE");
      Long captchaBitValueForVC = MFAUtil.getDefaultCaptchaBitValues().getLong("VC_AUTHENTICATOR_PAGE");
      responseObject.put("CAPTCHA_CH", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForCH) == 0L);
      responseObject.put("CAPTCHA_UV", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForVC) == 0L);
      Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT")) : 5L;
      Boolean isresendTimer = mfaProps.has("SMS_RESEND_TIMER") && mfaProps.optLong("SMS_RESEND_TIMER") > System.currentTimeMillis();
      responseObject.put("SHOW_RESEND", isresendTimer);
      Long limitRemaining = resendLimit - mfaProps.optLong("SMS_SEND_COUNT") + 1L;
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
      responseObject.put("IS_SMS_CONFIGURED", SMSHandler.getSMSSettings().optString("SELECTED_PROVIDER").length() > 0);
      String[] notIds = new String[0];
      String policyName = PolicyHandler.getPolicyName(policyId);
      if ("SystemPolicy".equals(policyName)) {
         notIds = new String[]{Long.toString(23L)};
      } else if (PolicyHandler.isLocalUserPolicyID(policyId)) {
         notIds = new String[]{Long.toString(25L)};
      } else {
         notIds = new String[]{
            Long.toString(5L), Long.toString(35L), Long.toString(23L), Long.toString(25L), Long.toString(27L), Long.toString(29L), Long.toString(31L)
         };
      }

      JSONObject notificationDetails = MFAUtil.getPolNotVals(policyId, notIds, new String[]{"NOTIFICATION_ID", "NOTIFICATION_TYPE", "MAIL_CONTENT", "ENABLED"});
      JSONArray mobile = new JSONArray();
      if ("SystemPolicy".equals(policyName)) {
         mobile.put(notificationDetails.getJSONObject(Long.toString(23L)));
      } else if (PolicyHandler.isLocalUserPolicyID(policyId)) {
         mobile.put(notificationDetails.getJSONObject(Long.toString(25L)));
      } else {
         mobile.put(notificationDetails.getJSONObject(Long.toString(5L)));
         mobile.put(notificationDetails.getJSONObject(Long.toString(35L)));
         mobile.put(notificationDetails.getJSONObject(Long.toString(23L)));
         mobile.put(notificationDetails.getJSONObject(Long.toString(25L)));
         mobile.put(notificationDetails.getJSONObject(Long.toString(27L)));
         mobile.put(notificationDetails.getJSONObject(Long.toString(29L)));
         mobile.put(notificationDetails.getJSONObject(Long.toString(31L)));
      }

      responseObject.put("MOBILE_PROPS", mobile);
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
      JSONArray mobileData = UserUtil.getMailMobileData(enrollmentToken.getLoginId(), "MOBILE", false);
      boolean secMobileForced = json.get("FORCE_SEC_MOBILE").equals("1") && json.get("ENABLE_SEC_MOBILE").equals("1");
      if (secMobileForced) {
         return mobileData.length() > 1;
      } else {
         Properties properties = SecondaryAttributesHandler.getNotificationAttributes(enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), "MOBILE");
         ArrayList adMobileList = new ArrayList();
         if (properties.get("MOBILE_NUMBERS") != null) {
            adMobileList = (ArrayList)properties.get("MOBILE_NUMBERS");
         }

         return adMobileList.size() > 0 || mobileData.length() > 1;
      }
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONArray smsInfo = new JSONArray(requestObject.optString("SMS_INFO"));
      JSONObject det = new JSONObject();
      String policyName = PolicyHandler.getPolicyName(policyId);
      if ("SystemPolicy".equals(policyName)) {
         det.put(Long.toString(23L), smsInfo.optJSONObject(0));
         det.put("NOTIFICATION_IDS", new String[]{Long.toString(23L)});
      } else if (PolicyHandler.isLocalUserPolicyID(policyId)) {
         det.put(Long.toString(25L), smsInfo.optJSONObject(0));
         det.put("NOTIFICATION_IDS", new String[]{Long.toString(25L)});
      } else {
         det.put(Long.toString(5L), smsInfo.optJSONObject(0));
         det.put(Long.toString(35L), smsInfo.optJSONObject(1));
         det.put(Long.toString(23L), smsInfo.optJSONObject(2));
         det.put(Long.toString(25L), smsInfo.optJSONObject(3));
         det.put(Long.toString(27L), smsInfo.optJSONObject(4));
         det.put(Long.toString(29L), smsInfo.optJSONObject(5));
         det.put(Long.toString(31L), smsInfo.optJSONObject(6));
         det.put(
            "NOTIFICATION_IDS",
            new String[]{
               Long.toString(5L), Long.toString(35L), Long.toString(23L), Long.toString(25L), Long.toString(27L), Long.toString(29L), Long.toString(31L)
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

   public String getPrimaryMobileValue(String loginName, String domainName) {
      String mobileNum = "";
      Properties properties = SecondaryAttributesHandler.getNotificationAttributes(loginName, domainName, "MOBILE");
      if (properties.get("MOBILE_NUMBERS") != null) {
         ArrayList adMobList = (ArrayList)properties.get("MOBILE_NUMBERS");
         if (!adMobList.isEmpty()) {
            mobileNum = (String)adMobList.get(0);
         }
      }

      return mobileNum;
   }

   @Override
   public void handleBack(JSONObject requestObject, String operation) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (operation.equals("MFA")) {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         Boolean isSkipChooseRecipient = mfaProps.optBoolean("SKIP_CHOOSE_RECIPIENT", false);
         JSONArray disabledAuthList = mfaProps.has("DISABLED_AUTH_LIST") ? (JSONArray)mfaProps.get("DISABLED_AUTH_LIST") : new JSONArray();
         if (!MFAUtil.isSendLimit(mfaProps.optLong("SMS_SEND_COUNT", 0L))) {
            if (!disabledAuthList.toList().contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
               disabledAuthList.put(MFAConfigurationHandler.SMS_VERIFICATION_ID);
            }

            mfaProps.put("DISABLED_AUTH_LIST", disabledAuthList);
         }

         mfaProps.remove("MOBILE_VC_OTP_FOR");
         mfaProps.remove("MOBILE_VC_OTP");
         mfaProps.remove("SMS_RESEND_TIMER");
         if (requestObject.optBoolean("REVERT_BACK")
            && (isSkipChooseRecipient || disabledAuthList.toList().contains(MFAConfigurationHandler.SMS_VERIFICATION_ID))) {
            throw new ADSSPException("CHOOSE_VERIFY");
         }
      } else if (operation.equals("ENROLLMENT")) {
         session.removeAttribute("MOBILE_VC_OTP_FOR");
         session.removeAttribute("MOBILE_VC_OTP");
         session.removeAttribute("SMS_RESEND_TIMER");
         Long sendCount = session.getAttribute("SMS_SEND_COUNT") != null ? (Long)session.getAttribute("SMS_SEND_COUNT") : 0L;
         Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null
               && Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT")) >= 0L
            ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT"))
            : 5L;
         Boolean isSendAllowed = resendLimit > sendCount;
         if (sendCount != null && !isSendAllowed) {
            JSONArray disabledAuthListx = session.getAttribute("DISABLED_AUTH_LIST") != null
               ? (JSONArray)session.getAttribute("DISABLED_AUTH_LIST")
               : new JSONArray();
            if (!disabledAuthListx.toList().contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
               disabledAuthListx.put(MFAConfigurationHandler.SMS_VERIFICATION_ID);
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
         Boolean isSendLimtExceeds = !MFAUtil.isSendLimit(mfaProps.optLong("SMS_SEND_COUNT", 0L));
         responseObject.put("ENABLE_RESEND", !isSendLimtExceeds);
         responseObject.put("SKIP_CHOOSE_RECIPIENT", isSkipChooseRecipient);
         if (chooseVerification && noOfFactors < availableUnverifiedAuthCount) {
            allowBackOption = true;
         } else if (mfaProps.has("MOBILE_VC_OTP_FOR")) {
            allowBackOption = !isSkipChooseRecipient && !isSendLimtExceeds;
         }
      } else if (operation.equals("ENROLLMENT")) {
         allowBackOption = MultiFactAuthenticatorInterface.super.isBackAllowedNow(requestObject, responseObject, optionAuthCount, noOfFactors, operation);
      }

      return allowBackOption;
   }

   public static boolean isSecondaryMobileEnrollmentAllowed(Long policyID) {
      try {
         JSONObject json = MFAAdvancedConfigHandler.getModuleFlagValues(policyID, "VERIFICATION_CODE");
         return json.get("ENABLE_SEC_MOBILE").equals("1");
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "VCMobileAuthenticator - isSecondaryMobileEnrollmentAllowed ::: " + var2.getMessage());
         return false;
      }
   }
}
