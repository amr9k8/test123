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
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserAccountControlUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class NonEnrolledUsersReportUtil extends EnrollmentReportHandler {
   private static Logger logger = Logger.getLogger(NonEnrolledUsersReportUtil.class.getName());

   public static ArrayList getNonEnrolledUsersList(JSONObject reportData, JSONObject requestObj) throws Exception {
      ArrayList list = new ArrayList();
      DataSet dataSet = null;
      Connection connection = null;
      ADSSPResourceBundle rb = null;
      new JSONObject();
      JSONObject customDateFormat;
      if (requestObj != null && requestObj.length() > 0) {
         customDateFormat = TimeZoneUtil.getCustomDateFormat(requestObj);
         rb = ResourceBundleMgr.getInstance().getBundle(requestObj);
      } else {
         customDateFormat = TimeZoneUtil.getCustomDateFormat(1L);
         rb = ResourceBundleMgr.getInstance().getBundle();
      }

      try {
         reportData.put("CUSTOM_DATE_FORMAT", customDateFormat);
         logger.log(Level.INFO, "getNonEnrolledUsersList method called");
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = getDSForNonEnrolled(connection, reportData);
         JSONArray selectedAttributeList = reportData.optJSONArray("ATTRIBUTE_LIST");
         Boolean isExport = (Boolean)reportData.get("EXPORT");
         String exportType = reportData.optString("REPORT_TYPE");

         while (dataSet.next()) {
            JSONObject resultObj = ReportUtil.getResultSet(selectedAttributeList, dataSet, reportData, rb);
            resultObj.put("OBJECT_GUID", dataSet.getString("OBJECT_GUID"));
            if (isExport) {
               CommonUtil.escapeFormulaInjectionInJson(resultObj, exportType);
            }

            list.add(resultObj);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      logger.log(Level.INFO, "getNonEnrolledUsersList method ends with count :: " + list.size());
      return list;
   }

   public static int getNonEnrolledUsersCount(JSONObject reportData) throws Exception {
      int count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         SelectQuery sq = null;
         if ("localusers.domain".equalsIgnoreCase(domainName)) {
            sq = new SelectQueryImpl(Table.getTable("SSPUserPropertyMap"));
            sq.addJoin(new Join(Table.getTable("SSPUserPropertyMap"), Table.getTable("AaaLogin"), new String[]{"USER_LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
            Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
            crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 0));
            sq.setCriteria(crit);
         } else {
            String usersTableName = DomainUtil.getDomainUserTableName(domainName);
            sq = getSQForNonEnrolledUsers(usersTableName, reportData);
         }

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
      } catch (Exception var11) {
         var11.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static DataSet getDSForNonEnrolled(Connection connection, JSONObject reportData) throws Exception {
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTableName = DomainUtil.getDomainUserTableName(domainName);
         SelectQuery sq = getSQForNonEnrolledUsers(usersTableName, reportData);
         JSONArray selectedAttributeListArray = reportData.optJSONArray("ATTRIBUTE_LIST");
         String sortColumn = (String)reportData.get("SORT_COLUMN");
         String sortByTable = usersTableName;
         if (reportData.optString("isPrimaryGroupIdSelected").equalsIgnoreCase("true")) {
            sq.addSelectColumn(Column.getColumn(DomainUtil.getDomainGroupTableName(domainName), "DISPLAY_NAME", "PRIMARY_GROUP_ID"));
         }

         for (int i = 0; i < selectedAttributeListArray.length(); i++) {
            JSONObject columnValues = (JSONObject)selectedAttributeListArray.get(i);
            String columnName = columnValues.optString("ATTRIB_COLUMN_NAME");
            String tableName = columnValues.optString("TABLE_NAME");
            if (!columnName.equals("OBJECT_GUID") && !columnName.equals("PRIMARY_GROUP_ID")) {
               sq.addSelectColumn(Column.getColumn(tableName, columnName));
               if (sortColumn.equals(columnName)) {
                  sortByTable = tableName;
               }
            }
         }

         sq.addSelectColumn(Column.getColumn(usersTableName, "OBJECT_GUID"));
         if (!(Boolean)reportData.get("EXPORT")) {
            int startIndex = (Integer)reportData.get("START_INDEX");
            int numOfObjects = (Integer)reportData.get("NO_OF_OBJECTS");
            sq.setRange(new Range(startIndex, numOfObjects));
         }

         if (sortColumn != null) {
            sq.addSortColumn(new SortColumn(Column.getColumn(sortByTable, sortColumn), (Boolean)reportData.get("ASCENDING")));
         }

         logger.log(Level.INFO, "getNonEnrolledUsersList method called");
         dataSet = RelationalAPI.getInstance().executeQuery(sq, connection);
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return dataSet;
   }

   public static DataSet getDSForNonEnrolled(Connection connection, String domainName, ArrayList ouList, boolean inheritChildOUs, String[] selectColumns) throws Exception {
      return getDSForNonEnrolled(connection, domainName, ouList, inheritChildOUs, null, selectColumns);
   }

   public static DataSet getDSForNonEnrolled(
      Connection connection, String domainName, ArrayList ouList, boolean inheritChildOUs, ArrayList groupList, String[] selectColumns
   ) throws Exception {
      JSONObject reportData = new JSONObject();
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
      return getDSForNonEnrolled(connection, reportData);
   }

   public static SelectQuery getSQForNonEnrolledUsers(String usersTableName, JSONObject reportData) {
      Table usersTable = Table.getTable(usersTableName);
      SelectQuery sq = new SelectQueryImpl(usersTable);

      try {
         if (!DBUtil.isMySQL4()) {
            return getMySQLSQForNonEnrolledUsers(usersTableName, reportData);
         }

         String domainName = (String)reportData.get("DOMAIN_NAME");
         String domainGroupTable = DomainUtil.getDomainGroupTableName(domainName);
         String searchString = (String)reportData.get("SEARCH_STRING");
         JSONArray ouList = reportData.optJSONArray("OU_LIST");
         JSONArray selectedAttributeList = reportData.optJSONArray("ATTRIBUTE_LIST");
         String[] groupList = CommonUtil.getArrayFromJSONArray(reportData.optJSONArray("GROUP_LIST"));
         boolean showNotified = (Boolean)reportData.get("SHOW_NOTIFIED");
         boolean inheritChildOUs = true;
         if (reportData.has("INHERIT_CHILD_OUS")) {
            Object inherit = reportData.opt("INHERIT_CHILD_OUS");
            inheritChildOUs = inherit == null || (Boolean)inherit;
         }

         if (showNotified) {
            Join join = new Join(usersTable, Table.getTable("SSPEnrollDeliveryStatus"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
            sq.addJoin(join);
         }

         String[] users = EnrolledUsersReportUtil.getEnrolledUsers(domainName);
         String[] staleUsers = EnrolledUsersReportUtil.getStaleUsers(usersTableName);
         Criteria crit = new Criteria(Column.getColumn(usersTableName, "SAM_ACCOUNT_NAME"), users, 9, false);
         crit = crit.and(new Criteria(Column.getColumn(usersTableName, "OBJECT_GUID"), staleUsers, 9));
         Criteria ouGroupCriteria = null;
         if (ouList != null && ouList.length() > 0) {
            ouGroupCriteria = OUUtil.getOUCriteria(usersTableName, ouList, inheritChildOUs);
         }

         try {
            if (groupList != null && groupList.length > 0) {
               Join enrollGroupJoin = new Join(
                  usersTable, Table.getTable("ADSMGroupMembers"), new String[]{"OBJECT_GUID"}, new String[]{"GROUP_MEMBER_OBJECTGUID"}, 1
               );
               sq.addJoin(enrollGroupJoin);
               Criteria crit1 = new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "DISTINGUISHED_NAME"), groupList, 8);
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
         } catch (Exception var25) {
            var25.printStackTrace();
         }

         if (ouGroupCriteria != null) {
            crit = crit.and(ouGroupCriteria);
         }

         if (searchString != null && !searchString.equals("")) {
            String[] splittedSearchStr = searchString.split(Pattern.quote("||"));

            for (String param : splittedSearchStr) {
               String searchByTable = null;
               String[] searchArr = param.split("=", 2);
               if ("PRIMARY_GROUP_ID".equalsIgnoreCase(searchArr[0])) {
                  crit = crit.and(getSearchCriteria(domainGroupTable, param));
               } else {
                  searchByTable = ReportUtil.getTableNameForSearchString(searchArr[0], selectedAttributeList);
                  crit = crit.and(getSearchCriteria(searchByTable, param));
               }
            }
         }

         sq.setCriteria(crit);
      } catch (Exception var26) {
         var26.printStackTrace();
      }

      return sq;
   }

   public static SelectQuery getMySQLSQForNonEnrolledUsers(String usersTableName, JSONObject reportData) {
      Table usersTable = Table.getTable(usersTableName);
      SelectQuery sq = new SelectQueryImpl(usersTable);

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String groupTableName = DomainUtil.getDomainGroupTableName(domainName);
         String searchString = (String)reportData.get("SEARCH_STRING");
         JSONArray ouList = reportData.optJSONArray("OU_LIST");
         String[] groupList = CommonUtil.getArrayFromJSONArray(reportData.optJSONArray("GROUP_LIST"));
         JSONArray selectedAttributeList = reportData.optJSONArray("ATTRIBUTE_LIST");
         boolean showNotified = (Boolean)reportData.get("SHOW_NOTIFIED");
         boolean inheritChildOUs = true;
         if (reportData.has("INHERIT_CHILD_OUS")) {
            Object inherit = reportData.opt("INHERIT_CHILD_OUS");
            inheritChildOUs = inherit == null || (Boolean)inherit;
         }

         Join staleJoin = new Join(usersTable, Table.getTable("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         sq.addJoin(staleJoin);
         Criteria crit = new Criteria(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"), null, 0);
         if (showNotified) {
            Join join = new Join(usersTable, Table.getTable("SSPEnrollDeliveryStatus"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
            sq.addJoin(join);
         }

         if (reportData.optInt("CUSTOM_ATTRIB_COUNT") != 0) {
            sq.addJoin(new Join(usersTable, Table.getTable("ADSMUserCustomDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1));
         }

         if (reportData.optString("isPrimaryGroupIdSelected").equalsIgnoreCase("true")) {
            Criteria groupCrit = new Criteria(Column.getColumn(usersTableName, "PRIMARY_GROUP_ID"), Column.getColumn(groupTableName, "GROUP_ID"), 0);
            sq.addJoin(new Join(usersTableName, usersTableName, groupTableName, groupTableName, groupCrit, 1));
         }

         SelectQuery subQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Criteria enrollCrit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         enrollCrit = enrollCrit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), new Integer(1), 0));
         subQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         subQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         subQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         subQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         subQuery.addJoin(
            new Join(Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2)
         );
         subQuery.setCriteria(enrollCrit);
         DerivedTable enrolledUsersTable = new DerivedTable("AaaLogin", subQuery);
         Join enrollJoin = new Join(usersTable, enrolledUsersTable, new String[]{"SAM_ACCOUNT_NAME"}, new String[]{"NAME"}, 1);
         sq.addJoin(enrollJoin);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), null, 0));
         Criteria ouGroupCriteria = null;
         if (ouList != null && !ouList.isEmpty()) {
            ouGroupCriteria = OUUtil.getOUCriteria(usersTableName, ouList, inheritChildOUs);
         }

         try {
            if (groupList != null && groupList.length > 0) {
               Join enrollGroupJoin = new Join(
                  usersTable, Table.getTable("ADSMGroupMembers"), new String[]{"OBJECT_GUID"}, new String[]{"GROUP_MEMBER_OBJECTGUID"}, 1
               );
               sq.addJoin(enrollGroupJoin);
               Criteria groupDNcrit = new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "DISTINGUISHED_NAME"), groupList, 8);
               ArrayList primaryGroupId = new ArrayList();
               ArrayList objectGUIDList = new ArrayList();
               DataObject obj = CommonUtil.getPersistence().get("ADSMGroupGeneralDetails", groupDNcrit);
               if (!obj.isEmpty()) {
                  Iterator it = obj.getRows("ADSMGroupGeneralDetails");

                  while (it.hasNext()) {
                     Row r = (Row)it.next();
                     String SID = (String)r.get("SID_STRING");
                     objectGUIDList.add((String)r.get("OBJECT_GUID"));
                     String value = SID.substring(SID.lastIndexOf(45) + 1);
                     primaryGroupId.add(value);
                  }

                  Criteria c = new Criteria(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"), objectGUIDList.toArray(), 8);
                  c = c.or(new Criteria(Column.getColumn(usersTableName, "PRIMARY_GROUP_ID"), primaryGroupId.toArray(), 8));
                  if (ouGroupCriteria != null) {
                     ouGroupCriteria = ouGroupCriteria.or(c);
                  } else {
                     ouGroupCriteria = c;
                  }
               }
            }
         } catch (Exception var28) {
            var28.printStackTrace();
         }

         if (ouGroupCriteria != null) {
            crit = crit.and(ouGroupCriteria);
         }

         if (searchString != null && !searchString.equals("")) {
            String[] searchStringArr = searchString.split(Pattern.quote("||"));

            for (String param : searchStringArr) {
               String searchByTable = null;
               String[] searchArr = param.split("=", 2);
               if ("PRIMARY_GROUP_ID".equalsIgnoreCase(searchArr[0])) {
                  crit = crit.and(getSearchCriteria(groupTableName, param));
               } else {
                  searchByTable = ReportUtil.getTableNameForSearchString(searchArr[0], selectedAttributeList);
                  crit = crit.and(getSearchCriteria(searchByTable, param));
               }
            }
         }

         sq.setCriteria(crit);
      } catch (Exception var29) {
         logger.log(Level.INFO, "Exception in getMySQLSQForNonEnrolledUsers method    ", (Throwable)var29);
      }

      return sq;
   }

   public static DataSet getDSNonEnrolledPNConfigUsers(
      Connection connection, String domainName, ArrayList ouList, ArrayList groupList, boolean showNotified, boolean dontInheritChildOUs, String[] attrList
   ) {
      DataSet dataSet = null;

      try {
         String users_Table = com.adventnet.sym.adsm.common.server.util.CommonUtil.getDomainUserTableName(domainName);
         Table pnRegTable = Table.getTable("ADSMobileRegistration");
         SelectQueryImpl sq = new SelectQueryImpl(pnRegTable);
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         Table aaaLogin = Table.getTable("AaaLogin");
         Join pnRegTableJoin = new Join(pnRegTable, Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         sq.addJoin(pnRegTableJoin);
         Join aaaTablejoin = new Join(aaaLogin, Table.getTable(users_Table), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         sq.addJoin(aaaTablejoin);
         if (showNotified) {
            Join join = new Join(
               Table.getTable(users_Table), Table.getTable("SSPEnrollDeliveryStatus"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2
            );
            sq.addJoin(join);
         }

         Join enrollJoin = new Join(aaaLogin, Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         sq.addJoin(enrollJoin);
         Criteria nonEnrolledUserCriteria = new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), null, 0);
         nonEnrolledUserCriteria = nonEnrolledUserCriteria.or(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), new Integer(0), 0));
         crit = crit.and(nonEnrolledUserCriteria);
         crit = crit.and(UserAccountControlUtil.getCriteriaForEnabledUsers(users_Table));
         crit = crit.and(UserAccountControlUtil.getCriteriaForUnExpiredUsers(users_Table));
         Criteria ouGroupCriteria = null;
         if (ouList != null && !ouList.isEmpty()) {
            JSONArray ouArray = new JSONArray(ouList);
            ouGroupCriteria = OUUtil.getOUCriteria(users_Table, ouArray, !dontInheritChildOUs);
         }

         try {
            if (groupList != null) {
               Join enrollGroupJoin = new Join(
                  Table.getTable(users_Table), Table.getTable("ADSMGroupMembers"), new String[]{"OBJECT_GUID"}, new String[]{"GROUP_MEMBER_OBJECTGUID"}, 1
               );
               sq.addJoin(enrollGroupJoin);
               Criteria crit1 = new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "DISTINGUISHED_NAME"), groupList.toArray(), 8);
               ArrayList primaryGroupId = new ArrayList();
               ArrayList objectGUIDList = new ArrayList();
               DataObject obj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get("ADSMGroupGeneralDetails", crit1);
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

               Criteria groupCriteria = new Criteria(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"), objectGUIDList.toArray(), 8);
               groupCriteria = groupCriteria.or(new Criteria(Column.getColumn(users_Table, "PRIMARY_GROUP_ID"), primaryGroupId.toArray(), 8));
               if (ouGroupCriteria != null) {
                  ouGroupCriteria = ouGroupCriteria.or(groupCriteria);
               } else {
                  ouGroupCriteria = groupCriteria;
               }
            }
         } catch (Exception var27) {
            logger.log(Level.SEVERE, "Exception in groupList criteria formation", (Throwable)var27);
         }

         if (ouGroupCriteria != null) {
            crit = crit.and(ouGroupCriteria);
         }

         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         sq.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn(users_Table, "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(users_Table, "DN_STRING"));

         for (String str : attrList) {
            sq.addSelectColumn(Column.getColumn(users_Table, str));
         }

         sq.setCriteria(crit);
         dataSet = RelationalAPI.getInstance().executeQuery(sq, connection);
      } catch (Exception var28) {
         var28.printStackTrace();
      }

      return dataSet;
   }
}
