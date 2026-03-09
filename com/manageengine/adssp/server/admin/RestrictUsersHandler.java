package com.manageengine.adssp.server.admin;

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
import com.adventnet.sym.adsm.common.server.mailalias.GSConfigHandler;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.StringTokenizer;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class RestrictUsersHandler {
   private static final Logger LOGGER = Logger.getLogger(RestrictUsersHandler.class.getName());
   public static final long ACCOUNT_ENABLED = 1L;
   public static final long SMARTCARD_DISABLED = 2L;
   public static final long EXPIRATION_CHANGES = 4L;
   public static final long LOGGED_IN_CHANGES = 8L;
   public static final Integer RESTRICTED_USER_REP_ID = new Integer(306);
   public static final String STALE_ACCOUNT_USERS = "StaleAccountUsers";
   public static final String SSP_STALE_ACCOUNT_UNRESTRICTION = "SSPStaleAccountUnrestriction";
   public static final String ADSM_USER_GENERAL_DETAILS = "ADSMUserGeneralDetails";
   public static final String RESTRICTED_USERS_DEFAULT_SORT_COLUMN_NAME = "DISPLAY_NAME";
   public static final int RESTRICTED_USERS_DEFAULT_SORT_COLUMN_ID = 1;
   public static String[] attrList = new String[]{
      "DISPLAY_NAME", "SAM_ACCOUNT_NAME", "EMAIL_ADDRESS", "OU_NAME", "REASON_FOR_RESTRICTION", "OBJECT_GUID", "STALE_ACCOUNT_ID"
   };
   public static HashMap<String, String> accountType = new HashMap<String, String>() {
      {
         this.put("301", "adssp.admin.general.restrict_users.account_type.inactive_user");
         this.put("302", "adssp.admin.general.restrict_users.account_type.disabled_user");
         this.put("303", "adssp.admin.general.restrict_users.account_type.account_expired");
         this.put("304", "adssp.admin.general.restrict_users.account_type.deleted_user");
         this.put("307", "adssp.admin.general.restrict_users.account_type.service_account");
         this.put("308", "adssp.admin.general.restrict_users.account_type.all_user");
         this.put("309", "adssp.admin.general.restrict_users.account_type.smartcard_user");
      }
   };
   public static String[] quickSearchList = new String[]{"DISPLAY_NAME", "SAM_ACCOUNT_NAME", "EMAIL_ADDRESS", "OU_NAME", "REASON_FOR_RESTRICTION"};

   public static void setUnrestrictDetails(String domainName, Long flag, Long noOfDays) throws Exception {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPStaleAccountUnrestriction", "DOMAIN_NAME"), domainName, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(crit);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("SSPStaleAccountUnrestriction");
         row.set("DOMAIN_NAME", domainName);
         row.set("UNRESTRICTION_FLAGS", flag);
         if ((flag & 8L) == 8L) {
            row.set("USER_ACTIVE_LOGON_DAYS", noOfDays);
         }

         dO.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dO);
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "Exception occured while setting Unrestriction settings", (Throwable)var6);
         throw new Exception("SET_UNRESTRICTION_EXCEPTION");
      }
   }

   public static JSONObject getUnrestrictDetails(String domName) throws Exception {
      JSONObject unrestrictionSettings = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPStaleAccountUnrestriction", "DOMAIN_NAME"), domName, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("SSPStaleAccountUnrestriction", crit);
         Long flags = 0L;
         Long noOfDays = 7L;
         if (!dO.isEmpty()) {
            Row row = dO.getRow("SSPStaleAccountUnrestriction");
            flags = (Long)row.get("UNRESTRICTION_FLAGS");
            noOfDays = (Long)row.get("USER_ACTIVE_LOGON_DAYS") != null ? (Long)row.get("USER_ACTIVE_LOGON_DAYS") : 7L;
         }

         unrestrictionSettings.put("UNRESTRICTION_ENABLED", flags != 0L);
         unrestrictionSettings.put("ACCOUNT_ENABLED", (flags & 1L) != 0L);
         unrestrictionSettings.put("SMART_CARD_USERS", (flags & 2L) != 0L);
         unrestrictionSettings.put("ACCOUNT_EXPIRY_CHANGED", (flags & 4L) != 0L);
         unrestrictionSettings.put("USER_LOGGED_IN", (flags & 8L) != 0L);
         unrestrictionSettings.put("NO_OF_DAYS", String.valueOf(noOfDays));
      } catch (Exception var7) {
         LOGGER.log(Level.INFO, "Exception occured while getting Unrestriction settings", (Throwable)var7);
      }

      return unrestrictionSettings;
   }

   public static JSONArray getUsers(Boolean export, HttpServletRequest request, JSONObject requestObj) {
      JSONArray resultList = new JSONArray();

      try {
         JSONObject selectedTables = new JSONObject();
         selectedTables.put("ADSMUserGeneralDetails", new JSONArray("[SAM_ACCOUNT_NAME,DISPLAY_NAME,EMAIL_ADDRESS,OU_NAME,OBJECT_GUID]"));
         selectedTables.put("StaleAccountUsers", new JSONArray("[STALE_ACCOUNT_ID,REASON_FOR_RESTRICTION]"));
         resultList = getUsers(export, request, requestObj, selectedTables);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getUsers method", (Throwable)var5);
      }

      return resultList;
   }

   public static JSONArray getUsers(Boolean export, HttpServletRequest request, JSONObject requestObj, JSONObject selectedTables) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONArray resultList = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String exportType = requestObj.optString("REPORT_TYPE", "-");
         String usersTable = "ADSMUserGeneralDetails";
         String staleAccountTable = "StaleAccountUsers";
         String domainName = (String)requestObj.get("DOMAIN_NAME");
         int fromIndex = requestObj.optInt("FROM_INDEX", 0);
         int range = requestObj.optInt("RANGE", 25);
         String sortColumn = requestObj.has("SORT_COLUMN_ATTRIB_ID") && !requestObj.optString("SORT_COLUMN_ATTRIB_ID", null).equals("")
            ? getSortColumnName(Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null)))
            : "DISPLAY_NAME";
         Boolean sortAscending = requestObj.optBoolean("IS_ASCENDING", true);
         SelectQuery sq = new SelectQueryImpl(new Table(usersTable));
         Criteria criteria = new Criteria(new Column(usersTable, "DOMAIN_NAME"), domainName, 0);
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         if (requestObj.has("SEARCH_CRITERIA") && !"UNRESTRICT_USERS".equals(requestObj.optString("ACTION"))) {
            criteria = criteria.and(getColumnSearchCriteria(requestObj, usersTable));
         }

         ArrayList ouList = new ArrayList();
         if (ouList != null && !ouList.isEmpty()) {
            Criteria c = getQueryCriteria(ouList, usersTable);
            criteria = criteria.and(c);
         }

         ArrayList<String> attrList = new ArrayList<>();
         String[] tableNames = JSONObject.getNames(selectedTables);

         for (String tableName : tableNames) {
            JSONArray columns = selectedTables.getJSONArray(tableName);

            for (int i = 0; i < columns.length(); i++) {
               attrList.add(columns.getString(i));
               sq.addSelectColumn(new Column(tableName, columns.getString(i)));
            }
         }

         sq.setCriteria(criteria);
         sq.addJoin(join);
         if (fromIndex != -1 && !export) {
            sq.setRange(new Range(fromIndex, range));
         }

         sq.addSortColumn(new SortColumn(Column.getColumn(usersTable, sortColumn), sortAscending));
         RelationalAPI rapi = RelationalAPI.getInstance();
         LOGGER.log(Level.INFO, "SELECT QUERY ::::::" + rapi.getSelectSQL(sq));
         connection = rapi.getConnection();
         dataSet = rapi.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject resultTable = new JSONObject();

            for (int j = 0; j < attrList.size(); j++) {
               if (dataSet.getValue(attrList.get(j)) == null) {
                  resultTable.put(attrList.get(j), "-");
               } else {
                  String value = dataSet.getValue(attrList.get(j)).toString();
                  if (attrList.get(j).equals("REASON_FOR_RESTRICTION")) {
                     if (accountType.containsKey(value)) {
                        value = rb.getString(accountType.get(value));
                     } else {
                        value = "-";
                     }
                  }

                  resultTable.put(attrList.get(j), value);
               }
            }

            if (export) {
               com.manageengine.adssp.server.util.CommonUtil.escapeFormulaInjectionInJson(resultTable, exportType);
            }

            resultList.put(resultTable);
         }
      } catch (Exception var31) {
         LOGGER.log(Level.SEVERE, "Exception in getUsers method", (Throwable)var31);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return resultList;
   }

   public static int getUsersCount(HttpServletRequest request, JSONObject requestObj) {
      int count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         String usersTable = "ADSMUserGeneralDetails";
         String baseTable = "StaleAccountUsers";
         ArrayList ouList = new ArrayList();
         Criteria crit = new Criteria(new Column(usersTable, "DOMAIN_NAME"), domainName, 0);
         LOGGER.log(Level.INFO, "Ou list is empty ::: " + ouList.isEmpty());
         if (!ouList.isEmpty()) {
            crit = getQueryCriteria(ouList, usersTable);
         }

         SelectQueryImpl sq = new SelectQueryImpl(new Table(usersTable));
         Join join = new Join(new Table(usersTable), new Table(baseTable), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         sq.addJoin(join);
         if (requestObj.has("SEARCH_CRITERIA") && !"UNRESTRICT_USERS".equals(requestObj.optString("ACTION"))) {
            Criteria c = getColumnSearchCriteria(requestObj, usersTable);
            if (crit != null) {
               crit = crit.and(c);
            } else {
               crit = c;
            }
         }

         sq.setCriteria(crit);
         Column col = new Column(baseTable, "OBJECT_GUID").count();
         sq.addSelectColumn(col);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         LOGGER.log(Level.INFO, "SELECT COUNT QUERY ::::::" + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getUsersCount method", (Throwable)var17);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      LOGGER.log(Level.INFO, "COUNT :::: " + count);
      return count;
   }

   public static Criteria getColumnSearchCriteria(JSONObject requestObj, String usersTable) {
      Criteria crit = null;

      try {
         String searchString = requestObj.optString("SEARCH_CRITERIA", null);
         if (searchString != null) {
            String searchKey = null;
            StringTokenizer st = new StringTokenizer(searchString, "||");

            while (st.hasMoreTokens()) {
               String columnSearchStr = st.nextToken();
               String[] keys = columnSearchStr.split("=");
               if ("REASON_FOR_RESTRICTION".equalsIgnoreCase(keys[0])) {
                  int reportId = Integer.parseInt(keys[1]);
                  if (crit == null) {
                     crit = new Criteria(Column.getColumn("StaleAccountUsers", keys[0]), reportId, 0);
                  } else {
                     crit = crit.and(new Criteria(Column.getColumn("StaleAccountUsers", keys[0]), reportId, 0));
                  }
               } else if (crit == null) {
                  crit = new Criteria(Column.getColumn(usersTable, keys[0]), QueryUtil.mickeyCriteriaEscape(keys[1]), 12, false);
               } else {
                  crit = crit.and(new Criteria(Column.getColumn(usersTable, keys[0]), QueryUtil.mickeyCriteriaEscape(keys[1]), 12, false));
               }
            }

            LOGGER.log(Level.INFO, "SEARCH STRING ::::::" + searchString);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in getColumnSearchCriteria method", (Throwable)var9);
      }

      return crit;
   }

   public static void unRestrictUsers(ArrayList list, String domainName) {
      try {
         int batchSize = 500;

         for (int from = 0; from < list.size(); from += batchSize) {
            int length = Math.min(from + batchSize, list.size());
            ArrayList userGUIDS = new ArrayList(list.subList(from, length));

            try {
               Criteria criteria = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"), userGUIDS.toArray(), 8, false);
               criteria = criteria.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "DOMAIN_NAME"), domainName, 0, false));
               SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMUserGeneralDetails"));
               selectQuery.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"));
               selectQuery.setCriteria(criteria);
               DerivedTable restrictedUsers = new DerivedTable("RestrictedUsers", selectQuery);
               DeleteQuery deleteQuery = new DeleteQueryImpl("StaleAccountUsers");
               deleteQuery.addJoin(new Join(Table.getTable("StaleAccountUsers"), restrictedUsers, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
               CommonUtil.getPersistence(new boolean[0]).delete(deleteQuery);
               auditRestrictedUser(userGUIDS, domainName, "adssp.layout.admin.license_man_unrestrict_users", -1);
               LOGGER.log(Level.INFO, "Successfully unrestrict the users (batch operation) :: Users Count -" + userGUIDS.size() + " Domain -" + domainName);
            } catch (Exception var10) {
               LOGGER.log(Level.SEVERE, "Exception in unRestrictUsers method", (Throwable)var10);
            }
         }

         LOGGER.log(Level.INFO, "Successfully unrestrict the users completely:: Users Count -" + list.size() + " Domain -" + domainName);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in unRestrictUsers method outer loop: ", (Throwable)var11);
      }
   }

   public static void deleteUnOwnedLicenses(ArrayList selectedUsersList, ArrayList rejectedList, String domainName) {
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String tableName = "AaaLogin";
         String colName = "NAME";
         String usersTable = DomainUtil.getDomainUserTableName(domainName);
         String critCol = "SAM_ACCOUNT_NAME";
         ArrayList list = new ArrayList();
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         sq.addSelectColumn(Column.getColumn(tableName, colName));
         sq.addSelectColumn(Column.getColumn(tableName, "DOMAINNAME"));
         sq.addSelectColumn(Column.getColumn(usersTable, critCol));
         Join join = new Join(Table.getTable(tableName), Table.getTable(usersTable), new String[]{colName}, new String[]{critCol}, 1);
         Criteria crit = new Criteria(Column.getColumn(usersTable, critCol), null, 0);
         crit = crit.and(new Criteria(Column.getColumn(tableName, "DOMAINNAME"), domainName, 0));
         if (selectedUsersList != null && selectedUsersList.size() > 0) {
            crit = crit.and(new Criteria(Column.getColumn(tableName, colName), selectedUsersList.toArray(), 8));
         }

         if (rejectedList != null && rejectedList.size() > 0) {
            crit = crit.and(new Criteria(Column.getColumn(tableName, colName), rejectedList.toArray(), 9));
         }

         sq.setCriteria(crit);
         sq.addJoin(join);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         LOGGER.log(Level.INFO, "The SELECT QUERY ::: " + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            list.add((String)dataSet.getValue(colName));
         }

         Criteria delCrit = new Criteria(Column.getColumn(tableName, colName), list.toArray(), 8);
         delCrit = delCrit.and(new Criteria(Column.getColumn(tableName, "DOMAINNAME"), domainName, 0));
         CommonUtil.getPersistence(new boolean[0]).delete(delCrit);
         delCrit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), list.toArray(), 8);
         delCrit = delCrit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
         DBUtil.getPersistence().delete(delCrit);
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception in deleteAllUnOwnedLicenses method", (Throwable)var18);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }
   }

   public static void auditRestrictedUser(ArrayList selectedUsers, String domainName, String action, int reason) {
      try {
         ArrayList userList = UserUtil.getUsersArrayFromGUID(selectedUsers, domainName);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         JSONObject jsonLog = AuditAPI.getInstance().setBulkAuditProps(domainName, userList.toString(), action, System.currentTimeMillis());
         if (reason != -1) {
            jsonLog.put("REASON_FOR_RESTRICTION", rb.getString(accountType.get(String.valueOf(reason))));
         }

         LogForwarderAPI.getInstance().sendMessage(jsonLog);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in auditRestrictedUser method", (Throwable)var7);
      }
   }

   public static JSONArray getDeletedUsers(String usersTable, JSONObject requestObj, boolean allRows) {
      JSONArray deletedUserslist = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         int range = requestObj.getInt("RANGE");
         Long fromIndex = requestObj.optLong("FROM_INDEX", 1L);
         String ascending = requestObj.optString("IS_ASCENDING", null);
         String searchString = requestObj.optString("SEARCH_CRITERIA", null);
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 1);
         Criteria searchAndOucriteria = getSearchCriteria(searchString, usersTable, domainName);
         selectQuery.addJoin(join);
         selectQuery.setCriteria(searchAndOucriteria);
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn(usersTable, "OBJECT_GUID"));
         if (!allRows) {
            selectQuery.setRange(new Range(fromIndex.intValue(), range));
         }

         selectQuery.addSortColumn(new SortColumn(Column.getColumn("AaaLogin", "NAME"), Boolean.parseBoolean(ascending)));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(selectQuery, connection);
         LOGGER.log(Level.INFO, "The query String : " + relAPI.getSelectSQL(selectQuery));

         while (dataSet.next()) {
            String userName = dataSet.getAsString("NAME");
            JSONObject deletedUser = new JSONObject();
            deletedUser.put("SAM_ACCOUNT_NAME", userName);
            deletedUserslist.put(deletedUser);
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception in getDeletedUsers method", (Throwable)var20);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return deletedUserslist;
   }

   public static Integer getDeletedUsersCount(String usersTable, JSONObject requestObj) throws Exception {
      Integer count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 1);
         Criteria ouAndSearchCriteria = getSearchCriteria(requestObj.optString("SEARCH_CRITERIA"), usersTable, requestObj.optString("DOMAIN_NAME", null));
         selectQuery.addJoin(join);
         selectQuery.setCriteria(ouAndSearchCriteria);
         selectQuery.addSelectColumn(Column.getColumn(null, "*").count());
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }

         LOGGER.log(Level.INFO, "The query String : " + relAPI.getSelectSQL(selectQuery));
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in getDeletedUsersCount method", (Throwable)var12);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static Criteria getSearchCriteria(String searchString, String usersTable, String domainName) {
      Criteria searchCrit = new Criteria(Column.getColumn(usersTable, "SAM_ACCOUNT_NAME"), null, 0, false);
      searchCrit = searchCrit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));

      try {
         if (!"".equals(searchString)) {
            StringTokenizer st = new StringTokenizer(searchString, "||");

            while (st.hasMoreTokens()) {
               String param = st.nextToken();
               String[] arr = param.split("=");
               if (searchCrit != null) {
                  searchCrit = searchCrit.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), "*" + arr[1] + "*", 2, false));
               } else {
                  searchCrit = new Criteria(Column.getColumn("AaaLogin", "NAME"), "*" + arr[1] + "*", 2, false);
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getSearchCriteria method", (Throwable)var7);
      }

      return searchCrit;
   }

   public static ArrayList deleteFromAaaLogin(ArrayList selectedUsers, String domainName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"), selectedUsers.toArray(), 8, false);
         criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         criteria = criteria.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "DOMAIN_NAME"), domainName, 0, false));
         Join join = new Join(Table.getTable("AaaLogin"), Table.getTable("ADSMUserGeneralDetails"), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"));
         selectQuery.setCriteria(criteria);
         selectQuery.addJoin(join);
         DerivedTable restrictedUsers = new DerivedTable("RestrictedUsers", selectQuery);
         DeleteQuery deleteQuery = new DeleteQueryImpl("IDMFMFABackupCode");
         deleteQuery.addJoin(new Join(Table.getTable("IDMFMFABackupCode"), restrictedUsers, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         CommonUtil.getPersistence(new boolean[0]).delete(deleteQuery);
         deleteQuery = new DeleteQueryImpl("SSPTFATrust");
         deleteQuery.addJoin(new Join(Table.getTable("SSPTFATrust"), restrictedUsers, new String[]{"LOGIN_NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
         deleteQuery.setCriteria(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0, false));
         CommonUtil.getPersistence(new boolean[0]).delete(deleteQuery);
         DeleteQuery var11 = new DeleteQueryImpl("AaaLogin");
         var11.addJoin(new Join(Table.getTable("AaaLogin"), restrictedUsers, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         CommonUtil.getPersistence(new boolean[0]).delete(var11);
         LOGGER.log(Level.INFO, "deleteFromAaaLogin :: Successfully delete the users :: Users Count -" + selectedUsers.size() + " Domain -" + domainName);
         if (CommonUtil.isProductIntegrated()) {
            TechnicianHandler.syncTechnicianDetails();
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in deleteFromAaaLogin method", (Throwable)var7);
      }

      return selectedUsers;
   }

   public static void addUserToRestrict(ArrayList selectedUsers, String domainName, int reason) {
      try {
         for (int from = 0; from < selectedUsers.size(); from += 200) {
            int length = Math.min(from + 200, selectedUsers.size());
            ArrayList userGUIDS = new ArrayList(selectedUsers.subList(from, length));

            try {
               deleteFromAaaLogin(userGUIDS, domainName);
               GSConfigHandler.deleteFromGSUsersTable(userGUIDS);
               Criteria criteria = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"), userGUIDS.toArray(), 8);
               criteria = criteria.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "DOMAIN_NAME"), domainName, 0, false));
               List selectedUsersList = DBUtil.getColumnValues("ADSMUserGeneralDetails", "OBJECT_GUID", criteria);
               DataObject dO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

               for (int i = 0; i < selectedUsersList.size(); i++) {
                  Row row = new Row("StaleAccountUsers");
                  row.set("OBJECT_GUID", (String)selectedUsersList.get(i));
                  row.set("REASON_FOR_RESTRICTION", reason);
                  dO.addRow(row);
               }

               CommonUtil.getPersistence(new boolean[0]).add(dO);
               LOGGER.log(Level.INFO, "addUserToRestrict :: Successfully restrict the users :: Users Count -" + userGUIDS.size() + " Domain -" + domainName);
               auditRestrictedUser(userGUIDS, domainName, "adssp.layout.admin.license_man_restrict_users", reason);
            } catch (Exception var11) {
               LOGGER.log(Level.SEVERE, "Exception in addUserToRestrict method", (Throwable)var11);
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in addUserToRestrict method", (Throwable)var12);
      }
   }

   public static Criteria getQueryCriteria(ArrayList ouList, String usersTable) {
      Criteria crit = null;

      try {
         if (!ouList.isEmpty()) {
            for (int i = 0; i < ouList.size(); i++) {
               if (crit != null) {
                  crit = crit.or(new Criteria(Column.getColumn(usersTable, "DN_STRING"), ouList.get(i), 11, false));
               } else {
                  crit = new Criteria(Column.getColumn(usersTable, "DN_STRING"), ouList.get(i), 11, false);
               }
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getQueryCriteria method", (Throwable)var4);
      }

      return crit;
   }

   public static ArrayList getGeneratedUsers(Hashtable reportParams) {
      ArrayList guIdList = new ArrayList();

      try {
         Long generationId = (Long)reportParams.get("REPORT_GENERATION_ID");
         ArrayList rejectedUsers = (ArrayList)reportParams.get("REJECTED_USERS_LIST");
         Criteria searchCrit = (Criteria)reportParams.get("SEARCH_CRITERIA");
         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSMUserReportResult"));
         sq.addSelectColumn(new Column(null, "*"));
         Join join = new Join(
            Table.getTable("ADSMUserReportResult"), Table.getTable("ADSMUserGeneralDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2
         );
         sq.addJoin(join);
         Criteria crit = new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), generationId, 0, false);
         if (searchCrit != null) {
            crit = crit.and(searchCrit);
         }

         if (rejectedUsers != null) {
            crit = crit.and(new Criteria(Column.getColumn("ADSMUserReportResult", "OBJECT_GUID"), rejectedUsers.toArray(), 9));
         }

         sq.setCriteria(crit);
         DataObject dob = CommonUtil.getPersistenceLite().get(sq);
         if (!dob.isEmpty()) {
            Iterator it = dob.getRows("ADSMUserReportResult");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               guIdList.add(r.get("OBJECT_GUID"));
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in getGeneratedUsers method", (Throwable)var11);
      }

      return guIdList;
   }

   public static JSONArray getColumnList() {
      JSONArray columnList = new JSONArray();

      try {
         columnList.put(
            new JSONObject(
               "{ATTRIB_ID:1,ATTRIB_COLUMN_NAME:DISPLAY_NAME,ATTRIB_DISP_NAME:adssp.reports.common.text.display_name_txt,SHOW_SEARCH:true,IS_SORT_AVAIL:true}"
            )
         );
         columnList.put(
            new JSONObject(
               "{ATTRIB_ID:2,ATTRIB_COLUMN_NAME:SAM_ACCOUNT_NAME,ATTRIB_DISP_NAME:adssp.reports.common.text.sam_name,SHOW_SEARCH:true,IS_SORT_AVAIL:true}"
            )
         );
         columnList.put(
            new JSONObject("{ATTRIB_ID:3,ATTRIB_COLUMN_NAME:EMAIL_ADDRESS,ATTRIB_DISP_NAME:adssp.xml.actiondetails.e_mail,SHOW_SEARCH:true,IS_SORT_AVAIL:true}")
         );
         columnList.put(
            new JSONObject("{ATTRIB_ID:4,ATTRIB_COLUMN_NAME:OU_NAME,ATTRIB_DISP_NAME:adssp.xml.attributedetails.ouName,SHOW_SEARCH:true,IS_SORT_AVAIL:true}")
         );
         columnList.put(
            new JSONObject(
               "{ATTRIB_ID:5,ATTRIB_COLUMN_NAME:REASON_FOR_RESTRICTION,ATTRIB_DISP_NAME:adssp.xml.attributedetails.reason,SHOW_SEARCH:true,IS_SORT_AVAIL:false}"
            )
         );
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in getColumnList method", (Throwable)var2);
      }

      return columnList;
   }

   public static synchronized DataObject getListOfColumns(String tableName) {
      DataObject dO = null;

      try {
         dO = CommonUtil.getPersistence(new boolean[0]).get(tableName, (Criteria)null);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getListOfColumns method", (Throwable)var3);
      }

      return dO;
   }

   public static ArrayList getUsersGuidList(HttpServletRequest request, JSONObject requestObj) {
      ArrayList guidList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         String searchCriteria = requestObj.optString("SEARCH_CRITERIA", null);
         String usersTable = "ADSMUserGeneralDetails";
         ArrayList ouList = new ArrayList();
         SelectQueryImpl sq = null;
         Criteria crit = new Criteria(new Column(usersTable, "DOMAIN_NAME"), domainName, 0);
         LOGGER.log(Level.INFO, "OU list is Empty ::: " + ouList.isEmpty());
         if (!ouList.isEmpty()) {
            crit = crit.and(getQueryCriteria(ouList, usersTable));
         }

         sq = new SelectQueryImpl(new Table(usersTable));
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         sq.addJoin(join);
         if (searchCriteria != null) {
            Criteria c = getColumnSearchCriteria(requestObj, usersTable);
            crit = crit.and(c);
         }

         sq.setCriteria(crit);
         sq.addSelectColumn(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         LOGGER.log(Level.INFO, "SELECT QUERY ::::" + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            guidList.add(dataSet.getValue("OBJECT_GUID").toString());
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in getUsersGuidList method", (Throwable)var16);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return guidList;
   }

   public static JSONObject getComputerList(HttpServletRequest request, JSONObject requestObj) {
      JSONObject resultObj = new JSONObject();

      try {
         resultObj = OUUtil.getComputerList(requestObj);
         JSONArray compList = (JSONArray)resultObj.get("COMPUTER_LIST");
         ArrayList selectedComputers = (ArrayList)request.getSession().getAttribute("SELECTED_COMPUTERS");
         if (selectedComputers != null) {
            for (int i = 0; i < compList.length(); i++) {
               JSONObject computerDetails = (JSONObject)compList.get(i);
               computerDetails.put("IS_SELECTED", selectedComputers.contains(computerDetails.optString("OBJECT_GUID", null)));
               compList.put(i, computerDetails);
            }
         }

         resultObj.put("COMPUTER_LIST", compList);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getComputerList method", (Throwable)var7);
      }

      return resultObj;
   }

   public static void checkAndSetSelectedComputers(HttpServletRequest request, JSONObject requestObj) {
      try {
         ArrayList<String> rejectedComputers = request.getSession().getAttribute("REJECTED_COMPUTERS") != null
            ? (ArrayList)request.getSession().getAttribute("REJECTED_COMPUTERS")
            : new ArrayList<>();
         ArrayList<String> selectedComputers = request.getSession().getAttribute("SELECTED_COMPUTERS") != null
            ? (ArrayList)request.getSession().getAttribute("SELECTED_COMPUTERS")
            : new ArrayList<>();
         ArrayList<String> currentlySelected = new ArrayList<>();
         String selectedCompGuids = requestObj.optString("SELECTED_COMPUTERS");
         if (selectedCompGuids != null && !"".equals(selectedCompGuids)) {
            StringTokenizer token = new StringTokenizer(selectedCompGuids, ",");

            while (token.hasMoreTokens()) {
               String objectGuid = (String)token.nextElement();
               currentlySelected.add(objectGuid);
               if (!selectedComputers.contains(objectGuid)) {
                  selectedComputers.add(objectGuid);
               }

               int index = rejectedComputers.indexOf(objectGuid);
               if (index != -1) {
                  rejectedComputers.remove(index);
               }
            }
         }

         String rejectedCompGuids = requestObj.optString("REJECTED_COMPUTERS");
         if (!"".equals(rejectedCompGuids)) {
            StringTokenizer token = new StringTokenizer(rejectedCompGuids, ",");

            while (token.hasMoreTokens()) {
               String objectGuidx = (String)token.nextElement();
               if (!currentlySelected.contains(objectGuidx)) {
                  if (!rejectedComputers.contains(objectGuidx)) {
                     rejectedComputers.add(objectGuidx);
                  }

                  if (selectedComputers.contains(objectGuidx)) {
                     selectedComputers.remove(objectGuidx);
                  }
               }
            }
         }

         request.getSession().setAttribute("REJECTED_COMPUTERS", rejectedComputers);
         request.getSession().setAttribute("SELECTED_COMPUTERS", selectedComputers);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in checkAndSetSelectedComputers method", (Throwable)var9);
      }
   }

   public static ArrayList getSelectedComputers(HttpServletRequest request, JSONObject requestObj) {
      ArrayList selectedComputers = request.getSession().getAttribute("SELECTED_COMPUTERS") != null
         ? (ArrayList)request.getSession().getAttribute("SELECTED_COMPUTERS")
         : new ArrayList();

      try {
         ArrayList currentlySelected = new ArrayList();
         String selectedComputer = requestObj.optString("SELECTED_COMPUTERS");
         if (!"".equals(selectedComputer)) {
            StringTokenizer token = new StringTokenizer(selectedComputer, ",");

            while (token.hasMoreTokens()) {
               String objectGuid = (String)token.nextElement();
               currentlySelected.add(objectGuid);
               if (!selectedComputers.contains(objectGuid)) {
                  selectedComputers.add(objectGuid);
               }
            }
         }

         request.getSession().setAttribute("SELECTED_COMPUTERS", selectedComputers);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getSelectedComputers method", (Throwable)var7);
      }

      return selectedComputers;
   }

   public static JSONObject updateSelectedComputers(JSONObject restrictScheduler) {
      JSONObject selectedComputers = new JSONObject();

      try {
         JSONArray scheduledDomains = restrictScheduler.getJSONArray("SCHEDULED_DOMAINS");
         JSONObject domainVsComputers = restrictScheduler.getJSONObject("DOMAIN_VS_COMPUTERS");

         for (int i = 0; i < scheduledDomains.length(); i++) {
            String domainName = (String)scheduledDomains.get(i);
            JSONArray selectedCompProps = new JSONArray();
            new ArrayList();
            if (domainVsComputers.has(domainName)) {
               ArrayList<String> tempList = (ArrayList<String>)domainVsComputers.get(domainName);
               String[] guidsList = new String[tempList.size()];
               guidsList = tempList.toArray(guidsList);
               selectedCompProps = OUUtil.getSelectedComputers(domainName, guidsList);
            }

            selectedComputers.put(domainName, selectedCompProps);
         }

         restrictScheduler.put("SELECTED_COMPUTERS_PROPS", selectedComputers);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in updateSelectedComputers method", (Throwable)var10);
      }

      return selectedComputers;
   }

   public static JSONObject setSelectedOus(long loginId, int reportId, JSONArray configuredDomains) {
      JSONObject selectedOuDetails = new JSONObject();

      try {
         for (int i = 0; i < configuredDomains.length(); i++) {
            JSONObject domainProps = (JSONObject)configuredDomains.get(i);
            String domainName = domainProps.optString("DOMAIN_NAME", null);
            String defaultNamingContext = DomainHandler.getDefaultNamingContext(domainName);
            String domainDNSName = DomainHandler.getDomainDNSName(domainName);
            JSONArray selectedOus = new JSONArray();
            HashMap<String, String> selectedOuList = ReportHandler.getUserVsReportOUMapping(loginId, reportId, domainName);

            for (Entry<String, String> ouEntrySet : selectedOuList.entrySet()) {
               JSONObject selectedOu = new JSONObject();
               String ouDn = ouEntrySet.getValue();
               selectedOu.put("NAME", ouDn.equalsIgnoreCase(defaultNamingContext) ? domainDNSName : StringUtil.getNameFromDN(ouDn));
               selectedOu.put("OU_PATH", OUUtil.getOUPath(domainName, domainDNSName, defaultNamingContext, ouDn));
               selectedOu.put("OBJECT_GUID", ouEntrySet.getKey());
               selectedOu.put("DISTINGUISHED_NAME", ouEntrySet.getValue());
               selectedOus.put(selectedOu);
            }

            selectedOuDetails.put(domainName, selectedOus);
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in setSelectedOus method", (Throwable)var16);
      }

      return selectedOuDetails;
   }

   public static ArrayList removeRestrictedUsersByDN(String[] groupMembers, String domainName) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList list = new ArrayList<>(Arrays.asList(groupMembers));

      try {
         RelationalAPI rapi = RelationalAPI.getInstance();
         connection = rapi.getConnection();
         ArrayList staleUsersList = new ArrayList();
         String usersTable = "ADSMUserGeneralDetails";
         SelectQuery selectQuery = new SelectQueryImpl(new Table(usersTable));
         selectQuery.addSelectColumn(Column.getColumn(usersTable, "DISTINGUISHED_NAME"));
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         selectQuery.addJoin(join);
         dataSet = rapi.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            staleUsersList.add(dataSet.getString("DISTINGUISHED_NAME"));
         }

         list.removeAll(staleUsersList);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in removeRestrictedUsersByDN method", (Throwable)var13);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static void setSearchCriteriaInColumnList(String searchString, JSONArray columnList) throws JSONException {
      try {
         if (searchString != null && searchString.length() > 0) {
            String[] splittedStr = searchString.split(Pattern.quote("||"));

            for (String param : splittedStr) {
               String[] arr = param.split("=", 2);

               for (int i = 0; i < columnList.length(); i++) {
                  JSONObject column = (JSONObject)columnList.get(i);
                  if (column.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase(arr[0]) || ("SEARCH_" + column.optString("ATTRIB_ID")).equalsIgnoreCase(arr[0])) {
                     column.put("SEARCH_STRING", arr[1]);
                  }
               }
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in setSearchCriteriaInColumnList method", (Throwable)var10);
      }
   }

   public static String getSortColumnName(int sortColAttId) {
      try {
         JSONArray restrictedColList = getColumnList();

         for (int i = 0; i < restrictedColList.length(); i++) {
            if (Integer.parseInt(restrictedColList.getJSONObject(i).optString("ATTRIB_ID", null)) == sortColAttId) {
               return restrictedColList.getJSONObject(i).optString("ATTRIB_COLUMN_NAME", null);
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getSortColumnName method", (Throwable)var3);
      }

      return "DISPLAY_NAME";
   }
}
