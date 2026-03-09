package com.manageengine.adssp.server.reports.enrollment;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.authenticators.CustomTOTPAuthenticator;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.sqa.SecurityQAReportHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.net.URLDecoder;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class EnrolledUsersReportUtil extends EnrollmentReportHandler {
   private static Logger logger = Logger.getLogger(EnrolledUsersReportUtil.class.getName());

   public static int getEnrolledUsersCount(JSONObject reportData) throws Exception {
      int count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         SelectQuery subQuery = null;
         if (CommonUtil.isNonADDomain(domainName)) {
            subQuery = getSQForADSSPEnrolledUsers(reportData);
         } else {
            String usersTable = DomainUtil.getDomainUserTableName(domainName);
            subQuery = getSQForEnrolledUsers(usersTable, reportData);
         }

         subQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         subQuery.setDistinct(Boolean.TRUE);
         DerivedTable resultTable = new DerivedTable("RESULT_TABLE", subQuery);
         SelectQuery resultQuery = new SelectQueryImpl(resultTable);
         Column countColumn = Column.getColumn(null, "*");
         resultQuery.addSelectColumn(countColumn.count());
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         logger.log(Level.INFO, "getEnrolledUsersCount method called ");
         dataSet = relApi.executeQuery(resultQuery, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }

         logger.log(Level.INFO, "Total Enrolled Users :: " + count + " ::For Domain :: " + domainName);
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static ArrayList getEnrolledUsersListForDisenroll(JSONObject reportData) throws Exception {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String disEnrollKey = reportData.optString("DISENROLL_BASEDON", null);
         Boolean isNonADDomain = CommonUtil.isNonADDomain(domainName);
         SelectQuery sq = null;
         if (isNonADDomain) {
            sq = getSQForADSSPEnrolledUsers(reportData);
            sq.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         } else {
            String usersTable = DomainUtil.getDomainUserTableName(domainName);
            sq = getSQForEnrolledUsers(usersTable, reportData);
            if (!disEnrollKey.equals("SECONDARY_EMAIL") && !disEnrollKey.equals("SECONDARY_MOBILE")) {
               sq.addSelectColumn(Column.getColumn(usersTable, disEnrollKey));
            }

            sq.addSelectColumn(Column.getColumn(usersTable, "SAM_ACCOUNT_NAME"));
         }

         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         dataSet = relApi.executeQuery(sq, connection);
         int attributeIndex = Arrays.asList(isNonADDomain ? ADSSP_DISENROLL_ATTRIBUTES : DISENROLL_ATTRIBUTES).indexOf(disEnrollKey);
         if (attributeIndex != -1) {
            getUsersDataFromDB(reportData, dataSet, list);
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in getEnrolledUsersListForDisenroll ", (Throwable)var13);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static ArrayList getEnrolledUsersList(JSONObject reportData, JSONObject requestObj) throws Exception {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;
      new JSONObject();
      ADSSPResourceBundle rb = null;
      String loginName = reportData.optString("LOGIN_USER_NAME");
      boolean isBackupCodeEnabled = requestObj.optBoolean("IS_BACKUP_CODE_ENABLED", false);
      boolean isADSSPUser = ADSSPRoleHandler.isADSSPUser(requestObj.optLong("LOGIN_ID"));
      JSONObject customDateFormat;
      if (requestObj != null && requestObj.length() > 0) {
         customDateFormat = TimeZoneUtil.getCustomDateFormat(requestObj);
         rb = ResourceBundleMgr.getInstance().getBundle(requestObj);
      } else {
         customDateFormat = TimeZoneUtil.getCustomDateFormat(1L);
         rb = ResourceBundleMgr.getInstance().getBundle();
      }

      reportData.put("CUSTOM_DATE_FORMAT", customDateFormat);

      try {
         Boolean isExport = reportData.optBoolean("EXPORT", false);
         String exportType = reportData.optString("REPORT_TYPE");
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTable = DomainUtil.getDomainUserTableName(domainName);
         SelectQuery sq = getSQForEnrolledUsers(usersTable, reportData);
         if (reportData.optString("isPrimaryGroupIdSelected").equalsIgnoreCase("true")) {
            sq.addSelectColumn(Column.getColumn(DomainUtil.getDomainGroupTableName(domainName), "DISPLAY_NAME", "PRIMARY_GROUP_ID"));
         }

         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
         JSONArray selectedAttributeListArray = reportData.optJSONArray("ATTRIBUTE_LIST");
         ArrayList secondaryAttributes = new ArrayList();
         String sortColumn = (String)reportData.get("SORT_COLUMN");
         String sortTable = usersTable;

         for (int i = 0; i < selectedAttributeListArray.length(); i++) {
            JSONObject columValues = (JSONObject)selectedAttributeListArray.get(i);
            String attribColumnName = columValues.optString("ATTRIB_COLUMN_NAME");
            String tableName = columValues.optString("TABLE_NAME");
            if (!attribColumnName.equals("OBJECT_GUID") && !attribColumnName.equals("PRIMARY_GROUP_ID")) {
               if (attribColumnName.equals("MFA_BACKUP_CODE")) {
                  selectedAttributeListArray.remove(i);
                  i--;
               } else if (!attribColumnName.equalsIgnoreCase("SECONDARY_EMAIL") && !attribColumnName.equalsIgnoreCase("SECONDARY_MOBILE")) {
                  sq.addSelectColumn(Column.getColumn(tableName, attribColumnName));
                  if (sortColumn.equalsIgnoreCase(attribColumnName)) {
                     sortTable = tableName;
                  }
               } else {
                  secondaryAttributes.add(attribColumnName);
                  selectedAttributeListArray.remove(i);
                  i--;
               }
            }
         }

         sq.addSelectColumn(Column.getColumn(usersTable, "OBJECT_GUID"));
         boolean sortType = (Boolean)reportData.get("ASCENDING");
         String searchString = (String)reportData.get("SEARCH_STRING");
         if (sortColumn != null && (sortColumn.equals("SECONDARY_EMAIL") || sortColumn.equals("SECONDARY_MOBILE"))
            || searchString != null && (searchString.contains("SECONDARY_EMAIL") || searchString.contains("SECONDARY_MOBILE"))) {
            sq.addGroupByColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
            sq.addGroupByColumn(Column.getColumn("AaaLogin", "NAME"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"));
            sq.addGroupByColumn(Column.getColumn(usersTable, "OBJECT_GUID"));

            for (int ix = 0; ix < selectedAttributeListArray.length(); ix++) {
               JSONObject columValues = (JSONObject)selectedAttributeListArray.get(ix);
               String tableName = columValues.optString("TABLE_NAME");
               String attribColumnName = columValues.optString("ATTRIB_COLUMN_NAME");
               sq.addGroupByColumn(Column.getColumn(tableName, attribColumnName));
            }

            if (reportData.optString("isPrimaryGroupIdSelected").equalsIgnoreCase("true")) {
               sq.addGroupByColumn(Column.getColumn(DomainUtil.getDomainGroupTableName(domainName), "DISPLAY_NAME"));
            }
         }

         if (sortColumn.equals("ENROLLED_TIME") || sortColumn.equals("MODIFIED_TIME") || sortColumn.equals("REGISTRATION_STATUS")) {
            sortTable = "SSPUserPropertyMap";
         }

         if (sortColumn.equals("SECONDARY_EMAIL")) {
            Column secondaryMailColumn = Column.createFunction("MIN", new Object[]{Column.getColumn("SECONDARY_MAIL_TABLE", "REGISTERED_CONTACT_VALUE")});
            secondaryMailColumn.setType(-15);
            secondaryMailColumn.setColumnAlias("SECONDARY_MAIL");
            sq.addSortColumn(new SortColumn(secondaryMailColumn, sortType, false, false));
         } else if (sortColumn.equals("SECONDARY_MOBILE")) {
            Column secondaryMobileColumn = Column.createFunction("MIN", new Object[]{Column.getColumn("SECONDARY_MOBILE_TABLE", "REGISTERED_CONTACT_VALUE")});
            secondaryMobileColumn.setType(-15);
            secondaryMobileColumn.setColumnAlias("SECONDARY_MOBILE");
            sq.addSortColumn(new SortColumn(secondaryMobileColumn, sortType, false, false));
         } else {
            sq.addSortColumn(new SortColumn(Column.getColumn(sortTable, sortColumn), (Boolean)reportData.get("ASCENDING")));
            if (sortTable.equalsIgnoreCase("SSPUserPropertyMap") && sortColumn.equalsIgnoreCase("REGISTRATION_STATUS")) {
               sq.addSortColumn(new SortColumn(Column.getColumn(sortTable, "IS_PARTIALLY_ENROLLED"), (Boolean)reportData.get("ASCENDING")));
            }
         }

         if (!(Boolean)reportData.get("EXPORT")) {
            int startIndex = (Integer)reportData.get("START_INDEX");
            int numOfObjects = (Integer)reportData.get("NO_OF_OBJECTS");
            sq.setRange(new Range(startIndex, numOfObjects));
         }

         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         logger.log(Level.INFO, "getEnrolledUsersList method called:" + relApi.getSelectSQL(sq));
         dataSet = relApi.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject resultObj = ReportUtil.getResultSet(selectedAttributeListArray, dataSet, reportData, rb);
            resultObj.put("OBJECT_GUID", dataSet.getString("OBJECT_GUID"));
            if (secondaryAttributes.size() != 0 && secondaryAttributes != null) {
               Hashtable mailMobData = getMailMobileData(
                  dataSet.getAsLong("USER_LOGIN_ID"),
                  (sortColumn.equals("SECONDARY_EMAIL") || sortColumn.equals("SECONDARY_MOBILE")) && (Boolean)reportData.get("ASCENDING")
               );
               if (secondaryAttributes.contains("SECONDARY_EMAIL")) {
                  Set<String> duplicatesRemoved = new LinkedHashSet<>(Arrays.asList(((String)mailMobData.get("MAIL")).split(",")));
                  String secMailListString = String.join(",", duplicatesRemoved);
                  boolean addMoreSecMail = duplicatesRemoved.size() > 1 && secMailListString.length() > 10;
                  resultObj.put("SECONDARY_EMAIL", "".equals((String)mailMobData.get("MAIL")) ? "-" : secMailListString);
                  resultObj.put("SEC_EMAIL_COLUMN_VALUE", addMoreSecMail ? secMailListString.substring(0, 10) + "..." : secMailListString);
                  resultObj.put("IS_MORE_SEC_MAIL", addMoreSecMail);
               }

               if (secondaryAttributes.contains("SECONDARY_MOBILE")) {
                  Set<String> duplicatesRemoved = new LinkedHashSet<>(Arrays.asList(((String)mailMobData.get("MOBILE")).split(",")));
                  String secMobListString = String.join(",", duplicatesRemoved);
                  boolean addMoreSecMobile = duplicatesRemoved.size() > 1 && secMobListString.length() > 10;
                  resultObj.put("SECONDARY_MOBILE", "".equals((String)mailMobData.get("MOBILE")) ? "-" : secMobListString);
                  resultObj.put("SEC_MOBILE_COLUMN_VALUE", addMoreSecMobile ? secMobListString.substring(0, 10) + "..." : secMobListString);
                  resultObj.put("IS_MORE_SEC_MOBILE", addMoreSecMobile);
               }
            }

            if (resultObj.has("REGISTRATION_STATUS")) {
               resultObj.put(
                  "REGISTRATION_STATUS",
                  dataSet.getInt("IS_PARTIALLY_ENROLLED") == 1 ? "adssp.reports.enroll.status.partial" : "adssp.reports.enroll.status.fully_enrolled"
               );
            }

            if (resultObj.has("AUTHENTICATOR_NAME")) {
               resultObj.put("TOTP_AUTH_NAME", "".equals(resultObj.optString("AUTHENTICATOR_NAME")) ? "-" : resultObj.optString("AUTHENTICATOR_NAME"));
            }

            resultObj.put("IS_PARTIALLY_ENROLLED", dataSet.getInt("IS_PARTIALLY_ENROLLED"));
            resultObj.put("SHOW_GENERATE_BACKUP_CODE", isBackupCodeEnabled && (isADSSPUser || !loginName.equals(dataSet.getAsString("SAM_ACCOUNT_NAME"))));
            if (isExport) {
               CommonUtil.escapeFormulaInjectionInJson(resultObj, exportType);
            }

            list.add(resultObj);
         }
      } catch (Exception var30) {
         logger.log(Level.SEVERE, "Exception in  getEnrolledUsersList  Method  ", (Throwable)var30);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      logger.log(Level.INFO, "getEnrolledUsersList method Ends with count of :: " + list.size());
      return list;
   }

   public static void getUsersDataFromDB(JSONObject reportData, DataSet dataSet, ArrayList list) {
      Map<String, ArrayList> usersDisEnrollBasedProp = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

      try {
         String domainName = reportData.optString("DOMAIN_NAME");
         String disEnrollBasedKey = reportData.optString("DISENROLL_BASEDON", "SAM_ACCOUNT_NAME");
         String columnName = CommonUtil.isNonADDomain(domainName) ? "NAME" : "SAM_ACCOUNT_NAME";

         while (dataSet.next()) {
            String disEnrollbasedValue = null;
            if (!disEnrollBasedKey.equals("SECONDARY_EMAIL") && !disEnrollBasedKey.equals("SECONDARY_MOBILE")) {
               disEnrollbasedValue = (String)dataSet.getValue(disEnrollBasedKey);
            } else {
               Hashtable mailMobData = getMailMobileData(dataSet.getAsLong("USER_LOGIN_ID"), true);
               disEnrollbasedValue = (String)mailMobData.get(disEnrollBasedKey.equals("SECONDARY_EMAIL") ? "MAIL" : "MOBILE");
            }

            if (!disEnrollBasedKey.equals("NAME") && !disEnrollBasedKey.equals("SAM_ACCOUNT_NAME")) {
               String[] disEnrollbasedValueArray = disEnrollbasedValue.split(",");

               for (int i = 0; i < disEnrollbasedValueArray.length; i++) {
                  ArrayList disEnrollKeyValue = new ArrayList();
                  if (usersDisEnrollBasedProp.containsKey(disEnrollbasedValueArray[i])) {
                     disEnrollKeyValue = usersDisEnrollBasedProp.get(disEnrollbasedValueArray[i]);
                     disEnrollKeyValue.add((String)dataSet.getValue(columnName));
                     usersDisEnrollBasedProp.put(disEnrollbasedValueArray[i], disEnrollKeyValue);
                  } else {
                     disEnrollKeyValue.add((String)dataSet.getValue(columnName));
                     usersDisEnrollBasedProp.put(disEnrollbasedValueArray[i], disEnrollKeyValue);
                  }
               }
            } else {
               ArrayList disEnrollKeyValue = new ArrayList();
               disEnrollKeyValue.add((String)dataSet.getValue(columnName));
               usersDisEnrollBasedProp.put(disEnrollbasedValue, disEnrollKeyValue);
            }
         }

         list.add(usersDisEnrollBasedProp);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getUsersDataFromDB", (Throwable)var11);
      }
   }

   public static ArrayList getEnrolledADSSPUsersList(JSONObject reportData, JSONObject requestObj) throws Exception {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;
      new JSONObject();
      ADSSPResourceBundle rb = null;
      String loginName = reportData.optString("LOGIN_USER_NAME");
      JSONObject customDateFormat;
      if (requestObj != null && requestObj.length() > 0) {
         customDateFormat = TimeZoneUtil.getCustomDateFormat(requestObj);
         rb = ResourceBundleMgr.getInstance().getBundle(requestObj);
      } else {
         customDateFormat = TimeZoneUtil.getCustomDateFormat(1L);
         rb = ResourceBundleMgr.getInstance().getBundle();
      }

      try {
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(reportData.optString("DOMAIN_NAME"));
         SelectQuery sq = getSQForADSSPEnrolledUsers(reportData);
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "ENROLLED_TIME"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "MODIFIED_TIME"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
         sq.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"));
         String sortColumn = (String)reportData.get("SORT_COLUMN");
         String sortTable = "AaaLogin";
         String searchString = (String)reportData.get("SEARCH_STRING");
         if (sortColumn != null && (sortColumn.equals("SECONDARY_EMAIL") || sortColumn.equals("SECONDARY_MOBILE"))
            || searchString != null && (searchString.contains("SECONDARY_EMAIL") || searchString.contains("SECONDARY_MOBILE"))) {
            sq.addGroupByColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
            sq.addGroupByColumn(Column.getColumn("AaaLogin", "NAME"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "ENROLLED_TIME"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "MODIFIED_TIME"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         }

         boolean sortType = (Boolean)reportData.get("ASCENDING");
         if (sortColumn.equals("ENROLLED_TIME") || sortColumn.equals("MODIFIED_TIME") || sortColumn.equals("REGISTRATION_STATUS")) {
            sortTable = "SSPUserPropertyMap";
         }

         if (sortColumn.equals("SECONDARY_EMAIL")) {
            Column secondaryMailColumn = Column.createFunction("MIN", new Object[]{Column.getColumn("SECONDARY_MAIL_TABLE", "REGISTERED_CONTACT_VALUE")});
            secondaryMailColumn.setType(-15);
            secondaryMailColumn.setColumnAlias("SECONDARY_MAIL");
            sq.addSortColumn(new SortColumn(secondaryMailColumn, sortType, false, false));
         } else if (sortColumn.equals("SECONDARY_MOBILE")) {
            Column secondaryMobileColumn = Column.createFunction("MIN", new Object[]{Column.getColumn("SECONDARY_MOBILE_TABLE", "REGISTERED_CONTACT_VALUE")});
            secondaryMobileColumn.setType(-15);
            secondaryMobileColumn.setColumnAlias("SECONDARY_MOBILE");
            sq.addSortColumn(new SortColumn(secondaryMobileColumn, sortType, false, false));
         } else {
            sq.addSortColumn(new SortColumn(Column.getColumn(sortTable, sortColumn), (Boolean)reportData.get("ASCENDING")));
         }

         if (sortTable.equalsIgnoreCase("SSPUserPropertyMap") && sortColumn.equalsIgnoreCase("REGISTRATION_STATUS")) {
            sq.addSortColumn(new SortColumn(Column.getColumn(sortTable, "IS_PARTIALLY_ENROLLED"), (Boolean)reportData.get("ASCENDING")));
         }

         if (!(Boolean)reportData.get("EXPORT")) {
            int startIndex = (Integer)reportData.get("START_INDEX");
            int numOfObjects = (Integer)reportData.get("NO_OF_OBJECTS");
            sq.setRange(new Range(startIndex, numOfObjects));
         }

         boolean isBackupCodeEnabled = requestObj.optBoolean("IS_BACKUP_CODE_ENABLED", false);
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         logger.log(Level.INFO, "getEnrolledADSSPUsersList method called:" + relApi.getSelectSQL(sq));
         dataSet = relApi.executeQuery(sq, connection);
         List secondaryAttributes = (ArrayList)reportData.opt("SECONDARY_ATTRIBUTES");

         while (dataSet.next()) {
            JSONObject p = new JSONObject();
            Long configId = CustomTOTPAuthenticator.getAuthConfigId(dataSet.getAsLong("USER_LOGIN_ID"), "SSPCustomTOTPEnrollment");
            JSONObject totpConfig = MFAConfigurationHandler.getConfiguration(configId, "SSPCustomTOTPConfiguration");
            p.put("NAME", dataSet.getString("NAME"));
            p.put(
               "ENROLLED_TIME",
               Long.valueOf(dataSet.getLong("ENROLLED_TIME")) == 0L
                  ? "adssp.reports.adreport.status.NA"
                  : TimeZoneUtil.getTimeInCustomFormat(dataSet.getLong("ENROLLED_TIME"), customDateFormat, rb)
            );
            p.put(
               "MODIFIED_TIME",
               Long.valueOf(dataSet.getLong("MODIFIED_TIME")) == 0L
                  ? "adssp.reports.adreport.status.NA"
                  : TimeZoneUtil.getTimeInCustomFormat(dataSet.getLong("MODIFIED_TIME"), customDateFormat, rb)
            );
            p.put(
               "REGISTRATION_STATUS",
               dataSet.getInt("IS_PARTIALLY_ENROLLED") == 1 ? "adssp.reports.enroll.status.partial" : "adssp.reports.enroll.status.fully_enrolled"
            );
            p.put("IS_PARTIALLY_ENROLLED", dataSet.getInt("IS_PARTIALLY_ENROLLED"));
            p.put("TOTP_AUTH_NAME", "".equals(totpConfig.optString("AUTHENTICATOR_NAME")) ? "-" : totpConfig.optString("AUTHENTICATOR_NAME"));
            p.put("ENROLLMENT_TYPE", dataSet.getAsLong("ENROLLMENT_TYPE"));
            p.put(
               "SHOW_GENERATE_BACKUP_CODE",
               isBackupCodeEnabled && (isLocalUserDomain || !loginName.equals(dataSet.getAsString("NAME")) && !dataSet.getAsLong("USER_LOGIN_ID").equals(1L))
            );
            Hashtable mailMobData = getMailMobileData(
               dataSet.getAsLong("USER_LOGIN_ID"),
               (sortColumn.equals("SECONDARY_EMAIL") || sortColumn.equals("SECONDARY_MOBILE")) && (Boolean)reportData.get("ASCENDING")
            );
            if (secondaryAttributes.contains("SECONDARY_EMAIL")) {
               Set<String> duplicatesRemoved = new LinkedHashSet<>(Arrays.asList(((String)mailMobData.get("MAIL")).split(",")));
               String secMailListString = String.join(",", duplicatesRemoved);
               boolean addMoreSecMail = duplicatesRemoved.size() > 1 && secMailListString.length() > 10;
               p.put("SECONDARY_EMAIL", "".equals((String)mailMobData.get("MAIL")) ? "-" : secMailListString);
               p.put("SEC_EMAIL_COLUMN_VALUE", addMoreSecMail ? secMailListString.substring(0, 10) + "..." : secMailListString);
               p.put("IS_MORE_SEC_MAIL", addMoreSecMail);
            }

            if (secondaryAttributes.contains("SECONDARY_MOBILE")) {
               Set<String> duplicatesRemoved = new LinkedHashSet<>(Arrays.asList(((String)mailMobData.get("MOBILE")).split(",")));
               String secMobListString = String.join(",", duplicatesRemoved);
               boolean addMoreSecMobile = duplicatesRemoved.size() > 1 && secMobListString.length() > 10;
               p.put("SECONDARY_MOBILE", "".equals((String)mailMobData.get("MOBILE")) ? "-" : secMobListString);
               p.put("SEC_MOBILE_COLUMN_VALUE", addMoreSecMobile ? secMobListString.substring(0, 10) + "..." : secMobListString);
               p.put("IS_MORE_SEC_MOBILE", addMoreSecMobile);
            }

            list.add(p);
            if (dataSet.getAsString("NAME").equals("admin")) {
               reportData.put("IS_DEFAULT_ADMIN_IN_RESULT", true);
            }
         }
      } catch (Exception var27) {
         logger.log(Level.SEVERE, var27.getMessage());
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      logger.log(Level.INFO, "getEnrolledADSSPUsersList method Ends with count of :: " + list.size());
      return list;
   }

   public static Hashtable getMailMobileData(Long loginId, Boolean isAscending) {
      Hashtable result = new Hashtable();
      String mailString = "";
      String mobileString = "";

      try {
         Criteria c = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPVerificationCodeEnrollment", c);
         if (!dataObject.isEmpty()) {
            dataObject.sortRows(
               "SSPVerificationCodeEnrollment",
               new SortColumn[]{new SortColumn(Column.getColumn("SSPVerificationCodeEnrollment", "REGISTERED_CONTACT_VALUE"), isAscending)}
            );
            Iterator iterator = dataObject.getRows("SSPVerificationCodeEnrollment");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               if (((String)row.get("CONTACT_MODE")).equalsIgnoreCase("MAIL")) {
                  if (mailString.length() > 0) {
                     mailString = mailString + ", ";
                  }

                  mailString = mailString + (String)row.get("REGISTERED_CONTACT_VALUE");
               } else {
                  if (mobileString.length() > 0) {
                     mobileString = mobileString + ",";
                  }

                  mobileString = mobileString + (String)row.get("REGISTERED_CONTACT_VALUE");
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      result.put("MAIL", mailString);
      result.put("MOBILE", mobileString);
      return result;
   }

   public static SelectQuery getSQForEnrolledUsers(String usersTable, JSONObject reportData) {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("SSPUserPropertyMap"));

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String groupTableName = DomainUtil.getDomainGroupTableName(domainName);
         String searchString = reportData.optString("SEARCH_STRING", "");
         JSONArray ouList = reportData.optJSONArray("OU_LIST");
         Long selectedEnrollmentTypes = reportData.optLong("SELECTED_ENROLLMENT_TYPES", 2097150L);
         sq.addJoin(new Join(Table.getTable("SSPUserPropertyMap"), Table.getTable("AaaLogin"), new String[]{"USER_LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         if (!CommonUtil.isADSSPDomain(domainName)) {
            sq.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
         }

         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         if (reportData.optInt("CUSTOM_ATTRIB_COUNT") != 0) {
            sq.addJoin(
               new Join(Table.getTable(usersTable), Table.getTable("ADSMUserCustomDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1)
            );
         }

         String sortColumn = reportData.optString("SORT_COLUMN", null);
         if (reportData.optString("TOTP_AUTH_NAME").equalsIgnoreCase("true")) {
            sq.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable("SSPCustomTOTPEnrollment"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
            sq.addJoin(
               new Join(
                  Table.getTable("SSPCustomTOTPEnrollment"),
                  Table.getTable("SSPCustomTOTPConfiguration"),
                  new String[]{"CONFIG_ID"},
                  new String[]{"CONFIG_ID"},
                  1
               )
            );
         }

         if (reportData.optString("isPrimaryGroupIdSelected").equalsIgnoreCase("true")) {
            Criteria groupCrit = new Criteria(Column.getColumn(usersTable, "PRIMARY_GROUP_ID"), Column.getColumn(groupTableName, "GROUP_ID"), 0);
            sq.addJoin(new Join(usersTable, usersTable, groupTableName, groupTableName, groupCrit, 1));
         }

         if (sortColumn != null && (sortColumn.equals("SECONDARY_EMAIL") || sortColumn.equals("SECONDARY_MOBILE"))
            || searchString != null && (searchString.contains("SECONDARY_EMAIL") || searchString.contains("SECONDARY_MOBILE"))) {
            Criteria secMailCrit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), Column.getColumn("SECONDARY_MAIL_TABLE", "LOGIN_ID"), 0);
            secMailCrit = secMailCrit.and(new Criteria(Column.getColumn("SECONDARY_MAIL_TABLE", "CONTACT_MODE"), "MAIL", 0));
            sq.addJoin(new Join("AaaLogin", "AaaLogin", "SSPVerificationCodeEnrollment", "SECONDARY_MAIL_TABLE", secMailCrit, 1));
            Criteria secMobCrit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), Column.getColumn("SECONDARY_MOBILE_TABLE", "LOGIN_ID"), 0);
            secMobCrit = secMobCrit.and(new Criteria(Column.getColumn("SECONDARY_MOBILE_TABLE", "CONTACT_MODE"), "MOBILE", 0));
            sq.addJoin(new Join("AaaLogin", "AaaLogin", "SSPVerificationCodeEnrollment", "SECONDARY_MOBILE_TABLE", secMobCrit, 1));
         }

         if (!ouList.isEmpty()) {
            crit = crit.and(OUUtil.getOUCriteria(usersTable, ouList, reportData.optBoolean("INHERIT_CHILD_OUS", true)));
         }

         if (searchString != null && !searchString.equals("")) {
            String[] splittedSearchStr = searchString.split(Pattern.quote("||"));

            for (String param : splittedSearchStr) {
               String searchByTable = null;
               String[] searchArr = param.split("=", 2);
               searchArr[1] = URLDecoder.decode(searchArr[1]);
               if ("QUESTION_TEXT".equalsIgnoreCase(searchArr[0])) {
                  sq.addJoin(
                     new Join(Table.getTable("AaaLogin"), Table.getTable("SSPBuildInQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1)
                  );
                  sq.addJoin(
                     new Join(Table.getTable("SSPBuildInQAMap"), Table.getTable("SSPSecretQues"), new String[]{"QUESTION_ID"}, new String[]{"QUESTION_ID"}, 1)
                  );
                  sq.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable("SSPCustomQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1));
                  Criteria searchCrit = SecurityQAReportHandler.getQuestionsCriteria(searchArr[1]);
                  crit = crit.and(searchCrit);
               } else if ("SAM_ACCOUNT_NAME".equalsIgnoreCase(searchArr[0]) && reportData.has("IS_SEC_QUE_REPORT")) {
                  crit = crit.and(getSearchCriteria(usersTable, param));
               } else if ("TOTP_AUTH_NAME".equalsIgnoreCase(searchArr[0]) && !"".equalsIgnoreCase(searchArr[1])) {
                  crit = crit.and(
                     new Criteria(
                        Column.getColumn("SSPCustomTOTPConfiguration", "AUTHENTICATOR_NAME"),
                        "*" + QueryUtil.mickeyCriteriaEscape(searchArr[1]) + "*",
                        2,
                        false
                     )
                  );
               } else if ("PRIMARY_GROUP_ID".equalsIgnoreCase(searchArr[0])) {
                  crit = crit.and(getSearchCriteria(groupTableName, param));
               } else {
                  searchByTable = ReportUtil.getTableNameForSearchString(searchArr[0], reportData.optJSONArray("ATTRIBUTE_LIST"));
                  crit = crit.and(getSearchCriteria(searchByTable, param));
               }
            }
         }

         crit = crit.and(getAllStatusSelectedEnrollmentTypesCrit(selectedEnrollmentTypes, reportData));
         if (!reportData.optString("disenrollTechnicianID", "").equals("")) {
            crit = crit.and(Column.getColumn("AaaLogin", "LOGIN_ID"), new Object[]{reportData.get("disenrollTechnicianID")}, 9, false);
         }

         sq.setCriteria(crit);
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in getSQForEnrolledUsers method   ", (Throwable)var18);
      }

      return sq;
   }

   public static SelectQuery getSQForADSSPEnrolledUsers(JSONObject reportData) {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("SSPUserPropertyMap"));

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String searchString = reportData.optString("SEARCH_STRING", "");
         Long selectedEnrollmentTypes = reportData.optLong("SELECTED_ENROLLMENT_TYPES", 2097150L);
         sq.addJoin(new Join(Table.getTable("SSPUserPropertyMap"), Table.getTable("AaaLogin"), new String[]{"USER_LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         String sortColumn = reportData.optString("SORT_COLUMN", null);
         if (sortColumn != null && (sortColumn.equals("SECONDARY_EMAIL") || sortColumn.equals("SECONDARY_MOBILE"))
            || searchString != null && (searchString.contains("SECONDARY_EMAIL") || searchString.contains("SECONDARY_MOBILE"))) {
            Criteria secMailCrit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), Column.getColumn("SECONDARY_MAIL_TABLE", "LOGIN_ID"), 0);
            secMailCrit = secMailCrit.and(new Criteria(Column.getColumn("SECONDARY_MAIL_TABLE", "CONTACT_MODE"), "MAIL", 0));
            sq.addJoin(new Join("AaaLogin", "AaaLogin", "SSPVerificationCodeEnrollment", "SECONDARY_MAIL_TABLE", secMailCrit, 1));
            Criteria secMobCrit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), Column.getColumn("SECONDARY_MOBILE_TABLE", "LOGIN_ID"), 0);
            secMobCrit = secMobCrit.and(new Criteria(Column.getColumn("SECONDARY_MOBILE_TABLE", "CONTACT_MODE"), "MOBILE", 0));
            sq.addJoin(new Join("AaaLogin", "AaaLogin", "SSPVerificationCodeEnrollment", "SECONDARY_MOBILE_TABLE", secMobCrit, 1));
         }

         if (searchString != null && !searchString.equals("")) {
            StringTokenizer st = new StringTokenizer(searchString, "||");

            while (st.hasMoreTokens()) {
               String param = st.nextToken();
               String[] arr = param.split("=");
               arr[1] = URLDecoder.decode(arr[1]);
               if ("QUESTION".equalsIgnoreCase(arr[0])) {
                  sq.addJoin(
                     new Join(Table.getTable("AaaLogin"), Table.getTable("SSPBuildInQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1)
                  );
                  sq.addJoin(
                     new Join(Table.getTable("SSPBuildInQAMap"), Table.getTable("SSPSecretQues"), new String[]{"QUESTION_ID"}, new String[]{"QUESTION_ID"}, 1)
                  );
                  sq.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable("SSPCustomQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1));
                  Criteria searchCrit = SecurityQAReportHandler.getQuestionsCriteria(arr[1]);
                  crit = crit.and(searchCrit);
               } else if (!arr[0].equalsIgnoreCase("SECONDARY_EMAIL") && !arr[0].equalsIgnoreCase("SECONDARY_MOBILE")) {
                  crit = crit.and(new Criteria(Column.getColumn("AaaLogin", arr[0]), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false));
               } else {
                  crit = crit.and(getSearchCriteria("SECONDARY_MAIL_TABLE", param));
               }
            }
         }

         crit = crit.and(getAllStatusSelectedEnrollmentTypesCrit(selectedEnrollmentTypes, reportData));
         if (!reportData.optString("disenrollTechnicianID", "").equals("")) {
            crit = crit.and(Column.getColumn("AaaLogin", "LOGIN_ID"), new Object[]{reportData.get("disenrollTechnicianID")}, 9, false);
         }

         sq.setCriteria(crit);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage());
      }

      return sq;
   }

   public static Criteria getAllStatusSelectedEnrollmentTypesCrit(Long selectedEnrollmentTypes, JSONObject reportData) {
      Criteria finalCriteria = null;

      try {
         boolean selectFullyEnrolledUsers = reportData.optBoolean("SELECT_FULLY_ENROLLED_USERS", false);
         boolean selectPartiallyEnrolledUsers = reportData.optBoolean("SELECT_PARTIALLY_ENROLLED_USERS", false);
         if (!selectFullyEnrolledUsers && !selectPartiallyEnrolledUsers) {
            selectPartiallyEnrolledUsers = true;
            selectFullyEnrolledUsers = true;
         }

         if (selectedEnrollmentTypes == null || selectedEnrollmentTypes <= 0L) {
            selectedEnrollmentTypes = 2097150L;
         }

         if (selectFullyEnrolledUsers && selectPartiallyEnrolledUsers) {
            finalCriteria = getCriteriaForEnrolledUsers();
         } else if (selectPartiallyEnrolledUsers) {
            finalCriteria = getCriteriaForPartiallyEnrolledUsers();
         } else {
            finalCriteria = getCriteriaForFullyEnrolledUsers();
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getAllStatusSelectedEnrollmentTypesCrit method", (Throwable)var5);
      }

      Criteria enrollmentTypeCrit = getSelectedEnrollmentTypesCrit(selectedEnrollmentTypes);
      return enrollmentTypeCrit != null ? enrollmentTypeCrit.and(finalCriteria) : finalCriteria;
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

   public static Criteria getSelectedEnrollmentTypesCrit(Long selectedEnrollTypes) {
      Criteria crit = null;

      try {
         if ((selectedEnrollTypes & 2097150L) != 2097150L) {
            for (long typeId : ENROLLMENT_TYPE_IDS) {
               if ((typeId & selectedEnrollTypes) == typeId && typeId != 2097150L) {
                  if (crit == null) {
                     crit = getenrollmentTypeCrit(typeId);
                  } else {
                     crit = crit.or(getenrollmentTypeCrit(typeId));
                  }
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Excepiton in getSelectedEnrollmentTypesCrit method ", (Throwable)var7);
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

   public static JSONObject getUsersForDisenrollment(
      HttpServletRequest request, String disenrollAttribute, List csvData, List enrolledUsersList, String domainName
   ) {
      JSONObject result = new JSONObject();

      try {
         JSONObject userParamMap = new JSONObject();
         JSONObject conflictData = new JSONObject();
         List usersToBeDisEnrolled = new ArrayList();
         List nonEnrolledData = new ArrayList();
         int attributeIndex = Arrays.asList(DISENROLL_ATTRIBUTES).indexOf(disenrollAttribute);
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         if (CommonUtil.isNonADDomain(domainName)) {
            attributeIndex = Arrays.asList(ADSSP_DISENROLL_ATTRIBUTES).indexOf(disenrollAttribute);
            if (csvData.contains("admin") && !isLocalUserDomain) {
               conflictData.put("admin", new ArrayList());
            }
         }

         if (attributeIndex != -1) {
            for (int i = 0; i < csvData.size(); i++) {
               String csvValue = (String)csvData.get(i);
               TreeMap<String, ArrayList> enrolledUsersObject = (TreeMap<String, ArrayList>)enrolledUsersList.get(0);
               if (!conflictData.has(csvValue) && !nonEnrolledData.contains(csvValue)) {
                  if (!enrolledUsersObject.containsKey(csvValue)) {
                     nonEnrolledData.add(csvValue);
                  } else if (enrolledUsersObject.get(csvValue) != null && enrolledUsersObject.get(csvValue).size() > 1) {
                     conflictData.put(csvValue, new ArrayList(enrolledUsersObject.get(csvValue)));
                  } else if (enrolledUsersObject.get(csvValue) != null && enrolledUsersObject.get(csvValue).size() == 1) {
                     ArrayList samValues = enrolledUsersObject.get(csvValue);
                     String samName = (String)samValues.get(0);
                     if (!usersToBeDisEnrolled.contains(samName)) {
                        usersToBeDisEnrolled.add(samName);
                        JSONObject userParams = new JSONObject();
                        if (!disenrollAttribute.equalsIgnoreCase(DISENROLL_ATTRIBUTES[0])) {
                           userParams.put("SAM_ACCOUNT_NAME", samName);
                        }

                        userParams.put(disenrollAttribute, csvValue);
                        userParams.put("IS_SELECTED", true);
                        userParamMap.put(samName, userParams);
                     } else {
                        JSONObject userParams = (JSONObject)userParamMap.get(samName);
                        boolean flag = false;

                        for (int l = 0; l < userParams.length(); l++) {
                           if (userParams.optString(disenrollAttribute, null).equalsIgnoreCase(csvValue)) {
                              flag = true;
                              break;
                           }
                        }

                        if (!flag) {
                           if (!disenrollAttribute.equalsIgnoreCase(DISENROLL_ATTRIBUTES[0])) {
                              userParams.put("SAM_ACCOUNT_NAME", samName);
                           }

                           userParams.put(disenrollAttribute, csvValue);
                           userParams.put("IS_SELECTED", true);
                        }
                     }
                  }
               }
            }
         }

         if (CommonUtil.isADSSPDomain(domainName) && usersToBeDisEnrolled.contains("admin")) {
            usersToBeDisEnrolled.remove("admin");
            userParamMap.remove("admin");
         }

         if (usersToBeDisEnrolled.size() > 0) {
            Collections.sort(usersToBeDisEnrolled);
            request.getSession().setAttribute("DISENROLL_USERS_SAM_NAMES", usersToBeDisEnrolled);
            request.getSession().setAttribute("DISENROLL_USERS_OBJECT", userParamMap);
            getDisEnrolledUsers(usersToBeDisEnrolled, userParamMap, result, new JSONObject().put("START_INDEX", 0).put("END_INDEX", 25));
         } else {
            result.put("eSTATUS", "adssp.reports.enroll_rep.disenroll.no_enrolled_users");
         }

         result.put("CONFLICT_DATA", conflictData);
         result.put("NON_ENROLLED_DATA", nonEnrolledData);
         result.put("TOTALCOUNT", usersToBeDisEnrolled.size());
         result.put("CONFLICT_DATA_SIZE", conflictData.length() + nonEnrolledData.size());
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var20);
      }

      return result;
   }

   public static void writeDisEnrollDataToLog(String domainName, Object[] usersToBeDisEnrolled, String action, String status) {
      try {
         long currentTimeMillis = System.currentTimeMillis();
         String dateTime = TimeZoneUtil.getPresentDateTime(new JSONObject(), null);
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
            jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime(new JSONObject(), null));
            jsonLog.put("STATUS", status);
            LogForwarderAPI.getInstance().sendMessage(jsonLog);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static long getSelectedEnrollmentTypes(long[] selectedEnrollmentTypeArr) {
      long selectedEnrollmentType = 0L;

      for (int i = 0; i < selectedEnrollmentTypeArr.length; i++) {
         if (selectedEnrollmentTypeArr[i] == 2097150L) {
            selectedEnrollmentType += 2097150L;
            break;
         }

         selectedEnrollmentType += selectedEnrollmentTypeArr[i];
      }

      return selectedEnrollmentType;
   }

   public static void setSelectedEnrollmentTypes(String[] selectedEnrollmentStatusArr, JSONObject requestObj) {
      try {
         requestObj.put("SELECT_PARTIALLY_ENROLLED_USERS", false);
         requestObj.put("SELECT_FULLY_ENROLLED_USERS", false);

         for (int i = 0; i < selectedEnrollmentStatusArr.length; i++) {
            requestObj.put(selectedEnrollmentStatusArr[i], true);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static JSONArray getEnrollmentFilterOptions(String domainName, Long... authsToExeclude) {
      JSONArray enrollmentTypeOptions = new JSONArray();

      try {
         List<Long> autoEnrollmentAuthList = Arrays.asList(authsToExeclude);
         long[] enrollmentAuthIdsList = CommonUtil.isADSSPDomain(domainName)
            ? SSP_ENROLLMENT_TYPE_IDS
            : (CommonUtil.isLocalUserDomain(domainName) ? LOCAL_USER_ENROLLMENT_TYPE_IDS : ENROLLMENT_TYPE_IDS);
         String[] enrollmentTypeNamesList = CommonUtil.isADSSPDomain(domainName)
            ? SSP_ENROLLMENT_TYPE_NAMES
            : (CommonUtil.isLocalUserDomain(domainName) ? LOCAL_USER_ENROLLMENT_TYPE_NAMES : ENROLLMENT_TYPE_NAMES);

         for (int i = 0; i < enrollmentAuthIdsList.length; i++) {
            if (!autoEnrollmentAuthList.contains(enrollmentAuthIdsList[i])) {
               JSONObject enrollmentType = new JSONObject();
               enrollmentType.put("CLIENT_VALUE", enrollmentTypeNamesList[i]);
               enrollmentType.put("SERVER_VALUE", enrollmentAuthIdsList[i]);
               enrollmentTypeOptions.put(enrollmentType);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception In getEnrollmentFilterOptions ::", (Throwable)var8);
      }

      return enrollmentTypeOptions;
   }

   public static JSONArray getDisenrollHeaderData(String disenrollAttribute) {
      try {
         if (disenrollSampleData == null) {
            disenrollSampleData = new JSONObject();
            disenrollSampleData.put(DISENROLL_ATTRIBUTES[0], Arrays.asList("sAMAccountName", "John", "Martin"));
            disenrollSampleData.put(DISENROLL_ATTRIBUTES[1], Arrays.asList("mobile", "9876543210", "9812345607"));
            disenrollSampleData.put(DISENROLL_ATTRIBUTES[2], Arrays.asList("mail", "john@test.com", "martin.alex@test.com"));
            disenrollSampleData.put(DISENROLL_ATTRIBUTES[3], Arrays.asList("secondaryEmail", "john@test.com", "martin.alex@test.com"));
            disenrollSampleData.put(DISENROLL_ATTRIBUTES[4], Arrays.asList("secondaryMobile", "9876895432", "8976567832"));
            disenrollSampleData.put(ADSSP_DISENROLL_ATTRIBUTES[0], Arrays.asList("NAME", "John", "Martin"));
         }

         if (disenrollSampleData.has(disenrollAttribute)) {
            return (JSONArray)disenrollSampleData.get(disenrollAttribute);
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return null;
   }

   public static String[] getEnrolledUsers(String domainName) {
      String[] users = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), new Integer(1), 0));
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

   public static String[] getStaleUsersDN(String usersTable) {
      String[] staleusers = null;
      ArrayList staleList = new ArrayList();

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("StaleAccountUsers"));
         Join j = new Join(Table.getTable("StaleAccountUsers"), Table.getTable(usersTable), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         sq.addSelectColumn(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(usersTable, "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(usersTable, "DN_STRING"));
         sq.addJoin(j);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(usersTable);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               staleList.add((String)r.get("DN_STRING"));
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

   public static int getNoOfDomainUserInResult(String domainName, Object[] samAccountNames, JSONObject reportData) {
      DataSet dataSet = null;
      Connection connection = null;

      int var10;
      try {
         SelectQuery selectQuery = null;
         String domainUserTable = "";
         Boolean isNonADDomain = CommonUtil.isNonADDomain(domainName);
         if (isNonADDomain) {
            domainUserTable = "AaaLogin";
            selectQuery = getSQForADSSPEnrolledUsers(reportData);
         } else {
            domainUserTable = DomainUtil.getDomainUserTableName(domainName);
            selectQuery = getSQForEnrolledUsers(domainUserTable, reportData);
         }

         Column countColumn = Column.getColumn(null, "*");
         selectQuery.addSelectColumn(countColumn.count());
         Criteria crit = null;
         if (isNonADDomain) {
            crit = selectQuery.getCriteria().and(new Criteria(Column.getColumn(domainUserTable, "NAME"), samAccountNames, 8, false));
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         } else {
            crit = selectQuery.getCriteria().and(new Criteria(Column.getColumn(domainUserTable, USERS_TABLE_COLUMNS[0]), samAccountNames, 8, false));
         }

         selectQuery.setCriteria(crit);
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selectQuery, connection);
         if (!dataSet.next()) {
            return 0;
         }

         var10 = (Integer)dataSet.getValue(1);
      } catch (Exception var14) {
         var14.printStackTrace();
         return 0;
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return var10;
   }

   public static void getDisEnrolledUsers(List usersToBeDisEnrolled, JSONObject userParamMap, JSONObject result, JSONObject navigationParams) {
      try {
         ArrayList usersToBeDisEnrolledNamesList = new ArrayList();
         JSONObject usersToBeDisEnrolledNamesProp = new JSONObject();

         for (int i = navigationParams.optInt("START_INDEX"); i < navigationParams.optInt("END_INDEX") && i < usersToBeDisEnrolled.size(); i++) {
            String disEnrollSamName = (String)usersToBeDisEnrolled.get(i);
            usersToBeDisEnrolledNamesList.add(disEnrollSamName);
            usersToBeDisEnrolledNamesProp.put(disEnrollSamName, userParamMap.get(disEnrollSamName));
         }

         result.put("ORDERED_SAM_ACCOUNT_NAMES", usersToBeDisEnrolledNamesList);
         result.put("USERS_TO_BE_DISENROLLED", usersToBeDisEnrolledNamesProp);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getDisEnrolledUsers :: ", (Throwable)var8);
      }
   }

   public static void setSelectedUsers(JSONObject usersToBeDisEnrolledObject, JSONArray usersList, JSONArray usersIsSelectedArr) {
      try {
         for (int i = 0; i < usersList.length() && i < usersIsSelectedArr.length(); i++) {
            JSONObject usersProp = usersToBeDisEnrolledObject.optJSONObject(usersList.getString(i));
            usersProp.put("IS_SELECTED", usersIsSelectedArr.getBoolean(i));
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in setSelectedUsers :: ", (Throwable)var5);
      }
   }

   public static JSONObject getUsersEnrollmentTypeValue(String[] userNames, String domainName) {
      DataSet dataSet = null;
      Connection connection = null;
      JSONObject usersVsEnrollmentType = new JSONObject();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPUserPropertyMap"));
         selectQuery.addJoin(
            new Join(Table.getTable("SSPUserPropertyMap"), Table.getTable("AaaLogin"), new String[]{"USER_LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2)
         );
         if (CommonUtil.isADDomain(domainName)) {
            String usersTable = DomainUtil.getDomainUserTableName(domainName);
            selectQuery.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
         }

         selectQuery.setCriteria(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         if (userNames.length > 0) {
            selectQuery.setCriteria(selectQuery.getCriteria().and(new Criteria(Column.getColumn("AaaLogin", "NAME"), userNames, 8, false)));
         }

         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"));
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            usersVsEnrollmentType.put(dataSet.getAsString(1), dataSet.getAsLong(2));
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in getUsersEnrollmentTypeValue :: ", (Throwable)var10);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return usersVsEnrollmentType;
   }
}
