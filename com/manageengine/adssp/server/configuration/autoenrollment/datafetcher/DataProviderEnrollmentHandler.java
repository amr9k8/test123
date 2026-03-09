package com.manageengine.adssp.server.configuration.autoenrollment.datafetcher;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.mysql.DBManager;
import com.adventnet.sym.adsm.common.server.mysql.DBManagerObject;
import com.adventnet.sym.adsm.common.server.reports.AuditReportHandler;
import com.adventnet.sym.adsm.common.server.scheduler.ScheduleQAFetcher;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.usermanagement.profile.ProfileBuilder;
import com.manageengine.adssp.server.util.CommonUtil;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DataProviderEnrollmentHandler {
   private static final Logger LOGGER = Logger.getLogger(DataProviderEnrollmentHandler.class.getName());
   public static final String SQA = "3";
   public static final String MOBILE_NO = "4";
   public static final String MAIL = "8";
   public static final String DUO = "16";
   public static final String GOOGLE_AUTH = "32";
   public static final String MS_AUTH = "64";
   public static final String ZOHO_ONE_AUTH = "128";
   public static final String CUSTOM_TOTP_AUTH = "256";

   public static JSONArray getDataSources(Long dataSourceId) {
      JSONArray dataSources = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(new Table("DataSource"));
         Criteria c = new Criteria(Column.getColumn("DataSource", "DSNAME"), "default", 1);
         if (dataSourceId != null) {
            c = c.and(new Criteria(Column.getColumn("DataSource", "DSID"), dataSourceId, 0));
         }

         sq.setCriteria(c);
         sq.addJoin(new Join(new Table("DataSource"), new Table("DBAdapter"), new String[]{"DSID"}, new String[]{"DSID"}, 1));
         sq.addJoin(new Join(new Table("DataSource"), new Table("DBConnector"), new String[]{"DSID"}, new String[]{"DSID"}, 1));
         sq.addSelectColumn(Column.getColumn("DataSource", "DSID"));
         sq.addSelectColumn(Column.getColumn("DataSource", "DSNAME"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "DBSERVER"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "HOSTNAME"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "PORT"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "DBNAME"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "DOMAINNAME"));
         sq.addSelectColumn(Column.getColumn("DBAdapter", "USERNAME"));
         sq.addSelectColumn(Column.getColumn("DBAdapter", "URL"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject dsProps = new JSONObject();
            dsProps.put("DSID", dataSet.getAsLong("DSID"));
            dsProps.put("DSNAME", dataSet.getAsString("DSNAME"));
            dsProps.put("USERNAME", dataSet.getAsString("USERNAME"));
            dsProps.put("DBSERVER", dataSet.getAsString("DBSERVER"));
            dsProps.put("HOSTNAME", dataSet.getAsString("HOSTNAME"));
            dsProps.put("PORT", dataSet.getAsString("PORT"));
            dsProps.put("DBNAME", dataSet.getAsString("DBNAME"));
            String domainName = dataSet.getAsString("DOMAINNAME");
            String authType = "SQL";
            String url = dataSet.getAsString("URL");
            if (url.contains("encrypt=")) {
               dsProps.put("SSL_CONNECTION", true);
            }

            if (domainName != null && !domainName.equals("")) {
               dsProps.put("DOMAINNAME", domainName);
               authType = "WIN";
            }

            if (dataSet.getAsString("DBSERVER").equalsIgnoreCase("ORACLE")) {
               if (url.contains("jdbc:oracle:thin:@//")) {
                  authType = "SERVICE";
               } else {
                  authType = "SID";
               }
            }

            dsProps.put("AUTHEN_TYPE", authType);
            dataSources.put(dsProps);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, " :: Exception in getDataSources :: " + var14.getMessage(), (Throwable)var14);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return dataSources;
   }

   public static DataObject getFetcherDataObject(Long verificationId) {
      DataObject obj = null;

      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = 1L;
         if (cred != null) {
            loginId = cred.getLoginId();
         }

         ArrayList tablesList = new ArrayList();
         tablesList.add("SSPSQAVerification");
         tablesList.add("DataSource");
         tablesList.add("PolicyConfiguration");
         Criteria crit = verificationId == null ? null : new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), verificationId, 0);
         if (!ADSSPRoleHandler.isADSSPUser(loginId)) {
            String domainName = DomainHandler.getDomainName(loginId);
            Boolean isLocalUserPolicyNeeded = ADSSPRoleHandler.isLocalUserPermissionEnabled();
            ArrayList policyIds = PolicyHandler.getPolicyIdsWithEnrollPermission(domainName, isLocalUserPolicyNeeded);
            Criteria c = new Criteria(new Column("SSPSQAVerification", "POLICY_ID"), policyIds.toArray(new Long[policyIds.size()]), 8);
            if (crit == null) {
               crit = c;
            } else {
               crit = crit.and(c);
            }
         }

         obj = CommonUtil.getPersistenceLite().get(tablesList, crit);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, " :: Exception in getDBFetchers :: " + var10.getMessage(), (Throwable)var10);
      }

      return obj;
   }

   public static JSONArray getDBFetchers(Long verificationId) {
      JSONArray fetchers = new JSONArray();

      try {
         DataObject obj = getFetcherDataObject(verificationId);
         if (obj != null && !obj.isEmpty()) {
            Iterator it = obj.getRows("SSPSQAVerification");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long dsId = (Long)r.get("DSID");
               Long pId = (Long)r.get("POLICY_ID");
               verificationId = (Long)r.get("VERIFICATION_ID");
               JSONObject props = new JSONObject();
               props.put("VERIFICATION_ID", verificationId);
               props.put("VERIFICATION_NAME", r.get("VERIFICATION_NAME"));
               props.put("DSID", dsId);
               props.put("POLICY_ID", pId);
               props.put("QUERY", r.get("QUERY"));
               props.put("OVERWRITE", r.get("OVERWRITE"));
               Long columnFlags = (Long)r.get("COLUMN_FLAGS");
               props.put("COLUMN_FLAGS", columnFlags != null && !columnFlags.equals(0L) ? columnFlags : 3L);
               r = obj.getRow("DataSource", new Criteria(Column.getColumn("DataSource", "DSID"), dsId, 0));
               props.put("DSNAME", r != null ? r.get("DSNAME") : "-");
               r = obj.getRow("PolicyConfiguration", new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), pId, 0));
               props.put("POLICY_NAME", r != null ? r.get("POLICY_NAME") : "-");
               props.put("SCHEDULE_DETAILS", DataProviderEnrollmentSchedulerHandler.getSchedulerDetails(verificationId));
               fetchers.put(props);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " :: Exception in getDBFetchers :: " + var9.getMessage(), (Throwable)var9);
      }

      return fetchers;
   }

   public static ArrayList getSQAVerifications(Long verId) {
      ArrayList verList = new ArrayList();

      try {
         DataObject obj = getFetcherDataObject(verId);
         if (obj != null && !obj.isEmpty()) {
            Iterator it = obj.getRows("SSPSQAVerification");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long dsId = (Long)r.get("DSID");
               Long pId = (Long)r.get("POLICY_ID");
               Hashtable props = new Hashtable();
               verId = (Long)r.get("VERIFICATION_ID");
               props.put("VERIFICATION_ID", verId);
               props.put("VERIFICATION_NAME", (String)r.get("VERIFICATION_NAME"));
               props.put("DSID", dsId);
               props.put("POLICY_ID", pId);
               props.put("QUERY", (String)r.get("QUERY"));
               props.put("OVERWRITE", (Boolean)r.get("OVERWRITE"));
               Long columnFlags = (Long)r.get("COLUMN_FLAGS");
               props.put("COLUMN_FLAGS", columnFlags != null && !columnFlags.equals(0L) ? columnFlags : 3L);
               r = obj.getRow("DataSource", new Criteria(Column.getColumn("DataSource", "DSID"), dsId, 0));
               props.put("DSNAME", r != null ? r.get("DSNAME") : "-");
               r = obj.getRow("PolicyConfiguration", new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), pId, 0));
               props.put("POLICY_NAME", r != null ? r.get("POLICY_NAME") : "-");
               props.put("ADMIN_STATUS", ScheduleQAFetcher.getAdminStatus(verId));
               verList.add(props);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " :: Exception in getSQAVerfications :: " + var9.getMessage(), (Throwable)var9);
      }

      return verList;
   }

   public static Hashtable populate(JSONObject props, Hashtable<String, ArrayList> toBeEnrolledList, Long policyId, Boolean overwrite) throws Exception {
      Hashtable result = new Hashtable();

      try {
         Long loginId = props.has("LOGIN_ID") ? Long.parseLong(props.optString("LOGIN_ID")) : TechnicianUtil.getDefaultAdminLoginId();
         Hashtable userDetails = ADSSPUserHandler.getUser(loginId);
         Hashtable enrollProperties = new Hashtable();
         enrollProperties.put("INITIATED_BY", (String)userDetails.get("NAME"));
         enrollProperties.put("INITIATOR_DOMAIN_NAME", (String)userDetails.get("DOMAIN_NAME"));
         enrollProperties.put("SCHEDULE_NAME", props.get("SCHEDULE_NAME"));
         enrollProperties.put("ENROLL_MODULE_NAME", "ADMIN_AUTO_ENROLLMENT_DB");
         enrollProperties.put("USER_AGENT", MFAAudit.getSystemBasedUserAgentVal());
         enrollProperties.put("IS_LOCAL_USER_ENROLLMENT", PolicyHandler.isLocalUserPolicyID(policyId));
         Map<String, String> failedUsers = new HashMap<>();
         ProfileBuilder profileBuilder = new ProfileBuilder(policyId, toBeEnrolledList, overwrite, failedUsers, enrollProperties);
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         Locale locale = ResourceBundleMgr.getInstance().getDefaultLocale();
         profileBuilder.setDefaultLocale(locale);
         profileBuilder.buildProfile();
         result.put("TOTALSIZE", toBeEnrolledList.size());
         result.put("FAILED", failedUsers);
         return result;
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, " :: Exception in populate :: " + var12.getMessage(), (Throwable)var12);
         throw new Exception(var12.getMessage());
      }
   }

   public static boolean checkIfDBSourceExists(JSONObject requestObject) throws Exception {
      JSONArray dataSources = getDataSources(null);
      String dbServer = requestObject.optString("DBSERVER");
      String host = requestObject.optString("HOSTNAME");
      JSONObject hostDetails = CommonUtil.getHostDetails(host);
      String resolvedHost = hostDetails.optString("host");
      String ip = hostDetails.optString("ip");
      String port = requestObject.optString("PORT");
      String dbName = requestObject.optString("DBNAME");
      String dsId = requestObject.optString("DSID");

      for (int i = 0; i < dataSources.length(); i++) {
         JSONObject dataSource = dataSources.optJSONObject(i);
         hostDetails = CommonUtil.getHostDetails(dataSource.optString("HOSTNAME"));
         String exResolvedHost = hostDetails.optString("host");
         String exIp = hostDetails.optString("ip");
         String exDsId = dataSource.optString("DSID");
         if (dsId != null
            && !dsId.equals(exDsId)
            && dbServer.equals(dataSource.optString("DBSERVER"))
            && (resolvedHost.equals(exResolvedHost) || ip.equals(exIp))
            && port.equals(dataSource.optString("PORT"))
            && dbName.equals(dataSource.optString("DBNAME"))) {
            return true;
         }
      }

      return false;
   }

   public static void deleteDataFetcher(Long fetcherId) {
      try {
         DBUtil.delete("SSPSQAVerification", "VERIFICATION_ID", fetcherId, 0);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, " :: Exception in deleteDataFetcher :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static Long setFetcherDetails(JSONObject fetcherDetails) {
      try {
         DataObject obj = null;
         Row r = null;
         if (fetcherDetails.has("VERIFICATION_ID")) {
            Criteria crit = new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), fetcherDetails.optLong("VERIFICATION_ID"), 0);
            obj = CommonUtil.getPersistence().get("SSPSQAVerification", crit);
            r = obj.getRow("SSPSQAVerification");
            setFetcherRow(r, fetcherDetails);
            obj.updateRow(r);
         } else {
            obj = CommonUtil.getPersistence().constructDataObject();
            r = new Row("SSPSQAVerification");
            setFetcherRow(r, fetcherDetails);
            obj.addRow(r);
         }

         CommonUtil.getPersistence().update(obj);
         return (Long)r.get("VERIFICATION_ID");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " :: Exception in setFetcherDetails :: " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static boolean isFetcherExists(Long verificationId, String columnName, Object columnValue, boolean caseSensitive) {
      Criteria criteria = new Criteria(Column.getColumn("SSPSQAVerification", columnName), columnValue, 0, caseSensitive);
      if (verificationId != null) {
         criteria = criteria.and(new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), verificationId, 1));
      }

      return DBUtil.getColumnValue("SSPSQAVerification", "VERIFICATION_ID", criteria) == null;
   }

   private static void setFetcherRow(Row row, JSONObject fetcherDetails) {
      row.set("VERIFICATION_NAME", fetcherDetails.optString("VERIFICATION_NAME"));
      row.set("DSID", fetcherDetails.optLong("DSID"));
      row.set("POLICY_ID", fetcherDetails.optLong("POLICY_ID"));
      row.set("QUERY", fetcherDetails.optString("QUERY"));
      row.set("COLUMN_FLAGS", fetcherDetails.optLong("IMPORT_COLUMNS"));
      row.set("OVERWRITE", fetcherDetails.optBoolean("OVERWRITE"));
   }

   public static Hashtable<String, ArrayList> fetchData(String dataSourceId, String query, int importColumns, JSONObject responseObj, Long policyId) throws Exception {
      Hashtable<String, ArrayList> result = new Hashtable<>();
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSet = null;
      ResultSetMetaData resultSetMetaData = null;

      try {
         DBManagerObject dbManObj = DBManager.getConnectionObject(DBManager.getDSProp(dataSourceId, "DSID", "DSNAME"));
         connection = dbManObj.getConnection();
         statement = connection.createStatement(1003, 1007);
         query = DBUtil.getMickeyReadOnlyQuery(query);
         resultSet = QueryUtil.executeQuery("Getting value from tables", statement, query, false);
         Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
         int index = 0;
         resultSetMetaData = resultSet.getMetaData();
         int rowCount = resultSetMetaData.getColumnCount();

         while (resultSet.next()) {
            boolean isAllowedToEnroll = false;
            boolean isPartialEmpty = false;
            int columnIndex = 1;
            Hashtable hash = new Hashtable();
            String name = resultSet.getString(columnIndex++);
            if (name != null && name.length() > 0) {
               hash.put("NAME", name);

               for (int iN = 0; iN < ProfileBuilder.IMPORT_NAMES.length; iN++) {
                  if (AuditReportHandler.isFilterEnabled(ProfileBuilder.IMPORT_NAMES_VALUES[iN], importColumns)) {
                     if (ProfileBuilder.IMPORT_NAMES[iN].equalsIgnoreCase("ENROLL_DUO")) {
                        hash.put(ProfileBuilder.IMPORT_NAMES[iN], true);
                        isAllowedToEnroll = true;
                     } else {
                        String value = resultSet.getString(columnIndex++);
                        if (value != null && value.length() > 0) {
                           hash.put(ProfileBuilder.IMPORT_NAMES[iN], value);
                           isAllowedToEnroll = true;
                           if (ProfileBuilder.IMPORT_NAMES[iN].equalsIgnoreCase("CUSTOM_TOTP") && isHardwareToken) {
                              hash.put(ProfileBuilder.IMPORT_NAMES[iN], value);
                              String hardwareTokenSerialNumber = resultSet.getString(columnIndex++);
                              if (hardwareTokenSerialNumber != null && hardwareTokenSerialNumber.length() > 0) {
                                 hash.put("HARDWARE_TOKEN_SERIAL_NUMBER", hardwareTokenSerialNumber);
                              } else {
                                 hash.put("HARDWARE_TOKEN_SERIAL_NUMBER", "-");
                                 isPartialEmpty = true;
                                 isAllowedToEnroll = false;
                              }
                           }
                        } else {
                           hash.put(ProfileBuilder.IMPORT_NAMES[iN], "-");
                           if (ProfileBuilder.IMPORT_NAMES[iN].equalsIgnoreCase("CUSTOM_TOTP") && isHardwareToken) {
                              hash.put("HARDWARE_TOKEN_SERIAL_NUMBER", "-");
                           }

                           isPartialEmpty = true;
                        }

                        if (ProfileBuilder.IMPORT_NAMES[iN].equalsIgnoreCase("ANSWER") && (hash.get("QUESTION").equals("-") || hash.get("ANSWER").equals("-"))) {
                           isAllowedToEnroll = false;
                        }
                     }
                  } else if (ProfileBuilder.IMPORT_NAMES[iN].equalsIgnoreCase("ENROLL_DUO")) {
                     hash.put(ProfileBuilder.IMPORT_NAMES[iN], false);
                  } else if (ProfileBuilder.IMPORT_NAMES[iN].equalsIgnoreCase("CUSTOM_TOTP") && isHardwareToken) {
                     hash.put(ProfileBuilder.IMPORT_NAMES[iN], "-");
                     hash.put("HARDWARE_TOKEN_SERIAL_NUMBER", "-");
                  } else {
                     hash.put(ProfileBuilder.IMPORT_NAMES[iN], "-");
                  }
               }

               hash.put("IS_SELECTED", true);
               hash.put("IS_PARTIAL_EMPTY", isPartialEmpty);
               if (isAllowedToEnroll) {
                  ArrayList userList = new ArrayList();
                  if (result.containsKey(name)) {
                     userList = result.get(name);
                  }

                  userList.add(hash);
                  result.put(name, userList);
               }
            }
         }

         responseObj.put("RESULTSET_COLUMN_COUNT", rowCount - 1);
      } catch (Exception var25) {
         LOGGER.log(Level.SEVERE, " :: Exception in fetchData :: " + var25.getMessage(), (Throwable)var25);
         throw new Exception("adssp.configuration.admin_tools.ext_dat_source.sqafetcher_invalid_query");
      } finally {
         DBUtil.closeQuietly(connection, resultSet, statement);
      }

      return result;
   }

   public static Map<String, String> enrollUsers(Long policyId, Hashtable<String, ArrayList> toBeEnrolledList, boolean isOverwrite, boolean allowPartiallyEmpty) throws Exception {
      try {
         Map<String, String> failedUsers = new HashMap<>();
         Hashtable enrollProperties = new Hashtable();
         enrollProperties.put("ALLOW_PARTIAL_EMPTY", allowPartiallyEmpty);
         enrollProperties.put("INITIATED_BY", AuthUtil.getUserCredential().getLoginName());
         enrollProperties.put("INITIATOR_DOMAIN_NAME", AuthUtil.getUserCredential().getDomainName());
         enrollProperties.put("ENROLL_MODULE_NAME", "ADMIN_AUTO_ENROLLMENT_DB");
         enrollProperties.put("USER_AGENT", MFAAudit.getSystemBasedUserAgentVal());
         enrollProperties.put("IS_LOCAL_USER_ENROLLMENT", PolicyHandler.isLocalUserPolicyID(policyId));
         ProfileBuilder profileBuilder = new ProfileBuilder(policyId, toBeEnrolledList, isOverwrite, failedUsers, enrollProperties);
         Long id = AuthUtil.getUserCredential().getLoginId();
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(id);
         Locale locale = ResourceBundleMgr.getInstance().getLocale(new Long(localeId));
         profileBuilder.setDefaultLocale(locale);
         profileBuilder.buildProfile();
         return failedUsers;
      } catch (Exception var10) {
         throw new Exception(var10.getMessage());
      }
   }

   public static JSONObject getImportOptions() {
      JSONObject importOptions = new JSONObject();
      importOptions.put("3", "adssp.configuration.auto_enroll.question_with_answer");
      importOptions.put("4", "adssp.configuration.auto_enroll.mobile");
      importOptions.put("8", "adssp.configuration.auto_enroll.email_id");
      importOptions.put("16", "adssp.login.tfa.duoweb_heading");
      importOptions.put("32", "adssp.config.quick_enroll.import_types.google_auth_secret");
      importOptions.put("64", "adssp.config.quick_enroll.import_types.ms_auth_secret");
      importOptions.put("128", "adssp.config.quick_enroll.import_types.zoho_auth_secret");
      return importOptions;
   }
}
