package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.authenticators.VCMailAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMobileAuthenticator;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.usermanagement.profile.ProfileBuilder;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class VCRegister {
   private static Logger logger = Logger.getLogger(VCRegister.class.getName());

   public static void register(HttpServletRequest request, Long loginId, Long policyId, String domainName, String logonName) throws Exception {
      String[] notIds = new String[]{Long.toString(4L), Long.toString(5L)};
      Hashtable notify = APCUtil.getPolNotVals(policyId, notIds);
      Long isMailEnabled = (Long)((Hashtable)notify.get(4L)).get("ENABLED");
      Long isSmsEnabled = (Long)((Hashtable)notify.get(5L)).get("ENABLED");
      if (isMailEnabled.equals(1L)) {
         registerEmailAddress(request, loginId);
      }

      if (isSmsEnabled.equals(1L)) {
         registerMobileNumber(request, domainName, loginId, logonName);
      }
   }

   private static JSONObject getUpdatedMailIds(HttpServletRequest request, Long loginId) throws Exception {
      JSONObject updatedMailIds = new JSONObject();
      String[] ids = request.getParameterValues("otherMailAddress");
      Hashtable secValues = UserUtil.getUserPersonal(loginId, new ArrayList<>(Arrays.asList("EMAIL_ADDRESSES")));
      ArrayList<String> secMailIds = new ArrayList<>();
      String secMail = (String)secValues.get("EMAIL_ADDRESSES");
      if (secMail != null && secMail.contains(",")) {
         String[] mailIds = secMail.split(",");

         for (String id : mailIds) {
            if (ProfileBuilder.isValidMailAddress(id)) {
               secMailIds.add(id);
            }
         }
      }

      String mailIds = "";
      if (ids != null) {
         for (String mailId : ids) {
            if (ProfileBuilder.isValidMailAddress(mailId)) {
               if (secMailIds.size() > 0 && secMailIds.contains(mailId)) {
                  secMailIds.remove(mailId);
                  mailId = "";
               }

               if (!mailId.equals("")) {
                  mailId = mailId + ",";
               }

               mailIds = mailIds + mailId;
            }
         }
      }

      updatedMailIds.put("ADDED_MAIL_IDS", !mailIds.equals("") ? mailIds.split(",") : new String[0]);
      updatedMailIds.put("REMOVED_MAIL_IDS", secMailIds.toArray(new String[secMailIds.size()]));
      return updatedMailIds;
   }

   private static JSONObject getUpdatedMobileNos(HttpServletRequest request, Long loginId) throws Exception {
      JSONObject updatedMobileNos = new JSONObject();
      String[] ids = request.getParameterValues("otherMobile");
      Hashtable secValues = UserUtil.getUserPersonal(loginId, new ArrayList<>(Arrays.asList("MOBILE_NUMBERS")));
      ArrayList<String> secMobNos = new ArrayList<>();
      String secMobile = (String)secValues.get("MOBILE_NUMBERS");
      if (secMobile != null && secMobile.contains(",")) {
         String[] mobileIds = secMobile.split(",");

         for (String id : mobileIds) {
            if (ProfileBuilder.isValidMobileNumber(id)) {
               secMobNos.add(id);
            }
         }
      }

      String mobileNos = "";
      if (ids != null) {
         for (String mobNo : ids) {
            if (ProfileBuilder.isValidMobileNumber(mobNo)) {
               if (secMobNos.size() > 0 && secMobNos.contains(mobNo)) {
                  secMobNos.remove(mobNo);
                  mobNo = "";
               }

               if (!mobNo.equals("")) {
                  mobNo = mobNo.trim() + ",";
               }

               mobileNos = mobileNos + mobNo;
            }
         }
      }

      updatedMobileNos.put("ADDED_MOBILE_NOS", !mobileNos.equals("") ? mobileNos.split(",") : new String[0]);
      updatedMobileNos.put("REMOVED_MOBILE_NOS", secMobNos.toArray(new String[secMobNos.size()]));
      return updatedMobileNos;
   }

   public static void registerEmailAddress(HttpServletRequest request, Long loginId) throws Exception {
      JSONObject updatedMailIds = getUpdatedMailIds(request, loginId);
      String mailIds = String.join(",", (String[])updatedMailIds.get("ADDED_MAIL_IDS"));
      Hashtable hash = new Hashtable();
      hash.put("EMAIL_ADDRESSES", mailIds);
      UserUtil.setUserPersonal(loginId, hash);
      String[] secMailIdsArr = (String[])updatedMailIds.get("REMOVED_MAIL_IDS");
      if (secMailIdsArr != null && secMailIdsArr.length > 0) {
         com.manageengine.adssp.server.util.UserUtil.removeMailMobData(loginId, "MAIL", secMailIdsArr, false);
      }
   }

   public static void registerMobileNumber(HttpServletRequest request, String domainName, Long loginId, String logonName) throws Exception {
      String[] ids = request.getParameterValues("otherMobile");
      Hashtable secValues = UserUtil.getUserPersonal(loginId, new ArrayList<>(Arrays.asList("MOBILE_NUMBERS")));
      ArrayList<String> secMobIds = new ArrayList<>();
      String secMobile = (String)secValues.get("MOBILE_NUMBERS");
      if (secMobile != null && secMobile.contains(",")) {
         String[] mobileIds = secMobile.split(",");

         for (String id : mobileIds) {
            if (ProfileBuilder.isValidMobileNumber(id)) {
               secMobIds.add(id);
            }
         }
      }

      String mobileNos = "";
      if (ids != null) {
         for (String mobNo : ids) {
            if (ProfileBuilder.isValidMobileNumber(mobNo)) {
               if (secMobIds.size() > 0 && secMobIds.contains(mobNo)) {
                  secMobIds.remove(mobNo);
                  mobNo = "";
               }

               if (!mobNo.equals("")) {
                  mobNo = mobNo.trim() + ",";
               }

               mobileNos = mobileNos + mobNo;
            }
         }
      }

      Hashtable hash = new Hashtable();
      hash.put("MOBILE_NUMBERS", mobileNos);
      UserUtil.setUserPersonal(loginId, hash);
      String[] secMobIdsArr = secMobIds.toArray(new String[secMobIds.size()]);
      if (secMobIdsArr != null && secMobIdsArr.length > 0) {
         com.manageengine.adssp.server.util.UserUtil.removeMailMobData(loginId, "MOBILE", secMobIdsArr, false);
      }
   }

   public static void loadRegisteredVC(HttpServletRequest request, Long loginId, Long policyId, String domainName, String logonName) {
      try {
         String[] notIds = new String[]{Long.toString(4L), Long.toString(5L)};
         Hashtable notify = APCUtil.getPolNotVals(policyId, notIds);
         Long isMailEnabled = (Long)((Hashtable)notify.get(4L)).get("ENABLED");
         Long isSmsEnabled = (Long)((Hashtable)notify.get(5L)).get("ENABLED");
         String[] secMailArr = new String[]{"EMAIL_ADDRESSES"};
         String[] secMobileArr = new String[]{"MOBILE_NUMBERS"};
         ArrayList attList = new ArrayList();
         ArrayList colList = new ArrayList();
         if (isMailEnabled.equals(1L)) {
            request.setAttribute("isEmailEnabled", 1L);
            attList.add("mail");
            colList.add(secMailArr[0]);
         }

         if (isSmsEnabled.equals(1L)) {
            request.setAttribute("isMobileEnabled", 1L);
            attList.add("mobile");
            colList.add(secMobileArr[0]);
         }

         Hashtable secValues = UserUtil.getUserPersonal(loginId, colList);
         Properties primaryValues = new Properties();
         if (attList.contains("mail") && attList.contains("mobile")) {
            primaryValues = SecondaryAttributesHandler.getNotificationAttributes(logonName, domainName);
         } else if (attList.contains("mail") || attList.contains("mobile")) {
            String attributeType = attList.contains("mail") ? "MAIL" : "MOBILE";
            primaryValues = SecondaryAttributesHandler.getNotificationAttributes(logonName, domainName, attributeType);
         }

         if (isMailEnabled.equals(1L)) {
            List primaryList = (ArrayList)primaryValues.get("MAIL_IDS");
            request.setAttribute("mail", primaryList);
            ArrayList ids = new ArrayList();
            String secMail = (String)secValues.get(secMailArr[0]);
            if (secMail != null && secMail.contains(",")) {
               String[] mailIds = secMail.split(",");

               for (String id : mailIds) {
                  if (!id.equals("-")) {
                     ids.add(id);
                  }
               }
            }

            request.setAttribute("MailIdList", ids);
         }

         if (isSmsEnabled.equals(1L)) {
            List primaryList = (ArrayList)primaryValues.get("MOBILE_NUMBERS");
            request.setAttribute("MobileList", primaryList);
            ArrayList ids = new ArrayList();
            String secMobile = (String)secValues.get(secMobileArr[0]);
            if (secMobile != null && secMobile.contains(",")) {
               String[] mobileIds = secMobile.split(",");

               for (String idx : mobileIds) {
                  if (!idx.equals("-")) {
                     ids.add(idx);
                  }
               }
            }

            request.setAttribute("OtherMobileList", ids);
         }
      } catch (Exception var23) {
         logger.log(Level.SEVERE, ":: Exception in the loadRegisteredVC::" + var23.getMessage(), (Throwable)var23);
      }
   }

   public static Hashtable validate(HttpServletRequest request, Long policyId, Long loginId, Long enSecMail, Long enSecMobile) {
      String errorStatus = "success";
      String errorMessage = "adssp.common.text.success";
      Hashtable result = new Hashtable();

      try {
         Properties userDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String loginName = userDetails.getProperty("LOGIN_NAME");
         String domainName = userDetails.getProperty("LOGIN_DOMAIN_NAME");
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String[] mobileNos = request.getParameterValues("otherMobile") != null ? request.getParameterValues("otherMobile") : new String[0];
         JSONObject updatedMobileNos = getUpdatedMobileNos(request, loginId);
         String[] addedMobileNos = (String[])updatedMobileNos.get("ADDED_MOBILE_NOS");
         String[] removedMobileNos = (String[])updatedMobileNos.get("REMOVED_MOBILE_NOS");
         Integer mobileMaxLimit = (Integer)DBUtil.getColumnValue(
            "SSPSecurity", "SEC_MOBILE_MAX_LIMIT", new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0), new SSPPersistenceBean[0]
         );
         result.put("ADDED_MOB_NO", addedMobileNos.length);
         result.put("REMOVED_MOB_NO", removedMobileNos.length);
         if (addedMobileNos.length > 0 || removedMobileNos.length > 0) {
            request.setAttribute("VC_SMS", true);
            EnrollmentHandler.setAuthList(request.getSession(), MFAConfigurationHandler.SMS_VERIFICATION_ID);
         }

         if (addedMobileNos.length > 0 && enSecMobile == 0L) {
            result.put("errorStatus", "error");
            result.put("errorMessage", "adssp.domain_user.enroll.mobile.disable_secondary_mobile");
            result.put("AUTH_ID", MFAConfigurationHandler.SMS_VERIFICATION_ID);
            result.put("AUTH_CONFIG_NAME", "adssp.configuration.mfa.sms_heading");
            return result;
         }

         if (mobileMaxLimit != -1 && mobileNos.length > mobileMaxLimit) {
            result.put("errorStatus", "error");
            result.put("errorMessage", MessageFormat.format(rb.getString("adssp.mfa.enrollment.sec_mobile_max_limit_exceed"), mobileMaxLimit));
            return result;
         }

         for (int i = 0; i < mobileNos.length; i++) {
            if (!"".equals(mobileNos[i]) && !ProfileBuilder.isValidMobileNumber(mobileNos[i])) {
               result.put("errorStatus", "error");
               result.put("errorMessage", "adssp.reports.ste_delivery_rep_invalid_mobile_number");
               result.put("AUTH_ID", MFAConfigurationHandler.SMS_VERIFICATION_ID);
               result.put("AUTH_CONFIG_NAME", "adssp.configuration.mfa.sms_heading");
               return result;
            }
         }

         for (int ix = 0; ix < addedMobileNos.length; ix++) {
            if (!VCMobileAuthenticator.isMobileFormatAllowed(policyId, addedMobileNos[ix])) {
               result.put("errorStatus", "error");
               result.put("errorMessage", "adssp.mobile.mfa.enrollment.mobile_format.restricted");
               result.put("AUTH_ID", MFAConfigurationHandler.SMS_VERIFICATION_ID);
               result.put("AUTH_CONFIG_NAME", "adssp.configuration.mfa.sms_heading");
               return result;
            }

            if (!com.manageengine.adssp.server.util.UserUtil.isDuplicateContactRegistrationAllowed(policyId, "MOBILE")
               && com.manageengine.adssp.server.util.UserUtil.isContactAlreadyExists(addedMobileNos[ix], "MOBILE")) {
               errorMessage = "adssp_domain_user_enrollment_ver_code_duplicate_mob_num";
               result.put("errorStatus", "error");
               result.put("errorMessage", errorMessage);
               AuditAPI.forwardLog(
                  loginName,
                  domainName,
                  TimeZoneUtil.getPresentDateTime(new JSONObject(), null),
                  rb.getString("adssp.admin.policies.policy_config.apc_enrollment"),
                  rb.getString(errorMessage)
               );
               return result;
            }
         }

         String[] mailAddresses = request.getParameterValues("otherMailAddress") != null ? request.getParameterValues("otherMailAddress") : new String[0];
         JSONObject updatedMailIds = getUpdatedMailIds(request, loginId);
         String[] addedMailId = (String[])updatedMailIds.get("ADDED_MAIL_IDS");
         String[] removedMailId = (String[])updatedMailIds.get("REMOVED_MAIL_IDS");
         Integer mailMaxLimit = (Integer)DBUtil.getColumnValue(
            "SSPSecurity", "SEC_MAIL_MAX_LIMIT", new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0), new SSPPersistenceBean[0]
         );
         result.put("ADDED_MAIL_IDS", addedMailId.length);
         result.put("REMOVED_MAIL_IDS", removedMailId.length);
         if (addedMailId.length > 0 || removedMailId.length > 0) {
            request.setAttribute("VC_MAIL", true);
            EnrollmentHandler.setAuthList(request.getSession(), MFAConfigurationHandler.MAIL_VERIFICATION_ID);
         }

         if (addedMailId.length > 0 && enSecMail == 0L) {
            result.put("errorStatus", "error");
            result.put("errorMessage", "adssp.domain_user.enroll.mobile.disable_secondary_mail");
            result.put("AUTH_ID", MFAConfigurationHandler.MAIL_VERIFICATION_ID);
            result.put("AUTH_CONFIG_NAME", "adssp.configuration.mfa.email_heading");
            return result;
         }

         if (mailMaxLimit != -1 && mailAddresses.length > mailMaxLimit) {
            result.put("errorStatus", "error");
            result.put("errorMessage", MessageFormat.format(rb.getString("adssp.mfa.enrollment.sec_mail_max_limit_exceed"), mailMaxLimit));
            return result;
         }

         for (int ix = 0; ix < mailAddresses.length; ix++) {
            if (!"".equals(mailAddresses[ix]) && !ProfileBuilder.isValidMailAddress(mailAddresses[ix])) {
               result.put("errorStatus", "error");
               result.put("errorMessage", "adssp.application.invalid_email");
               result.put("AUTH_ID", MFAConfigurationHandler.MAIL_VERIFICATION_ID);
               result.put("AUTH_CONFIG_NAME", "adssp.configuration.mfa.email_heading");
               return result;
            }
         }

         for (int ixx = 0; ixx < addedMailId.length; ixx++) {
            if (!VCMailAuthenticator.isMailFormatAllowed(policyId, addedMailId[ixx])) {
               result.put("errorStatus", "error");
               result.put("errorMessage", "adssp.mobile.mfa.enrollment.mail_domain.restricted");
               result.put("AUTH_ID", MFAConfigurationHandler.MAIL_VERIFICATION_ID);
               result.put("AUTH_CONFIG_NAME", "adssp.configuration.mfa.email_heading");
               return result;
            }

            if (!com.manageengine.adssp.server.util.UserUtil.isDuplicateContactRegistrationAllowed(policyId, "MAIL")
               && com.manageengine.adssp.server.util.UserUtil.isContactAlreadyExists(addedMailId[ixx], "MAIL")) {
               errorMessage = "adssp_domain_user_enrollment_ver_code_duplicate_email_id";
               result.put("errorStatus", "error");
               result.put("errorMessage", errorMessage);
               AuditAPI.forwardLog(
                  loginName,
                  domainName,
                  TimeZoneUtil.getPresentDateTime(new JSONObject(), null),
                  rb.getString("adssp.admin.policies.policy_config.apc_enrollment"),
                  rb.getString(errorMessage)
               );
               return result;
            }
         }
      } catch (Exception var23) {
         errorStatus = "error";
         errorMessage = var23.getMessage();
         logger.log(Level.SEVERE, ":: Exception in the validate::" + var23.getMessage(), (Throwable)var23);
      }

      result.put("errorStatus", errorStatus);
      result.put("errorMessage", errorMessage);
      return result;
   }
}
