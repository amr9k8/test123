package com.manageengine.adssp.client.configuration;

import com.adventnet.sym.adsm.common.server.mysql.DBManager;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.autoenrollment.datafetcher.DataProviderEnrollmentHandler;
import com.manageengine.adssp.server.configuration.autoenrollment.datafetcher.DataProviderEnrollmentSchedulerHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class DataProviderEnrollmentServlet {
   private static final Logger LOGGER = Logger.getLogger(DataProviderEnrollmentServlet.class.getName());
   private static volatile DataProviderEnrollmentServlet instance = null;
   public static final String[] DATA_SOURCE_HEADERS = new String[]{
      "adssp.common.text.actions",
      "adssp.configuration.admin_tools.ext_dat_source.dbsource_dbsource_col",
      "adssp.configuration.admin_tools.ext_dat_source.dbsource_dbserver_col",
      "adssp.configuration.quick_enrollment.ds.header.serverName_ip",
      "adssp.common.text.user_name"
   };
   public static final String[] DATA_FETCHER_HEADERS = new String[]{
      "adssp.common.text.actions",
      "adssp.configuration.admin_tools.ext_dat_source.sqafetcher_fetcher_col",
      "adssp.configuration.admin_tools.ext_dat_source.dbsource_dbsource_col",
      "adssp.admin.policies.policy_config.policy_name",
      "adssp.configuration.quick_enrollment.db_fetcher.header.overwrite_enrollment"
   };
   public static final String[] DEFAULT_DATA_SOURCES = new String[]{"Oracle Database Connection", "MS SQL Database Connection"};
   public static final String[] DB_CONNECTION_PROPS = new String[]{
      "DSID", "DSNAME", "DBSERVER", "HOSTNAME", "PORT", "DBNAME", "AUTHEN_TYPE", "DOMAINNAME", "USERNAME", "PASSWORD", "SSL_CONNECTION"
   };

   public static DataProviderEnrollmentServlet getInstance() {
      if (instance == null) {
         synchronized (DataProviderEnrollmentServlet.class) {
            if (instance == null) {
               instance = new DataProviderEnrollmentServlet();
            }
         }
      }

      return instance;
   }

   public void getAllProviderDetails(HttpServletRequest request, HttpServletResponse response) {
      new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         JSONObject dataSourceDetails = new JSONObject();
         JSONArray dataSources = DataProviderEnrollmentHandler.getDataSources(null);
         if (dataSources.length() == 0) {
            dataSourceDetails.put("IS_DATASOURCE_EMPTY", true);

            for (String defValue : DEFAULT_DATA_SOURCES) {
               JSONObject defaultDataSource = new JSONObject();
               defaultDataSource.put("DSNAME", defValue);
               defaultDataSource.put("DSID", "add");
               defaultDataSource.put("DBSERVER", "-");
               defaultDataSource.put("USERNAME", "-");
               defaultDataSource.put("HOSTNAME", "-");
               dataSources.put(defaultDataSource);
            }
         }

         dataSourceDetails.put("DATASOURCES", dataSources);
         dataSourceDetails.put("HEADER_DETAILS", DATA_SOURCE_HEADERS);
         JSONObject dataBaseFetcherDetails = new JSONObject();
         JSONArray dataBaseFetchers = DataProviderEnrollmentHandler.getDBFetchers(null);
         dataBaseFetcherDetails.put("HEADER_DETAILS", DATA_FETCHER_HEADERS);
         dataBaseFetcherDetails.put("DATABASE_FETCHERS", dataBaseFetchers);
         responseObject.put("DATASOURCE_DETAILS", dataSourceDetails);
         responseObject.put("DATABASE_FETCHER_DETAILS", dataBaseFetcherDetails);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, ":: Exception in getAllProviderDetails ::" + var12.getMessage(), (Throwable)var12);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void deleteDataSource(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         DBManager.deleteDataSource(requestObject.optString("DSID"));
         responseObject.put("sSTATUS", "adssp.common.text.success_deleted");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in deleteDataSource ::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getDataSourceDetail(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         JSONArray dataSources = DataProviderEnrollmentHandler.getDataSources(requestObject.optLong("DSID"));
         if (dataSources.length() > 0) {
            responseObject.put("DATASOURCE_DETAIL", dataSources.optJSONObject(0));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in getDataSourceDetail ::" + var6.getMessage(), (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setDataSource(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         if (requestObject.has("PASSWORD")) {
            requestObject.put("PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("PASSWORD", null)));
         }

         if (requestObject.optString("PASSWORD").length() > 30) {
            throw new ADSSPException("adssp.common.text.invalid_param_length");
         }

         if (!DataProviderEnrollmentHandler.checkIfDBSourceExists(requestObject)) {
            Hashtable dataSourceProps = new Hashtable();

            for (String key : DB_CONNECTION_PROPS) {
               dataSourceProps.put(key, requestObject.optString(key));
            }

            if (requestObject.has("DSID")) {
               if (!DBManager.isDataSourceNameExists(requestObject.optString("DSNAME"), requestObject.optLong("DSID"))) {
                  DBManager.updateDataSource(dataSourceProps);
                  responseObject.put("sSTATUS", "adssp.common.text.success_update");
               } else {
                  responseObject.put("eSTATUS", "adssp.configuration.admin_tools.ext_dat_source.dbsource_already_con_exist");
               }
            } else {
               DBManager.addDataSource(dataSourceProps);
               responseObject.put("sSTATUS", "adssp.configuration.admin_tools.ext_dat_source.dbsource_con_created_success");
            }
         } else if (requestObject.has("DSID")) {
            responseObject.put("eSTATUS", "adssp.configuration.quick_enrollment.dbsource.conn_exist_already_update");
         } else {
            responseObject.put("eSTATUS", "adssp.configuration.quick_enrollment.dbsource.conn_exist_already_add");
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in setDataSource ::" + var10.getMessage(), (Throwable)var10);
         responseObject.put("eSTATUS", var10.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(
            DataProviderEnrollmentSchedulerHandler.getDataFetcherDetails(requestObject.optLong("VERIFICATION_ID", -1L), new String[]{"POLICY_ID"})
               .optLong("POLICY_ID")
         )) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         DataProviderEnrollmentSchedulerHandler.setSchedulerDetails(requestObject);
         responseObject.put("sSTATUS", "adssp.configuration.quick_enrollment.sqa_fetcher.update_success");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in setScheduleDetails ::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void deleteDataFetcher(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(
            DataProviderEnrollmentSchedulerHandler.getDataFetcherDetails(requestObject.optLong("VERIFICATION_ID", -1L), new String[]{"POLICY_ID"})
               .optLong("POLICY_ID")
         )) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         DataProviderEnrollmentHandler.deleteDataFetcher(requestObject.optLong("VERIFICATION_ID"));
         responseObject.put("sSTATUS", "adssp.common.text.success_deleted");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in deleteDataFetcher ::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getFetcherDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         JSONObject fetcherDetails = null;
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         JSONObject importOptions = DataProviderEnrollmentHandler.getImportOptions();
         JSONArray enrollmentEnabledPolicies = PolicyHandler.getAllPoliciesWithEnrollPermission(true);
         if (requestObject.has("POLICY_ID")) {
            fetcherDetails = new JSONObject();
            fetcherDetails.put("IMPORT_COLUMNS", getImportColumns(fetcherDetails.optInt("COLUMN_FLAGS")));
            Long policyId = requestObject.optLong("POLICY_ID");
            JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[]{true});
            if (configDetails != null && !configDetails.isEmpty()) {
               importOptions.put(
                  "256",
                  MessageFormat.format(
                     rb.getString("adssp.config.quick_enroll.import_types.custom_totp_auth_secret"), configDetails.optString("AUTHENTICATOR_NAME")
                  )
               );
               fetcherDetails.put("IS_HARDWARE_TOKEN", configDetails.getBoolean("IS_HARDWARE_TOKEN"));
            }

            fetcherDetails.put("POLICY_ID", policyId);
            fetcherDetails.put("IMPORT_OPTIONS", importOptions);
            responseObject.put("FETCHER_DETAILS", fetcherDetails);
         } else if (enrollmentEnabledPolicies.length() <= 0) {
            responseObject.put("eSTATUS", "adssp.quick_enroll.no_reset_unlock_policies_present");
         } else {
            JSONArray dataSources = DataProviderEnrollmentHandler.getDataSources(null);
            if (requestObject.has("VERIFICATION_ID")) {
               JSONArray fetchers = DataProviderEnrollmentHandler.getDBFetchers(requestObject.optLong("VERIFICATION_ID"));
               if (fetchers.length() == 1) {
                  fetcherDetails = fetchers.getJSONObject(0);
                  fetcherDetails.put("IMPORT_COLUMNS", getImportColumns(fetcherDetails.optInt("COLUMN_FLAGS")));
                  fetcherDetails.remove("COLUMN_FLAGS");
                  Long policyId = fetcherDetails.optLong("POLICY_ID");
                  JSONObject configDetails = TOTPUtil.getConfigurationDetails(
                     policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[]{true}
                  );
                  if (configDetails != null && !configDetails.isEmpty()) {
                     importOptions.put(
                        "256",
                        MessageFormat.format(
                           rb.getString("adssp.config.quick_enroll.import_types.custom_totp_auth_secret"), configDetails.optString("AUTHENTICATOR_NAME")
                        )
                     );
                     fetcherDetails.put("IS_HARDWARE_TOKEN", configDetails.getBoolean("IS_HARDWARE_TOKEN"));
                  }

                  fetcherDetails.put("POLICY_ID", policyId);
                  fetcherDetails.put("IMPORT_OPTIONS", importOptions);
               }
            } else if (dataSources.length() > 0) {
               fetcherDetails = new JSONObject();
               Long defaultPolicyId = PolicyHandler.getDefaultDomainPolicyID();
               String defaultDomain = DomainHandler.getDefaultDomain();
               Long policyId = enrollmentEnabledPolicies.optJSONObject(0).optLong("POLICY_ID");

               for (int i = 0; i < enrollmentEnabledPolicies.length(); i++) {
                  if (enrollmentEnabledPolicies.optJSONObject(i).optString("DOMAIN_NAME").equalsIgnoreCase(defaultDomain)) {
                     policyId = enrollmentEnabledPolicies.optJSONObject(i).optLong("POLICY_ID");
                  }

                  if (enrollmentEnabledPolicies.optJSONObject(i).optLong("POLICY_ID") == defaultPolicyId) {
                     policyId = defaultPolicyId;
                     break;
                  }
               }

               fetcherDetails.put("POLICY_ID", policyId);
               fetcherDetails.put("IMPORT_COLUMNS", getImportColumns(3));
               fetcherDetails.put("DSID", dataSources.optJSONObject(0).optInt("DSID"));
               JSONObject configDetails = TOTPUtil.getConfigurationDetails(
                  policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[]{true}
               );
               if (configDetails != null && !configDetails.isEmpty()) {
                  importOptions.put(
                     "256",
                     MessageFormat.format(
                        rb.getString("adssp.config.quick_enroll.import_types.custom_totp_auth_secret"), configDetails.optString("AUTHENTICATOR_NAME")
                     )
                  );
                  fetcherDetails.put("IS_HARDWARE_TOKEN", configDetails.getBoolean("IS_HARDWARE_TOKEN"));
               }

               fetcherDetails.put("IMPORT_OPTIONS", importOptions);
            }

            responseObject.put("FETCHER_DETAILS", fetcherDetails);
            responseObject.put("DATASOURCE_DETAILS", dataSources);
         }

         if (fetcherDetails == null && enrollmentEnabledPolicies.length() > 0) {
            responseObject.put("eSTATUS", "adssp.configuration.admin_tools.ext_dat_source.sqafetcher_no_fetcher_found");
         }

         responseObject.put("ENROLLMENT_ENABLED_POLICIES", enrollmentEnabledPolicies);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, ":: Exception in getFetcherDetails ::" + var14.getMessage(), (Throwable)var14);
         if (!responseObject.has("eSTATUS")) {
            responseObject.put("eSTATUS", var14.getMessage());
         }
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setFetcherDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(requestObject.optLong("POLICY_ID"))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         if (!DBUtil.isReadOnlyQuery(requestObject.optString("QUERY"))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         Long verificationId = requestObject.optLong("VERIFICATION_ID");
         if (DataProviderEnrollmentHandler.isFetcherExists(verificationId, "VERIFICATION_NAME", requestObject.optString("VERIFICATION_NAME"), false)) {
            if (DataProviderEnrollmentHandler.isFetcherExists(verificationId, "POLICY_ID", requestObject.optLong("POLICY_ID"), false)) {
               DataProviderEnrollmentHandler.setFetcherDetails(requestObject);
               responseObject.put("sSTATUS", requestObject.has("VERIFICATION_ID") ? "adssp.common.text.success_update" : "adssp.common.text.success_added");
            } else {
               responseObject.put("eSTATUS", "adssp_configuration_admin_tools_ext_dat_source_policy_already_mapped");
            }
         } else {
            responseObject.put("eSTATUS", "adssp_configuration_admin_tools_ext_dat_source_name_already_exist");
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, " :: Exception in setFetcherDetails :: " + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void fetchData(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(requestObject.optLong("POLICY_ID"))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         if (!DBUtil.isReadOnlyQuery(requestObject.optString("QUERY"))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         Long verificationId = requestObject.optLong("VERIFICATION_ID");
         if (DataProviderEnrollmentHandler.isFetcherExists(verificationId, "VERIFICATION_NAME", requestObject.optString("VERIFICATION_NAME"), false)) {
            if (DataProviderEnrollmentHandler.isFetcherExists(verificationId, "POLICY_ID", requestObject.optLong("POLICY_ID"), false)) {
               Hashtable<String, ArrayList> result = DataProviderEnrollmentHandler.fetchData(
                  requestObject.optString("DSID"),
                  requestObject.optString("QUERY"),
                  requestObject.optInt("IMPORT_COLUMNS"),
                  responseObject,
                  requestObject.optLong("POLICY_ID")
               );
               int resultSetColumnCount = (Integer)responseObject.get("RESULTSET_COLUMN_COUNT");
               Boolean isHardwareToken = TOTPUtil.isHardwareToken(requestObject.optLong("POLICY_ID"));
               CSVEnrollmentSchedulerServlet.getInstance();
               ArrayList importedColumn = (ArrayList)CSVEnrollmentSchedulerServlet.getImportColumn(requestObject.optLong("IMPORT_COLUMNS"), false);
               resultSetColumnCount = importedColumn.contains("question") ? resultSetColumnCount - 1 : resultSetColumnCount;
               resultSetColumnCount = importedColumn.contains("duo") ? resultSetColumnCount + 1 : resultSetColumnCount;
               if (result.isEmpty()) {
                  responseObject.put("eSTATUS", "adssp.admin.policies.import_enroll_data.empty_values");
               } else if (isHardwareToken && importedColumn.contains("customtotp secret key") && resultSetColumnCount != importedColumn.size() + 1) {
                  responseObject.put("eSTATUS", "adssp.configuration.admin_tools.ext_dat_source.sqafetcher_invalid_query");
               } else if (isHardwareToken && !importedColumn.contains("customtotp secret key") && resultSetColumnCount != importedColumn.size()) {
                  responseObject.put("eSTATUS", "adssp.configuration.admin_tools.ext_dat_source.sqafetcher_invalid_query");
               } else if (!isHardwareToken && resultSetColumnCount != importedColumn.size()) {
                  responseObject.put("eSTATUS", "adssp.configuration.admin_tools.ext_dat_source.sqafetcher_invalid_query");
               } else {
                  request.getSession().setAttribute("FETCHED_DATA", result);
                  responseObject.put("FETCHED_DATA", result);
                  responseObject.put("POLICY_ID", requestObject.optLong("POLICY_ID"));
                  responseObject.put("OVERWRITE", requestObject.optBoolean("OVERWRITE"));
                  responseObject.put("IMPORT_COLUMNS", importedColumn);
                  responseObject.put("IS_HARDWARE_TOKEN", isHardwareToken);
               }
            } else {
               responseObject.put("eSTATUS", "adssp_configuration_admin_tools_ext_dat_source_policy_already_mapped");
            }
         } else {
            responseObject.put("eSTATUS", "adssp_configuration_admin_tools_ext_dat_source_name_already_exist");
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, " :: Exception in fetchData :: " + var10.getMessage(), (Throwable)var10);
         responseObject.put("eSTATUS", var10.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void enrollUsers(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(requestObject.optLong("POLICY_ID"))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         Hashtable<String, ArrayList> fetchedData = (Hashtable<String, ArrayList>)session.getAttribute("FETCHED_DATA");
         if (fetchedData != null && !fetchedData.isEmpty()) {
            if (requestObject.optBoolean("IS_EDIT")) {
               DataProviderEnrollmentHandler.setFetcherDetails(requestObject);
            }

            JSONArray unSelectedUsers = new JSONArray(requestObject.optString("UNSELECTED_USERS"));

            for (int i = 0; i < unSelectedUsers.length(); i++) {
               fetchedData.remove(unSelectedUsers.getString(i));
            }

            if (!fetchedData.isEmpty()) {
               Map<String, String> failedUsers = DataProviderEnrollmentHandler.enrollUsers(
                  requestObject.getLong("POLICY_ID"), fetchedData, requestObject.optBoolean("OVERWRITE"), requestObject.optBoolean("ALLOW_PARTIAL_EMPTY", true)
               );
               if (fetchedData.size() == failedUsers.size()) {
                  responseObject.put("eSTATUS", "adssp.admin.policies.external_sources.sqa_failure_all_users");
               } else if (!failedUsers.isEmpty()) {
                  responseObject.put("eSTATUS", "adssp.admin.policies.external_sources.sqa_failure_some_users");
               } else {
                  responseObject.put("sSTATUS", "adssp.admin.policies.import_ans.auto_enroll_success");
               }

               responseObject.put("FAILED_USERS", failedUsers.size());
               responseObject.put("TOTAL_USERS", fetchedData.size());
               responseObject.put("FAILED_USERS_REPORT", failedUsers);
            } else {
               responseObject.put("eSTATUS", "adssp.common.text.no_users_found");
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, ":: Exception in enrollUsers ::" + var12.getMessage(), (Throwable)var12);
         responseObject.put("eSTATUS", var12.getMessage());
      } finally {
         session.removeAttribute("FETCHED_DATA");
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   private static List<String> getImportColumns(int importColumn) {
      List<String> importColumns = new ArrayList<>();
      if ((importColumn & 1) == 1 && (importColumn & 2) == 2) {
         importColumns.add("3");
      }

      if ((importColumn & 4) == 4) {
         importColumns.add("4");
      }

      if ((importColumn & 8) == 8) {
         importColumns.add("8");
      }

      if ((importColumn & 16) == 16) {
         importColumns.add("16");
      }

      if ((importColumn & 32) == 32) {
         importColumns.add("32");
      }

      if ((importColumn & 64) == 64) {
         importColumns.add("64");
      }

      if ((importColumn & 128) == 128) {
         importColumns.add("128");
      }

      if ((importColumn & 256) == 256) {
         importColumns.add("256");
      }

      return importColumns;
   }
}
