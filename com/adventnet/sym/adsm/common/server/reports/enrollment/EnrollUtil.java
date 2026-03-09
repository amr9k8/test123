package com.adventnet.sym.adsm.common.server.reports.enrollment;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.ProviderHandler;
import com.adventnet.sym.adsm.common.server.reports.AuditReportHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DBUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.mobile.pushnotification.PushNotificationConstants;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.sqa.SecurityQAReportHandler;
import com.manageengine.adssp.server.usermanagement.profile.ProfileBuilder;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.UserAccountControlUtil;
import java.io.File;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class EnrollUtil implements PushNotificationConstants {
   public static final String PUSH_REG_REPORT_ID = "115";
   public static final String ENROLL_REPORT_ID = "104";
   public static final String NON_ENROLL_REPORT_ID = "105";
   private static Logger logger = Logger.getLogger(EnrollUtil.class.getName());
   public static final long SQA_ENROLLED = 2L;
   public static final long VC_SEC_EMAIL_ENROLLED = 4L;
   public static final long VC_SEC_MOBILE_ENROLLED = 8L;
   public static final long GA_ENROLLED = 16L;
   public static final long DUO_ENROLLED = 32L;
   public static final long RSA_ENROLLED = 64L;
   public static final long RADIUS_ENROLLED = 128L;
   public static final long PN_ENROLLED = 256L;
   public static final long FP_ENROLLED = 512L;
   public static final long QR_ENROLLED = 1024L;
   public static final long TOTP_ENROLLED = 2048L;
   public static final long SAML_IDP_ENROLLED = 4096L;
   public static final long AD_QUES_ENROLLED = 8192L;
   public static final long MS_AUTH_ENROLLED = 16384L;
   public static final long YK_AUTH_ENROLLED = 32768L;
   public static final long ZOHO_ONE_AUTH_ENROLLED = 65536L;
   public static final long SCA_ENROLLED = 131072L;
   public static final long CUSTOM_TOTP_AUTH_ENROLLED = 262144L;
   public static final long AZURE_NPS_MFA_ENROLLED = 524288L;
   public static final long FIDO_AUTH_ENROLLED = 1048576L;
   public static final long ALL_ENROLLMENT_TYPES = 2097152L;
   public static final long[] ENROLLMENT_TYPE_IDS = new long[]{
      2L, 4L, 8L, 16L, 32L, 64L, 128L, 256L, 512L, 1024L, 2048L, 4096L, 8192L, 16384L, 32768L, 65536L, 131072L, 262144L, 524288L, 1048576L
   };
   public static final String[] DISENROLL_ATTRIBUTES = new String[]{"SAM_ACCOUNT_NAME", "MOBILE_NUMBER", "E_MAIL"};
   public static final int[] ACCOUNT_ENABLED_UAC_VALS = new int[]{512, 66048};
   public static final long[] ACCOUNT_NEVER_EXPIRES_VALS = new long[]{0L, Long.MAX_VALUE};
   public static JSONObject disenrollSampleData = null;

   public static SelectQuery getSQForEnrolledUsers(String usersTable, Hashtable reportData) {
      String domainName = (String)reportData.get("DOMAIN_NAME");
      String searchString = (String)reportData.get("SEARCH_STRING");
      ArrayList ouList = (ArrayList)reportData.get("OU_LIST");
      Long selectedEnrollmentTypes = (Long)reportData.get("SELECTED_ENROLLMENT_TYPES");
      SelectQuery sq = new SelectQueryImpl(Table.getTable("SSPUserPropertyMap"));
      sq.addJoin(new Join(Table.getTable("SSPUserPropertyMap"), Table.getTable("AaaLogin"), new String[]{"USER_LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
      sq.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
      Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
      String sortColumn = (String)reportData.get("SORT_COLUMN");
      if (sortColumn != null && (sortColumn.equals("EMAIL_ADDRESSES") || sortColumn.equals("MOBILE_NUMBERS"))
         || searchString != null && (searchString.contains("EMAIL_ADDRESSES") || searchString.contains("MOBILE_NUMBERS"))) {
         sq.addJoin(
            new Join(
               Table.getTable("AaaLogin"),
               Table.getTable("SSPVerificationCodeEnrollment", "SECONDARY_MAIL_TABLE"),
               new String[]{"LOGIN_ID"},
               new String[]{"LOGIN_ID"},
               1
            )
         );
         sq.addJoin(
            new Join(
               Table.getTable("AaaLogin"),
               Table.getTable("SSPVerificationCodeEnrollment", "SECONDARY_MOBILE_TABLE"),
               new String[]{"LOGIN_ID"},
               new String[]{"LOGIN_ID"},
               1
            )
         );
      }

      if (!ouList.isEmpty()) {
         JSONArray ouArray = new JSONArray(ouList);
         crit = crit.and(OUUtil.getOUCriteria(usersTable, ouArray, true));
      }

      if (searchString != null && !searchString.equals("")) {
         if ("QUESTION_TEXT".equals(searchString.substring(0, searchString.indexOf("=")))) {
            sq.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable("SSPBuildInQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1));
            sq.addJoin(
               new Join(Table.getTable("SSPBuildInQAMap"), Table.getTable("SSPSecretQues"), new String[]{"QUESTION_ID"}, new String[]{"QUESTION_ID"}, 1)
            );
            sq.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable("SSPCustomQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1));
            Criteria searchCrit = getSearchCriteria("SSPSecretQues", searchString);
            searchCrit = searchCrit.or(getSearchCriteria("SSPCustomQAMap", searchString));
            String[] split = searchString.split("=", 2);
            searchCrit = searchCrit.or(SecurityQAReportHandler.getDefaultQuestionsCriteria(split[1]));
            searchString = searchString.replaceFirst("QUESTION_TEXT", "SAM_ACCOUNT_NAME");
            searchCrit = searchCrit.or(getSearchCriteria(usersTable, searchString));
            crit = crit.and(searchCrit);
         } else {
            crit = crit.and(getSearchCriteria(usersTable, searchString));
         }
      }

      crit = crit.and(getAllStatusSelectedEnrollmentTypesCrit(selectedEnrollmentTypes, reportData));
      if (reportData.get("disenrollTechnicianID") != null) {
         crit = crit.and(Column.getColumn("AaaLogin", "LOGIN_ID"), new Object[]{reportData.get("disenrollTechnicianID")}, 9, false);
      }

      sq.setCriteria(crit);
      return sq;
   }

   public static Criteria getAllStatusSelectedEnrollmentTypesCrit(Long selectedEnrollmentTypes, Hashtable reportData) {
      boolean selectFullyEnrolledUsers = reportData.get("SELECT_FULLY_ENROLLED_USERS") != null ? (Boolean)reportData.get("SELECT_FULLY_ENROLLED_USERS") : false;
      boolean selectPartiallyEnrolledUsers = reportData.get("SELECT_PARTIALLY_ENROLLED_USERS") != null
         ? (Boolean)reportData.get("SELECT_PARTIALLY_ENROLLED_USERS")
         : false;
      if (!selectFullyEnrolledUsers && !selectPartiallyEnrolledUsers) {
         selectPartiallyEnrolledUsers = true;
         selectFullyEnrolledUsers = true;
      }

      if (selectedEnrollmentTypes == null || selectedEnrollmentTypes <= 0L) {
         selectedEnrollmentTypes = 2097152L;
      }

      Criteria finalCriteria = null;
      if (selectFullyEnrolledUsers && selectPartiallyEnrolledUsers) {
         finalCriteria = getCriteriaForEnrolledUsers();
      } else if (selectPartiallyEnrolledUsers) {
         finalCriteria = getCriteriaForPartiallyEnrolledUsers();
      } else {
         finalCriteria = getCriteriaForFullyEnrolledUsers();
      }

      return getSelectedEnrollmentTypesCrit(selectedEnrollmentTypes).and(finalCriteria);
   }

   public static Criteria getCriteriaForEnrolledUsers() {
      return new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 1, 0);
   }

   public static Criteria getCriteriaForFullyEnrolledUsers() {
      return getCriteriaForEnrolledUsers().and(new Criteria(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"), 0, 0));
   }

   public static Criteria getCriteriaForPartiallyEnrolledUsers() {
      return getCriteriaForEnrolledUsers().and(new Criteria(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"), 1, 0));
   }

   public static SelectQuery getSQForPushRegisteredDevices(String usersTable, Hashtable reportData) {
      String domainName = (String)reportData.get("DOMAIN_NAME");
      String searchString = (String)reportData.get("SEARCH_STRING");
      ArrayList ouList = (ArrayList)reportData.get("OU_LIST");
      String filter = (String)reportData.get("FILTER");
      SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ADSMobileRegistration"));
      sQuery.addJoin(new Join(Table.getTable("ADSMobileRegistration"), Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
      if (domainName != null) {
         sQuery.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
      }

      sQuery.addJoin(
         new Join(Table.getTable("ADSMobileRegistration"), Table.getTable("ADSMobileApplications"), new String[]{"MAPP_ID"}, new String[]{"MAPP_ID"}, 2)
      );
      Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
      if (!ouList.isEmpty()) {
         JSONArray ouArray = new JSONArray(ouList);
         crit = crit.and(OUUtil.getOUCriteria(usersTable, ouArray, true));
      }

      if (filter != null && !filter.equals("") && filter.equalsIgnoreCase("Android")) {
         crit = crit.and(new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_ID"), 1, 0, false));
      } else if (filter != null && !filter.equals("") && filter.equalsIgnoreCase("IOS")) {
         crit = crit.and(new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_ID"), 2, 0, false));
      }

      if (searchString != null && !searchString.equals("")) {
         crit = crit.and(getSearchCriteria(usersTable, searchString));
      }

      sQuery.setCriteria(crit);
      return sQuery;
   }

   public static SelectQuery getSQForNonEnrolledUsers(String usersTableName, Hashtable reportData) {
      if (!CommonUtil.isMySQL4()) {
         return EnrollMssqlUtil.getSQForNonEnrolledUsers(usersTableName, reportData);
      } else {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String searchString = (String)reportData.get("SEARCH_STRING");
         ArrayList ouList = (ArrayList)reportData.get("OU_LIST");
         ArrayList groupList = (ArrayList)reportData.get("GROUP_LIST");
         boolean showNotified = (Boolean)reportData.get("SHOW_NOTIFIED");
         Object inherit = reportData.get("INHERIT_CHILD_OUS");
         boolean inheritChildOUs = inherit == null || (Boolean)inherit;
         Table usersTable = Table.getTable(usersTableName);
         SelectQuery sq = new SelectQueryImpl(usersTable);
         if (showNotified) {
            Join join = new Join(usersTable, Table.getTable("SSPEnrollDeliveryStatus"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
            sq.addJoin(join);
         }

         String[] users = getEnrolledUsers(domainName);
         String[] staleUsers = getStaleUsers(usersTableName);
         Criteria crit = new Criteria(Column.getColumn(usersTableName, "SAM_ACCOUNT_NAME"), users, 9, false);
         crit = crit.and(new Criteria(Column.getColumn(usersTableName, "OBJECT_GUID"), staleUsers, 9));
         crit = crit.and(UserAccountControlUtil.getCriteriaForEnabledUsers(usersTableName));
         crit = crit.and(UserAccountControlUtil.getCriteriaForUnExpiredUsers(usersTableName));
         Criteria ouGroupCriteria = null;
         if (ouList != null && !ouList.isEmpty()) {
            JSONArray ouArray = new JSONArray(ouList);
            ouGroupCriteria = OUUtil.getOUCriteria(usersTableName, ouArray, inheritChildOUs);
         }

         try {
            if (groupList != null) {
               Join enrollGroupJoin = new Join(
                  usersTable, Table.getTable("ADSMGroupMembers"), new String[]{"OBJECT_GUID"}, new String[]{"GROUP_MEMBER_OBJECTGUID"}, 1
               );
               sq.addJoin(enrollGroupJoin);
               Criteria crit1 = new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "DISTINGUISHED_NAME"), groupList.toArray(), 8);
               ArrayList primaryGroupId = new ArrayList();
               ArrayList objectGUIDList = new ArrayList();
               DataObject obj = CommonUtil.getPersistence().get("ADSMGroupGeneralDetails", crit1);
               if (!obj.isEmpty()) {
                  Iterator it = obj.getRows("ADSMGroupGeneralDetails");

                  while (it.hasNext()) {
                     Row r = (Row)it.next();
                     String SID = (String)r.get("SID_STRING");
                     objectGUIDList.add((String)r.get("OBJECT_GUID"));
                     String value = SID.substring(SID.lastIndexOf(45) + 1);
                     primaryGroupId.add(value);
                  }
               }

               Criteria c = new Criteria(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"), objectGUIDList.toArray(), 8);
               c = c.or(new Criteria(Column.getColumn(usersTableName, "PRIMARY_GROUP_ID"), primaryGroupId.toArray(), 8));
               if (ouGroupCriteria != null) {
                  ouGroupCriteria = ouGroupCriteria.or(c);
               } else {
                  ouGroupCriteria = c;
               }
            }
         } catch (Exception var24) {
            var24.printStackTrace();
         }

         if (ouGroupCriteria != null) {
            crit = crit.and(ouGroupCriteria);
         }

         if (searchString != null && !searchString.equals("")) {
            crit = crit.and(getSearchCriteria(usersTableName, searchString));
         }

         sq.setCriteria(crit);
         return sq;
      }
   }

   public static Criteria getSearchCriteria(String usersTable, String searchString) {
      Criteria searchCrit = null;
      String[] splittedStr = searchString.split(Pattern.quote("||"));

      for (String param : splittedStr) {
         String[] arr = param.split("=", 2);
         String searchColumn = arr[0];
         Criteria crit = null;
         if ("EMAIL_ADDRESSES".equals(arr[0])) {
            crit = new Criteria(
               Column.getColumn("SECONDARY_MAIL_TABLE", "REGISTERED_CONTACT_VALUE"), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false
            );
            crit = crit.or(new Criteria(Column.getColumn(usersTable, "E_MAIL"), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false));
         } else if ("MOBILE_NUMBERS".equals(arr[0])) {
            crit = new Criteria(
               Column.getColumn("SECONDARY_MOBILE_TABLE", "REGISTERED_CONTACT_VALUE"), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false
            );
            crit = crit.or(new Criteria(Column.getColumn(usersTable, "MOBILE_NUMBER"), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false));
         } else {
            crit = new Criteria(Column.getColumn(usersTable, searchColumn), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false);
         }

         if (searchCrit != null) {
            searchCrit = searchCrit.and(crit);
         } else {
            searchCrit = crit;
         }
      }

      return searchCrit;
   }

   public static Criteria getSelectedEnrollmentTypesCrit(Long selectedEnrollTypes) {
      Criteria crit = null;

      try {
         for (long typeId : ENROLLMENT_TYPE_IDS) {
            if ((typeId & selectedEnrollTypes) == typeId) {
               if (crit == null) {
                  crit = getenrollmentTypeCrit(typeId);
               } else {
                  crit = crit.or(getenrollmentTypeCrit(typeId));
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return crit;
   }

   public static Criteria getenrollmentTypeCrit(long selEnrollmentType) {
      Criteria enrollmentTypeCrit = null;

      try {
         Column enrollmentType = Column.createFunction(
            "AND_OPERATOR", new Object[]{Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"), selEnrollmentType}
         );
         enrollmentType.setType(-5);
         enrollmentTypeCrit = new Criteria(enrollmentType, selEnrollmentType, 0);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return enrollmentTypeCrit;
   }

   public static String[] getEnrolledUsers(String domainName) {
      String[] users = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), new Integer(1), 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"), new Integer(1), 1));
         sq.setCriteria(crit);
         sq.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         sq.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         sq.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2));
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         logger.log(Level.INFO, "getEnrolledUsers method called");
         dataSet = relApi.executeQuery(sq, connection);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            ArrayList list = new ArrayList();
            Iterator it = obj.getRows("AaaLogin");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               list.add((String)r.get("NAME"));
            }

            users = list.toArray(new String[list.size()]);
            logger.log(Level.INFO, "getEnrolledUsers method ends with count :: " + list.size());
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      if (users == null) {
         users = new String[]{""};
      }

      return users;
   }

   public static String[] getStaleUsers(String usersTable) {
      String[] staleusers = null;
      ArrayList staleList = new ArrayList();

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("StaleAccountUsers"));
         Join j = new Join(Table.getTable("StaleAccountUsers"), Table.getTable(usersTable), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         sq.addSelectColumn(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(usersTable, "OBJECT_GUID"));
         sq.addJoin(j);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(usersTable);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               staleList.add((String)r.get("OBJECT_GUID"));
            }
         }

         staleusers = staleList.toArray(new String[staleList.size()]);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      if (staleusers == null) {
         staleusers = new String[]{""};
      }

      return staleusers;
   }

   public static Hashtable enrollFromCSV(Hashtable props) {
      Integer importColumn = 2;
      Boolean overWrite = false;
      Long policyId = 0L;
      Long queId = 0L;
      Hashtable impColhash = null;
      File file = null;
      Hashtable returnHash = new Hashtable();

      try {
         ArrayList policyIds = (ArrayList)props.get("SCHEDULED_POLICY_IDS");
         policyId = (Long)policyIds.get(0);
         importColumn = ((Long)props.get("IMPORT_COLUMNS")).intValue();
         file = (File)props.get("CSV_FILE");
         overWrite = (Boolean)props.get("OVERWRITE");
         impColhash = ProviderHandler.getImportColumn(importColumn);
         if (!(Boolean)impColhash.get("question")) {
            queId = (Long)props.get("QUESTION_ID");
         }

         Boolean needToEnrollDuo = AuditReportHandler.isFilterEnabled(16L, importColumn.intValue());
         Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
         if (isHardwareToken && (Boolean)impColhash.get("customtotp secret key")) {
            impColhash.put("customtotp hardware serial number", true);
         }

         int hIndex = getHeaderIndex(impColhash);
         String encodingFormat = (String)props.get("FILE_ENCODING");
         Hashtable csvHeaderList = ReportUtil.getListFromCSV(file, encodingFormat);
         if (csvHeaderList == null || csvHeaderList.size() == 0) {
            logger.log(Level.INFO, "Enrollment Failed  : Specified file is not found or no users found");
            returnHash.put("statusMessage", "CSV Enrollment Failed.");
            return returnHash;
         }

         ArrayList<Vector> list = (ArrayList<Vector>)csvHeaderList.get("CsvList");
         Vector headerVector = (Vector)csvHeaderList.get("HeaderVector");
         Hashtable indexing = getHeaderIndex(list, hIndex, headerVector, impColhash);
         int sANPos = (Integer)indexing.get("sANPos");
         int quePos = (Integer)indexing.get("quePos");
         int ansPos = (Integer)indexing.get("ansPos");
         int mobilePos = (Integer)indexing.get("mobilePos");
         int mailPos = (Integer)indexing.get("mailPos");
         int googleAuthPos = (Integer)indexing.get("googleAuthPos");
         int msAuthPos = (Integer)indexing.get("msAuthPos");
         int zohoOneAuthPos = (Integer)indexing.get("zohoOneAuthPos");
         int customTotpPos = (Integer)indexing.get("customTotpPos");
         int customTotpHardwareSerialNoPos = (Integer)indexing.get("customTotpHardwareSerialNoPos");
         String names = PolicyHandler.isLocalUserPolicyID(policyId) ? "localusers.domain" : APCUtil.getDomainName(policyId);
         String dName = !com.manageengine.adssp.server.util.CommonUtil.isLocalUserDomain(names) ? new JSONObject(names).optString("DOMAIN_NAME", null) : names;
         boolean delPre = overWrite != null && overWrite;
         int mismatch = 0;
         new ArrayList();
         ArrayList failure = new ArrayList();
         Hashtable<String, ArrayList> usersToBeEnrolled = new Hashtable<>();

         for (Vector vector : list) {
            int fields = vector.size();
            if (fields != hIndex) {
               failure.add((String)vector.get(sANPos));
               mismatch++;
            } else {
               Hashtable hash = new Hashtable();
               hash.put("NAME", (String)vector.get(sANPos));
               hash.put("QUESTION", impColhash.get("question") ? (String)vector.get(quePos) : "-");
               hash.put("QUESTION_ID", queId);
               hash.put("ANSWER", ansPos != -1 ? (String)vector.get(ansPos) : "-");
               hash.put("MOBILE", mobilePos != -1 ? (String)vector.get(mobilePos) : "-");
               hash.put("MAIL", mailPos != -1 ? (String)vector.get(mailPos) : "-");
               hash.put("DOMAIN_NAME", dName);
               hash.put("ENROLL_DUO", needToEnrollDuo);
               hash.put("GOOGLE_AUTH", googleAuthPos != -1 ? (String)vector.get(googleAuthPos) : "-");
               hash.put("MS_AUTH", msAuthPos != -1 ? (String)vector.get(msAuthPos) : "-");
               hash.put("ZOHO_ONEAUTH", zohoOneAuthPos != -1 ? (String)vector.get(zohoOneAuthPos) : "-");
               hash.put("CUSTOM_TOTP", customTotpPos != -1 ? (String)vector.get(customTotpPos) : "-");
               hash.put("HARDWARE_TOKEN_SERIAL_NUMBER", customTotpHardwareSerialNoPos != -1 ? (String)vector.get(customTotpHardwareSerialNoPos) : "-");
               ArrayList userEnrollmentDataList = new ArrayList();
               if (usersToBeEnrolled.containsKey((String)vector.get(sANPos))) {
                  userEnrollmentDataList = usersToBeEnrolled.get((String)vector.get(sANPos));
               }

               userEnrollmentDataList.add(hash);
               usersToBeEnrolled.put((String)vector.get(sANPos), userEnrollmentDataList);
            }
         }

         Map<String, String> failedUsers = new HashMap<>();
         Hashtable enrollProperties = new Hashtable();
         if (props.get("LOGIN_ID") != null) {
            Hashtable userDetails = ADSSPUserHandler.getUser((Long)props.get("LOGIN_ID"));
            enrollProperties.put("INITIATED_BY", (String)userDetails.get("NAME"));
            enrollProperties.put("INITIATOR_DOMAIN_NAME", (String)userDetails.get("DOMAIN_NAME"));
         } else {
            enrollProperties.put("INITIATED_BY", TechnicianUtil.getDefaultAdminName());
            enrollProperties.put("INITIATOR_DOMAIN_NAME", "ADSelfService Plus Authentication");
         }

         enrollProperties.put("ENROLL_MODULE_NAME", "ADMIN_AUTO_ENROLLMENT_CSV");
         enrollProperties.put("USER_AGENT", MFAAudit.getSystemBasedUserAgentVal());
         enrollProperties.put("SCHEDULE_NAME", props.get("SCHEDULE_NAME"));
         enrollProperties.put("IS_LOCAL_USER_ENROLLMENT", PolicyHandler.isLocalUserPolicyID(policyId));
         ProfileBuilder profileBuilder = new ProfileBuilder(policyId, usersToBeEnrolled, delPre, failedUsers, enrollProperties);
         Long id = (Long)props.get("LOGIN_ID");
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(id);
         Locale locale = ResourceBundleMgr.getInstance().getLocale(new Long(localeId));
         profileBuilder.setDefaultLocale(locale);
         profileBuilder.buildProfile();
      } catch (Exception var40) {
         returnHash.put("statusMessage", var40.getMessage());
         var40.printStackTrace();
      }

      return returnHash;
   }

   private static int getHeaderIndex(Hashtable hash) {
      int i = 1;
      Enumeration e = hash.elements();

      while (e.hasMoreElements()) {
         Boolean bool = (Boolean)e.nextElement();
         if (bool) {
            i++;
         }
      }

      return i;
   }

   private static Hashtable getHeaderIndex(ArrayList<Vector> list, int hIndex, Vector headerVector, Hashtable impColHash) throws Exception {
      Hashtable indexing = new Hashtable();

      try {
         int sANPos = -1;
         int quePos = -1;
         int ansPos = -1;
         int mobilePos = -1;
         int mailPos = -1;
         int googleAuthPos = -1;
         int msAuthPos = -1;
         int zohoOneAuthPos = -1;
         int customTotpPos = -1;
         int customTotpHardwareSerialNoPos = -1;
         if (list.size() == 0) {
            throw new Exception("adssp.admin.policies.import_ans.file_no_content");
         } else if (headerVector.size() == 0) {
            throw new Exception("adssp.admin.policies.import_ans.provide_header");
         } else if (hIndex != headerVector.size()) {
            throw new Exception("adssp.admin.policies.import_ans.mismatch_option");
         } else {
            int allField = 0;

            for (int j = 0; j < hIndex; j++) {
               String key = (String)headerVector.get(j);
               if (!key.equalsIgnoreCase("samaccountname") && (impColHash.get(key.toLowerCase()) == null || !(Boolean)impColHash.get(key.toLowerCase()))) {
                  throw new Exception("adssp.admin.policies.import_ans.mismatch_option");
               }

               if (key.equalsIgnoreCase("samaccountname") && sANPos == -1) {
                  sANPos = j;
                  allField++;
               } else if (key.equalsIgnoreCase("question") && quePos == -1) {
                  quePos = j;
                  allField++;
               } else if (key.equalsIgnoreCase("answer") && ansPos == -1) {
                  ansPos = j;
                  allField++;
               } else if (key.equalsIgnoreCase("mobile") && mobilePos == -1) {
                  mobilePos = j;
                  allField++;
               } else if (key.equalsIgnoreCase("mail") && mailPos == -1) {
                  mailPos = j;
                  allField++;
               } else if (key.equalsIgnoreCase("googleauth secret key") && googleAuthPos == -1) {
                  googleAuthPos = j;
                  allField++;
               } else if (key.equalsIgnoreCase("microsoftauth secret key") && msAuthPos == -1) {
                  msAuthPos = j;
                  allField++;
               } else if (key.equalsIgnoreCase("zohooneauth secret key") && zohoOneAuthPos == -1) {
                  zohoOneAuthPos = j;
                  allField++;
               } else if (key.equalsIgnoreCase("customtotp secret key") && customTotpPos == -1) {
                  customTotpPos = j;
                  allField++;
               } else {
                  if (!key.equalsIgnoreCase("customtotp hardware serial number") || customTotpHardwareSerialNoPos != -1) {
                     throw new Exception("adssp.admin.policies.import_ans.provide_header");
                  }

                  customTotpHardwareSerialNoPos = j;
                  allField++;
               }
            }

            if (allField == hIndex && sANPos != -1) {
               indexing.put("sANPos", sANPos);
               indexing.put("quePos", quePos);
               indexing.put("ansPos", ansPos);
               indexing.put("mobilePos", mobilePos);
               indexing.put("mailPos", mailPos);
               indexing.put("googleAuthPos", googleAuthPos);
               indexing.put("msAuthPos", msAuthPos);
               indexing.put("zohoOneAuthPos", zohoOneAuthPos);
               indexing.put("customTotpPos", customTotpPos);
               indexing.put("customTotpHardwareSerialNoPos", customTotpHardwareSerialNoPos);
               return indexing;
            } else {
               throw new Exception("adssp.admin.policies.import_ans.provide_header");
            }
         }
      } catch (Exception var18) {
         throw new Exception(var18.getMessage());
      }
   }

   private static Hashtable getStatusMessage(ArrayList<Vector> list, ArrayList failure, int formatFailed) {
      Hashtable hash = new Hashtable();
      String statusMessage = "";

      try {
         if (list.size() == 0) {
            statusMessage = "adssp.admin.policies.import_ans.file_no_content";
         } else if (list.size() == failure.size()) {
            hash.put("failureList", failure);
            statusMessage = "adssp.admin.policies.import_ans.auto_enroll_failed_all_users";
         } else if (failure.size() != 0) {
            hash.put("failureList", failure);
            statusMessage = "adssp.admin.policies.import_ans.auto_enroll_failed_all_users_some_users";
         } else if (formatFailed == list.size()) {
            statusMessage = "adssp.admin.policies.import_ans.improper_file";
         } else {
            statusMessage = "adssp.admin.policies.import_ans.auto_enroll_success";
         }

         hash.put("statusMessage", statusMessage);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return hash;
   }

   public static JSONArray getDisenrollHeaderData(String disenrollAttribute) {
      try {
         if (disenrollSampleData == null) {
            disenrollSampleData = new JSONObject();
            disenrollSampleData.put(DISENROLL_ATTRIBUTES[0], Arrays.asList("sAMAccountName", "John", "Martin"));
            disenrollSampleData.put(DISENROLL_ATTRIBUTES[1], Arrays.asList("mobile", "9876543210", "9812345607"));
            disenrollSampleData.put(DISENROLL_ATTRIBUTES[2], Arrays.asList("mail", "john@test.com", "martin.alex@test.com"));
         }

         if (disenrollSampleData.has(disenrollAttribute)) {
            return (JSONArray)disenrollSampleData.get(disenrollAttribute);
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return null;
   }

   public static Hashtable getUsersForDisenrollment(String disenrollAttribute, List csvData, List enrolledUsersList) {
      JSONObject userParamMap = new JSONObject();
      JSONObject conflictData = new JSONObject();
      List usersToBeDisEnrolled = new ArrayList();
      List nonEnrolledData = new ArrayList();
      Hashtable result = new Hashtable();
      int attributeIndex = Arrays.asList(DISENROLL_ATTRIBUTES).indexOf(disenrollAttribute);

      try {
         JSONObject isSingleValued = new JSONObject();
         isSingleValued.put(DISENROLL_ATTRIBUTES[0], true);
         isSingleValued.put(DISENROLL_ATTRIBUTES[1], false);
         isSingleValued.put(DISENROLL_ATTRIBUTES[2], false);
         if (attributeIndex != -1) {
            for (int i = 0; i < csvData.size(); i++) {
               String cvsValue = (String)csvData.get(i);
               if (!conflictData.has(cvsValue) && !nonEnrolledData.contains(cvsValue)) {
                  Set matchedData = new HashSet();

                  for (int j = 0; j < enrolledUsersList.size(); j++) {
                     Properties props = (Properties)enrolledUsersList.get(j);
                     String[] propertyValueToBeChecked;
                     if (isSingleValued.getBoolean(disenrollAttribute)) {
                        propertyValueToBeChecked = new String[]{props.getProperty(DISENROLL_ATTRIBUTES[attributeIndex])};
                     } else {
                        propertyValueToBeChecked = props.getProperty(DISENROLL_ATTRIBUTES[attributeIndex]).split(",");
                     }

                     for (String tmpVal : propertyValueToBeChecked) {
                        if (cvsValue.equalsIgnoreCase(tmpVal)) {
                           matchedData.add(props.getProperty("SAM_ACCOUNT_NAME"));
                           break;
                        }
                     }
                  }

                  if (matchedData.size() > 1) {
                     conflictData.put(cvsValue, new ArrayList(matchedData));
                  } else if (matchedData.size() == 0) {
                     nonEnrolledData.add(cvsValue);
                  } else if (matchedData.size() == 1) {
                     for (Object match : matchedData) {
                        if (!usersToBeDisEnrolled.contains((String)match)) {
                           usersToBeDisEnrolled.add((String)match);
                           JSONArray userParams = new JSONArray();
                           userParams.put(userParams.length(), cvsValue);
                           userParamMap.put((String)match, userParams);
                        } else {
                           JSONArray userParams = (JSONArray)userParamMap.get((String)match);
                           boolean flag = false;
                           int l = 0;

                           while (true) {
                              if (l < userParams.length()) {
                                 if (!userParams.getString(l).equalsIgnoreCase(cvsValue)) {
                                    l++;
                                    continue;
                                 }

                                 flag = true;
                              }

                              if (!flag) {
                                 userParams.put(userParams.length(), cvsValue);
                              }
                              break;
                           }
                        }
                     }
                  }
               }
            }
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      if (usersToBeDisEnrolled.size() > 0) {
         Collections.sort(usersToBeDisEnrolled);
         result.put("orderedSAMAccountNames", usersToBeDisEnrolled);
         result.put("usersToBeDisEnrolled", userParamMap);
      }

      result.put("conflictData", conflictData);
      result.put("nonEnrolledData", nonEnrolledData);
      return result;
   }

   public static void writeDisEnrollDataToLog(String domainName, Object[] usersToBeDisEnrolled, String action, String status) {
      try {
         long currentTimeMillis = System.currentTimeMillis();
         String dateTime = TimeZoneUtil.getPresentDateTime((HttpServletRequest)null, null);
         int i = 0;

         for (int j = 300; i < usersToBeDisEnrolled.length; j += 300) {
            JSONArray jsonArray = new JSONArray();

            for (int k = 0; i < usersToBeDisEnrolled.length && i < j; i++) {
               jsonArray.put(k++, usersToBeDisEnrolled[i]);
            }

            JSONObject jsonLog = new JSONObject();
            jsonLog.put("DOMAIN_NAME", domainName);
            jsonLog.put("USERS_LIST", jsonArray.toString());
            jsonLog.put("ACTION_NAME", action);
            jsonLog.put("TIME", System.currentTimeMillis());
            jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime((HttpServletRequest)null, null));
            jsonLog.put("STATUS", status);
            LogForwarderAPI.getInstance().sendMessage(jsonLog);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }
}
