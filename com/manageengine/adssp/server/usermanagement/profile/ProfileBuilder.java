package com.manageengine.adssp.server.usermanagement.profile;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.CustomTOTPAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MicrosoftAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MobileAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.SQAAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMailAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMobileAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.ZohoOneAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.net.InetAddress;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringEscapeUtils;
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
   public static final int[] IMPORT_NAMES_VALUES = new int[]{1, 2, 4, 8, 16, 32, 64, 128, 256};
   public static final String[] IMPORT_NAMES = new String[]{
      "QUESTION", "ANSWER", "MOBILE", "MAIL", "ENROLL_DUO", "GOOGLE_AUTH", "MS_AUTH", "ZOHO_ONEAUTH", "CUSTOM_TOTP"
   };
   private static final String[] COLUMNS = new String[]{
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
   private static final String[] KEYS = new String[]{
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
   private Logger logger;
   private Map<String, String> failedUsers;
   HashMap<String, Long> newWorkgroupUser;
   private Long enrolledUsersCount;
   private Long policyId;
   private Hashtable<String, ArrayList> usersToBeEnrolled;
   private Hashtable enrollmentProperties;
   private boolean isOverWrite;
   private String domainName;
   private String userTableName;
   private ArrayList<String> enrolledUsers;
   private boolean isDuoAuthAPICheckNeeded;
   private DataObject userPropertyMapDataObject;
   private DataObject usersPersonalDataObject;
   private DataObject buildInQuestionsDataObject;
   private DataObject customQuestionsDataObject;
   private DataObject duoEnrollmentDataObject;
   private DataObject sspEnrollmentDetailsDataObject;
   private Locale defaultLocale;
   private boolean isLocalUserEnrollment;

   public ProfileBuilder(
      Long policyId, Hashtable<String, ArrayList> usersToBeEnrolled, boolean isOverWrite, Map<String, String> failedUsers, Hashtable enrollmentProperties
   ) throws DataAccessException {
      this.policyId = policyId;
      this.usersToBeEnrolled = usersToBeEnrolled;
      this.enrollmentProperties = enrollmentProperties;
      this.isOverWrite = isOverWrite;
      this.logger = Logger.getLogger(this.getClass().getName() + "_" + this.hashCode());
      this.enrolledUsersCount = 0L;
      this.failedUsers = failedUsers;
      this.newWorkgroupUser = new HashMap<>();
      this.isLocalUserEnrollment = enrollmentProperties.containsKey("IS_LOCAL_USER_ENROLLMENT")
         && (Boolean)enrollmentProperties.get("IS_LOCAL_USER_ENROLLMENT");
      if (this.isLocalUserEnrollment) {
         this.domainName = "localusers.domain";
      } else {
         this.domainName = CommonUtil.getDomainName(policyId);
         this.userTableName = DomainUtil.getDomainUserTableName(this.domainName);
      }

      this.enrolledUsers = new ArrayList<>();
      this.isDuoAuthAPICheckNeeded = DUOAuthenticator.isAuthAPIConfigured(policyId);
      this.userPropertyMapDataObject = CommonUtil.getPersistenceLite().get("SSPUserPropertyMap", (Criteria)null);
      this.usersPersonalDataObject = CommonUtil.getPersistenceLite().get("ADMPUsersPersonal", (Criteria)null);
      this.buildInQuestionsDataObject = CommonUtil.getPersistenceLite().get("SSPBuildInQAMap", (Criteria)null);
      this.customQuestionsDataObject = CommonUtil.getPersistenceLite().get("SSPCustomQAMap", (Criteria)null);
      this.duoEnrollmentDataObject = CommonUtil.getPersistenceLite().get("SSPDuoAuthenticator", (Criteria)null);
      this.sspEnrollmentDetailsDataObject = CommonUtil.getPersistenceLite().get("SSPEnrollmentDetails", (Criteria)null);
   }

   public void setDefaultLocale(Locale defaultLocale) {
      this.defaultLocale = defaultLocale;
   }

   public Locale getDefaultLocale() {
      return this.defaultLocale;
   }

   public Map<String, String> getFailedUsers() {
      return this.failedUsers;
   }

   public Long getEnrolledUsersCount() {
      return this.enrolledUsersCount;
   }

   public Hashtable<String, ArrayList> getUsersToBeEnrolled() {
      return this.usersToBeEnrolled;
   }

   private void addFailedUser(String samAccountName, String errorMessage, String logMessage) {
      try {
         this.logger.log(Level.INFO, logMessage);
         if (!this.enrolledUsers.contains(samAccountName.toLowerCase())) {
            this.failedUsers.put(samAccountName, errorMessage);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public void buildProfile() {
      buildProfile(this);
   }

   private static void buildProfile(ProfileBuilder profileBuilderInstance) {
      try {
         Long policyId = profileBuilderInstance.policyId;
         Hashtable<String, ArrayList> usersToBeEnrolled = profileBuilderInstance.usersToBeEnrolled;
         String userTableName = profileBuilderInstance.userTableName;
         String domainName = profileBuilderInstance.domainName;
         profileBuilderInstance.enrollmentProperties.put("ENROLLMENT_AUDIT_TYPE_ID", MFAAudit.getMFAAuditTypeId("Enroll"));
         profileBuilderInstance.enrollmentProperties
            .put(
               "ENROLLMENT_AUDIT_MODULE_ID",
               MFAAudit.getMFAEnrollmentModuleId(
                  (String)profileBuilderInstance.enrollmentProperties.get("ENROLL_MODULE_NAME"), MFAAudit.getMFAAccessEndPointID("PRODUCT")
               )
            );
         profileBuilderInstance.enrollmentProperties.put("ENROLLMENT_ACCESS_MODE_ID", MFAAudit.getMFAAccessModeId("Desktop"));
         profileBuilderInstance.enrollmentProperties.put("IP_ADDRESS", InetAddress.getLocalHost().getHostAddress());
         profileBuilderInstance.enrollmentProperties.put("HOST", InetAddress.getLocalHost().getHostName());
         profileBuilderInstance.enrollmentProperties.put("POLICY_NAME", PolicyHandler.getPolicyName(profileBuilderInstance.policyId));
         if (!profileBuilderInstance.enrollmentProperties.containsKey("SCHEDULE_NAME")) {
            profileBuilderInstance.enrollmentProperties.put("SCHEDULE_NAME", "-");
         }

         DataObject staleAccDO = CommonUtil.getPersistenceLite().get("StaleAccountUsers", (Criteria)null);
         ArrayList quesList = SQAAuthenticator.getQuestionDetails(policyId);
         JSONObject needToEnroll = new JSONObject();
         int size = usersToBeEnrolled.size();
         int poolSize = size > 2000 ? 2000 : size;
         String[] str = new String[poolSize];
         Enumeration<ArrayList> usersEnumerator = usersToBeEnrolled.elements();
         ArrayList tempList = new ArrayList();
         JSONArray contactColumnNames = new JSONArray();
         contactColumnNames.put("DENY_DUPLICATE_EMAILID_ENROLLMENT");
         contactColumnNames.put("DENY_DUPLICATE_MOBILENO_ENROLLMENT");
         contactColumnNames.put("SEC_MAIL_MAX_LIMIT");
         contactColumnNames.put("SEC_MOBILE_MAX_LIMIT");
         JSONObject contactColumnData = MFAUtil.getRequiredPCValues(policyId, contactColumnNames, "SSPSecurity");
         boolean isDuplicateMailRestricted = contactColumnData.optBoolean("DENY_DUPLICATE_EMAILID_ENROLLMENT");
         boolean isDuplicateMobileRestricted = contactColumnData.optBoolean("DENY_DUPLICATE_MOBILENO_ENROLLMENT");
         int secMailLimit = contactColumnData.optInt("SEC_MAIL_MAX_LIMIT");

         label429:
         for (int secMobileLimit = contactColumnData.optInt("SEC_MOBILE_MAX_LIMIT"); usersEnumerator.hasMoreElements(); needToEnroll = new JSONObject()) {
            int strIndex = 0;
            DataObject mailDuplicateDO = null;
            DataObject mobileDuplicateDO = null;
            Set<String> enrolledMailData = new HashSet<>();
            Set<String> enrolledMobileData = new HashSet<>();
            List<String> csvMailList = new ArrayList<>();
            List<String> csvMobileList = new ArrayList<>();
            int i = 0;

            while (i < poolSize) {
               ArrayList userPropList = usersEnumerator.nextElement();

               for (int uPL = 0; uPL < userPropList.size(); uPL++) {
                  Hashtable userProp = (Hashtable)userPropList.get(uPL);
                  tempList.add(userProp);
                  if (uPL == 0) {
                     String userName = ((String)userProp.get("NAME")).trim();
                     str[strIndex++] = userName;
                  }

                  String mailId = ((String)userProp.get("MAIL")).trim();
                  String mobileNo = ((String)userProp.get("MOBILE")).trim();
                  if (mailId != null && !mailId.isEmpty() && !"-".equals(mailId) && isDuplicateMailRestricted) {
                     csvMailList.add(mailId);
                  }

                  if (mobileNo != null && !mobileNo.isEmpty() && !"-".equals(mobileNo) && isDuplicateMobileRestricted) {
                     csvMobileList.add(mobileNo);
                  }
               }

               i++;
               continue;

               if (csvMailList.size() > 0) {
                  mailDuplicateDO = UserUtil.fetchVCBulkEnrollmentDO("MAIL", csvMailList);
               }

               if (csvMobileList.size() > 0) {
                  mobileDuplicateDO = UserUtil.fetchVCBulkEnrollmentDO("MOBILE", csvMobileList);
               }

               Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), str, 8, false);
               DataObject accountDO = CommonUtil.getPersistenceLite()
                  .get("AaaLogin", crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false)));
               Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);

               for (int ix = 0; ix < tempList.size(); ix++) {
                  Hashtable enrollProps = (Hashtable)tempList.get(ix);
                  if (profileBuilderInstance.enrollmentProperties.get("ALLOW_PARTIAL_EMPTY") == null
                     || (Boolean)profileBuilderInstance.enrollmentProperties.get("ALLOW_PARTIAL_EMPTY")
                     || enrollProps.get("IS_PARTIAL_EMPTY") == null
                     || !(Boolean)enrollProps.get("IS_PARTIAL_EMPTY")) {
                     String name = ((String)enrollProps.get("NAME")).trim();
                     String que = ((String)enrollProps.get("QUESTION")).trim();
                     String ans = ((String)enrollProps.get("ANSWER")).trim();
                     String mailIdx = ((String)enrollProps.get("MAIL")).trim();
                     String mobileNox = ((String)enrollProps.get("MOBILE")).trim();
                     Boolean needToEnrollDuo = (Boolean)enrollProps.get("ENROLL_DUO");
                     String customTotpSecret = ((String)enrollProps.get("CUSTOM_TOTP")).trim();
                     String googleAuthSecret = ((String)enrollProps.get("GOOGLE_AUTH")).trim();
                     String msAuthSecret = ((String)enrollProps.get("MS_AUTH")).trim();
                     String zohoOneAuthSecret = ((String)enrollProps.get("ZOHO_ONEAUTH")).trim();
                     String hardwareTokenSerialNumber = isHardwareToken ? ((String)enrollProps.get("HARDWARE_TOKEN_SERIAL_NUMBER")).trim() : "-";
                     Long queId = enrollProps.get("QUESTION_ID") == null ? 0L : (Long)enrollProps.get("QUESTION_ID");
                     List<Long> methodsChosen = new ArrayList<>();
                     if ((queId != 0L || que != null && !que.isEmpty() && !"-".equals(que)) && ans != null && !ans.isEmpty() && !"-".equals(ans)) {
                        methodsChosen.add(MFAConfigurationHandler.SQA_VERIFICATION_ID);
                     }

                     if (mailIdx != null && !mailIdx.isEmpty() && !"-".equals(mailIdx)) {
                        if (!isValidMailAddress(mailIdx)) {
                           profileBuilderInstance.addFailedUser(
                              name, "adssp.admin.policies.import_enroll_data.invalid_emailid", "Email ID of the user " + name + " is not valid."
                           );
                           MFAAudit.addMFAEnrollmentAudit(
                              name,
                              profileBuilderInstance.domainName,
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
                              (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
                              MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                              MFAConfigurationHandler.getAuthenticatorDetails()
                                 .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                                 .optString("AUTHENTICATOR_DISPLAY_NAME"),
                              System.currentTimeMillis(),
                              (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
                              (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
                              (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
                              (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
                              0,
                              "adssp.admin.policies.import_enroll_data.invalid_emailid"
                           );
                           continue;
                        }

                        if (!VCMailAuthenticator.isMailFormatAllowed(policyId, mailIdx)) {
                           profileBuilderInstance.addFailedUser(
                              name, "adssp.mfa.enrollment.mail_domain_csv.restricted", "Email ID of the user " + name + " is not in valid format."
                           );
                           MFAAudit.addMFAEnrollmentAudit(
                              name,
                              profileBuilderInstance.domainName,
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
                              (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
                              MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                              MFAConfigurationHandler.getAuthenticatorDetails()
                                 .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                                 .optString("AUTHENTICATOR_DISPLAY_NAME"),
                              System.currentTimeMillis(),
                              (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
                              (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
                              (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
                              (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
                              0,
                              "adssp.mfa.enrollment.mail_domain_csv.restricted"
                           );
                           continue;
                        }

                        boolean isDuplicateMailId = false;
                        if (mailDuplicateDO != null && !mailDuplicateDO.isEmpty()) {
                           Long loginId = getUserLoginId(name, accountDO, profileBuilderInstance);
                           Criteria mailCrit = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "REGISTERED_CONTACT_VALUE"), mailIdx, 0);
                           if (loginId == null) {
                              isDuplicateMailId = mailDuplicateDO.getRow("SSPVerificationCodeEnrollment", mailCrit) != null;
                           } else {
                              Criteria hash = mailCrit.and(Column.getColumn("SSPVerificationCodeEnrollment", "LOGIN_ID"), loginId, 1);
                              isDuplicateMailId = mailDuplicateDO.getRow("SSPVerificationCodeEnrollment", hash) != null;
                           }
                        }

                        if (isDuplicateMailRestricted && enrolledMailData.contains(mailIdx) || isDuplicateMailId) {
                           profileBuilderInstance.addFailedUser(
                              name, "adssp_domain_user_enrollment_ver_code_duplicate_email_id", "Email ID of the user " + name + " is already enrolled."
                           );
                           MFAAudit.addMFAEnrollmentAudit(
                              name,
                              profileBuilderInstance.domainName,
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
                              (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
                              MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                              MFAConfigurationHandler.getAuthenticatorDetails()
                                 .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                                 .optString("AUTHENTICATOR_DISPLAY_NAME"),
                              System.currentTimeMillis(),
                              (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
                              (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
                              (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
                              (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
                              0,
                              "adssp_domain_user_enrollment_ver_code_duplicate_email_id"
                           );
                           continue;
                        }

                        enrolledMailData.add(mailIdx);
                        methodsChosen.add(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
                     }

                     if (mobileNox != null && !mobileNox.isEmpty() && !"-".equals(mobileNox)) {
                        if (!isValidMobileNumber(mobileNox)) {
                           profileBuilderInstance.addFailedUser(
                              name, "adssp.admin.policies.import_enroll_data.invalid_mobile_number", "Mobile Number of the user " + name + " is not valid."
                           );
                           MFAAudit.addMFAEnrollmentAudit(
                              name,
                              profileBuilderInstance.domainName,
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
                              (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
                              MFAConfigurationHandler.SMS_VERIFICATION_ID,
                              MFAConfigurationHandler.getAuthenticatorDetails()
                                 .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                                 .optString("AUTHENTICATOR_DISPLAY_NAME"),
                              System.currentTimeMillis(),
                              (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
                              (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
                              (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
                              (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
                              0,
                              "adssp.admin.policies.import_enroll_data.invalid_mobile_number"
                           );
                           continue;
                        }

                        if (!VCMobileAuthenticator.isMobileFormatAllowed(policyId, mobileNox)) {
                           profileBuilderInstance.addFailedUser(
                              name, "adssp.mfa.enrollment.mobile_format_csv.restricted", "Mobile Number of the user " + name + " is not in the valid format."
                           );
                           MFAAudit.addMFAEnrollmentAudit(
                              name,
                              profileBuilderInstance.domainName,
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
                              (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
                              MFAConfigurationHandler.SMS_VERIFICATION_ID,
                              MFAConfigurationHandler.getAuthenticatorDetails()
                                 .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                                 .optString("AUTHENTICATOR_DISPLAY_NAME"),
                              System.currentTimeMillis(),
                              (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
                              (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
                              (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
                              (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
                              0,
                              "adssp.mfa.enrollment.mobile_format_csv.restricted"
                           );
                           continue;
                        }

                        boolean isDuplicateMobileNo = false;
                        if (mobileDuplicateDO != null && !mobileDuplicateDO.isEmpty()) {
                           Criteria mobileCrit = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "REGISTERED_CONTACT_VALUE"), mobileNox, 0);
                           Long loginId = getUserLoginId(name, accountDO, profileBuilderInstance);
                           if (loginId == null) {
                              isDuplicateMobileNo = mobileDuplicateDO.getRow("SSPVerificationCodeEnrollment", mobileCrit) != null;
                           } else {
                              Criteria var97 = mobileCrit.and(Column.getColumn("SSPVerificationCodeEnrollment", "LOGIN_ID"), loginId, 1);
                              isDuplicateMobileNo = mobileDuplicateDO.getRow("SSPVerificationCodeEnrollment", var97) != null;
                           }
                        }

                        if (isDuplicateMobileRestricted && enrolledMobileData.contains(mobileNox) || isDuplicateMobileNo) {
                           profileBuilderInstance.addFailedUser(
                              name, "adssp_domain_user_enrollment_ver_code_duplicate_mob_num", "Mobile Number of the user " + name + " is already enrolled."
                           );
                           MFAAudit.addMFAEnrollmentAudit(
                              name,
                              profileBuilderInstance.domainName,
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
                              (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
                              MFAConfigurationHandler.SMS_VERIFICATION_ID,
                              MFAConfigurationHandler.getAuthenticatorDetails()
                                 .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                                 .optString("AUTHENTICATOR_DISPLAY_NAME"),
                              System.currentTimeMillis(),
                              (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
                              (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
                              (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
                              (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
                              0,
                              "adssp_domain_user_enrollment_ver_code_duplicate_mob_num"
                           );
                           continue;
                        }

                        enrolledMobileData.add(mobileNox);
                        methodsChosen.add(MFAConfigurationHandler.SMS_VERIFICATION_ID);
                     }

                     if (needToEnrollDuo != null && needToEnrollDuo) {
                        if (profileBuilderInstance.isDuoAuthAPICheckNeeded
                           && !DUOAuthenticator.isDuoAuthApiEnrolled(name, profileBuilderInstance.domainName, profileBuilderInstance.policyId, null)) {
                           profileBuilderInstance.addFailedUser(
                              name,
                              "adssp.admin.policies.import_enroll_data.invalid_duo_security",
                              "Duo Security enrollment is not valid for the user " + name + " in accordance with AuthAPI."
                           );
                           continue;
                        }

                        methodsChosen.add(MFAConfigurationHandler.DUO_VERIFICATION_ID);
                     }

                     if (!StringUtil.isEmpty(customTotpSecret) && !"-".equals(customTotpSecret)) {
                        new JSONObject();
                        JSONObject var86 = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
                        String customTOTPAuthenticatorName = var86.getString("AUTHENTICATOR_NAME");
                        ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                        if (!TOTPUtil.isValidSecretKey(customTotpSecret, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
                           profileBuilderInstance.addFailedUser(
                              name,
                              MessageFormat.format(
                                 rb.getString("adssp.config.quick_enroll.custom_totp_auth.error.invalid_key"),
                                 StringEscapeUtils.escapeHtml4(customTOTPAuthenticatorName)
                              ),
                              "Custom TOTP secret key for the user " + name + " is not valid."
                           );
                           continue;
                        }

                        if (isHardwareToken && !TOTPUtil.isValidHardwareSerialNumber(hardwareTokenSerialNumber)) {
                           profileBuilderInstance.addFailedUser(
                              name,
                              MessageFormat.format(
                                 rb.getString("adssp.config.quick_enroll.custom_totp_auth.error.invalid_serial_number"),
                                 StringEscapeUtils.escapeHtml4(customTOTPAuthenticatorName)
                              ),
                              "Hardware token serial number for the user " + name + " is not valid."
                           );
                           profileBuilderInstance.logger
                              .log(
                                 Level.INFO,
                                 "The length of the of the CustomTOTP Hardware Serial Number is"
                                    + hardwareTokenSerialNumber.length()
                                    + "The excpeted length of Custom TOTP Hardware Serial Number must be greater than 4 and less than 50"
                              );
                           continue;
                        }

                        customTotpSecret = TOTPUtil.parseSecretKey(customTotpSecret).toUpperCase();
                        methodsChosen.add(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
                     }

                     if (!StringUtil.isEmpty(googleAuthSecret) && !"-".equals(googleAuthSecret)) {
                        if (!TOTPUtil.isValidSecretKey(googleAuthSecret, MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)) {
                           profileBuilderInstance.addFailedUser(
                              name,
                              "adssp.config.quick_enroll.google_auth.error.invalid_key",
                              "Google Authenticator secret key for the user " + name + " is not valid."
                           );
                           continue;
                        }

                        googleAuthSecret = TOTPUtil.parseSecretKey(googleAuthSecret).toUpperCase();
                        methodsChosen.add(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
                     }

                     if (!StringUtil.isEmpty(msAuthSecret) && !"-".equals(msAuthSecret)) {
                        if (!TOTPUtil.isValidSecretKey(msAuthSecret, MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)) {
                           profileBuilderInstance.addFailedUser(
                              name,
                              "adssp.config.quick_enroll.ms_auth.error.invalid_key",
                              "Microsoft Authenticator secret key for the user " + name + " is not valid."
                           );
                           continue;
                        }

                        msAuthSecret = TOTPUtil.parseSecretKey(msAuthSecret).toUpperCase();
                        methodsChosen.add(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
                     }

                     if (!StringUtil.isEmpty(zohoOneAuthSecret) && !"-".equals(zohoOneAuthSecret)) {
                        if (!TOTPUtil.isValidSecretKey(zohoOneAuthSecret, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
                           profileBuilderInstance.addFailedUser(
                              name, "adssp.config.quick_enroll.zoho_auth.error.invalid_key", "Zoho OneAuth secret key for the user " + name + " is not valid."
                           );
                           continue;
                        }

                        zohoOneAuthSecret = TOTPUtil.parseSecretKey(zohoOneAuthSecret).toUpperCase();
                        methodsChosen.add(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
                     }

                     if (methodsChosen.isEmpty()) {
                        profileBuilderInstance.addFailedUser(
                           name, "adssp.admin.policies.import_enroll_data.empty_values", "Some of the values are empty : " + name
                        );
                     } else {
                        try {
                           boolean isUserHasPermission = false;
                           Properties props = new Properties();
                           if (!profileBuilderInstance.isLocalUserEnrollment) {
                              DataObject usersDO = DBUtil.getPersistenceLite()
                                 .get(userTableName, new Criteria(Column.getColumn(userTableName, "SAM_ACCOUNT_NAME"), str, 8, false));
                              props = com.adventnet.sym.adsm.common.server.util.UserUtil.getUserProps(usersDO, userTableName, name, COLUMNS, KEYS);
                              isUserHasPermission = isUserPermitted(props, name, staleAccDO, profileBuilderInstance);
                           }

                           if (isUserHasPermission || profileBuilderInstance.isLocalUserEnrollment) {
                              Long loginId = null;
                              if (!profileBuilderInstance.isLocalUserEnrollment) {
                                 Hashtable loginInfo = getUserLoginInfo(name, accountDO, props, profileBuilderInstance);
                                 loginId = (Long)loginInfo.get("loginId");
                              } else {
                                 loginId = getUserLoginId(name, accountDO, profileBuilderInstance);
                                 if (loginId == null) {
                                    Properties prop = new Properties();
                                    prop.put("name", name);

                                    try {
                                       loginId = ADSSPUserHandler.addLocalUser(prop, domainName);
                                       accountDO = DBUtil.getPersistenceLite()
                                          .get("AaaLogin", crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false)));
                                       profileBuilderInstance.newWorkgroupUser.put(name, loginId);
                                    } catch (ADSSPException var50) {
                                       profileBuilderInstance.addFailedUser(
                                          name,
                                          "adssp.admin.policies.import_enroll_data.license_count_exceed",
                                          "License Count Exceeded! User skipped from enrollment : " + name
                                       );
                                       continue;
                                    } catch (Exception var51) {
                                       String errMsg = var51.getMessage();
                                       profileBuilderInstance.addFailedUser(name, errMsg, "User creation failed kindly check your inputs for: " + name);
                                       continue;
                                    }
                                 }
                              }

                              if (loginId == null) {
                                 String errorMessage = profileBuilderInstance.failedUsers.containsKey(name)
                                    ? profileBuilderInstance.failedUsers.get(name)
                                    : "adssp.admin.policies.import_enroll_data.license_count_exceed";
                                 profileBuilderInstance.addFailedUser(name, errorMessage, "User skipped from enrollment : " + name);
                              } else {
                                 Hashtable hash = new Hashtable();
                                 if (queId == 0L && !que.equals("")) {
                                    Long questionId = getBuildInQuestionId(quesList, que);
                                    if (!questionId.equals(0L)) {
                                       queId = questionId;
                                    } else {
                                       hash.put("Que", que);
                                    }
                                 }

                                 hash.put("Answer", ans);
                                 hash.put("QId", queId);
                                 hash.put("LoginId", loginId);
                                 hash.put("samAccName", name);
                                 hash.put("Mobile", mobileNox);
                                 hash.put("MailId", mailIdx);
                                 hash.put("enrollDuo", needToEnrollDuo);
                                 hash.put("customTOTP", customTotpSecret);
                                 hash.put("googleAuth", googleAuthSecret);
                                 hash.put("msAuth", msAuthSecret);
                                 hash.put("zohoOneAuth", zohoOneAuthSecret);
                                 hash.put("hardwareTokenSerialNumber", hardwareTokenSerialNumber);
                                 hash.put("methodsChosen", methodsChosen);
                                 needToEnroll.append(Long.toString(loginId), hash);
                              }
                           }
                        } catch (Exception var52) {
                           String message = var52.getMessage() != null ? var52.getMessage() : "-";
                           profileBuilderInstance.addFailedUser(name, message, message);
                        }
                     }
                  }
               }

               if (needToEnroll.length() != 0 && (secMailLimit != -1 || secMobileLimit != -1)) {
                  ArrayList<String> keysToRemove = new ArrayList<>();
                  boolean isOverWrite = profileBuilderInstance.isOverWrite;

                  for (String key : needToEnroll.keySet()) {
                     JSONArray userEnrollDetails = needToEnroll.optJSONArray(key);
                     JSONArray computedDetails = new JSONArray();
                     Integer mailCount = 0;
                     Integer mobileCount = 0;
                     if (!isOverWrite) {
                        mailCount = UserUtil.getMailMobileData(Long.valueOf(key), "MAIL", false).length();
                        mobileCount = UserUtil.getMailMobileData(Long.valueOf(key), "MOBILE", false).length();
                     }

                     for (int ixx = 0; ixx < userEnrollDetails.length(); ixx++) {
                        Hashtable<String, String> hash = (Hashtable<String, String>)userEnrollDetails.get(ixx);
                        String mailIdxx = hash.get("MailId");
                        String mobile = hash.get("Mobile");
                        String namex = hash.get("samAccName").trim();
                        if (secMailLimit != -1 && !mailIdxx.equals("-") && mailCount = mailCount + 1 > secMailLimit) {
                           profileBuilderInstance.addFailedUser(
                              namex,
                              "adssp.admin.policies.import_enroll_data.secondary_mail_count_exceed",
                              "Secondary email enrollment limit exceeded. User skipped from enrollment. : " + namex
                           );
                           MFAAudit.addMFAEnrollmentAudit(
                              namex,
                              profileBuilderInstance.domainName,
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
                              (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
                              MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                              MFAConfigurationHandler.getAuthenticatorDetails()
                                 .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                                 .optString("AUTHENTICATOR_DISPLAY_NAME"),
                              System.currentTimeMillis(),
                              (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
                              (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
                              (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
                              (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
                              0,
                              "adssp.admin.policies.import_enroll_data.secondary_mail_count_exceed"
                           );
                        } else if (secMobileLimit != -1 && !mobile.equals("-") && mobileCount = mobileCount + 1 > secMobileLimit) {
                           profileBuilderInstance.addFailedUser(
                              namex,
                              "adssp.admin.policies.import_enroll_data.secondary_mobile_count_exceed",
                              "Secondary mobile number enrollment limit exceeded. User skipped from enrollment. : " + namex
                           );
                           MFAAudit.addMFAEnrollmentAudit(
                              namex,
                              profileBuilderInstance.domainName,
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
                              (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
                              (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
                              (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
                              MFAConfigurationHandler.SMS_VERIFICATION_ID,
                              MFAConfigurationHandler.getAuthenticatorDetails()
                                 .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                                 .optString("AUTHENTICATOR_DISPLAY_NAME"),
                              System.currentTimeMillis(),
                              (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
                              (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
                              (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
                              (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
                              0,
                              "adssp.admin.policies.import_enroll_data.secondary_mobile_count_exceed"
                           );
                        } else {
                           computedDetails.put(userEnrollDetails.get(ixx));
                        }
                     }

                     if (!computedDetails.isEmpty()) {
                        needToEnroll.put(key, computedDetails);
                     } else {
                        keysToRemove.add(key);
                     }
                  }

                  for (String key : keysToRemove) {
                     needToEnroll.remove(key);
                  }
               }

               if (needToEnroll.length() != 0) {
                  enrollUsers(needToEnroll, profileBuilderInstance);
               }

               if (profileBuilderInstance.isLocalUserEnrollment) {
                  for (String userName : new ArrayList<>(profileBuilderInstance.failedUsers.keySet())) {
                     if (profileBuilderInstance.newWorkgroupUser.containsKey(userName)) {
                        Table aaaLoginTable = new Table("AaaLogin");
                        SelectQuery failedUserSelectQuery = new SelectQueryImpl(aaaLoginTable);
                        failedUserSelectQuery.addSelectColumn(new Column(null, "*"));
                        Criteria failedUsercrit = new Criteria(
                           Column.getColumn("AaaLogin", "LOGIN_ID"), profileBuilderInstance.newWorkgroupUser.get(userName), 0, false
                        );
                        failedUsercrit = failedUsercrit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
                        failedUserSelectQuery.setCriteria(failedUsercrit);
                        DataObject failedUserAccountDO = DBUtil.getPersistenceLite().get(failedUserSelectQuery);
                        if (!failedUserAccountDO.isEmpty()) {
                           Row failedUserRow = failedUserAccountDO.getFirstRow("AaaLogin");
                           ADSSPUserHandler.deleteADSSPUser((Long)failedUserRow.get("LOGIN_ID"));
                        }
                     }
                  }
               }

               size -= strIndex;
               poolSize = size > 2000 ? 2000 : size;
               str = new String[poolSize];
               tempList = new ArrayList();
               continue label429;
            }
            break;
         }
      } catch (Exception var53) {
         var53.printStackTrace();
      }
   }

   private static void enrollUsers(JSONObject enrollList, ProfileBuilder profileBuilderInstance) {
      try {
         profileBuilderInstance.userPropertyMapDataObject = CommonUtil.getPersistenceLite().get("SSPUserPropertyMap", (Criteria)null);
         profileBuilderInstance.usersPersonalDataObject = CommonUtil.getPersistenceLite().get("ADMPUsersPersonal", (Criteria)null);
         profileBuilderInstance.buildInQuestionsDataObject = CommonUtil.getPersistenceLite().get("SSPBuildInQAMap", (Criteria)null);
         profileBuilderInstance.customQuestionsDataObject = CommonUtil.getPersistenceLite().get("SSPCustomQAMap", (Criteria)null);
         profileBuilderInstance.duoEnrollmentDataObject = CommonUtil.getPersistenceLite().get("SSPDuoAuthenticator", (Criteria)null);
         profileBuilderInstance.sspEnrollmentDetailsDataObject = CommonUtil.getPersistenceLite().get("SSPEnrollmentDetails", (Criteria)null);
         JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
         Iterator keys = enrollList.keys();
         List<Long> loginIds = new ArrayList<>();
         List<Long> methodsChosen = new ArrayList<>();
         boolean isOverWrite = profileBuilderInstance.isOverWrite;
         Long policyId = profileBuilderInstance.policyId;

         while (keys.hasNext()) {
            String key = (String)keys.next();
            JSONArray list = (JSONArray)enrollList.get(key);

            for (int j = 0; j < list.length(); j++) {
               Hashtable hash = (Hashtable)list.get(j);
               Long loginId = (Long)hash.get("LoginId");
               methodsChosen = (List<Long>)hash.get("methodsChosen");
               String sAN = (String)hash.get("samAccName");
               if (isOverWrite && !loginIds.contains(loginId)) {
                  if (hash.containsKey("Answer") && !"-".equals(hash.get("Answer"))) {
                     profileBuilderInstance.buildInQuestionsDataObject
                        .deleteRows("SSPBuildInQAMap", new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), Long.valueOf(key), 0));
                     profileBuilderInstance.customQuestionsDataObject
                        .deleteRows("SSPCustomQAMap", new Criteria(Column.getColumn("SSPCustomQAMap", "USER_LOGIN_ID"), Long.valueOf(key), 0));
                  }

                  if (hash.containsKey("MailId") && !"-".equals(hash.get("MailId"))) {
                     UserUtil.removeMailMobData(loginId, "MAIL", null, true);
                  }

                  if (hash.containsKey("Mobile") && !"-".equals(hash.get("Mobile"))) {
                     UserUtil.removeMailMobData(loginId, "MOBILE", null, true);
                  }
               }

               if (updateEnrollmentDO(hash, profileBuilderInstance)) {
                  loginIds.add(loginId);
                  if (!profileBuilderInstance.enrolledUsers.contains(sAN.toLowerCase())) {
                     profileBuilderInstance.enrolledUsers.add(sAN.toLowerCase());
                     profileBuilderInstance.enrolledUsersCount = profileBuilderInstance.enrolledUsersCount + 1L;
                  }
               }
            }
         }

         CommonUtil.getPersistenceLite().update(profileBuilderInstance.buildInQuestionsDataObject);
         CommonUtil.getPersistenceLite().update(profileBuilderInstance.usersPersonalDataObject);
         CommonUtil.getPersistenceLite().update(profileBuilderInstance.customQuestionsDataObject);
         CommonUtil.getPersistenceLite().update(profileBuilderInstance.duoEnrollmentDataObject);
         CommonUtil.getPersistenceLite().update(profileBuilderInstance.sspEnrollmentDetailsDataObject);

         for (int i = 0; i < loginIds.size(); i++) {
            updateCSVEnrollment(profileBuilderInstance.userPropertyMapDataObject, loginIds.get(i), policyId, methodsChosen);
         }

         CommonUtil.getPersistenceLite().update(profileBuilderInstance.userPropertyMapDataObject);
         String domainName = profileBuilderInstance.domainName;
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(System.currentTimeMillis(), dateFormatMap));
         keyPairValue.put("ipAddress", " ");
         keyPairValue.put("hostName", " ");
         keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
         ArrayList nIds = new ArrayList();
         nIds.add(13L);
         nIds.add(14L);
         nIds.add(19L);
         HashMap<String, List> authenticatorNameHash = new HashMap<>();
         List<String> authDisplayNames = EnrollmentHandler.getAuthenticatorDisplayNames(methodsChosen, policyId);

         for (int i = 0; i < profileBuilderInstance.enrolledUsers.size(); i++) {
            Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginIds.get(i));
            Locale locale;
            if (localeId <= 0L) {
               locale = profileBuilderInstance.getDefaultLocale();
            } else {
               locale = ResourceBundleMgr.getInstance().getLocale(new Long(localeId));
            }

            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
            String lang = locale.toString();
            List authenticatorList = null;
            if (authenticatorNameHash.containsKey(lang)) {
               authenticatorList = authenticatorNameHash.get(lang);
            } else {
               authenticatorList = EnrollmentHandler.getLocalizedAuthenticatorNames(authDisplayNames, rb);
               authenticatorNameHash.put(lang, authenticatorList);
            }

            String authenticatorName = EnrollmentHandler.constructAuthDisplayName(authenticatorList);
            keyPairValue.put("authenticatorName", authenticatorName);
            keyPairValue.put("EnrollmentAction", rb.getString("adssp.admin.policies.adv_policy_config.new_user_enrollment"));
            PolicyNotifications.sendNotification(domainName, profileBuilderInstance.enrolledUsers.get(i), policyId, nIds, keyPairValue);
         }

         JSONObject jsonLog = AuditAPI.getInstance()
            .setBulkAuditProps(
               domainName, profileBuilderInstance.enrolledUsers.toString(), "adssp.congig.enrollment.bulk_enrollment", System.currentTimeMillis()
            );
         jsonLog.put("FAILURE_USERS_LIST", profileBuilderInstance.failedUsers.toString());
         LogForwarderAPI.getInstance().sendMessage(jsonLog);
      } catch (Exception var20) {
         var20.printStackTrace();
      }
   }

   private static void addMFAEnrollmentAudit(
      String name, ProfileBuilder profileBuilderInstance, Long authId, String authConfigName, int statusType, String statusMessage
   ) {
      MFAAudit.addMFAEnrollmentAudit(
         name,
         profileBuilderInstance.domainName,
         (String)profileBuilderInstance.enrollmentProperties.get("INITIATED_BY"),
         (String)profileBuilderInstance.enrollmentProperties.get("INITIATOR_DOMAIN_NAME"),
         (String)profileBuilderInstance.enrollmentProperties.get("POLICY_NAME"),
         (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_TYPE_ID"),
         (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_AUDIT_MODULE_ID"),
         (Integer)profileBuilderInstance.enrollmentProperties.get("ENROLLMENT_ACCESS_MODE_ID"),
         authId,
         authConfigName,
         System.currentTimeMillis(),
         (String)profileBuilderInstance.enrollmentProperties.get("IP_ADDRESS"),
         (String)profileBuilderInstance.enrollmentProperties.get("HOST"),
         (String)profileBuilderInstance.enrollmentProperties.get("USER_AGENT"),
         (String)profileBuilderInstance.enrollmentProperties.get("SCHEDULE_NAME"),
         statusType,
         statusMessage
      );
   }

   private static Boolean updateEnrollmentDO(Hashtable hash, ProfileBuilder profileBuilderInstance) {
      try {
         Long policyId = profileBuilderInstance.policyId;
         boolean isOverwrite = profileBuilderInstance.isOverWrite;
         Long loginId = (Long)hash.get("LoginId");
         Long qId = (Long)hash.get("QId");
         String que = (String)hash.get("Que");
         String ans = (String)hash.get("Answer");
         String mobile = (String)hash.get("Mobile");
         String mailId = (String)hash.get("MailId");
         Boolean enrollDuo = (Boolean)hash.get("enrollDuo");
         String googleAuthSecret = (String)hash.get("googleAuth");
         String msAuthSecret = (String)hash.get("msAuth");
         String zohoOneAuthSecret = (String)hash.get("zohoOneAuth");
         String customTotpSecret = (String)hash.get("customTOTP");
         String hardwareTokenSerialNumber = (String)hash.get("hardwareTokenSerialNumber");
         String name = (String)hash.get("samAccName");
         List<Long> methodsChosen = (List<Long>)hash.get("methodsChosen");
         Criteria userPerCriteria = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         Row row = profileBuilderInstance.usersPersonalDataObject.getRow("ADMPUsersPersonal", userPerCriteria);
         JSONObject contactDetails = UserUtil.getMailMobileData(loginId, false);
         String userMail = contactDetails.optString("EMAIL_ADDRESSES", "");
         String userMobile = contactDetails.optString("MOBILE_NUMBERS", "");
         if (isOverwrite) {
            if (methodsChosen.contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)) {
               UserUtil.setMailMobileStringData(loginId, "MAIL", new JSONArray().put(mailId));
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
               UserUtil.setMailMobileStringData(loginId, "MOBILE", new JSONArray().put(mobile));
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.SMS_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
               Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
               String authenticatorName = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                  .optString("AUTHENTICATOR_NAME", null);
               if (isHardwareToken) {
                  CustomTOTPAuthenticator.addEnrollment(
                     loginId,
                     customTotpSecret,
                     "SSPCustomTOTPEnrollment",
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId),
                     hardwareTokenSerialNumber
                  );
               } else {
                  CustomTOTPAuthenticator.addEnrollment(
                     loginId,
                     customTotpSecret,
                     "SSPCustomTOTPEnrollment",
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId),
                     null
                  );
               }

               addMFAEnrollmentAudit(
                  name, profileBuilderInstance, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, authenticatorName, 1, "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)) {
               TOTPUtil.addEnrollment(loginId, googleAuthSecret, "SSPMobileAuthenticator", MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)) {
               TOTPUtil.addEnrollment(loginId, msAuthSecret, "SSPMicrosoftAuthenticator", MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
               TOTPUtil.addEnrollment(loginId, zohoOneAuthSecret, "SSPZohoOneAuthenticator", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }
         } else {
            if (methodsChosen.contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)) {
               if (isDuplicateExists(userMail, mailId)) {
                  profileBuilderInstance.addFailedUser(
                     name,
                     "adssp.config.quick_enroll.mail_auth.error.user_already_enrolled",
                     "User " + name + "has already enrolled this Mail ID; check 'overwrite' if desired."
                  );
                  addMFAEnrollmentAudit(
                     name,
                     profileBuilderInstance,
                     MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     3,
                     "adssp.config.quick_enroll.mail_auth.error.user_already_enrolled"
                  );
                  return false;
               }

               UserUtil.setMailMobileStringData(loginId, "MAIL", new JSONArray().put(mailId));
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
               if (isDuplicateExists(userMobile, mobile)) {
                  profileBuilderInstance.addFailedUser(
                     name,
                     "adssp.config.quick_enroll.sms_auth.error.user_already_enrolled",
                     "User " + name + "has already enrolled this Mobile number; check 'overwrite' if desired."
                  );
                  addMFAEnrollmentAudit(
                     name,
                     profileBuilderInstance,
                     MFAConfigurationHandler.SMS_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     3,
                     "adssp.config.quick_enroll.sms_auth.error.user_already_enrolled"
                  );
                  return false;
               }

               UserUtil.setMailMobileStringData(loginId, "MOBILE", new JSONArray().put(mobile));
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.SMS_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SMS_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
               Long configId = MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId);
               String authenticatorName = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                  .optString("AUTHENTICATOR_NAME", null);
               boolean isEnrolled = DBUtil.isRowExist(
                  new String[]{"CONFIG_ID", "LOGIN_ID"}, new Long[]{configId, loginId}, new int[]{0, 0}, new boolean[]{true}, "SSPCustomTOTPEnrollment"
               );
               Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
               if (!isEnrolled && isHardwareToken) {
                  CustomTOTPAuthenticator.addEnrollment(
                     loginId,
                     customTotpSecret,
                     "SSPCustomTOTPEnrollment",
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId),
                     hardwareTokenSerialNumber
                  );
                  addMFAEnrollmentAudit(
                     name, profileBuilderInstance, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, authenticatorName, 1, "adssp.common.text.success"
                  );
               } else {
                  if (isEnrolled) {
                     new JSONObject();
                     JSONObject configDeatils = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
                     String customTOTPAuthenticatorName = configDeatils.getString("AUTHENTICATOR_NAME");
                     ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                     profileBuilderInstance.addFailedUser(
                        name,
                        MessageFormat.format(
                           rb.getString("adssp.config.quick_enroll.custom_totp_auth.error.user_already_enrolled"),
                           StringEscapeUtils.escapeHtml4(customTOTPAuthenticatorName)
                        ),
                        "Enrollment had already done for the user" + name
                     );
                     addMFAEnrollmentAudit(
                        name,
                        profileBuilderInstance,
                        MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                        authenticatorName,
                        3,
                        "adssp.config.quick_enroll.custom_totp_auth.error.user_already_enrolled"
                     );
                     return false;
                  }

                  CustomTOTPAuthenticator.addEnrollment(
                     loginId,
                     customTotpSecret,
                     "SSPCustomTOTPEnrollment",
                     MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId),
                     null
                  );
                  addMFAEnrollmentAudit(
                     name, profileBuilderInstance, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, authenticatorName, 1, "adssp.common.text.success"
                  );
               }
            }

            if (methodsChosen.contains(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)) {
               boolean isEnrolled = DBUtil.isRowExist(
                  new String[]{"LOGIN_ID"}, new Long[]{loginId}, new int[]{0}, new boolean[]{true}, "SSPMobileAuthenticator"
               );
               if (isEnrolled) {
                  profileBuilderInstance.addFailedUser(
                     name, "adssp.config.quick_enroll.google_auth.error.user_already_enrolled", "Enrollment had already done for the user : " + name
                  );
                  addMFAEnrollmentAudit(
                     name,
                     profileBuilderInstance,
                     MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     3,
                     "adssp.config.quick_enroll.google_auth.error.user_already_enrolled"
                  );
                  return false;
               }

               TOTPUtil.addEnrollment(loginId, googleAuthSecret, "SSPMobileAuthenticator", MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)) {
               boolean isEnrolled = DBUtil.isRowExist(
                  new String[]{"LOGIN_ID"}, new Long[]{loginId}, new int[]{0}, new boolean[]{true}, "SSPMicrosoftAuthenticator"
               );
               if (isEnrolled) {
                  profileBuilderInstance.addFailedUser(
                     name, "adssp.config.quick_enroll.ms_auth.error.user_already_enrolled", "Enrollment had already done for the user : " + name
                  );
                  addMFAEnrollmentAudit(
                     name,
                     profileBuilderInstance,
                     MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     3,
                     "adssp.config.quick_enroll.ms_auth.error.user_already_enrolled"
                  );
                  return false;
               }

               TOTPUtil.addEnrollment(loginId, msAuthSecret, "SSPMicrosoftAuthenticator", MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            if (methodsChosen.contains(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
               boolean isEnrolled = DBUtil.isRowExist(
                  new String[]{"LOGIN_ID"}, new Long[]{loginId}, new int[]{0}, new boolean[]{true}, "SSPZohoOneAuthenticator"
               );
               if (isEnrolled) {
                  profileBuilderInstance.addFailedUser(
                     name, "adssp.config.quick_enroll.zoho_auth.error.user_already_enrolled", "Enrollment had already done for the user : " + name
                  );
                  addMFAEnrollmentAudit(
                     name,
                     profileBuilderInstance,
                     MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     3,
                     "adssp.config.quick_enroll.zoho_auth.error.user_already_enrolled"
                  );
                  return false;
               }

               TOTPUtil.addEnrollment(loginId, zohoOneAuthSecret, "SSPZohoOneAuthenticator", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }
         }

         if (methodsChosen.contains(MFAConfigurationHandler.SQA_VERIFICATION_ID)) {
            if (qId != 0L) {
               Criteria crit = new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), loginId, 0);
               crit = crit.and(Column.getColumn("SSPBuildInQAMap", "QUESTION_ID"), qId, 0);
               Row r = profileBuilderInstance.buildInQuestionsDataObject.getRow("SSPBuildInQAMap", crit);
               if (r != null) {
                  profileBuilderInstance.addFailedUser(
                     name,
                     "adssp.admin.policies.import_ans.user_already_enrolled",
                     "User " + name + "has already answered this question; check 'overwrite' if desired."
                  );
                  addMFAEnrollmentAudit(
                     name,
                     profileBuilderInstance,
                     MFAConfigurationHandler.SQA_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     3,
                     "adssp.admin.policies.import_ans.user_already_enrolled"
                  );
                  return false;
               }

               r = new Row("SSPBuildInQAMap");
               r.set("USER_LOGIN_ID", loginId);
               r.set("QUESTION_ID", qId);
               SQAAuthenticator.addAnswer(policyId, ans, r);
               profileBuilderInstance.buildInQuestionsDataObject.addRow(r);
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.SQA_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            } else {
               Criteria crit = new Criteria(Column.getColumn("SSPCustomQAMap", "USER_LOGIN_ID"), loginId, 0);
               crit = crit.and(Column.getColumn("SSPCustomQAMap", "QUESTION_TEXT"), que, 0);
               Row r = profileBuilderInstance.customQuestionsDataObject.getRow("SSPCustomQAMap", crit);
               if (r != null) {
                  profileBuilderInstance.addFailedUser(
                     name,
                     "adssp.admin.policies.import_ans.user_already_enrolled",
                     "User " + name + "has already answered this question; check 'overwrite' if desired."
                  );
                  addMFAEnrollmentAudit(
                     name,
                     profileBuilderInstance,
                     MFAConfigurationHandler.SQA_VERIFICATION_ID,
                     MFAConfigurationHandler.getAuthenticatorDetails()
                        .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                        .optString("AUTHENTICATOR_DISPLAY_NAME"),
                     3,
                     "adssp.admin.policies.import_ans.user_already_enrolled"
                  );
                  return false;
               }

               r = new Row("SSPCustomQAMap");
               r.set("USER_LOGIN_ID", loginId);
               r.set("QUESTION_TEXT", que);
               SQAAuthenticator.addAnswer(policyId, ans, r);
               profileBuilderInstance.customQuestionsDataObject.addRow(r);
               addMFAEnrollmentAudit(
                  name,
                  profileBuilderInstance,
                  MFAConfigurationHandler.SQA_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  1,
                  "adssp.common.text.success"
               );
            }

            EnrollmentHandler.register(loginId, MFAConfigurationHandler.SQA_VERIFICATION_ID, profileBuilderInstance.sspEnrollmentDetailsDataObject);
         }

         if (!profileBuilderInstance.isLocalUserEnrollment) {
            profileBuilderInstance.usersPersonalDataObject.updateRow(row);
         }

         if (enrollDuo) {
            boolean enrolledStatus = setEnrolledforDuo(loginId, profileBuilderInstance.duoEnrollmentDataObject, isOverwrite);
            if (!enrolledStatus) {
               profileBuilderInstance.addFailedUser(
                  name, "adssp.config.quick_enroll.duo_security.error.user_already_enrolled", "Enrollment had already done for the user : " + name
               );
            }

            return enrolledStatus;
         } else {
            return true;
         }
      } catch (Exception var30) {
         var30.printStackTrace();
         String message = var30.getMessage();
         if (message == null) {
            message = "-";
         }

         profileBuilderInstance.addFailedUser(hash.get("samAccName").toString(), message, message);
         return false;
      }
   }

   public static boolean isValidMailAddress(String mailId) {
      String mailRegex = "^[a-zA-Z0-9]([\\w\\-\\.\\+\\']*)@([\\w\\-\\.]*)(\\.[a-zA-Z]{2,8}(\\.[a-zA-Z]{2}){0,2})$";
      return mailId.matches(mailRegex);
   }

   public static boolean isValidMobileNumber(String mobile) {
      String mobRegex = ADSSPPersUtil.getSyMParameter("ALLOWED_MOBILE_CHARS");
      if (mobRegex == null) {
         mobRegex = "[0-9+\\(\\)\\- ]+";
      }

      return mobile.matches(mobRegex);
   }

   private static boolean isDuplicateExists(String parentStr, String subStr) {
      String[] strArray = parentStr.split(",");
      List list = Arrays.asList(strArray);
      return list.contains(subStr);
   }

   public static void updateCSVEnrollment(DataObject obj, Long loginId, Long policyId, List<Long> methodsChosen) {
      try {
         Long enrollmentType = 0L;
         if (methodsChosen.contains(MFAConfigurationHandler.SQA_VERIFICATION_ID) && SQAAuthenticator.isUserQuestionExist(loginId)) {
            enrollmentType = enrollmentType + 2L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID) && VCMailAuthenticator.isSecondaryMailRegistered(loginId)) {
            enrollmentType = enrollmentType + 4L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.SMS_VERIFICATION_ID) && VCMobileAuthenticator.isSecondaryMobileRegistered(loginId)) {
            enrollmentType = enrollmentType + 8L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.DUO_VERIFICATION_ID)
            && new DUOAuthenticator()
               .isEnrolled(MFAConfigurationHandler.DUO_VERIFICATION_ID, loginId, policyId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 32L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)
            && new MobileAuthenticator()
               .isEnrolled(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID, loginId, policyId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 16L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)
            && new MicrosoftAuthenticator()
               .isEnrolled(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, loginId, policyId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 16384L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)
            && new ZohoOneAuthenticator()
               .isEnrolled(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, loginId, policyId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 65536L;
         }

         if (methodsChosen.contains(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
            && new CustomTOTPAuthenticator()
               .isEnrolled(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, loginId, policyId, "", "", new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrollmentType = enrollmentType + 262144L;
         }

         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         Row row = obj.getRow("SSPUserPropertyMap", c);
         long currentTime = System.currentTimeMillis();
         if (row == null && enrollmentType != 0L) {
            row = new Row("SSPUserPropertyMap");
            row.set("ENROLLED_TIME", currentTime);
            row.set("MODIFIED_TIME", currentTime);
            row.set("USER_LOGIN_ID", loginId);
            row.set("REGISTRATION_STATUS", 1);
            row.set("ENROLLMENT_TYPE", enrollmentType);
            obj.addRow(row);
         } else if (enrollmentType != 0L) {
            Long enrollmentTypeValue = (Long)row.get("ENROLLMENT_TYPE");
            row.set("REGISTRATION_STATUS", 1);
            enrollmentType = enrollmentType | (Long)row.get("ENROLLMENT_TYPE");
            row.set("ENROLLMENT_TYPE", enrollmentType);
            row.set("MODIFIED_TIME", currentTime);
            if (enrollmentTypeValue == 0L) {
               row.set("ENROLLED_TIME", currentTime);
            }

            obj.updateRow(row);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   private static Boolean isUserPermitted(Properties props, String samAccountName, DataObject staleAccDO, ProfileBuilder profileBuilderInstance) {
      try {
         String userDN = props != null && !props.isEmpty() ? ((String)props.get("distinguishedName")).toLowerCase() : null;
         String objGuid = props != null && !props.isEmpty() ? (String)props.get("objectGuid") : null;
         if (userDN != null) {
            ArrayList groupsDN = GroupUtil.getAllGroupsOfUser(profileBuilderInstance.domainName, objGuid, (String)props.get("primaryGroupID"));
            Hashtable hash = PolicyHandler.checkUserPermission(profileBuilderInstance.domainName, userDN, groupsDN);
            if ((Boolean)hash.get("status") && hash.get("policyId").equals(profileBuilderInstance.policyId)) {
               if (PolicyHandler.isAccountRestricted(staleAccDO, objGuid)) {
                  profileBuilderInstance.addFailedUser(
                     samAccountName,
                     "adssp.admin.policies.import_enroll_data.restricted_account",
                     "User " + samAccountName + " is not permitted to enroll! Reason : Restricted from Product"
                  );
                  return false;
               }

               if (props.get("accountExpires") != null && UserUtil.isUserAccountExpired(Long.parseLong((String)props.get("accountExpires")))) {
                  profileBuilderInstance.addFailedUser(
                     samAccountName,
                     "adssp.admin.policies.import_enroll_data.account_expired",
                     "User " + samAccountName + " is not permitted to enroll! Reason : Expired from AD"
                  );
                  return false;
               }

               if (props.get("userAccountControl") != null && UserUtil.isUserAccountDisabled(Long.parseLong((String)props.get("userAccountControl")))) {
                  profileBuilderInstance.addFailedUser(
                     samAccountName,
                     "adssp.admin.policies.import_enroll_data.account_disabled",
                     "User " + samAccountName + " is not permitted to enroll! Reason : Disabled from AD"
                  );
                  return false;
               }

               return true;
            }
         }

         profileBuilderInstance.addFailedUser(
            samAccountName,
            "adssp.admin.policies.import_ans.user_might_not_belong_policy",
            "User " + samAccountName + " is not permitted to enroll! Reason : not in domain or user not under selected policy"
         );
      } catch (Exception var8) {
         var8.printStackTrace();
         profileBuilderInstance.addFailedUser(samAccountName, var8.getMessage(), var8.getMessage());
      }

      return false;
   }

   private static synchronized Hashtable getUserLoginInfo(String sAN, DataObject accountDO, Properties props, ProfileBuilder profileBuilderInstance) {
      Long userLoginId = null;
      Hashtable userLoginInfo = new Hashtable();
      Boolean isLicensed = true;

      try {
         userLoginId = getUserLoginId(sAN, accountDO, profileBuilderInstance);
         if (userLoginId == null) {
            try {
               LicenseUtil.isUserCountExceeded();
            } catch (Exception var8) {
               throw new ADSSPException("adssp.exception.java.license.license_exceeded_contact_admin");
            }

            userLoginId = ADSSPUserHandler.addDomainUser(props, profileBuilderInstance.domainName);
            isLicensed = false;
            Row r = new Row("AaaLogin");
            r.set("LOGIN_ID", userLoginId);
            r.set("USER_ID", userLoginId);
            r.set("NAME", sAN);
            r.set("DOMAINNAME", profileBuilderInstance.domainName);
            accountDO.addRow(r);
         } else {
            profileBuilderInstance.logger.log(Level.INFO, "User Name already exist, updating it : " + sAN);
         }

         userLoginInfo.put("loginId", userLoginId);
         userLoginInfo.put("isLicensed", isLicensed);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return userLoginInfo;
   }

   private static Long getUserLoginId(String sAN, DataObject accountDO, ProfileBuilder profileBuilderInstance) {
      Long userLoginId = null;

      try {
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), sAN, 0, false);
         c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), profileBuilderInstance.domainName, 0, false));
         Row r = accountDO.getRow("AaaLogin", c);
         userLoginId = r == null ? null : (Long)r.get("LOGIN_ID");
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return userLoginId;
   }

   private static Long getBuildInQuestionId(ArrayList questions, String question) {
      Long questionId = 0L;

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

         for (int i = 0; i < questions.size(); i++) {
            JSONObject questionDetails = (JSONObject)questions.get(i);
            if (rb.getString(questionDetails.optString("QUESTION_TEXT", null)).equalsIgnoreCase(question)
               || questionDetails.optString("QUESTION_TEXT", null).equalsIgnoreCase(question)) {
               return questionDetails.getLong("QUESTION_ID");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return questionId;
   }

   public static boolean setEnrolledforDuo(Long loginId, DataObject dataObject, boolean shouldOverwriteEnrollment) {
      try {
         Long time = System.currentTimeMillis();
         Criteria c = new Criteria(Column.getColumn("SSPDuoAuthenticator", "USER_LOGIN_ID"), loginId, 0);
         Row row = dataObject.getRow("SSPDuoAuthenticator", c);
         if (row == null) {
            row = new Row("SSPDuoAuthenticator");
            row.set("ENROLLED_TIME", time);
            row.set("USER_LOGIN_ID", loginId);
            dataObject.addRow(row);
            return true;
         }

         if (shouldOverwriteEnrollment) {
            row.set("MODIFIED_TIME", time);
            dataObject.updateRow(row);
            return true;
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return false;
   }
}
