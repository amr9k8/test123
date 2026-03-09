package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.EnrollmentNotifyHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.CustomTOTPAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MicrosoftAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MobileAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.ZohoOneAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.zoho.security.api.wrapper.PatternMatcherWrapper;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ProfileBuilder {
   public static final int QUESTION = 1;
   public static final int ANSWER = 2;
   public static final int MOBILE_NUMBER = 4;
   public static final int MAIL_ID = 8;
   public static final int DUO_USERS = 16;
   public static final int GOOGLE_AUTH = 32;
   public static final int MS_AUTH = 64;
   public static final int ZOHO_ONEAUTH = 128;
   public static final int CUSTOM_TOTP = 256;
   private static Logger logger = Logger.getLogger(ProfileBuilder.class.getName());
   private static String[] cols = new String[]{
      "SAM_ACCOUNT_NAME",
      "NAME",
      "DISPLAY_NAME",
      "E_MAIL",
      "NAME",
      "NAME",
      "NAME",
      "DN_STRING",
      "OBJECT_GUID",
      "PRIMARY_GROUP_ID",
      "ACCOUNT_EXPIRY_DATE",
      "USER_ACCOUNT_CONTROL"
   };
   private static String[] keys = new String[]{
      "sAMAccountName",
      "name",
      "displayName",
      "mail",
      "givenName",
      "initials",
      "sn",
      "distinguishedName",
      "objectGuid",
      "primaryGroupID",
      "accountExpires",
      "userAccountControl"
   };
   private static int freeLicenseCount;

   public static ArrayList buildProfile(ArrayList list, Long polId, Boolean delPre) {
      return buildProfile(new JSONObject(), list, polId, delPre);
   }

   public static ArrayList buildProfile(JSONObject json, ArrayList list, Long polId, Boolean delPre) {
      ArrayList failure = new ArrayList();

      try {
         freeLicenseCount = LicensedUsersHandler.getAvailableLicenseCount();
         String names = APCUtil.getDomainName(polId);
         String dName = new JSONObject(names).optString("DOMAIN_NAME", null);
         String userTN = CommonUtil.getDomainUserTableName(dName);
         DataObject staleAccDO = CommonUtil.getPersistence().get("StaleAccountUsers", (Criteria)null);
         ArrayList quesList = PolicyHandler.getQuestionDetails(polId);
         json.put("DOMAIN_NAME", dName);
         json.put("POLICY_ID", polId);
         JSONObject needToEnroll = new JSONObject();
         int size = list.size();
         int poolSize = size > 2000 ? 2000 : size;
         String[] str = new String[poolSize];
         Iterator<Hashtable> iterator = list.iterator();

         for (ArrayList tempList = new ArrayList(); iterator.hasNext(); needToEnroll = new JSONObject()) {
            for (int i = 0; i < poolSize; i++) {
               Hashtable userProp = iterator.next();
               String userName = ((String)userProp.get("NAME")).trim();
               tempList.add(userProp);
               str[i] = userName;
            }

            DataObject usersDO = CommonUtil.getPersistence().get(userTN, new Criteria(Column.getColumn(userTN, "SAM_ACCOUNT_NAME"), str, 8, false));
            Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), str, 8, false);
            DataObject accountDO = CommonUtil.getPersistence()
               .get("AaaLogin", crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), dName, 0, false)));
            Boolean isHardwareToken = TOTPUtil.isHardwareToken(polId);

            for (int i = 0; i < tempList.size(); i++) {
               Hashtable enrollProps = (Hashtable)tempList.get(i);
               String name = ((String)enrollProps.get("NAME")).trim();
               String que = ((String)enrollProps.get("QUESTION")).trim();
               String ans = ((String)enrollProps.get("ANSWER")).trim();
               String mailId = ((String)enrollProps.get("MAIL")).trim();
               String mobileNo = ((String)enrollProps.get("MOBILE")).trim();
               Boolean needToEnrollDuo = (Boolean)enrollProps.get("ENROLL_DUO");
               String customTotpSecret = ((String)enrollProps.get("CUSTOM_TOTP")).trim();
               String googleAuthSecret = ((String)enrollProps.get("GOOGLE_AUTH")).trim();
               String msAuthSecret = ((String)enrollProps.get("MS_AUTH")).trim();
               String zohoOneAuthSecret = ((String)enrollProps.get("ZOHO_ONEAUTH")).trim();
               String hardwareTokenSerialNumber = isHardwareToken ? ((String)enrollProps.get("HARDWARE_TOKEN_SERIAL_NUMBER")).trim() : "-";
               ArrayList methodsChosen = new ArrayList();
               if (ans != null && !"-".equals(ans)) {
                  methodsChosen.add(IdentityVerifyHandler.SQA_VERIFICATION_ID);
               }

               if (mailId != null && !"-".equals(mailId)) {
                  methodsChosen.add(IdentityVerifyHandler.CODE_VERIFICATION_ID);
               }

               if (mobileNo != null && !"-".equals(mobileNo)) {
                  methodsChosen.add(IdentityVerifyHandler.CODE_VERIFICATION_ID);
               }

               if (needToEnrollDuo != null && needToEnrollDuo) {
                  methodsChosen.add(IdentityVerifyHandler.DUO_VERIFICATION_ID);
               }

               if (customTotpSecret != null && !"-".equals(customTotpSecret)) {
                  if (isHardwareToken && !TOTPUtil.isValidHardwareSerialNumber(hardwareTokenSerialNumber)) {
                     logger.log(Level.INFO, "Provided Hardware serial number is not compatible with Custom TOTP Authenticator");
                  }

                  if (!TOTPUtil.isValidSecretKey(customTotpSecret, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
                     logger.log(Level.INFO, "Provided Secret Key is not compatible with Custom TOTP Authenticator");
                  } else {
                     customTotpSecret = TOTPUtil.parseSecretKey(customTotpSecret).toUpperCase();
                     methodsChosen.add(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
                  }
               }

               if (googleAuthSecret != null && !"-".equals(googleAuthSecret)) {
                  if (!TOTPUtil.isValidSecretKey(googleAuthSecret, MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)) {
                     logger.log(Level.INFO, "Provided Secret Key is not compatible with Google Authenticator");
                  } else {
                     googleAuthSecret = TOTPUtil.parseSecretKey(googleAuthSecret).toUpperCase();
                     methodsChosen.add(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
                  }
               }

               if (msAuthSecret != null && !"-".equals(msAuthSecret)) {
                  if (!TOTPUtil.isValidSecretKey(msAuthSecret, MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)) {
                     logger.log(Level.INFO, "Provided Secret Key is not compatible with Microsoft Authenticator");
                  } else {
                     msAuthSecret = TOTPUtil.parseSecretKey(msAuthSecret).toUpperCase();
                     methodsChosen.add(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
                  }
               }

               if (zohoOneAuthSecret != null && !"-".equals(zohoOneAuthSecret)) {
                  if (!TOTPUtil.isValidSecretKey(zohoOneAuthSecret, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
                     logger.log(Level.INFO, "Provided Secret Key is not compatible with Zoho OneAuth Authenticator");
                  } else {
                     zohoOneAuthSecret = TOTPUtil.parseSecretKey(zohoOneAuthSecret).toUpperCase();
                     methodsChosen.add(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
                  }
               }

               Long queId = enrollProps.get("QUESTION_ID") == null ? new Long(0L) : (Long)enrollProps.get("QUESTION_ID");

               try {
                  Properties props = UserUtil.getUserProps(usersDO, userTN, name, cols, keys);
                  if (isUserPermitted(props, name, polId, dName, staleAccDO)) {
                     Long loginId = null;
                     if (freeLicenseCount > 0) {
                        Hashtable loginInfo = getUserLoginInfo(name, accountDO, props, dName);
                        loginId = (Long)loginInfo.get("loginId");
                        if (!(Boolean)loginInfo.get("isLicensed")) {
                           freeLicenseCount--;
                        }
                     } else {
                        loginId = getUserLoginId(name, accountDO, props, dName);
                        if (loginId == null) {
                           failure.add(name);
                           logger.log(Level.INFO, "License Count Exceeded! User skipped from enrollment : " + name);
                           continue;
                        }

                        logger.log(Level.INFO, "User Name already exist, updating it : " + name);
                     }

                     Hashtable hash = new Hashtable();
                     Long questionId = 0L;
                     if (queId == 0L && !que.equals("")) {
                        questionId = PolicyHandler.buildInQID(quesList, que);
                        if (!questionId.equals(0L)) {
                           queId = questionId;
                        } else {
                           hash.put("Que", que);
                        }
                     }

                     hash.put("Answer", ans);
                     hash.put("QId", queId);
                     hash.put("PId", polId);
                     hash.put("LoginId", loginId);
                     hash.put("Delete_Pre", delPre);
                     hash.put("samAccName", name);
                     hash.put("Mobile", mobileNo);
                     hash.put("MailId", mailId);
                     hash.put("enrollDuo", needToEnrollDuo);
                     hash.put("googleAuth", googleAuthSecret);
                     hash.put("msAuth", msAuthSecret);
                     hash.put("zohoOneAuth", zohoOneAuthSecret);
                     hash.put("customTotpAuth", customTotpSecret);
                     hash.put("hardwareTokenSerialNumber", hardwareTokenSerialNumber);
                     hash.put("methodsChosen", methodsChosen);
                     needToEnroll.append(Long.toString(loginId), hash);
                  } else {
                     failure.add(name);
                     logger.log(
                        Level.INFO,
                        "User " + name + " is not permitted to enroll! Reason : Restricted from Product or not in domain or user not under selected policy"
                     );
                  }
               } catch (Exception var39) {
                  failure.add(name);
               }
            }

            if (needToEnroll.length() != 0) {
               enrollUsers(json, needToEnroll, failure, delPre);
            }

            size -= poolSize;
            poolSize = size > 2000 ? 2000 : size;
            str = new String[poolSize];
            tempList = new ArrayList();
         }
      } catch (Exception var40) {
         logger.log(Level.SEVERE, "ProfileBuilder :: buildProfile : Exception - ", (Throwable)var40);
      }

      return failure;
   }

   private static Boolean isUserPermitted(Properties props, String samAccountName, Long policyId, String dName, DataObject staleAccDO) {
      try {
         String groupTN = CommonUtil.getDomainGroupTableName(dName);
         new ArrayList();
         String userDN = props != null && !props.isEmpty() ? ((String)props.get("distinguishedName")).toLowerCase() : null;
         String objGuid = props != null && !props.isEmpty() ? (String)props.get("objectGuid") : null;
         if (userDN != null) {
            ArrayList groupsDN = GroupUtil.getAllGroupsOfUser(dName, objGuid, (String)props.get("primaryGroupID"));
            Hashtable hash = PolicyHandler.checkUserPermission(dName, userDN, groupsDN);
            if ((Boolean)hash.get("status") && ((Long)hash.get("policyId")).equals(policyId)) {
               if (PolicyHandler.isAccountRestricted(staleAccDO, objGuid)) {
                  logger.log(Level.INFO, "User " + samAccountName + " is not permitted to enroll! Reason : Restricted from Product");
                  return false;
               }

               if (props.get("accountExpires") != null
                  && com.manageengine.adssp.server.util.UserUtil.isUserAccountExpired(Long.parseLong((String)props.get("accountExpires")))) {
                  logger.log(Level.INFO, "User " + samAccountName + " is not permitted to enroll! Reason : Expired from AD");
                  return false;
               }

               if (props.get("userAccountControl") != null
                  && com.manageengine.adssp.server.util.UserUtil.isUserAccountDisabled(Long.parseLong((String)props.get("userAccountControl")))) {
                  logger.log(Level.INFO, "User " + samAccountName + " is not permitted to enroll! Reason : Disabled from AD");
                  return false;
               }

               return true;
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "ProfileBuilder :: isUserPermitted : Exception - ", (Throwable)var10);
      }

      return false;
   }

   private static Long getUserLoginId(String sAN, DataObject accountDO, Properties props, String dName) {
      Long userLoginId = null;

      try {
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), sAN, 0, false);
         c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), dName, 0, false));
         Row r = accountDO.getRow("AaaLogin", c);
         userLoginId = r == null ? null : (Long)r.get("LOGIN_ID");
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "ProfileBuilder :: getUserLoginId : Exception - ", (Throwable)var7);
      }

      return userLoginId;
   }

   private static synchronized Hashtable getUserLoginInfo(String sAN, DataObject accountDO, Properties props, String dName) {
      Long userLoginId = null;
      Hashtable userLoginInfo = new Hashtable();
      Boolean isLicensed = true;

      try {
         userLoginId = getUserLoginId(sAN, accountDO, props, dName);
         if (userLoginId == null) {
            userLoginId = ADMPUserHandler.addDomainUser(props, dName);
            isLicensed = false;
            Row r = new Row("AaaLogin");
            r.set("LOGIN_ID", userLoginId);
            r.set("USER_ID", userLoginId);
            r.set("NAME", sAN);
            r.set("DOMAINNAME", dName);
            accountDO.addRow(r);
         }

         userLoginInfo.put("loginId", userLoginId);
         userLoginInfo.put("isLicensed", isLicensed);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "ProfileBuilder :: getUserLoginInfo : Exception - ", (Throwable)var8);
      }

      return userLoginInfo;
   }

   private static void enrollUsers(JSONObject autoEnrollmentData, JSONObject enrollList, ArrayList failure, Boolean delPre) {
      try {
         DataObject objR = CommonUtil.getPersistence().get("SSPUserPropertyMap", (Criteria)null);
         DataObject obj = CommonUtil.getPersistence().get("ADMPUsersPersonal", (Criteria)null);
         DataObject objS = CommonUtil.getPersistence().get("SSPBuildInQAMap", (Criteria)null);
         DataObject objC = CommonUtil.getPersistence().get("SSPCustomQAMap", (Criteria)null);
         Long polId = null;
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         HashMap dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
         Iterator keys = enrollList.keys();
         ArrayList loginIds = new ArrayList();
         ArrayList enrolledUsers = new ArrayList();
         ArrayList methodsChosen = new ArrayList();
         autoEnrollmentData.put("ENROLLMENT_AUDIT_TYPE_ID", MFAAudit.getMFAAuditTypeId("Enroll"));
         autoEnrollmentData.put(
            "ENROLLMENT_AUDIT_MODULE_ID", MFAAudit.getMFAEnrollmentModuleId("ADMIN_AUTO_ENROLLMENT_DB", MFAAudit.getMFAAccessEndPointID("PRODUCT"))
         );
         autoEnrollmentData.put("ENROLLMENT_ACCESS_MODE_ID", MFAAudit.getMFAAccessModeId("Desktop"));
         autoEnrollmentData.put("IP_ADDRESS", InetAddress.getLocalHost().getHostAddress());
         autoEnrollmentData.put("HOST", InetAddress.getLocalHost().getHostName());
         autoEnrollmentData.put(
            "POLICY_NAME", com.manageengine.adssp.server.configuration.policy.PolicyHandler.getPolicyName(autoEnrollmentData.optLong("POLICY_ID"))
         );

         while (keys.hasNext()) {
            String key = (String)keys.next();
            JSONArray list = (JSONArray)enrollList.get(key);

            for (int j = 0; j < list.length(); j++) {
               Hashtable hash = (Hashtable)list.get(j);
               Long loginId = (Long)hash.get("LoginId");
               methodsChosen = (ArrayList)hash.get("methodsChosen");
               polId = (Long)hash.get("PId");
               String sAN = (String)hash.get("samAccName");
               if (delPre && hash.containsKey("Answer") && !"-".equals((String)hash.get("Answer")) && !loginIds.contains(loginId)) {
                  objS.deleteRows("SSPBuildInQAMap", new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), Long.valueOf(key), 0));
                  objC.deleteRows("SSPCustomQAMap", new Criteria(Column.getColumn("SSPCustomQAMap", "USER_LOGIN_ID"), Long.valueOf(key), 0));
               }

               if (updateEnrollmentDO(objS, objC, obj, hash, autoEnrollmentData)) {
                  loginIds.add(loginId);
                  if (!enrolledUsers.contains(sAN.toLowerCase())) {
                     enrolledUsers.add(sAN.toLowerCase());
                  }
               } else {
                  failure.add(sAN);
               }
            }
         }

         CommonUtil.getPersistence().update(objS);
         CommonUtil.getPersistence().update(obj);
         CommonUtil.getPersistence().update(objC);

         for (int i = 0; i < loginIds.size(); i++) {
            updateCSVEnrollment(objR, (Long)loginIds.get(i), polId, methodsChosen);
         }

         CommonUtil.getPersistence().update(objR);
         String names = APCUtil.getDomainName(polId);
         String dName = new JSONObject(names).optString("DOMAIN_NAME", null);
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(System.currentTimeMillis(), dateFormatMap));
         keyPairValue.put("ipAddress", " ");
         keyPairValue.put("hostName", " ");
         keyPairValue.put("accessURL", AdminHandler.getAccessURL());

         for (int i = 0; i < enrolledUsers.size(); i++) {
            String loginName = (String)enrolledUsers.get(i);
            ArrayList nIds = new ArrayList();
            nIds.add(new Long(13L));
            nIds.add(new Long(14L));
            nIds.add(new Long(19L));
            PolicyNotifications.sendNotification(dName, loginName, polId, nIds, keyPairValue);
         }

         JSONObject jsonLog = AuditAPI.getInstance()
            .setBulkAuditProps(dName, enrolledUsers.toString(), "adssp.congig.enrollment.bulk_enrollment", System.currentTimeMillis());
         jsonLog.put("FAILURE_USERS_LIST", failure.toString());
         LogForwarderAPI.getInstance().sendMessage(jsonLog);
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "ProfileBuilder :: enrollUsers : Exception - ", (Throwable)var21);
      }
   }

   private static Boolean updateEnrollmentDO(DataObject objS, DataObject objC, DataObject obj, Hashtable hash, JSONObject autoEnrollmentData) {
      try {
         Long polId = (Long)hash.get("PId");
         Long loginId = (Long)hash.get("LoginId");
         Long qId = (Long)hash.get("QId");
         String que = (String)hash.get("Que");
         String ans = (String)hash.get("Answer");
         Boolean delPre = (Boolean)hash.get("Delete_Pre");
         String mobile = (String)hash.get("Mobile");
         String mailId = (String)hash.get("MailId");
         Boolean enrollDuo = (Boolean)hash.get("enrollDuo");
         String googleAuthSecret = (String)hash.get("googleAuth");
         String msAuthSecret = (String)hash.get("msAuth");
         String zohoOneAuthSecret = (String)hash.get("zohoOneAuth");
         String customTotpSecret = (String)hash.get("customTotpAuth");
         String hardwareTokenSerialNumber = (String)hash.get("hardwareTokenSerialNumber");
         String name = (String)hash.get("samAccName");
         List<Long> methodsChosen = (List<Long>)hash.get("methodsChosen");
         Long mfaEnrollmentAuditId = (Long)hash.get("MFA_ENROLLMENT_AUDIT_ID");
         String systemUserAgentString = MFAAudit.getSystemBasedUserAgentVal();
         if (qId != 0L) {
            Criteria crit = new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), loginId, 0);
            crit = crit.and(Column.getColumn("SSPBuildInQAMap", "QUESTION_ID"), qId, 0);
            Row r = objS.getRow("SSPBuildInQAMap", crit);
            if (ans != null && !ans.equals("-")) {
               if (!delPre && (delPre || r != null)) {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.SQA_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     3,
                     "adssp.admin.policies.import_ans.user_already_enrolled"
                  );
                  return false;
               }

               r = new Row("SSPBuildInQAMap");
               r.set("USER_LOGIN_ID", loginId);
               r.set("QUESTION_ID", qId);
               PolicyHandler.addAnswer(polId, ans, r);
               objS.addRow(r);
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.SQA_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  3,
                  "adssp.config.quick_enroll.error.user_already_enrolled"
               );
            }
         } else if (que != null && !que.equals("")) {
            Criteria crit = new Criteria(Column.getColumn("SSPCustomQAMap", "USER_LOGIN_ID"), loginId, 0);
            crit = crit.and(Column.getColumn("SSPCustomQAMap", "QUESTION_TEXT"), que, 0);
            Row r = objC.getRow("SSPCustomQAMap", crit);
            if (ans != null && !ans.equals("-")) {
               if (!delPre && (delPre || r != null)) {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.SQA_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     3,
                     "adssp.admin.policies.import_ans.user_already_enrolled"
                  );
                  return false;
               }

               r = new Row("SSPCustomQAMap");
               r.set("USER_LOGIN_ID", loginId);
               r.set("QUESTION_TEXT", que);
               PolicyHandler.addAnswer(polId, ans, r);
               objC.addRow(r);
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.SQA_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  3,
                  "adssp.config.quick_enroll.error.user_already_enrolled"
               );
            }
         }

         Criteria userPerCriteria = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         Row row = obj.getRow("ADMPUsersPersonal", userPerCriteria);
         JSONObject contactDetails = com.manageengine.adssp.server.util.UserUtil.getMailMobileData(loginId, false);
         String userMail = contactDetails.optString("EMAIL_ADDRESSES", "");
         String userMobile = contactDetails.optString("MOBILE_NUMBERS", "");
         String mailRegex = "^[a-zA-Z0-9]([\\w\\-\\.\\+\\']*)@([\\w\\-\\.]*)(\\.[a-zA-Z]{2,8}(\\.[a-zA-Z]{2}){0,2})$";
         String mobRegex = ADSMPersUtil.getSyMParameter("ALLOWED_MOBILE_CHARS");
         if (mobRegex == null) {
            mobRegex = "[0-9+\\(\\)\\- ]+";
         }

         PatternMatcherWrapper mobileRegex = new PatternMatcherWrapper(mobRegex);
         if (delPre) {
            if (mailId != null && !mailId.equals("-")) {
               if (!EnrollmentNotifyHandler.MAIL_REGEX.matches(mailId)) {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     3,
                     "adssp.admin.policies.import_ans.user_already_enrolled"
                  );
                  return false;
               }

               com.manageengine.adssp.server.util.UserUtil.removeMailMobData(loginId, "MAIL", null, true);
               com.manageengine.adssp.server.util.UserUtil.setMailMobileStringData(loginId, "MAIL", new JSONArray().put(mailId));
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (mobile != null && !mobile.equals("-")) {
               if (!mobileRegex.matches(mobile)) {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.SMS_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     3,
                     "adssp.common.invalid_mobileno"
                  );
                  return false;
               }

               com.manageengine.adssp.server.util.UserUtil.removeMailMobData(loginId, "MOBILE", null, true);
               com.manageengine.adssp.server.util.UserUtil.setMailMobileStringData(loginId, "MOBILE", new JSONArray().put(mobile));
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.SMS_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (customTotpSecret != null && !customTotpSecret.equals("-")) {
               Boolean isHardwareToken = TOTPUtil.isHardwareToken(polId);
               String authenticatorName = TOTPUtil.getConfigurationDetails(polId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
                  .optString("AUTHENTICATOR_NAME", null);
               if (isHardwareToken) {
                  CustomTOTPAuthenticator.addEnrollment(
                     loginId,
                     customTotpSecret,
                     "SSPCustomTOTPEnrollment",
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, polId),
                     hardwareTokenSerialNumber
                  );
               } else {
                  CustomTOTPAuthenticator.addEnrollment(
                     loginId,
                     customTotpSecret,
                     "SSPCustomTOTPEnrollment",
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, polId),
                     null
                  );
               }

               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  authenticatorName,
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (zohoOneAuthSecret != null && !zohoOneAuthSecret.equals("-")) {
               TOTPUtil.addEnrollment(loginId, zohoOneAuthSecret, "SSPZohoOneAuthenticator", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (msAuthSecret != null && !msAuthSecret.equals("-")) {
               TOTPUtil.addEnrollment(loginId, msAuthSecret, "SSPMicrosoftAuthenticator", MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (googleAuthSecret != null && !googleAuthSecret.equals("-")) {
               TOTPUtil.addEnrollment(loginId, googleAuthSecret, "SSPMobileAuthenticator", MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  1,
                  "adssp.common.text.success"
               );
            }
         } else {
            if (mailId != null && !mailId.equals("-") && !isDuplicateExists(userMail, mailId)) {
               if (!EnrollmentNotifyHandler.MAIL_REGEX.matches(mailId)) {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     3,
                     "adssp.common.invalid_mailId"
                  );
                  return false;
               }

               com.manageengine.adssp.server.util.UserUtil.setMailMobileStringData(loginId, "MAIL", new JSONArray().put(mailId));
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (mobile != null && !mobile.equals("-") && !isDuplicateExists(userMobile, mobile)) {
               if (!mobileRegex.matches(mobile)) {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.SMS_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     3,
                     "adssp.common.invalid_mobileno"
                  );
                  return false;
               }

               com.manageengine.adssp.server.util.UserUtil.setMailMobileStringData(loginId, "MOBILE", new JSONArray().put(mobile));
               MFAAudit.addMFAEnrollmentAudit(
                  (String)hash.get("samAccName"),
                  autoEnrollmentData.optString("DOMAIN_NAME"),
                  autoEnrollmentData.optString("INITIATED_BY"),
                  autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                  autoEnrollmentData.optString("POLICY_NAME"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                  autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.SMS_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  autoEnrollmentData.optString("IP_ADDRESS"),
                  autoEnrollmentData.optString("HOST"),
                  autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                  autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (customTotpSecret != null && !customTotpSecret.equals("-")) {
               Long configId = MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, polId);
               String authenticatorName = TOTPUtil.getConfigurationDetails(polId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
                  .optString("AUTHENTICATOR_NAME", null);
               boolean isEnrolled = DBUtil.isRowExist(
                  new String[]{"CONFIG_ID", "LOGIN_ID"},
                  new Long[]{configId, loginId},
                  new int[]{0, 0},
                  new boolean[]{true},
                  "SSPCustomTOTPEnrollment",
                  new SSPPersistenceBean[0]
               );
               Boolean isHardwareToken = TOTPUtil.isHardwareToken(polId);
               if (!isEnrolled && isHardwareToken) {
                  CustomTOTPAuthenticator.addEnrollment(
                     loginId,
                     customTotpSecret,
                     "SSPCustomTOTPEnrollment",
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, polId),
                     hardwareTokenSerialNumber
                  );
                  if (mfaEnrollmentAuditId != null) {
                     MFAAudit.addMFAEnrollmentAudit(
                        (String)hash.get("samAccName"),
                        autoEnrollmentData.optString("DOMAIN_NAME"),
                        autoEnrollmentData.optString("INITIATED_BY"),
                        autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                        autoEnrollmentData.optString("POLICY_NAME"),
                        autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                        autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                        autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                        MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                        authenticatorName,
                        System.currentTimeMillis(),
                        autoEnrollmentData.optString("IP_ADDRESS"),
                        autoEnrollmentData.optString("HOST"),
                        autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                        1,
                        "adssp.common.text.success"
                     );
                  }
               } else if (!isEnrolled) {
                  CustomTOTPAuthenticator.addEnrollment(
                     loginId,
                     customTotpSecret,
                     "SSPCustomTOTPEnrollment",
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, polId),
                     null
                  );
                  if (mfaEnrollmentAuditId != null) {
                     MFAAudit.addMFAEnrollmentAudit(
                        (String)hash.get("samAccName"),
                        autoEnrollmentData.optString("DOMAIN_NAME"),
                        autoEnrollmentData.optString("INITIATED_BY"),
                        autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                        autoEnrollmentData.optString("POLICY_NAME"),
                        autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                        autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                        autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                        MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                        authenticatorName,
                        System.currentTimeMillis(),
                        autoEnrollmentData.optString("IP_ADDRESS"),
                        autoEnrollmentData.optString("HOST"),
                        autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                        1,
                        "adssp.common.text.success"
                     );
                  }
               } else {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     authenticatorName,
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     3,
                     "adssp.config.quick_enroll.custom_totp_auth.error.user_already_enrolled"
                  );
                  logger.log(Level.INFO, "The user had already been enrolled for Custom Totp Authenticator");
               }
            }

            if (zohoOneAuthSecret != null && !zohoOneAuthSecret.equals("-")) {
               boolean isEnrolled = DBUtil.isRowExist(
                  new String[]{"LOGIN_ID"}, new Long[]{loginId}, new int[]{0}, new boolean[]{true}, "SSPMobileAuthenticator", new SSPPersistenceBean[0]
               );
               if (!isEnrolled) {
                  TOTPUtil.addEnrollment(loginId, zohoOneAuthSecret, "SSPZohoOneAuthenticator", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     1,
                     "adssp.common.text.success"
                  );
               } else {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     1,
                     "adssp.config.quick_enroll.error.user_already_enrolled"
                  );
                  logger.log(Level.INFO, "The user had already been enrolled for Zoho OneAuth Authenticator");
               }
            }

            if (msAuthSecret != null && !msAuthSecret.equals("-")) {
               boolean isEnrolled = DBUtil.isRowExist(
                  new String[]{"LOGIN_ID"}, new Long[]{loginId}, new int[]{0}, new boolean[]{true}, "SSPMobileAuthenticator", new SSPPersistenceBean[0]
               );
               if (!isEnrolled) {
                  TOTPUtil.addEnrollment(loginId, msAuthSecret, "SSPMicrosoftAuthenticator", MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     1,
                     "adssp.common.text.success"
                  );
               } else {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     3,
                     "adssp.config.quick_enroll.error.user_already_enrolled"
                  );
                  logger.log(Level.INFO, "The user had already been enrolled for Microsoft Authenticator");
               }
            }

            if (googleAuthSecret != null && !googleAuthSecret.equals("-")) {
               boolean isEnrolled = DBUtil.isRowExist(
                  new String[]{"LOGIN_ID"}, new Long[]{loginId}, new int[]{0}, new boolean[]{true}, "SSPMobileAuthenticator", new SSPPersistenceBean[0]
               );
               if (!isEnrolled) {
                  TOTPUtil.addEnrollment(loginId, googleAuthSecret, "SSPMobileAuthenticator", MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     1,
                     "adssp.common.text.success"
                  );
               } else {
                  MFAAudit.addMFAEnrollmentAudit(
                     (String)hash.get("samAccName"),
                     autoEnrollmentData.optString("DOMAIN_NAME"),
                     autoEnrollmentData.optString("INITIATED_BY"),
                     autoEnrollmentData.optString("INITIATOR_DOMAIN_NAME"),
                     autoEnrollmentData.optString("POLICY_NAME"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_TYPE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_AUDIT_MODULE_ID"),
                     autoEnrollmentData.optInt("ENROLLMENT_ACCESS_MODE_ID"),
                     MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     System.currentTimeMillis(),
                     autoEnrollmentData.optString("IP_ADDRESS"),
                     autoEnrollmentData.optString("HOST"),
                     autoEnrollmentData.optString("USER_AGENT", systemUserAgentString),
                     autoEnrollmentData.optString("SCHEDULE_NAME", "-"),
                     3,
                     "adssp.config.quick_enroll.error.user_already_enrolled"
                  );
                  logger.log(Level.INFO, "The user had already been enrolled for Google Authenticator");
               }
            }
         }

         obj.updateRow(row);
         if (enrollDuo) {
            boolean enrolledStatus = EnrollmentHandler.setEnrolledforDuo(loginId, delPre);
            if (!enrolledStatus) {
               logger.log(Level.INFO, "The user had already been enrolled for Duo Security");
            }

            return enrolledStatus;
         } else {
            return true;
         }
      } catch (Exception var35) {
         logger.log(Level.SEVERE, "ProfileBuilder :: updateEnrollmentDO : Exception - ", (Throwable)var35);
         return false;
      }
   }

   public static void updateEnrollStatusDO(DataObject obj, Long loginId, Long policyId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         Row row = obj.getRow("SSPUserPropertyMap", c);
         Long enrollmentType = EnrollmentHandler.getEnrollmentType(loginId, policyId);
         if (row == null && enrollmentType != 0L) {
            row = new Row("SSPUserPropertyMap");
            row.set("ENROLLED_TIME", System.currentTimeMillis());
            row.set("USER_LOGIN_ID", loginId);
            row.set("REGISTRATION_STATUS", new Integer(1));
            row.set("ENROLLMENT_TYPE", enrollmentType);
            obj.addRow(row);
         } else if (enrollmentType != 0L) {
            Long enrollmentTypeValue = (Long)row.get("ENROLLMENT_TYPE");
            enrollmentType = enrollmentType | (Long)row.get("ENROLLMENT_TYPE");
            row.set("ENROLLMENT_TYPE", enrollmentType);
            row.set("MODIFIED_TIME", System.currentTimeMillis());
            if (enrollmentTypeValue == 0L) {
               row.set("ENROLLED_TIME", System.currentTimeMillis());
            }

            obj.updateRow(row);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "ProfileBuilder :: updateEnrollStatusDO : Exception - ", (Throwable)var7);
      }
   }

   private static boolean isDuplicateExists(String parentStr, String subStr) {
      String[] strArray = parentStr.split(",");
      List list = Arrays.asList(strArray);
      return list.contains(subStr);
   }

   public static void updateCSVEnrollment(DataObject obj, Long loginId, Long polId, ArrayList methodsChosen) {
      try {
         Long enrollmentType = 0L;
         if (EnrollmentHandler.isUserQExist(loginId) && methodsChosen.contains(IdentityVerifyHandler.SQA_VERIFICATION_ID)) {
            enrollmentType = enrollmentType + 2L;
         }

         if (EnrollmentHandler.isVCSecMailRegistered(loginId) && methodsChosen.contains(IdentityVerifyHandler.CODE_VERIFICATION_ID)) {
            enrollmentType = enrollmentType + 4L;
         }

         if (EnrollmentHandler.isVCSecMobRegistered(loginId) && methodsChosen.contains(IdentityVerifyHandler.CODE_VERIFICATION_ID)) {
            enrollmentType = enrollmentType + 8L;
         }

         if (EnrollmentHandler.isDuoEnrollmentRegistered(loginId) && methodsChosen.contains(IdentityVerifyHandler.DUO_VERIFICATION_ID)) {
            enrollmentType = enrollmentType + 32L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)
            && new MobileAuthenticator()
               .isEnrolled(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID, loginId, polId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 16L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)
            && new MicrosoftAuthenticator()
               .isEnrolled(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, loginId, polId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 16384L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)
            && new ZohoOneAuthenticator()
               .isEnrolled(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, loginId, polId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 65536L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
            && new CustomTOTPAuthenticator()
               .isEnrolled(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, loginId, polId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 262144L;
         }

         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         Row row = obj.getRow("SSPUserPropertyMap", c);
         if (row == null && enrollmentType != 0L) {
            row = new Row("SSPUserPropertyMap");
            row.set("ENROLLED_TIME", System.currentTimeMillis());
            row.set("USER_LOGIN_ID", loginId);
            row.set("REGISTRATION_STATUS", new Integer(1));
            row.set("ENROLLMENT_TYPE", enrollmentType);
            obj.addRow(row);
         } else if (enrollmentType != 0L) {
            Long enrollmentTypeValue = (Long)row.get("ENROLLMENT_TYPE");
            row.set("REGISTRATION_STATUS", new Integer(1));
            enrollmentType = enrollmentType | (Long)row.get("ENROLLMENT_TYPE");
            row.set("ENROLLMENT_TYPE", enrollmentType);
            row.set("MODIFIED_TIME", System.currentTimeMillis());
            if (enrollmentTypeValue == 0L) {
               row.set("ENROLLED_TIME", System.currentTimeMillis());
            }

            obj.updateRow(row);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "ProfileBuilder :: updateCSVEnrollment : Exception - ", (Throwable)var8);
      }
   }
}
