package com.adventnet.sym.adsm.common.server.reports.enrollment;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DBUtil;
import com.manageengine.ads.fw.mobile.pushnotification.PushNotificationConstants;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;

public class EnrollHandler implements PushNotificationConstants {
   private static Logger logger = Logger.getLogger(EnrollHandler.class.getName());
   public static final String[] DEFAULT_COLUMNS = new String[]{"SAM_ACCOUNT_NAME", "DISPLAY_NAME", "E_MAIL", "MOBILE_NUMBER", "OU_NAME"};
   public static final String[] DEFAULT_COLUMNS_DISPLAY = new String[]{
      "adssp.reports.common.text.sam_name",
      "adssp.reports.common.text.display_name_txt",
      "adssp.reports.common.text.e_mail",
      "adssp.reports.common.text.mob_num",
      "adssp.common.text.ou_name"
   };
   public static final String[] ENROLL_COLUMNS = new String[]{
      "SAM_ACCOUNT_NAME", "DISPLAY_NAME", "EMAIL_ADDRESSES", "MOBILE_NUMBERS", "OU_NAME", "ENROLLED_TIME", "MODIFIED_TIME", "REGISTRATION_STATUS"
   };
   public static final String[] ENROLL_COLUMNS_DISPLAY = new String[]{
      "adssp.reports.common.text.sam_name",
      "adssp.reports.common.text.display_name_txt",
      "adssp.reports.common.text.e_mail",
      "adssp.reports.common.text.mob_num",
      "adssp.common.text.ou_name",
      "adssp.reports.enroll_rep.enroll.head_enrolled_time",
      "adssp.reports.enroll_rep.enroll.head_modified_time",
      "adssp.reports.enroll_rep.enroll.registration_status"
   };
   public static final String[] PUSH_REG_DEVICE_COLUMNS = new String[]{
      "SAM_ACCOUNT_NAME", "DOMAINNAME", "MAPP_PLATFORM", "DEVICE_MODEL", "DEVICE_OS_VERSION", "MAPP_STATUS", "DEVICE_INSTALLATION_ID"
   };
   public static final String[] PUSH_REG_DEVICE_COLUMNS_DISPLAY = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.common.text.domain_name",
      "adssp.reports.audit_report.push_device_platform",
      "adssp.reports.audit_report.push_device_productName",
      "adssp.reports.audit_report.push_device_osVersion",
      "adssp.reports.enroll_report.push_device_status"
   };
   public static final String[] USER_TABLE_COLUMNS = new String[]{"SAM_ACCOUNT_NAME", "DISPLAY_NAME", "E_MAIL", "MOBILE_NUMBER", "OU_NAME", "OTHER_MOBILE"};

   public static int getEnrolledUsersCount(Hashtable reportData) throws Exception {
      int count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTable = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery subQuery = EnrollUtil.getSQForEnrolledUsers(usersTable, reportData);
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
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static ArrayList getEnrolledUsersList(Hashtable reportData) throws Exception {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTable = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery sq = EnrollUtil.getSQForEnrolledUsers(usersTable, reportData);
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "ENROLLED_TIME"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "MODIFIED_TIME"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
         sq.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));

         for (String str : USER_TABLE_COLUMNS) {
            sq.addSelectColumn(Column.getColumn(usersTable, str));
         }

         String sortColumn = (String)reportData.get("SORT_COLUMN");
         String sortTable = usersTable;
         boolean sortType = (Boolean)reportData.get("ASCENDING");
         String searchString = (String)reportData.get("SEARCH_STRING");
         if (sortColumn != null && (sortColumn.equals("EMAIL_ADDRESSES") || sortColumn.equals("MOBILE_NUMBERS"))
            || searchString != null && (searchString.contains("EMAIL_ADDRESSES") || searchString.contains("MOBILE_NUMBERS"))) {
            sq.addGroupByColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "ENROLLED_TIME"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "MODIFIED_TIME"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
            sq.addGroupByColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
            sq.addGroupByColumn(Column.getColumn("AaaLogin", "NAME"));

            for (String str : USER_TABLE_COLUMNS) {
               sq.addGroupByColumn(Column.getColumn(usersTable, str));
            }
         }

         if (sortColumn.equals("ENROLLED_TIME") || sortColumn.equals("MODIFIED_TIME") || sortColumn.equals("REGISTRATION_STATUS")) {
            sortTable = "SSPUserPropertyMap";
         }

         if (sortColumn.equals("EMAIL_ADDRESSES")) {
            Column secondaryMailColumn = Column.createFunction("MIN", new Object[]{Column.getColumn("SECONDARY_MAIL_TABLE", "REGISTERED_CONTACT_VALUE")});
            secondaryMailColumn.setType(-15);
            secondaryMailColumn.setColumnAlias("SECONDARY_MAIL");
            sq.addSortColumn(new SortColumn(Column.getColumn(usersTable, "E_MAIL"), sortType));
            sq.addSortColumn(new SortColumn(secondaryMailColumn, sortType));
         } else if (sortColumn.equals("MOBILE_NUMBERS")) {
            Column secondaryMobileColumn = Column.createFunction("MIN", new Object[]{Column.getColumn("SECONDARY_MOBILE_TABLE", "REGISTERED_CONTACT_VALUE")});
            secondaryMobileColumn.setType(-15);
            secondaryMobileColumn.setColumnAlias("SECONDARY_MOBILE");
            Column tempCol = Column.createFunction(
               "CONCAT", new Object[]{Column.getColumn(usersTable, "MOBILE_NUMBER"), Column.getColumn(usersTable, "OTHER_MOBILE")}
            );
            tempCol.setType(-15);
            sq.addSortColumn(new SortColumn(tempCol, sortType));
            sq.addSortColumn(new SortColumn(secondaryMobileColumn, sortType));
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
            Properties p = new Properties();

            for (String str : USER_TABLE_COLUMNS) {
               String val = dataSet.getString(str);
               if (val == null) {
                  val = "-";
               }

               if ("E_MAIL".equals(str) || "MOBILE_NUMBER".equals(str) || "OTHER_MOBILE".equals(str)) {
                  val = val.replaceAll(",", ", ");
               }

               p.put(str, val);
            }

            if (!"-".equals(p.getProperty("OTHER_MOBILE"))) {
               String mob = "-".equals(p.getProperty("MOBILE_NUMBER"))
                  ? p.getProperty("OTHER_MOBILE")
                  : p.getProperty("MOBILE_NUMBER") + ", " + p.getProperty("OTHER_MOBILE").replaceAll(",", ", ");
               p.put("MOBILE_NUMBER", mob);
            }

            Hashtable mailMobData = getMailMobileData(
               dataSet.getAsLong("USER_LOGIN_ID"),
               (sortColumn.equals("EMAIL_ADDRESSES") || sortColumn.equals("MOBILE_NUMBERS")) && (Boolean)reportData.get("ASCENDING")
            );
            String mob = "-".equals(p.getProperty("MOBILE_NUMBER"))
               ? (String)mailMobData.get("MOBILE")
               : p.getProperty("MOBILE_NUMBER") + ", " + ((String)mailMobData.get("MOBILE")).replaceAll(",", ", ");
            mob = mob.endsWith(", ") ? mob.substring(0, mob.length() - 2) : mob;
            p.put("MOBILE_NUMBER", mob);
            if (!"-".equals(p.getProperty("MOBILE_NUMBER"))) {
               String[] mobileList = p.getProperty("MOBILE_NUMBER")
                  .replaceAll("  ,", ",")
                  .replaceAll(" ,", ",")
                  .replaceAll(", ", ",")
                  .replaceAll(",  ", ",")
                  .split(",");
               Set<String> duplicatesRemoved = new HashSet<>(Arrays.asList(mobileList));
               String moblist = duplicatesRemoved.toString();
               p.put("MOBILE_NUMBER", moblist.substring(1, moblist.length() - 1));
            }

            String email = "-".equals(p.getProperty("E_MAIL"))
               ? (String)mailMobData.get("MAIL")
               : p.getProperty("E_MAIL") + ", " + ((String)mailMobData.get("MAIL")).replaceAll(",", ", ");
            email = email.endsWith(", ") ? email.substring(0, email.length() - 2) : email;
            p.put("E_MAIL", email);
            if (!"-".equals(p.getProperty("E_MAIL"))) {
               String[] mailList = p.getProperty("E_MAIL").replaceAll("  ,", ",").replaceAll(" ,", ",").replaceAll(", ", ",").replaceAll(",  ", ",").split(",");
               Set<String> duplicatesRemoved = new HashSet<>(Arrays.asList(mailList));
               String maillist = duplicatesRemoved.toString();
               p.put("E_MAIL", maillist.substring(1, maillist.length() - 1));
            }

            p.put("ENROLLED_TIME", dataSet.getLong("ENROLLED_TIME"));
            p.put("MODIFIED_TIME", dataSet.getLong("MODIFIED_TIME"));
            p.put("REGISTRATION_STATUS", dataSet.getLong("REGISTRATION_STATUS"));
            p.put("IS_PARTIALLY_ENROLLED", dataSet.getInt("IS_PARTIALLY_ENROLLED"));
            list.add(p);
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      logger.log(Level.INFO, "getEnrolledUsersList method Ends with count of :: " + list.size());
      return list;
   }

   public static Hashtable getMailMobileData(Long loginId, Boolean isAscending) {
      Hashtable result = new Hashtable();
      String mailString = "";
      String mobileString = "";

      try {
         Criteria c = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPVerificationCodeEnrollment", c);
         dataObject.sortRows(
            "SSPVerificationCodeEnrollment",
            new SortColumn[]{new SortColumn(Column.getColumn("SSPVerificationCodeEnrollment", "REGISTERED_CONTACT_VALUE"), isAscending)}
         );
         if (!dataObject.isEmpty()) {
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

   public static int getNonEnrolledUsersCount(Hashtable reportData) throws Exception {
      int count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTableName = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery sq = EnrollUtil.getSQForNonEnrolledUsers(usersTableName, reportData);
         Column col = new Column(null, "*").count();
         sq.addSelectColumn(col);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         logger.log(Level.INFO, "getNonEnrolledUserCount method called");
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }

         logger.log(Level.INFO, "Total Non-Enrolled Users :: " + count + " ::For Domain :: " + domainName);
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static int getPushRegisteredDevicesCount(Hashtable reportData) {
      int count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTableName = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery sQuery = EnrollUtil.getSQForPushRegisteredDevices(usersTableName, reportData);
         Column col = new Column(null, "*").count();
         sQuery.addSelectColumn(col);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         logger.log(Level.INFO, "getNonEnrolledUserCount method called");
         dataSet = relAPI.executeQuery(sQuery, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }

         logger.log(Level.INFO, "Total Push Registered Devices :: " + count + " ::For Domain :: " + domainName);
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static ArrayList getPushRegisteredDevicesList(Hashtable reportData) {
      ArrayList list = new ArrayList();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         logger.log(Level.INFO, "getPushRegisteredDevicesList method called");
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = getDSForPushRegisteredDevices(connection, reportData);

         while (dataSet.next()) {
            Properties p = new Properties();

            for (String str : PUSH_REG_DEVICE_COLUMNS) {
               String val = dataSet.getString(str);
               if (val == null) {
                  val = "";
               }

               p.put(str, val);
            }

            list.add(p);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static DataSet getDSForPushRegisteredDevices(Connection connection, Hashtable reportData) {
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTableName = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery sQuery = EnrollUtil.getSQForPushRegisteredDevices(usersTableName, reportData);
         RelationalAPI r = RelationalAPI.getInstance();
         sQuery.addSelectColumn(new Column(usersTableName, "SAM_ACCOUNT_NAME"));
         sQuery.addSelectColumn(new Column("AaaLogin", "DOMAINNAME"));
         sQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sQuery.addSelectColumn(new Column("ADSMobileRegistration", "DEVICE_INSTALLATION_ID"));
         sQuery.addSelectColumn(new Column("ADSMobileApplications", "MAPP_PLATFORM"));
         sQuery.addSelectColumn(new Column("ADSMobileRegistration", "DEVICE_MODEL"));
         sQuery.addSelectColumn(new Column("ADSMobileRegistration", "DEVICE_OS_VERSION"));
         sQuery.addSelectColumn(new Column("ADSMobileRegistration", "MAPP_STATUS"));
         if (!(Boolean)reportData.get("EXPORT")) {
            int startIndex = (Integer)reportData.get("START_INDEX");
            int numOfObjects = (Integer)reportData.get("NO_OF_OBJECTS");
            sQuery.setRange(new Range(startIndex, numOfObjects));
         }

         String sortColumn = (String)reportData.get("SORT_COLUMN");
         if (sortColumn != null) {
            String table = usersTableName;
            if (sortColumn.equalsIgnoreCase("MAPP_PLATFORM")) {
               table = "ADSMobileApplications";
            } else if (sortColumn.equalsIgnoreCase("DEVICE_MODEL") || sortColumn.equals("DEVICE_OS_VERSION") || sortColumn.equalsIgnoreCase("MAPP_STATUS")) {
               table = "ADSMobileRegistration";
            } else if (sortColumn.equalsIgnoreCase("DOMAINNAME")) {
               table = "AaaLogin";
            }

            sQuery.addSortColumn(new SortColumn(Column.getColumn(table, sortColumn), (Boolean)reportData.get("ASCENDING")));
         }

         dataSet = RelationalAPI.getInstance().executeQuery(sQuery, connection);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return dataSet;
   }

   public static ArrayList getNonEnrolledUsersList(Hashtable reportData) throws Exception {
      ArrayList list = new ArrayList();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         logger.log(Level.INFO, "getNonEnrolledUsersList method called");
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = getDSForNonEnrolled(connection, reportData, DEFAULT_COLUMNS);
         Boolean isExport = (Boolean)reportData.get("EXPORT");

         while (dataSet.next()) {
            Properties p = new Properties();

            for (String str : DEFAULT_COLUMNS) {
               String val = dataSet.getString(str);
               if (val == null) {
                  val = "-";
               }

               if (isExport && val.length() > 30) {
                  val = val.replaceAll(",", ", ");
               }

               p.put(str, val);
            }

            list.add(p);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      logger.log(Level.INFO, "getNonEnrolledUsersList method ends with count :: " + list.size());
      return list;
   }

   public static DataSet getDSForNonEnrolled(Connection connection, Hashtable reportData, String[] selColumns) throws Exception {
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTableName = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery sq = EnrollUtil.getSQForNonEnrolledUsers(usersTableName, reportData);
         sq.addSelectColumn(Column.getColumn(usersTableName, "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(usersTableName, "DN_STRING"));
         sq.addSelectColumn(Column.getColumn(usersTableName, "OU_NAME"));
         if (selColumns == null) {
            selColumns = DEFAULT_COLUMNS;
         }

         for (String str : selColumns) {
            Column col = Column.getColumn(usersTableName, str);
            if (!sq.getSelectColumns().contains(col)) {
               sq.addSelectColumn(col);
            }
         }

         if (!(Boolean)reportData.get("EXPORT")) {
            int startIndex = (Integer)reportData.get("START_INDEX");
            int numOfObjects = (Integer)reportData.get("NO_OF_OBJECTS");
            sq.setRange(new Range(startIndex, numOfObjects));
         }

         String sortColumn = (String)reportData.get("SORT_COLUMN");
         if (sortColumn != null) {
            sq.addSortColumn(new SortColumn(Column.getColumn(usersTableName, sortColumn), (Boolean)reportData.get("ASCENDING")));
         }

         logger.log(Level.INFO, "getNonEnrolledUsersList method called");
         dataSet = RelationalAPI.getInstance().executeQuery(sq, connection);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return dataSet;
   }

   public static DataSet getDSForNonEnrolled(Connection connection, String domainName, ArrayList ouList, boolean inheritChildOUs, String[] selectColumns) throws Exception {
      return getDSForNonEnrolled(connection, domainName, ouList, inheritChildOUs, null, selectColumns);
   }

   public static DataSet getDSForNonEnrolled(
      Connection connection, String domainName, ArrayList ouList, boolean inheritChildOUs, ArrayList groupList, String[] selectColumns
   ) throws Exception {
      Hashtable reportData = new Hashtable();
      reportData.put("DOMAIN_NAME", domainName);
      if (ouList != null) {
         reportData.put("OU_LIST", ouList);
      }

      if (groupList != null) {
         reportData.put("GROUP_LIST", groupList);
      }

      reportData.put("INHERIT_CHILD_OUS", inheritChildOUs);
      reportData.put("EXPORT", true);
      reportData.put("ASCENDING", true);
      reportData.put("SHOW_NOTIFIED", false);
      return getDSForNonEnrolled(connection, reportData, selectColumns);
   }

   public static void disenrollListOfUsers(String domainName, String[] users, Long selectedEnrollmentTypes, Hashtable reportData, boolean isIN) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("AaaLogin");
         deleteQuery.addJoin(
            new Join(Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2)
         );
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(EnrollUtil.getAllStatusSelectedEnrollmentTypesCrit(selectedEnrollmentTypes, reportData));
         int queryConstant = isIN ? 8 : 9;
         crit = crit.and(Column.getColumn("AaaLogin", "NAME"), users, queryConstant, false);
         deleteQuery.setCriteria(crit);
         logger.log(Level.INFO, "Enrollment Delete Query : " + RelationalAPI.getInstance().getDeleteSQL(deleteQuery));
         CommonUtil.getPersistence().delete(deleteQuery);
         clearTFATrustDetails(domainName, users, isIN);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static ArrayList getDisenrollListOfUsers(String domainName, String[] users, Long selectedEnrollmentTypes, Hashtable reportData, boolean isIN) {
      ArrayList selectedSIDs = new ArrayList();

      try {
         SelectQuery selQuery = new SelectQueryImpl(new Table("AaaLogin"));
         selQuery.addJoin(
            new Join(Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2)
         );
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(EnrollUtil.getAllStatusSelectedEnrollmentTypesCrit(selectedEnrollmentTypes, reportData));
         int queryConstant = isIN ? 8 : 9;
         crit = crit.and(Column.getColumn("AaaLogin", "NAME"), users, queryConstant, false);
         selQuery.setCriteria(crit);
         selQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         DataObject dobj = CommonUtil.getPersistence().get(selQuery);
         if (!dobj.isEmpty()) {
            Iterator it = dobj.getRows("AaaLogin");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               selectedSIDs.add(row.get("NAME"));
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return selectedSIDs;
   }

   private static void clearTFATrustDetails(String domainName, String[] users, boolean isIN) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPTFATrust");
         Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0, false);
         int queryConstant = isIN ? 8 : 9;
         crit = crit.and(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), users, queryConstant, false);
         deleteQuery.setCriteria(crit);
         CommonUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void generateDisenrollSampleCsv(String disenrollAttribute) {
      FileOutputStream fos = null;
      OutputStreamWriter osr = null;
      BufferedWriter out = null;

      try {
         JSONArray csvFileData = EnrollUtil.getDisenrollHeaderData(disenrollAttribute);
         if (csvFileData != null) {
            String productHomeDir = System.getProperty("server.home");
            String filePath = productHomeDir
               + File.separator
               + "webapps"
               + File.separator
               + "adssp"
               + File.separator
               + "html"
               + File.separator
               + "disenrollSample.csv";
            fos = new FileOutputStream(filePath);
            osr = new OutputStreamWriter(fos, System.getProperty("file.encoding"));
            out = new BufferedWriter(osr);

            for (int i = 0; i < csvFileData.length(); i++) {
               if (FileUtil.isWritePermitted(new File(filePath).getCanonicalPath(), WHITE_LISTED_FILE_PATHS.ENROLLMENT_REPORT)) {
                  out.write(csvFileData.getString(i));
                  out.newLine();
               }
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         try {
            out.close();
            osr.close();
            fos.close();
         } catch (Exception var15) {
            var15.printStackTrace();
         }
      }
   }

   public static int getNoOfDomainUserInResult(String domainName, Object[] samAccountNames, Hashtable reportData) {
      DataSet dataSet = null;
      Connection connection = null;

      int var10;
      try {
         String domainUserTable = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery selectQuery = EnrollUtil.getSQForEnrolledUsers(domainUserTable, reportData);
         Column countColumn = Column.getColumn(null, "*");
         selectQuery.addSelectColumn(countColumn.count());
         int queryConstant = 8;
         if (reportData.get("isIn") != null && !(Boolean)reportData.get("isIn")) {
            queryConstant = 9;
         }

         Criteria crit = selectQuery.getCriteria()
            .and(new Criteria(Column.getColumn(domainUserTable, USER_TABLE_COLUMNS[0]), samAccountNames, queryConstant, false));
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
}
