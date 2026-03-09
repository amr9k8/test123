package com.adventnet.sym.adsm.common.server.admin;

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
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mailalias.GSConfigHandler;
import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class RestrictUsersHandler {
   private static Logger logger = Logger.getLogger(RestrictUsersHandler.class.getName());
   public static String[] colList = new String[]{
      "adssp.reports.common.text.display_name_txt",
      "adssp.reports.common.text.sam_name",
      "adssp.xml.actiondetails.e_mail",
      "adssp.xml.attributedetails.ouName",
      "adssp.xml.attributedetails.reason"
   };
   public static String[] attrList = new String[]{
      "DISPLAY_NAME", "SAM_ACCOUNT_NAME", "EMAIL_ADDRESS", "OU_NAME", "REASON_FOR_RESTRICTION", "OBJECT_GUID", "STALE_ACCOUNT_ID"
   };
   public static String[] quickSearchList = new String[]{"DISPLAY_NAME", "SAM_ACCOUNT_NAME", "EMAIL_ADDRESS", "OU_NAME", "REASON_FOR_RESTRICTION"};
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
   public static final long ACCOUNT_ENABLED = 1L;
   public static final long SMARTCARD_DISABLED = 2L;
   public static final long EXPIRATION_CHANGES = 4L;
   public static final long LOGGED_IN_CHANGES = 8L;
   public static final Integer RESTRICTED_USER_REP_ID = new Integer(306);
   public static final Integer SERVICE_ACCOUNTS_REP_ID = new Integer(307);

   public static ArrayList deleteFromAaaLogin(ArrayList selectedUsers, String domainName) {
      try {
         String[] users = selectedUsers.toArray(new String[selectedUsers.size()]);
         String userTN = "ADSMUserGeneralDetails";
         Criteria criteria = new Criteria(Column.getColumn(userTN, "OBJECT_GUID"), users, 8, false);
         Join join = new Join(new Table("AaaLogin"), new Table(userTN), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         SelectQuery selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn(userTN, "OBJECT_GUID"));
         selectQuery.addSelectColumn(Column.getColumn(userTN, "SAM_ACCOUNT_NAME"));
         selectQuery.setCriteria(criteria);
         selectQuery.addJoin(join);
         DataObject obj = CommonUtil.getPersistenceLite().get(selectQuery);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(userTN);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String sAN = (String)r.get("SAM_ACCOUNT_NAME");
               Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), sAN, 0, false);
               c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
               CommonUtil.getPersistenceLite().delete(c);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return selectedUsers;
   }

   public static void deleteSelectedUsers(ArrayList list, String domainName, String tableName, String columnName, String critColumnName) {
      try {
         String[] users = list.toArray(new String[list.size()]);
         Criteria aAACriteria = new Criteria(Column.getColumn(tableName, columnName), users, 8, false);
         if (!critColumnName.equals("")) {
            aAACriteria = aAACriteria.and(new Criteria(Column.getColumn(tableName, critColumnName), domainName, 0, false));
         }

         CommonUtil.getPersistenceLite().delete(aAACriteria);
         auditRestrictedUser(list, domainName, "adssp.layout.admin.license_man_unrestrict_users", -1);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void unRestrict(String domainName) {
      try {
         ArrayList selectedUsersList = new ArrayList();
         JSONObject settings = getUnrestrictDetails(domainName);
         String domainUserTable = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("StaleAccountUsers"));
         Join join = new Join("StaleAccountUsers", domainUserTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         selQuery.addJoin(join);
         selQuery.addSelectColumn(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"));
         Criteria unRestrictAccountsCriteria = null;
         if (settings.optBoolean("EnabledUsers")) {
            Criteria accountEnabledCriteria = new Criteria(Column.getColumn("StaleAccountUsers", "REASON_FOR_RESTRICTION"), 302, 0);
            Column bitwiseANDFunc = Column.createFunction("AND_OPERATOR", new Object[]{Column.getColumn(domainUserTable, "USER_ACCOUNT_CONTROL"), 2});
            bitwiseANDFunc.setType(-5);
            accountEnabledCriteria = accountEnabledCriteria.and(new Criteria(bitwiseANDFunc, 2, 1));
            unRestrictAccountsCriteria = accountEnabledCriteria;
         }

         if (settings.optBoolean("SmartcardUsers")) {
            Criteria smartCardCriteria = new Criteria(Column.getColumn("StaleAccountUsers", "REASON_FOR_RESTRICTION"), 309, 0);
            Column bitwiseANDFunc = Column.createFunction("AND_OPERATOR", new Object[]{Column.getColumn(domainUserTable, "USER_ACCOUNT_CONTROL"), 262144});
            bitwiseANDFunc.setType(-5);
            smartCardCriteria = smartCardCriteria.and(new Criteria(bitwiseANDFunc, 262144, 1));
            if (unRestrictAccountsCriteria != null) {
               unRestrictAccountsCriteria = unRestrictAccountsCriteria.or(smartCardCriteria);
            } else {
               unRestrictAccountsCriteria = smartCardCriteria;
            }
         }

         if (settings.optBoolean("AccountExpiry")) {
            Long curTime = CommonUtil.getFileTimeFromSystemTime(System.currentTimeMillis());
            Criteria accountExpiryReason = new Criteria(Column.getColumn("StaleAccountUsers", "REASON_FOR_RESTRICTION"), 303, 0);
            Criteria accountExpiryCriteria = new Criteria(Column.getColumn(domainUserTable, "ACCOUNT_EXPIRY_DATE"), EnrollUtil.ACCOUNT_NEVER_EXPIRES_VALS[0], 0);
            accountExpiryCriteria = accountExpiryCriteria.or(
               new Criteria(Column.getColumn(domainUserTable, "ACCOUNT_EXPIRY_DATE"), EnrollUtil.ACCOUNT_NEVER_EXPIRES_VALS[1], 0)
            );
            accountExpiryCriteria = accountExpiryCriteria.or(new Criteria(Column.getColumn(domainUserTable, "ACCOUNT_EXPIRY_DATE"), curTime, 4));
            accountExpiryCriteria = accountExpiryReason.and(accountExpiryCriteria);
            if (unRestrictAccountsCriteria != null) {
               unRestrictAccountsCriteria = unRestrictAccountsCriteria.or(accountExpiryCriteria);
            } else {
               unRestrictAccountsCriteria = accountExpiryCriteria;
            }
         }

         if (settings.optBoolean("LoggedIn")) {
            int unrestrictNoOfDays = settings.optInt("MAX_DAYS");
            if (unrestrictNoOfDays > 0) {
               Long currentTimeInMillis = System.currentTimeMillis() - unrestrictNoOfDays * 24L * 60L * 60L * 1000L;
               Criteria lastLogonCriteria = new Criteria(Column.getColumn("StaleAccountUsers", "REASON_FOR_RESTRICTION"), 301, 0);
               lastLogonCriteria = lastLogonCriteria.and(new Criteria(Column.getColumn(domainUserTable, "LAST_LOGON_TIMESTAMP"), currentTimeInMillis, 4));
               if (unRestrictAccountsCriteria != null) {
                  unRestrictAccountsCriteria = unRestrictAccountsCriteria.or(lastLogonCriteria);
               } else {
                  unRestrictAccountsCriteria = lastLogonCriteria;
               }
            }
         }

         selQuery.setCriteria(unRestrictAccountsCriteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();

         try (Connection connection = relationalAPI.getConnection()) {
            DataSet dataSet = relationalAPI.executeQuery(selQuery, connection);
            Throwable var11 = null;

            try {
               while (dataSet.next()) {
                  selectedUsersList.add(dataSet.getAsString("OBJECT_GUID"));
                  if (selectedUsersList.size() >= 2000) {
                     deleteSelectedUsers(selectedUsersList, domainName, "StaleAccountUsers", "OBJECT_GUID", "");
                     selectedUsersList.clear();
                  }
               }

               if (!selectedUsersList.isEmpty()) {
                  deleteSelectedUsers(selectedUsersList, domainName, "StaleAccountUsers", "OBJECT_GUID", "");
               }
            } catch (Throwable var36) {
               var11 = var36;
               throw var36;
            } finally {
               if (dataSet != null) {
                  if (var11 != null) {
                     try {
                        dataSet.close();
                     } catch (Throwable var35) {
                        var11.addSuppressed(var35);
                     }
                  } else {
                     dataSet.close();
                  }
               }
            }
         }

         deleteSelectedUsers(selectedUsersList, domainName, "StaleAccountUsers", "OBJECT_GUID", "");
      } catch (Exception var40) {
         var40.printStackTrace();
      }
   }

   public static JSONObject getUnrestrictDetails(String domName) {
      JSONObject settings = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPStaleAccountUnrestriction", "DOMAIN_NAME"), domName, 0);
         DataObject dob = CommonUtil.getPersistence().get("SSPStaleAccountUnrestriction", crit);
         Long flags = 0L;
         Long max_days = 7L;
         if (!dob.isEmpty()) {
            Row r = dob.getRow("SSPStaleAccountUnrestriction");
            flags = (Long)r.get("UNRESTRICTION_FLAGS");
            max_days = (Long)r.get("USER_ACTIVE_LOGON_DAYS") != null ? (Long)r.get("USER_ACTIVE_LOGON_DAYS") : 7L;
         }

         settings.put("EnabledUsers", (flags & 1L) != 0L ? "true" : "false");
         settings.put("SmartcardUsers", (flags & 2L) != 0L ? "true" : "false");
         settings.put("AccountExpiry", (flags & 4L) != 0L ? "true" : "false");
         settings.put("LoggedIn", (flags & 8L) != 0L ? "true" : "false");
         settings.put("MAX_DAYS", max_days.toString());
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return settings;
   }

   public static boolean isUnrestrictSchedulerEnabled(String domName) {
      Long flags = 0L;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPStaleAccountUnrestriction", "DOMAIN_NAME"), domName, 0);
         DataObject dob = CommonUtil.getPersistence().get("SSPStaleAccountUnrestriction", crit);
         if (!dob.isEmpty()) {
            Row r = dob.getRow("SSPStaleAccountUnrestriction");
            flags = (Long)r.get("UNRESTRICTION_FLAGS");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return flags != 0L;
   }

   public static String setUnrestrictDetails(String domName, Long flag, Long max_days) {
      String result = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPStaleAccountUnrestriction", "DOMAIN_NAME"), domName, 0);
         CommonUtil.getPersistence().delete(crit);
         DataObject dob = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPStaleAccountUnrestriction");
         r.set("DOMAIN_NAME", domName);
         r.set("UNRESTRICTION_FLAGS", flag);
         r.set("USER_ACTIVE_LOGON_DAYS", max_days);
         dob.addRow(r);
         CommonUtil.getPersistence().add(dob);
         result = "success";
      } catch (Exception var7) {
         result = "failure";
         var7.printStackTrace();
      }

      return result;
   }

   public static void addUserToRestrict(ArrayList selectedUsers, String domainName, int reason) {
      try {
         preserveMDMDeviceDetails(selectedUsers, domainName);
         deleteFromAaaLogin(selectedUsers, domainName);
         GSConfigHandler.deleteFromGSUsersTable(selectedUsers);
         DataObject obj = CommonUtil.getPersistenceLite().constructDataObject();

         for (int i = 0; i < selectedUsers.size(); i++) {
            Row r = new Row("StaleAccountUsers");
            r.set("OBJECT_GUID", (String)selectedUsers.get(i));
            r.set("REASON_FOR_RESTRICTION", reason);
            obj.addRow(r);
         }

         CommonUtil.getPersistenceLite().add(obj);
         auditRestrictedUser(selectedUsers, domainName, "adssp.layout.admin.license_man_restrict_users", reason);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void auditRestrictedUser(ArrayList selectedUsers, String domainName, String action, int reason) {
      try {
         ArrayList userList = UserUtil.getUsersArrayFromGUID(selectedUsers, domainName);
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         JSONObject jsonLog = AuditAPI.getInstance().setBulkAuditProps(domainName, userList.toString(), action, System.currentTimeMillis());
         if (reason != -1) {
            jsonLog.put("REASON_FOR_RESTRICTION", rb.getString(accountType.get(String.valueOf(reason))));
         }

         LogForwarderAPI.getInstance().sendMessage(jsonLog);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void addUserToRestrict(ArrayList selectedUsers, String domainName) {
      addUserToRestrict(selectedUsers, domainName, (Integer)null);
   }

   public static DataObject getListOfColumns(String tableName) {
      DataObject dob = null;

      try {
         dob = CommonUtil.getPersistenceLite().get(tableName, (Criteria)null);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return dob;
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
         var11.printStackTrace();
      }

      return guIdList;
   }

   public static void deleteAllUnOwnedLicenses(ArrayList rejectedList, String domainName) {
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String tableName = "AaaLogin";
         String colName = "NAME";
         String usersTable = CommonUtil.getDomainUserTableName(domainName);
         String critCol = "SAM_ACCOUNT_NAME";
         ArrayList list = new ArrayList();
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         sq.addSelectColumn(Column.getColumn(tableName, colName));
         sq.addSelectColumn(Column.getColumn(tableName, "DOMAINNAME"));
         sq.addSelectColumn(Column.getColumn(usersTable, critCol));
         Join join = new Join(Table.getTable(tableName), Table.getTable(usersTable), new String[]{colName}, new String[]{critCol}, 1);
         Criteria crit = new Criteria(Column.getColumn(usersTable, critCol), null, 0);
         crit = crit.and(new Criteria(Column.getColumn(tableName, "DOMAINNAME"), domainName, 0));
         if (rejectedList != null && rejectedList.size() > 0) {
            crit = crit.and(new Criteria(Column.getColumn(tableName, colName), rejectedList.toArray(), 9));
         }

         sq.setCriteria(crit);
         sq.addJoin(join);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         logger.log(Level.INFO, "The SELECT QUERY ::: " + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            list.add((String)dataSet.getValue(colName));
         }

         Criteria delCrit = new Criteria(Column.getColumn(tableName, colName), list.toArray(), 8);
         CommonUtil.getPersistenceLite().delete(delCrit);
      } catch (Exception var17) {
         var17.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }
   }

   public static String[] getSearchList() {
      return quickSearchList;
   }

   private static void preserveMDMDeviceDetails(ArrayList selectedUsers, String domainName) {
      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSMPMEnrolledDevices", (Criteria)null);
         if (obj.isEmpty()) {
            logger.log(Level.INFO, "preserveMDMDeviceDetails - No device enrolled for MDM");
            return;
         }

         logger.log(Level.INFO, "preserveMDMDeviceDetails - Preserving the Enrolled MDM device details");
         String[] users = selectedUsers.toArray(new String[selectedUsers.size()]);
         String userTN = "ADSMUserGeneralDetails";
         Criteria criteria = new Criteria(Column.getColumn(userTN, "OBJECT_GUID"), users, 8, false);
         Join join1 = new Join(new Table("ADSMPMEnrolledDevices"), new Table("AaaLogin"), new String[]{"USER_ID"}, new String[]{"LOGIN_ID"}, 2);
         Join join2 = new Join(new Table("AaaLogin"), new Table(userTN), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         SelectQuery selectQuery = new SelectQueryImpl(new Table("ADSMPMEnrolledDevices"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMPMEnrolledDevices", "*"));
         selectQuery.addJoin(join1);
         selectQuery.addJoin(join2);
         selectQuery.setCriteria(criteria);
         logger.log(Level.INFO, "SELECT QUERY MDM ::: " + RelationalAPI.getInstance().getSelectSQL(selectQuery));
         obj = CommonUtil.getPersistence().get(selectQuery);
         if (!obj.isEmpty()) {
            logger.log(Level.INFO, "preserveMDMDeviceDetails - Restricted Users list contains users enrolled for MDM.");
            Iterator it = obj.getRows("ADSMPMEnrolledDevices");
            DataObject dataObject = CommonUtil.getPersistence().constructDataObject();

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Row row = new Row("ADSMPMRestrictedDevices");
               row.set("INSTALLATION_ID", (String)r.get("INSTALLATION_ID"));
               dataObject.addRow(row);
            }

            CommonUtil.getPersistence().add(dataObject);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }
}
