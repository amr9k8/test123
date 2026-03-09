package com.manageengine.adssp.server.configuration.policy;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.manageengine.ads.fw.iamapps.handler.IAMAppHandler;
import com.manageengine.adssp.server.api.idmf.IDMApplicationsDataProviderImpl;
import com.manageengine.adssp.server.api.idmf.IDMCAPDataProviderImpl;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.common.FileAttachmentHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.SmartCardConfigHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.selfservice.GroupSubscriptionHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.GroupUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPAnalyzer;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessSpecifier;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PolicyHandler {
   private static Logger logger = Logger.getLogger(PolicyHandler.class.getName());
   private static final String EXCLUDE_URLS = "^(/ServletAPI/configuration/).*|^(/ServletAPI/admin/).*";
   public static final String SSP_TECHNICIAN_POLICY = "SystemPolicy";
   public static final String LOCAL_USER_POLICY = "localusers.domain";
   public static final String ALL_POLICIES = "AllPolicies";
   public static long adminPolicyId = 0L;
   public static Long localUserPolicyId = 0L;

   public static void addDefaultPolicy(Properties prop) {
      try {
         String domainName = prop.getProperty("DOMAIN_NAME");
         String objectGUID = prop.getProperty("OBJECT_GUID");
         String distinguishedName = prop.getProperty("DISTINGUISHED_NAME");
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("PolicyConfiguration");
         r.set("POLICY_NAME", domainName);
         r.set("RESET_PASSWORD", "true");
         r.set("UNLOCK_ACCOUNT", "true");
         r.set("SELF_UPDATE", "true");
         r.set("CHANGE_PASSWORD", "true");
         r.set("DOMAIN_NAME", domainName);
         r.set("MODIFIED_BY", getModifiedUsername());
         r.set("MODIFIED_AT", System.currentTimeMillis());
         dataObject.addRow(r);
         Row r1 = new Row("PolicyCriteria");
         r1.set("POLICY_ID", r.get("POLICY_ID"));
         r1.set("OBJECT_GUID", objectGUID);
         r1.set("DISTINGUISHED_NAME", distinguishedName);
         r1.set("DOMAIN_NAME", domainName);
         dataObject.addRow(r1);
         Row r2 = new Row("SSPQASettings");
         r2.set("POLICY_ID", r.get("POLICY_ID"));
         dataObject.addRow(r2);
         Row r6 = new Row("PolicySULayout");
         r6.set("POLICY_ID", r.get("POLICY_ID"));
         r6.set("LAYOUT_ID", new Long(1L));
         dataObject.addRow(r6);
         PPEHandler.addDefaultLdapPpeParams(dataObject, PPEHandler.PPE_PARAMS_LDAP_KEYS, "PPE_CONS_CHAR_RULE_LDAP_ATTRIBUTE", r.get("POLICY_ID"));
         DataObject o = CommonUtil.getPersistence().get("SSPBuildInQ", (Criteria)null);
         Iterator it = o.getRows("SSPBuildInQ");

         while (it.hasNext()) {
            Row r12 = (Row)it.next();
            Row r11 = new Row("SSPSecretQues");
            r11.set("POLICY_ID", r.get("POLICY_ID"));
            r11.set("QUESTION_TEXT", (String)r12.get("QUESTION_TEXT"));
            dataObject.addRow(r11);
         }

         CommonUtil.getPersistenceLite().add(dataObject);
         AdvancedPolicyHandler.addAPCRows((Long)r.get("POLICY_ID"));
         MFAConfigurationHandler.addAuthenticatorRows((Long)r.get("POLICY_ID"));
         MFAConfigurationHandler.assignUnMappedPolicies();
         PrivilegeAuthorizer.Handler.addPermissionInDefault(
            (Long)r.get("POLICY_ID"),
            Arrays.asList(
               PrivilegeAuthorizer.PERMISSION.CHANGE_PASSWORD,
               PrivilegeAuthorizer.PERMISSION.SELF_UPDATE,
               PrivilegeAuthorizer.PERMISSION.ENROLLMENT,
               PrivilegeAuthorizer.PERMISSION.PERSONALIZE,
               PrivilegeAuthorizer.PERMISSION.BACKUP_CODE
            )
         );
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in addDefaultPolicy", (Throwable)var13);
      }
   }

   public static void addLocalUserPolicy() throws Exception {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("PolicyConfiguration");
         r.set("POLICY_NAME", getLocalUserPolicyName());
         r.set("RESET_PASSWORD", "false");
         r.set("UNLOCK_ACCOUNT", "false");
         r.set("SELF_UPDATE", "false");
         r.set("CHANGE_PASSWORD", "false");
         r.set("MODIFIED_BY", getModifiedUsername());
         r.set("MODIFIED_AT", System.currentTimeMillis());
         dataObject.addRow(r);
         Row r2 = new Row("SSPQASettings");
         r2.set("POLICY_ID", r.get("POLICY_ID"));
         dataObject.addRow(r2);
         DataObject o = CommonUtil.getPersistence().get("SSPBuildInQ", (Criteria)null);
         Iterator it = o.getRows("SSPBuildInQ");

         while (it.hasNext()) {
            Row r12 = (Row)it.next();
            Row r11 = new Row("SSPSecretQues");
            r11.set("POLICY_ID", r.get("POLICY_ID"));
            r11.set("QUESTION_TEXT", (String)r12.get("QUESTION_TEXT"));
            dataObject.addRow(r11);
         }

         for (int i = 0; i < MFAConfigurationHandler.LOCAL_USER_DEFAULT_AUTH.length; i++) {
            Long authId = MFAConfigurationHandler.LOCAL_USER_DEFAULT_AUTH[i];
            Row authRow = new Row("SSPEnrollmentSettings");
            authRow.set("POLICY_ID", r.get("POLICY_ID"));
            authRow.set("PRIORITY", i + 1);
            authRow.set("AUTHENTICATOR_ID", authId);
            authRow.set("IS_ENABLED", authId.equals(MFAConfigurationHandler.SQA_VERIFICATION_ID));
            authRow.set("IS_MANDATORY", false);
            dataObject.addRow(authRow);
         }

         CommonUtil.getPersistenceLite().add(dataObject);
         fetchLocalUserPolicyId();
         AdvancedPolicyHandler.addLocalUserAPCRows((Long)r.get("POLICY_ID"));
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in addLocalUserPolicy", (Throwable)var8);
         throw new Exception("adssp.common.text.unexpected_error");
      }
   }

   public static Boolean isPolicyUpdated() {
      Boolean check = false;

      try {
         JSONArray dnList = getDomainDnList();

         for (int i = 0; i < dnList.length(); i++) {
            JSONObject dnProps = dnList.getJSONObject(i);
            Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DISTINGUISHED_NAME"), dnProps.optString("DISTINGUISHED_NAME", null), 0, false);
            DataObject o = CommonUtil.getPersistence().get("PolicyCriteria", crit);
            if (o.isEmpty()) {
               check = true;
               break;
            }
         }

         if (!check) {
            int ix;
            for (ix = 0; ix < dnList.length(); ix++) {
               JSONObject dnProps = dnList.getJSONObject(ix);
               Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), dnProps.optString("NAME", null), 0, false);
               DataObject o = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
               if (o.size("PolicyConfiguration") > 1) {
                  check = true;
                  break;
               }
            }

            if (ix == dnList.length()) {
               check = false;
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isPolicyUpdated", (Throwable)var6);
      }

      return check;
   }

   public static Criteria getExcludedPoliciesCriteria() {
      return new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), new Long[]{getLocalUserPolicyID(), getTechnicianPolicyID()}, 9, false);
   }

   public static JSONArray getPolicyDetails(JSONObject navigationDetails, JSONObject searchDetails, ADSSPResourceBundle rb) {
      JSONArray policyDetails = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         ArrayList domainlist = DomainHandler.getDomainList();
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         Criteria criteria = null;
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), true));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"), true));
         sq.addJoin(new Join("PolicyConfiguration", "ADSMDomainConfiguration", new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DISPLAY_NAME"));
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            criteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         } else {
            criteria = getExcludedPoliciesCriteria();
         }

         if (searchDetails != null && searchDetails.length() != 0) {
            String[] searchColumns = new String[]{"POLICY_NAME", "DOMAIN_NAME", "DOMAIN_DISPLAY_NAME"};

            for (String column : searchColumns) {
               String searchData = searchDetails.optString(column, "");
               if (searchDetails.has(column) && !searchData.equalsIgnoreCase("")) {
                  String tableName = "PolicyConfiguration";
                  if (column.equalsIgnoreCase("DOMAIN_DISPLAY_NAME")) {
                     tableName = "ADSMDomainConfiguration";
                  }

                  Criteria searchcrit = new Criteria(Column.getColumn(tableName, column), QueryUtil.mickeyCriteriaEscape(searchData), 12, false);
                  if (criteria != null) {
                     criteria = criteria.and(searchcrit);
                  } else {
                     criteria = searchcrit;
                  }
               }
            }
         }

         sq.setCriteria(criteria);
         if (navigationDetails != null && navigationDetails.length() != 0) {
            int totalRecords = QueryUtil.getQueryResultCount(sq);
            CommonUtil.getRangeforNavData(navigationDetails, totalRecords);
            sq.setRange(new Range(navigationDetails.getInt("START_COUNT"), navigationDetails.getInt("RECORDS_PER_PAGE")));
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);
         int endCount = 0;

         for (Properties props = new Properties(); dataSet.next(); endCount++) {
            props.setProperty("DOMAIN_NAME", dataSet.getAsString("DOMAIN_NAME"));
            if (domainlist.contains(props)) {
               policyDetails.put(getPolicyPropsObj(dataSet, rb));
            }
         }

         if (navigationDetails != null && navigationDetails.length() != 0) {
            CommonUtil.setEndCntForNavData(navigationDetails, endCount);
         }
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Exception in getPolicyDetails", (Throwable)var22);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return policyDetails;
   }

   public static JSONObject deletePolicy(Long policyId, String policyName, String domainName, ADSSPResourceBundle rb) throws Exception {
      JSONObject status = new JSONObject();

      try {
         if (policyId != null) {
            Criteria c = new Criteria(Column.getColumn("SchedulerConfiguration", "POLICY_ID"), policyId, 0);
            DataObject dataObj = CommonUtil.getPersistence().get("SchedulerConfiguration", c);
            Iterator iterator = dataObj.getRows("SchedulerConfiguration");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), r.get("SCHEDULE_ID"), 0);
               CommonUtil.getPersistence().delete(c);
            }

            c = new Criteria(Column.getColumn("SSPSchedulerPolicyMapping", "POLICY_ID"), policyId, 0);
            dataObj = CommonUtil.getPersistence().get("SSPSchedulerPolicyMapping", c);
            iterator = dataObj.getRows("SSPSchedulerPolicyMapping");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Long schId = (Long)r.get("SCHEDULE_ID");
               Criteria criteria = new Criteria(Column.getColumn("SSPSchedulerPolicyMapping", "SCHEDULE_ID"), schId, 0);
               dataObj = CommonUtil.getPersistence().get("SSPSchedulerPolicyMapping", criteria);
               if (dataObj.size("SSPSchedulerPolicyMapping") == 1) {
                  c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), r.get("SCHEDULE_ID"), 0);
                  CommonUtil.getPersistence().delete(c);
               }
            }

            MFAConfigurationHandler.removeAuthConfiguration(policyId);
            Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
            Criteria var20 = crit.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
            CommonUtil.getPersistence().delete(var20);
            new IDMApplicationsDataProviderImpl().checkAndDisableUnassignedConf();
            status.put(
               "sSTATUS",
               MessageFormat.format(rb.getString("adssp.admin.policies.policy_config.policy_success_deleted"), StringUtil.encodeURIComponent(policyName))
            );
         }

         PPEHandler.deleteAllDictsForPolicy(policyId);
         ArrayList policyList = new ArrayList();
         policyList.add(policyId);
         SmartCardConfigHandler.deleteAllSmartCardForPolicy(policyList);
         FileAttachmentHandler.deleteMailAttachmentFolder("notification", AdvancedPolicyHandler.getSavedFolders(policyId));
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in deletePolicy", (Throwable)var11);
         status.put("eSTATUS", var11.getMessage());
      }

      return status;
   }

   public static Boolean checkDeletePolicy(Long policyId, String domainName) throws Exception {
      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 1));
         DataObject dataObj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         if (dataObj.isEmpty()) {
            return false;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in checkDeletePolicy", (Throwable)var4);
      }

      return true;
   }

   public static void disableMappedPolicy(Long policyId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPSPolicies", "POLICY_ID"), policyId, 0);
         DataObject dO = CommonUtil.getPersistence().get("SSPPSPolicies", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("SSPPSPolicies");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long appConfigId = (Long)row.get("APP_CONFIG_ID");
               crit = new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), appConfigId, 0);
               dO = CommonUtil.getPersistence().get("SSPPSPolicies", crit);
               if (dO.size("SSPPSPolicies") == 1) {
                  JSONArray appConfigIds = new JSONArray();
                  appConfigIds.put(appConfigId);
                  IAMAppHandler.setHostStatus(appConfigIds, false);
                  dO = CommonUtil.getPersistence().constructDataObject();
                  Row r = new Row("ADSIAMAppConfigParams");
                  r.set("APP_CONFIG_ID", appConfigId);
                  r.set("PARAM_NAME", "NO_POLICY_MAPPED");
                  r.set("PARAM_VALUE", "true");
                  dO.addRow(r);
                  CommonUtil.getPersistence().add(dO);
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in disableMappedPolicy", (Throwable)var8);
      }
   }

   public static Long addPolicyConfig(JSONObject prop, Boolean updatePermission) {
      Long policyId = new Long(0L);
      prop.remove("POLICY_ID");

      try {
         List<String> actionNamesList = new ArrayList<>();
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName("PolicyConfiguration");
         Row r = new Row("PolicyConfiguration");
         Iterator<String> keys = prop.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            if (tableDef.hasColumn(key)) {
               r.set(key, prop.optString(key, null));
            }

            if (updatePermission && Boolean.valueOf(String.valueOf(prop.get(key)))) {
               if (PrivilegeAuthorizer.PERMISSION.has(key)) {
                  actionNamesList.add(PrivilegeAuthorizer.PERMISSION.valueOf(key).getActionName());
               } else if ("RESET_PASSWORD".equals(key) || "UNLOCK_ACCOUNT".equals(key)) {
                  actionNamesList.add(PrivilegeAuthorizer.PERMISSION.ENROLLMENT.getActionName());
               }
            }
         }

         r.set("MODIFIED_BY", getModifiedUsername());
         r.set("MODIFIED_AT", System.currentTimeMillis());
         dataObject.addRow(r);
         PPEHandler.addDefaultLdapPpeParams(dataObject, PPEHandler.PPE_PARAMS_LDAP_KEYS, "PPE_CONS_CHAR_RULE_LDAP_ATTRIBUTE", r.get("POLICY_ID"));
         CommonUtil.getPersistence().add(dataObject);
         policyId = (Long)r.get("POLICY_ID");
         if (updatePermission) {
            PrivilegeAuthorizer.Handler.updatePolicyPermissions(policyId, actionNamesList);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in addPolicyConfig", (Throwable)var9);
      }

      return policyId;
   }

   public static void updatePolicyConfig(Long policyId, JSONObject prop, Long loggedInUserPolicyId, Hashtable aaaDetails) {
      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         crit = crit.and(getExcludedPoliciesCriteria());
         DataObject obj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         Row r = obj.getFirstRow("PolicyConfiguration");
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName("PolicyConfiguration");
         ArrayList<String> actionNamesList = new ArrayList<>();
         ArrayList<String> removeAccessList = new ArrayList<>();
         Boolean isEnrollmentPermited = false;
         Iterator<String> keys = prop.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            if (tableDef.hasColumn(key)) {
               String columnType = r.getColumnType(key);
               if (!columnType.equals("NCHAR") && !columnType.equals("SCHAR") && !columnType.equals("CHAR")) {
                  r.set(key, prop.get(key));
               } else {
                  r.set(key, String.valueOf(prop.get(key)));
               }

               if (key.equals(PrivilegeAuthorizer.PERMISSION.SELF_UPDATE.name()) || key.equals(PrivilegeAuthorizer.PERMISSION.CHANGE_PASSWORD.name())) {
                  if (Boolean.valueOf(String.valueOf(prop.get(key)))) {
                     actionNamesList.add(PrivilegeAuthorizer.PERMISSION.valueOf(key).getActionName());
                  } else {
                     removeAccessList.add(PrivilegeAuthorizer.PERMISSION.valueOf(key).getActionName());
                  }
               }

               if ((key.equals("RESET_PASSWORD") || key.equals("UNLOCK_ACCOUNT")) && Boolean.valueOf(String.valueOf(prop.get(key)))) {
                  isEnrollmentPermited = true;
               }
            }
         }

         r.set("MODIFIED_BY", getModifiedUsername());
         r.set("MODIFIED_AT", System.currentTimeMillis());
         obj.updateRow(r);
         CommonUtil.getPersistence().update(obj);
         if (isEnrollmentPermited) {
            actionNamesList.add(PrivilegeAuthorizer.PERMISSION.ENROLLMENT.getActionName());
         } else {
            removeAccessList.add(PrivilegeAuthorizer.PERMISSION.ENROLLMENT.getActionName());
         }

         if (actionNamesList.size() > 0) {
            PrivilegeAuthorizer.Handler.updatePolicyPermissions(policyId, actionNamesList);
            if (aaaDetails != null && policyId.equals(loggedInUserPolicyId)) {
               List<Long> actionIds = PrivilegeAuthorizer.Handler.getActionIdList(actionNamesList);
               List featueActions = (List)aaaDetails.get("FEATURE_BASED_ACTION_ID");
               featueActions.addAll(actionIds);
            }
         }

         if (removeAccessList.size() > 0) {
            List<Long> actionIdList = PrivilegeAuthorizer.Handler.getActionIdList(removeAccessList);
            PrivilegeAuthorizer.Handler.removePrivilegeAccess(policyId, actionIdList);
            if (aaaDetails != null && policyId.equals(loggedInUserPolicyId)) {
               List<Long> actionIds = PrivilegeAuthorizer.Handler.getActionIdList(removeAccessList);
               List featueActions = (List)aaaDetails.get("FEATURE_BASED_ACTION_ID");
               featueActions.removeAll(actionIds);
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in updatePolicyConfig", (Throwable)var15);
      }
   }

   public static void delThisOpt(String option, Long policyId) {
      try {
         if (option.equals("update")) {
            Criteria cusCri = new Criteria(Column.getColumn("PolicySULayout", "POLICY_ID"), policyId, 0);
            DataObject cusObj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("PolicySULayout", cusCri);
            if (!cusObj.isEmpty()) {
               com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).delete(cusCri);
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in delThisOpt", (Throwable)var4);
      }
   }

   public static boolean isAlreadyExists(String policyName, Long policyID) {
      String tableName = "PolicyConfiguration";

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), policyName, 0);
         if (policyID != 0L) {
            crit = crit.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyID, 1));
         }

         DataObject obj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         return !obj.isEmpty();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "::Exception in the isAlreadyExists:: " + var5.getMessage());
         return true;
      }
   }

   public static boolean isSortAllowed() {
      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSMDomainGeneralDetails", (Criteria)null);
         if (!obj.isEmpty()) {
            JSONArray dnList = getDomainDnList();

            for (int i = 0; i < dnList.length(); i++) {
               JSONObject dnProps = dnList.getJSONObject(i);
               Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), dnProps.optString("NAME", null), 0, false);
               DataObject o = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
               if (o.size("PolicyConfiguration") > 1) {
                  return true;
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isSortAllowed", (Throwable)var6);
      }

      return false;
   }

   public static boolean setPolicyPriority(JSONObject policyPriorityMap) {
      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         Criteria criteria = null;
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            criteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         } else {
            criteria = getExcludedPoliciesCriteria();
         }

         DataObject dObj = CommonUtil.getPersistence().get("PolicyConfiguration", criteria);
         Iterator it = dObj.getRows("PolicyConfiguration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String policyId = r.get("POLICY_ID").toString();
            if (!policyPriorityMap.has(policyId)) {
               return false;
            }

            r.set("PRIORITY", policyPriorityMap.getInt(policyId));
            dObj.updateRow(r);
         }

         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in setPolicyPriority", (Throwable)var8);
      }

      return true;
   }

   public static void addOrUpdatePolicyCri(
      Long policyId, String method, String domainName, String[] groupGuids, String[] ouGuids, Long loginId, String dontInherit
   ) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Criteria c = new Criteria(Column.getColumn("ADSMDomainGeneralDetails", "NAME"), domainName, 0, false);
         DataObject o = CommonUtil.getPersistence().get("ADSMDomainGeneralDetails", c);
         Row domainRow = o.getRow("ADSMDomainGeneralDetails");
         if (method.equalsIgnoreCase("update")) {
            Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "POLICY_ID"), policyId, 0, false);
            CommonUtil.getPersistence().delete(crit);
         }

         updateGRPPolicyCriteriaDO(obj, groupGuids, domainName, policyId);
         boolean isDontInheritEnabled = dontInherit.equalsIgnoreCase("1");
         updateOUPolicyCriteriaDO(obj, ouGuids, domainName, policyId, loginId, domainRow, isDontInheritEnabled);
         CommonUtil.getPersistence().update(obj);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in addOrUpdatePolicyCri", (Throwable)var12);
      }
   }

   public static void updateOUPolicyCriteriaDO(
      DataObject obj, String[] ouGuids, String domainName, Long policyId, Long loginId, Row domainRow, boolean isDontInheritEnabled
   ) throws SQLException {
      RelationalAPI relationalAPI = RelationalAPI.getInstance();
      Connection conn = relationalAPI.getConnection();
      DataSet ouSet = null;

      try {
         try {
            String domainGuid = (String)domainRow.get("OBJECT_GUID");
            int invalidOUsCount = 0;
            if (ouGuids == null || ouGuids.length <= 0) {
               return;
            }

            ArrayList selOUsGuids = new ArrayList<>(Arrays.asList(ouGuids));
            if (selOUsGuids.contains(domainGuid)) {
               Row row = new Row("PolicyCriteria");
               row.set("POLICY_ID", policyId);
               row.set("OBJECT_GUID", domainRow.get("OBJECT_GUID"));
               row.set("DISTINGUISHED_NAME", domainRow.get("DISTINGUISHED_NAME"));
               row.set("DOMAIN_NAME", domainName);
               row.set("OBJECT_CLASS", "OU");
               obj.addRow(row);
               if (selOUsGuids.size() == 1 || !isDontInheritEnabled) {
                  return;
               }
            }

            String ouTable = "ADSMOUDetails";
            int totalIterationCount = ouGuids.length / 100;
            int endIndexCount = totalIterationCount > 0 ? 99 : ouGuids.length % 100 - 1;
            int currentIteration = 0;
            boolean executeQuery = true;

            while (totalIterationCount > 0 || executeQuery) {
               int startIndex = currentIteration * 100;
               int endIndex = startIndex + endIndexCount + 1;
               String[] requiredOUs = Arrays.copyOfRange(ouGuids, startIndex, endIndex);
               SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(ouTable));
               Criteria guidCriteria = new Criteria(Column.getColumn(ouTable, "OBJECT_GUID"), requiredOUs, 8);
               selectQuery.setCriteria(guidCriteria);
               selectQuery.addSelectColumn(Column.getColumn(ouTable, "OBJECT_GUID"));
               selectQuery.addSelectColumn(Column.getColumn(ouTable, "DISTINGUISHED_NAME"));
               ouSet = relationalAPI.executeQuery(selectQuery, conn);

               while (ouSet.next()) {
                  String ouDN = (String)ouSet.getValue("DISTINGUISHED_NAME");
                  String objectGuid = (String)ouSet.getValue("OBJECT_GUID");
                  if (ouDN != null) {
                     Row row = new Row("PolicyCriteria");
                     row.set("POLICY_ID", policyId);
                     row.set("OBJECT_GUID", objectGuid);
                     row.set("DISTINGUISHED_NAME", ouDN);
                     row.set("DOMAIN_NAME", domainName);
                     row.set("OBJECT_CLASS", "OU");
                     obj.addRow(row);
                  } else {
                     invalidOUsCount++;
                  }
               }

               totalIterationCount--;
               currentIteration++;
               executeQuery = false;
               if (totalIterationCount == 0 && currentIteration == ouGuids.length / 100) {
                  int remainingOus = ouGuids.length % 100;
                  if (remainingOus > 0) {
                     endIndexCount = remainingOus - 1;
                     executeQuery = true;
                  }
               }
            }

            logger.log(Level.INFO, "Invalid OUs Count is :: " + invalidOUsCount);
         } catch (Exception var29) {
            logger.log(Level.SEVERE, "Exception in updateOUPolicyCriteriaDO", (Throwable)var29);
         }
      } finally {
         CommonUtil.closeResources(ouSet, conn);
      }
   }

   public static void updateGRPPolicyCriteriaDO(DataObject obj, String[] groupGuids, String domainName, Long policyId) {
      try {
         if (groupGuids != null && groupGuids.length > 0) {
            JSONObject grpData = OUUtil.getGroupProp(domainName, "OBJECT_GUID", groupGuids, new ArrayList<>(Arrays.asList("DN_STRING")));

            for (String groupGuid : groupGuids) {
               if (grpData.has(groupGuid)) {
                  Row row = new Row("PolicyCriteria");
                  row.set("POLICY_ID", policyId);
                  row.set("OBJECT_GUID", groupGuid);
                  row.set("DISTINGUISHED_NAME", grpData.getJSONObject(groupGuid).optString("DN_STRING", null));
                  row.set("DOMAIN_NAME", domainName);
                  row.set("OBJECT_CLASS", "GROUP");
                  obj.addRow(row);
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in updateGRPPolicyCriteriaDO", (Throwable)var10);
      }
   }

   public static JSONObject getPolicyInfo(Long policyConfigId, Long policyId) {
      JSONObject jObj = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPolicies", "POLICYCONFIG_ID"), policyConfigId, 0);
         crit = crit.and(Column.getColumn("SSPPolicies", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPPolicies", crit);
         if (!obj.isEmpty()) {
            jObj.put("policy", obj.getFirstRow("SSPPolicies"));
         }

         Criteria c = new Criteria(Column.getColumn("SSPPolicyDetails", "POLICYCONFIG_ID"), policyConfigId, 0);
         c = c.and(Column.getColumn("SSPPolicyDetails", "POLICY_ID"), policyId, 0);
         DataObject o = CommonUtil.getPersistence().get("SSPPolicyDetails", c);
         if (!o.isEmpty()) {
            Iterator it = o.getRows("SSPPolicyDetails");
            JSONObject policyProps = new JSONObject();

            while (it.hasNext()) {
               Row r = (Row)it.next();
               policyProps.put("PWD_TYPE", r.get("PROPERTY_NAME"));
               policyProps.put("PWD_VALUE", r.get("PROPERTY_VALUE"));
            }

            jObj.put("policyProps", policyProps);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in getPolicyInfo", (Throwable)var10);
      }

      return jObj;
   }

   public static Long getDefaultDomainPolicyID() {
      Long policyId = new Long(0L);

      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         Criteria criteria = null;
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), true));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"), true));
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            criteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         } else {
            Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"), "true", 0, false);
            DataObject obj = CommonUtil.getPersistence().get("ADSMDomainConfiguration", crit);
            Row r = obj.getFirstRow("ADSMDomainConfiguration");
            criteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), r.get("DOMAIN_NAME"), 0, false);
            criteria = criteria.and(getExcludedPoliciesCriteria());
         }

         sq.setCriteria(criteria);
         DataObject dataObj = CommonUtil.getPersistence().get(sq);
         Row row = dataObj.getFirstRow("PolicyConfiguration");
         policyId = (Long)row.get("POLICY_ID");
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getDefaultDomainPolicyID", (Throwable)var8);
      }

      return policyId;
   }

   public static Long getTechnicianPolicyID() {
      try {
         if (adminPolicyId == 0L) {
            Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), "SystemPolicy", 0, false);
            DataObject dataObj = DBUtil.getDataObject("PolicyConfiguration", criteria);
            Row row = dataObj.getFirstRow("PolicyConfiguration");
            adminPolicyId = (Long)row.get("POLICY_ID");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception occurred :: ", (Throwable)var3);
      }

      return adminPolicyId;
   }

   public static Boolean isTechnicianPolicyID(Long policyId) {
      return policyId.equals(getTechnicianPolicyID());
   }

   public static String getLocalUserPolicyName() {
      return "localusers.domain";
   }

   public static Boolean isLocalUserPolicyID(Long policyId) {
      return getLocalUserPolicyID().equals(policyId);
   }

   public static void fetchLocalUserPolicyId() {
      logger.fine("Entering method: fetchLocalUserPolicyId");

      try {
         Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), "SystemPolicy", 1, false);
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), null, 0, false));
         DataObject dataObj = DBUtil.getPersistence().get("PolicyConfiguration", criteria);
         Row row = dataObj.getFirstRow("PolicyConfiguration");
         localUserPolicyId = (Long)row.get("POLICY_ID");
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception occurred :: fetchLocalUserPolicyId ", var6.getMessage());
         localUserPolicyId = 0L;
      } finally {
         logger.fine("Exiting method: fetchLocalUserPolicyId");
      }
   }

   public static Long getLocalUserPolicyID() {
      if (ADSSPPersUtil.isLocalUserFeatureEnabled() && localUserPolicyId == 0L) {
         fetchLocalUserPolicyId();
      }

      return localUserPolicyId;
   }

   public static JSONArray getDomainPolicyIDs(String domainName) {
      JSONArray policyIds = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(getExcludedPoliciesCriteria());
         DataObject obj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               policyIds.put(r.get("POLICY_ID"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getDomainPolicyIDs", (Throwable)var6);
      }

      return policyIds;
   }

   public static Boolean isPolicyPresent(Long policyId) {
      Boolean isPolicyPresent = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0, false);
         DataObject obj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         if (!obj.isEmpty()) {
            isPolicyPresent = true;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isPolicyPresent", (Throwable)var4);
      }

      return isPolicyPresent;
   }

   public static void getDomainPolicyProps(Long policyId, JSONObject domainPolicyProps, String ouParam, String grpParam, ADSSPResourceBundle rb) {
      ArrayList OUList = new ArrayList();
      ArrayList OuGuidList = new ArrayList();
      ArrayList GroupList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;
      JSONObject selDomainData = new JSONObject();

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "*"));
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0, false);
         sq.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);
         dataSet.next();
         domainPolicyProps.put("OPEN_POLICY_CONFIG", getPolicyPropsObj(dataSet, rb));
         String domainName = dataSet.getAsString("DOMAIN_NAME");
         String groupTN = DomainUtil.getDomainGroupTableName(domainName);
         sq = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         Join ouJoin = new Join("PolicyCriteria", "ADSMOUDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         Join groupJoin = new Join("PolicyCriteria", groupTN, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         sq.addJoin(ouJoin);
         sq.addJoin(groupJoin);
         sq.addSelectColumn(Column.getColumn("PolicyCriteria", "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"));
         sq.addSelectColumn(Column.getColumn("PolicyCriteria", "POLICY_ID"));
         sq.addSelectColumn(Column.getColumn("PolicyCriteria", "DISTINGUISHED_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"));
         sq.addSelectColumn(Column.getColumn(groupTN, "OBJECT_GUID"));
         crit = new Criteria(Column.getColumn("PolicyCriteria", "POLICY_ID"), policyId, 0, false);
         sq.setCriteria(crit);
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            if ("OU".equalsIgnoreCase((String)dataSet.getValue("OBJECT_CLASS"))) {
               OUList.add((String)dataSet.getValue(ouParam));
               OuGuidList.add((String)dataSet.getValue("OBJECT_GUID"));
            } else {
               GroupList.add((String)dataSet.getValue(grpParam));
            }
         }

         selDomainData.put("DOMAIN_NAME", domainName);
         domainPolicyProps.put("OU_GUID_LIST", OuGuidList);
         selDomainData.put("OBJECT_GUID", DomainHandler.getDomainGUID(domainName));
         selDomainData.put("DONT_INHERIT_OUS", !AdvancedPolicyHandler.getRequiredPCValue(policyId, "DONT_INHERIT_OUS", "SSPPolicyGeneral").equals("0"));
         domainPolicyProps.put("OU_LIST", OUList);
         domainPolicyProps.put("OU_GUID_LIST", OuGuidList);
         domainPolicyProps.put("GROUP_LIST", GroupList);
         domainPolicyProps.put("SEL_DOMAIN_DATA", selDomainData);
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Exception in getDomainPolicyProps", (Throwable)var21);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }
   }

   public static JSONObject getPolicyConfigProps(Long policyId) {
      JSONObject policyProps = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0, false);
         DataObject obj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         policyProps = getPolicyPropsObj(obj.getFirstRow("PolicyConfiguration"));
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in getPolicyConfigProps", (Throwable)var4);
      }

      return policyProps;
   }

   private static JSONArray getDomainDnList() {
      JSONArray domainDNList = new JSONArray();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSMDomainGeneralDetails", (Criteria)null);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSMDomainGeneralDetails");

            while (it.hasNext()) {
               JSONObject dnProps = new JSONObject();
               Row r = (Row)it.next();
               dnProps.put("DISTINGUISHED_NAME", r.get("DISTINGUISHED_NAME"));
               dnProps.put("NAME", r.get("NAME"));
               domainDNList.put(dnProps);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getDomainDnList", (Throwable)var5);
      }

      return domainDNList;
   }

   private static JSONObject getPolicyPropsObj(DataSet dataSet, ADSSPResourceBundle rb) {
      JSONObject policyProps = new JSONObject();

      try {
         String[] policyPermissions = new String[]{"RESET_PASSWORD", "UNLOCK_ACCOUNT", "SELF_UPDATE", "CHANGE_PASSWORD"};
         String[] policyPermissionsKey = new String[]{
            "adssp.common.text.reset_pwd", "adssp.common.text.unlock", "adssp.common.text.self_update", "adssp.common.text.change_password"
         };
         JSONObject domNameVSDomDispName = DomainUtil.getDomainNameVSDomainDispNameMap();
         String domainName = dataSet.getAsString("DOMAIN_NAME");
         policyProps.put("POLICY_ID", (Long)dataSet.getValue("POLICY_ID"));
         policyProps.put("POLICY_NAME", dataSet.getAsString("POLICY_NAME"));
         policyProps.put("DOMAIN_NAME", domainName);
         policyProps.put("DOMAIN_DISPLAY_NAME", domNameVSDomDispName.optString(domainName, domainName));
         policyProps.put("PRIORITY", (Integer)dataSet.getValue("PRIORITY"));
         Long lastModifiedTime = (Long)dataSet.getValue("MODIFIED_AT");
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONObject customDateFormat = TimeZoneUtil.getCustomDateFormat(loginId);
         String formattedValue = lastModifiedTime != 0L ? TimeZoneUtil.getTimeInCustomFormat(lastModifiedTime, customDateFormat, rb) : "-";
         String lastModifiedBy = dataSet.getAsString("MODIFIED_BY");
         lastModifiedBy = !StringUtil.isEmpty(lastModifiedBy) ? CommonUtil.adSelfServiceUserDomainNameTranslation(lastModifiedBy) : null;
         policyProps.put("MODIFIED_BY", lastModifiedBy);
         policyProps.put("MODIFIED_AT", formattedValue);
         String policyPermissionString = "";

         for (int i = 0; i < policyPermissions.length; i++) {
            String permission = policyPermissions[i];
            policyProps.put(permission, Boolean.parseBoolean(dataSet.getAsString(permission)));
            if (policyProps.getBoolean(permission)) {
               if (!policyPermissionString.equals("")) {
                  policyPermissionString = policyPermissionString + ", ";
               }

               policyPermissionString = policyPermissionString + rb.getString(policyPermissionsKey[i]);
            }
         }

         policyProps.put("POLICY_PERMISSION_STRING", policyPermissionString);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getPolicyPropsObj", (Throwable)var15);
      }

      return policyProps;
   }

   private static JSONObject getPolicyPropsObj(Row r) {
      JSONObject policyProps = new JSONObject();

      try {
         policyProps.put("POLICY_ID", (Long)r.get("POLICY_ID"));
         policyProps.put("POLICY_NAME", (String)r.get("POLICY_NAME"));
         policyProps.put("RESET_PASSWORD", Boolean.parseBoolean((String)r.get("RESET_PASSWORD")));
         policyProps.put("UNLOCK_ACCOUNT", Boolean.parseBoolean((String)r.get("UNLOCK_ACCOUNT")));
         policyProps.put("SELF_UPDATE", Boolean.parseBoolean((String)r.get("SELF_UPDATE")));
         policyProps.put("CHANGE_PASSWORD", Boolean.parseBoolean((String)r.get("CHANGE_PASSWORD")));
         policyProps.put("DOMAIN_NAME", (String)r.get("DOMAIN_NAME"));
         policyProps.put("PRIORITY", (Integer)r.get("PRIORITY"));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getPolicyPropsObj", (Throwable)var3);
      }

      return policyProps;
   }

   public static int getNewPolicyPriority(String domainName) {
      int priority = 0;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"), false));
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0);
         sq.setCriteria(crit);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         priority = (Integer)obj.getFirstValue("PolicyConfiguration", "PRIORITY") + 1;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getNewPolicyPriority", (Throwable)var5);
      }

      return priority;
   }

   public static void clonePolicy(JSONObject polDetails) {
      try {
         String[] tableNames = new String[]{
            "SSPQASettings",
            "SSPSecurity",
            "SSPBlocking",
            "PolicyNotifications",
            "PolicyNotificationsProps",
            "SSPPolicies",
            "SSPPolicyDetails",
            "SSPCustomScript",
            "SSPPasswordPolicy",
            "SSPPolicyGeneral",
            "SSPTabSettings",
            "SSPPCPOLICYVSMODULES",
            "SSPVerificationsSettings",
            "SSPPolicyLDAPCriteria",
            "SSPPPECustomizedRules",
            "SSPMFAADQuestionsMap",
            "SSPMFASettings",
            "SSPEnrollmentSettings",
            "SSPAuthConfigVsPolicies",
            "ADSSPActionsVsPolicies",
            "SSPOfflineMFASettings",
            "SSPRADIUSMFAResponseAttributes"
         };
         ArrayList policyTables = new ArrayList<>(Arrays.asList(tableNames));
         String oldPolicyDomainName = polDetails.optString("OLD_POLICY_DOMAIN_NAME");
         boolean isSameDomain = polDetails.optString("NEW_DOMAIN_NAME").equals(oldPolicyDomainName);
         if (isSameDomain) {
            policyTables.add("SSPPolicyDCMapping");
         }

         Long oldPolId = new Long((Long)polDetails.get("OLD_POLICY_ID"));
         Long newPolId = new Long((Long)polDetails.get("NEW_POLICY_ID"));
         String criteriaCol = "POLICY_ID";
         copyPolicy(policyTables, criteriaCol, oldPolId, newPolId);
         String oldPolDontInheritOusValue = polDetails.optString("DONT_INHERIT_OUS");
         JSONObject valuesToBeUpdated = new JSONObject().put("DONT_INHERIT_OUS", oldPolDontInheritOusValue);
         if (!isSameDomain) {
            valuesToBeUpdated.put("UPDATE_ALL_DC", "0");
         }

         MFAUtil.setRequestedPCValues(newPolId, "SSPPolicyGeneral", valuesToBeUpdated);
         ArrayList SecretQuesVal = getQuestionDetails(oldPolId);
         CommonUtil.createConfigRecord(SecretQuesVal, "SSPSecretQues", newPolId, criteriaCol);
         SmartCardConfigHandler.cloneSmartCardDetails(oldPolId, newPolId);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in clonePolicy", (Throwable)var11);
      }
   }

   public static boolean copyPolicy(ArrayList policyTables, String criteriaCol, Long oldPolId, Long newPolId) {
      return CommonUtil.replicateConfiguration(policyTables, criteriaCol, oldPolId, newPolId);
   }

   public static ArrayList getQuestionDetails(Long pId) {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String tN = "SSPSecretQues";
         Criteria crit = new Criteria(Column.getColumn(tN, "POLICY_ID"), pId, 0);
         if (pId == 0L) {
            crit = (Criteria)null;
            tN = "SSPBuildInQ";
         }

         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(tN));
         sq.addSelectColumn(Column.getColumn(tN, "*"));
         sq.setCriteria(crit);
         sq.addSortColumn(new SortColumn(Column.getColumn(tN, "QUESTION_ID"), true));
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         dataSet = relApi.executeQuery(sq, connection);

         while (dataSet.next()) {
            Properties prop = new Properties();
            prop.put("QUESTION_ID", dataSet.getLong("QUESTION_ID"));
            String qT = dataSet.getString("QUESTION_TEXT");
            prop.put("QUESTION_TEXT", qT);
            prop.put("QUESTION_TYPE", "PreDefined");
            if (pId != 0L) {
               prop.put("MANDATORY", dataSet.getString("MANDATORY"));
            } else {
               prop.put("MANDATORY", "No");
            }

            list.add(prop);
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in getQuestionDetails", (Throwable)var13);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static void copyPolicyScheduler(Long newpolId, Long oldPolId) {
      Long[] taskIds = new Long[]{SchedulerHandler.UNLOCK_TASK_ID, SchedulerHandler.RESET_TASK_ID};
      String[] schedulerName = new String[]{"LockedOutScheduler_", "PwdExpiredScheduler_"};
      String[] schedulerDesc = new String[]{"Takes a database incremental backup.", "Report Scheduled Task"};

      try {
         for (int i = 0; i < taskIds.length; i++) {
            Long copySchedId = 0L;
            Long scheduleId = 0L;
            copySchedId = getCopyScheduleId(oldPolId, taskIds[i]);
            if (copySchedId != 0L) {
               scheduleId = SchedulerHandler.createSchedule(schedulerName[i] + newpolId, schedulerDesc[i]);
               ArrayList policyTables = new ArrayList<>(Arrays.asList("Calendar", "Periodic", "Scheduled_Task", "TASK_INPUT"));
               copyPolicy(policyTables, "SCHEDULE_ID", copySchedId, scheduleId);
               DataObject obj = CommonUtil.getPersistence().constructDataObject();
               SchedulerHandler.addScheduleConfiguration(obj, newpolId, scheduleId, taskIds[i]);
               CommonUtil.getPersistence().add(obj);
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in copyPolicyScheduler", (Throwable)var10);
      }
   }

   public static Long getCopyScheduleId(Long copyPolId, Long taskId) {
      Long copySchedId = new Long(0L);

      try {
         Criteria crit = new Criteria(Column.getColumn("SchedulerConfiguration", "POLICY_ID"), copyPolId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SchedulerConfiguration", "TASK_ID"), taskId, 0, false));
         DataObject obj = CommonUtil.getPersistence().get("SchedulerConfiguration", crit);
         if (!obj.isEmpty()) {
            Iterator itr = obj.getRows("SchedulerConfiguration");
            Row r1 = (Row)itr.next();
            copySchedId = (Long)r1.get("SCHEDULE_ID");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getCopyScheduleId", (Throwable)var7);
      }

      return copySchedId;
   }

   public static void copyDictionary(Long policyId, Long oldPolId) {
      try {
         String fileLoc = System.getProperty("user.dir") + File.separator + ".." + File.separator + "webapps" + File.separator + "adssp" + File.separator;
         Criteria crit1 = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         crit1 = crit1.and(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), "Custom", 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPPasswordPolicy", crit1);
         Row row = obj.getFirstRow("SSPPasswordPolicy");
         String dictFileName = (String)row.get("DICTIONARY");
         if (!dictFileName.equals("-1") && !dictFileName.equals("defaultDictionary.txt")) {
            File dictFile = new File(fileLoc + "resources/dictionaries/" + dictFileName);
            String newDictFileName = dictFileName.replace(String.valueOf(oldPolId), String.valueOf(policyId));
            if (newDictFileName != null && !newDictFileName.equals("")) {
               String dictDirectory = new String(
                  System.getProperty("user.dir")
                     + File.separator
                     + ".."
                     + File.separator
                     + "webapps"
                     + File.separator
                     + "adssp"
                     + File.separator
                     + "resources"
                     + File.separator
                     + "dictionaries"
               );
               FileUtil.storeFile(dictFile, dictDirectory, newDictFileName, FileUtil.WHITE_LISTED_FILE_PATHS.PASSWORD_POLICY_ENFORCER);
            }

            row.set("DICTIONARY", newDictFileName);
            obj.updateRow(row);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in copyDictionary", (Throwable)var10);
      }
   }

   public static JSONArray getPolicyProps(ADSSPResourceBundle rb) {
      JSONArray policyDetails = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         ArrayList domainlist = DomainHandler.getDomainList();
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         Criteria criteria = null;
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), true));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"), true));
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            criteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         } else {
            criteria = getExcludedPoliciesCriteria();
         }

         sq.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);
         Properties props = new Properties();

         while (dataSet.next()) {
            props.setProperty("DOMAIN_NAME", dataSet.getAsString("DOMAIN_NAME"));
            if (domainlist.contains(props)) {
               policyDetails.put(getPolicyPropsObj(dataSet, rb));
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in getPolicyProps", (Throwable)var14);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return policyDetails;
   }

   public static ArrayList getPolicyIds() {
      ArrayList policyIds = new ArrayList();

      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         Criteria criteria = null;
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), true));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"), true));
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            criteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         } else {
            criteria = getExcludedPoliciesCriteria();
         }

         sq.setCriteria(criteria);
         DataObject dataObj = CommonUtil.getPersistence().get(sq);
         if (!dataObj.isEmpty()) {
            Iterator iterator = dataObj.getRows("PolicyConfiguration");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               policyIds.add(r.get("POLICY_ID"));
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getPolicyIds", (Throwable)var8);
      }

      return policyIds;
   }

   public static void deletePolicyScheduler(String domainName) {
      try {
         Criteria c = new Criteria(Column.getColumn("SchedulerConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         DataObject dataObj = CommonUtil.getPersistence().get("SchedulerConfiguration", c);
         if (!dataObj.isEmpty()) {
            Iterator iterator = dataObj.getRows("SchedulerConfiguration");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), r.get("SCHEDULE_ID"), 0);
               CommonUtil.getPersistence().delete(crit);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in deletePolicyScheduler", (Throwable)var6);
      }
   }

   public static ArrayList getAllPolicyIdsForDomain(String domainName) {
      ArrayList policyIds = new ArrayList();
      String tableName = "PolicyConfiguration";
      Criteria c = null;

      try {
         domainName = DomainHandler.getDomainDetails(domainName).optString("DOMAIN_NAME", null);
         if (!domainName.equals("")) {
            c = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0, false);
            c = c.and(getExcludedPoliciesCriteria());
         }

         DataObject dataobject = CommonUtil.getPersistence().get(tableName, c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows(tableName);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               policyIds.add(r.get("POLICY_ID"));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getAllPolicyIdsForDomain", (Throwable)var7);
      }

      return policyIds;
   }

   public static JSONObject getUserPermissionsfromPId(Long policyId, Long loginId) {
      return getUserPermissionsfromPId(policyId, loginId, false);
   }

   public static JSONObject getUserPermissionsfromPId(Long policyId, Long loginId, boolean isMobile) {
      logger.fine("Entering method: getUserPermissionsfromPId");
      JSONObject policyProps = new JSONObject();

      try {
         policyProps = getPolicyConfigProps(policyId);
         JSONObject userDetails = ADSSPUserHandler.getLogonUserDetails(loginId);
         policyProps.put(
            "MY_GROUP",
            GroupSubscriptionHandler.isGroupsAvailableForUser(userDetails.optString("DOMAIN_NAME", null), userDetails.optString("LOGON_NAME", null))
         );
         JSONArray configuredAppUserAccounts = isMobile ? new JSONArray() : LicenseComponentUtil.getLicensedAppList(loginId, userDetails);
         Boolean linkAcc = false;
         boolean hideAppTab = !AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_APPLICATION_TAB", "SSPPolicyGeneral").equals("0");
         if (!hideAppTab) {
            if (configuredAppUserAccounts.length() > 0) {
               linkAcc = true;
            }
         } else {
            for (int i = 0; i < configuredAppUserAccounts.length(); i++) {
               JSONObject otherUserAccountsObj = configuredAppUserAccounts.getJSONObject(i);
               String iamModule = otherUserAccountsObj.optString("MODULES", null).toUpperCase();
               if (iamModule.contains("SSO")
                  || iamModule.contains("BOOKMARK")
                  || iamModule.contains("PASSWORD_SYNC") && !otherUserAccountsObj.getBoolean("IS_AUTO_LINKING_ENABLED")) {
                  linkAcc = true;
                  break;
               }
            }
         }

         policyProps.put("MAPPED_APP_ACCOUNTS", linkAcc);
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in getUserPermissionsfromPId", (Throwable)var14);
      } finally {
         logger.fine("Exiting method: getUserPermissionsfromPId");
      }

      return policyProps;
   }

   public static JSONObject checkUserPermission(String domainName, String userOUDN, ArrayList groupsDN) {
      logger.fine("Entering method: checkUserPermission(domainName, userOUDN, groupsDN)");
      JSONObject jObjOU = new JSONObject();
      JSONObject jObjGroup = new JSONObject();

      JSONObject e;
      try {
         IDMCAPDataProviderImpl.setUserInfo(domainName, userOUDN, groupsDN);
         jObjOU = checkDNPermission(domainName, userOUDN);
         jObjGroup.put("status", false);
         if (groupsDN != null && !groupsDN.isEmpty()) {
            jObjGroup = checkGroupDNPermission(domainName, groupsDN.toArray(new String[groupsDN.size()]), userOUDN);
         }

         if (!(Boolean)jObjGroup.get("status")) {
            return jObjOU;
         }

         if (!(Boolean)jObjOU.get("status")) {
            return jObjGroup;
         }

         if ((Integer)jObjGroup.get("priority") >= (Integer)jObjOU.get("priority")) {
            return jObjOU;
         }

         e = jObjGroup;
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in checkUserPermission", (Throwable)var9);
         return jObjOU;
      } finally {
         logger.fine("Exiting method: checkUserPermission(domainName, userOUDN, groupsDN)");
      }

      return e;
   }

   private static JSONObject checkGroupDNPermission(String domainName, String[] groupsDN) {
      logger.fine("Entering method: checkGroupDNPermission(domainName, groupsDN)");
      JSONObject jObj = new JSONObject();
      Boolean status = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "DISTINGUISHED_NAME"), groupsDN, 8, false));
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"), "GROUP", 0, false));
         Join j = new Join(Table.getTable("PolicyCriteria"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         SelectQuery query = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         query.setCriteria(getCAPCriteria(crit));
         query.addSelectColumn(Column.getColumn("PolicyCriteria", "POLICY_ID"));
         query.addSelectColumn(Column.getColumn("PolicyCriteria", "OBJECT_GUID"));
         query.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         query.addSelectColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"));
         query.addSortColumn(new SortColumn("PolicyConfiguration", "PRIORITY", true));
         query.addJoin(j);
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            status = true;
            jObj.put("policyId", dataObject.getFirstValue("PolicyCriteria", "POLICY_ID"));
            jObj.put("priority", dataObject.getFirstValue("PolicyConfiguration", "PRIORITY"));
         }

         jObj.put("status", status);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in checkGroupDNPermission", (Throwable)var11);
      } finally {
         logger.fine("Exiting method: checkGroupDNPermission(domainName, groupsDN)");
      }

      return jObj;
   }

   private static JSONObject checkGroupDNPermission(String domainName, String[] groupsDN, String userOUDN) {
      logger.fine("Entering method: checkGroupDNPermission(domainName, groupsDN, userOUDN)");
      JSONObject jObj = new JSONObject();
      Boolean status = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "DISTINGUISHED_NAME"), groupsDN, 8, false));
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"), "GROUP", 0, false));
         Join j = new Join(Table.getTable("PolicyCriteria"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         SelectQuery query = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         query.setCriteria(getCAPCriteria(crit));
         query.addSelectColumn(Column.getColumn("PolicyCriteria", "POLICY_ID"));
         query.addSelectColumn(Column.getColumn("PolicyCriteria", "OBJECT_GUID"));
         query.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         query.addSelectColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"));
         query.addSortColumn(new SortColumn("PolicyConfiguration", "PRIORITY", true));
         query.addJoin(j);
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            for (Iterator it = dataObject.getRows("PolicyCriteria"); it.hasNext(); status = false) {
               Row polCriRow = (Row)it.next();
               Long policyId = (Long)polCriRow.get("POLICY_ID");
               Object priority = dataObject.getValue(
                  "PolicyConfiguration", "PRIORITY", new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0)
               );
               JSONObject PLDAPCriteria = checkPolicyLDAPCriteria(policyId, domainName, userOUDN);
               if (!(Boolean)PLDAPCriteria.get("PLDAPCriStatus")) {
                  status = true;
                  jObj.put("policyId", policyId);
                  jObj.put("priority", priority);
                  break;
               }

               if ((Boolean)PLDAPCriteria.get("status")) {
                  status = true;
                  jObj.put("policyId", policyId);
                  jObj.put("priority", priority);
                  break;
               }
            }
         }

         jObj.put("status", status);
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in checkGroupDNPermission", (Throwable)var17);
      } finally {
         logger.fine("Exiting method: checkGroupDNPermission(domainName, groupsDN, userOUDN)");
      }

      return jObj;
   }

   private static JSONObject checkDNPermission(String domainName, String userOUDN) {
      logger.fine("Entering method: checkDNPermission(domainName, userOUDN)");
      JSONObject jObj = new JSONObject();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"), "OU", 0, false));
         Join j = new Join(Table.getTable("PolicyCriteria"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         query.addJoin(j);
         query.setCriteria(getCAPCriteria(crit));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn("PolicyConfiguration", "PRIORITY", true));
         DataObject obj = CommonUtil.getPersistence().get(query);
         jObj = checkDNPermission(obj, userOUDN, domainName);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in checkDNPermission", (Throwable)var10);
      } finally {
         logger.fine("Exiting method: checkDNPermission(domainName, userOUDN)");
      }

      return jObj;
   }

   private static JSONObject checkDNPermission(DataObject polConDO, String userOUDN, String domainName) {
      logger.fine("Entering method: checkDNPermission(polConDO, userOUDN, domainName)");
      JSONObject hash = new JSONObject();
      Boolean status = false;

      try {
         DataObject polGenDO = CommonUtil.getPersistence().get("SSPPolicyGeneral", (Criteria)null);
         if (!polConDO.isEmpty()) {
            String domainDistName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
            Criteria criteria = new Criteria(Column.getColumn("ADSMOUDetails", "PARENT_OU_DN"), domainDistName, 0);
            Iterator it = polConDO.getRows("PolicyCriteria");

            while (it.hasNext()) {
               Row polCriRow = (Row)it.next();
               Long policyId = (Long)polCriRow.get("POLICY_ID");
               String ou = ((String)polCriRow.get("DISTINGUISHED_NAME")).toLowerCase();
               Criteria crit = new Criteria(Column.getColumn("SSPPolicyGeneral", "POLICY_ID"), policyId, 0);
               Row polGenRow = polGenDO.getRow("SSPPolicyGeneral", crit);
               Boolean dontInherit = polGenRow.get("DONT_INHERIT_OUS").equals("1");
               Boolean isDNSatisified = false;
               if (ou.equalsIgnoreCase(domainDistName)) {
                  if (isUserDNPermitted(ou, userOUDN, !dontInherit)
                     || !dontInherit && isUserDNPermitted(OUUtil.getOUList(domainName, criteria), userOUDN, true)) {
                     isDNSatisified = true;
                  }
               } else if (isUserDNPermitted(ou, userOUDN, !dontInherit)) {
                  isDNSatisified = true;
               }

               if (isDNSatisified) {
                  Object priority = polConDO.getValue(
                     "PolicyConfiguration", "PRIORITY", new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0)
                  );
                  JSONObject PLDAPCriteria = checkPolicyLDAPCriteria(policyId, domainName, userOUDN);
                  Boolean isLDAPCritSatisfied = false;
                  if ((Boolean)PLDAPCriteria.get("PLDAPCriStatus")) {
                     if ((Boolean)PLDAPCriteria.get("status")) {
                        isLDAPCritSatisfied = true;
                     }
                  } else {
                     isLDAPCritSatisfied = true;
                  }

                  if (isLDAPCritSatisfied) {
                     status = true;
                     hash.put("policyId", policyId);
                     hash.put("priority", priority);
                     break;
                  }
               }
            }
         }

         hash.put("status", status);
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Exception in checkDNPermission", (Throwable)var22);
      } finally {
         logger.fine("Exiting method: checkDNPermission(polConDO, userOUDN, domainName)");
      }

      return hash;
   }

   public static boolean isUserDNPermitted(String ouDN, String userDN, Boolean inherit) {
      if (inherit) {
         if (userDN.endsWith(ouDN)) {
            return true;
         }
      } else if (userDN.endsWith(ouDN) && userDN.replace("," + ouDN, "").indexOf(",ou=") == -1) {
         return true;
      }

      return false;
   }

   public static boolean isUserDNPermitted(ArrayList ouList, String userOuDN, Boolean inherit) {
      String userOUDN = userOuDN.toLowerCase();

      for (int i = 0; i < ouList.size(); i++) {
         if (isUserDNPermitted(((String)ouList.get(i)).toLowerCase(), userOUDN, inherit)) {
            return true;
         }
      }

      return false;
   }

   public static JSONObject checkPolicyLDAPCriteria(long policyID, String domainName, String userDN) {
      logger.fine("Entering method: checkPolicyLDAPCriteria(policyID, domainName");
      JSONObject jObj = new JSONObject();
      Boolean status = false;
      Boolean PLDAPCriStatus = false;

      try {
         ArrayList<String> ldapAttributes = new ArrayList<>();
         JSONArray conditions = getPolicyLDAPCriteria(policyID);

         for (int i = 0; i < conditions.length() && conditions.getJSONObject(i).has("ATTRIB_LDAP_NAME"); i++) {
            ldapAttributes.add(conditions.getJSONObject(i).optString("ATTRIB_LDAP_NAME", null));
         }

         new Properties();
         Properties var36 = UserUtil.getObjValList(userDN, DomainHandler.getConfiguredValues(domainName, new Long(1L)), ldapAttributes, "distinguishedName");
         boolean isPolicyCriteriaTrue = false;
         if (conditions.length() > 0) {
            PLDAPCriStatus = true;
         }

         for (int i = 0; i < conditions.length() && conditions.getJSONObject(i).has("ATTRIB_LDAP_NAME"); i++) {
            JSONObject condition = conditions.getJSONObject(i);
            String ldapName = condition.optString("ATTRIB_LDAP_NAME", null);
            String relationalOperator = condition.optString("RELATIONAL_OPERATOR", null);
            String logicalOpr = condition.optString("LOGICAL_OPERATOR", null);
            String attributeValue = condition.optString("ATTRIB_VALUE", null);
            int policyPriority = condition.getInt("PRIORITY");
            boolean isConditionTrue = false;
            new ArrayList();
            ArrayList directoryValues = (ArrayList)var36.get(ldapName);
            String directoryValue = null;
            if (directoryValues != null && !directoryValues.isEmpty()) {
               String Value = (String)directoryValues.get(0);

               for (int j = 1; j < directoryValues.size(); j++) {
                  Value = Value + "," + (String)directoryValues.get(j);
               }

               if (Value.length() > 0) {
                  directoryValue = Value;
               }
            }

            if (directoryValue != null) {
               directoryValue = directoryValue.toLowerCase();
            }

            attributeValue = attributeValue.toLowerCase();
            switch (relationalOperator) {
               case "equals":
                  if (directoryValue != null) {
                     isConditionTrue = attributeValue.equalsIgnoreCase(directoryValue);
                     if (isConditionTrue) {
                     }
                  }
                  break;
               case "not_equals":
                  if (directoryValue != null) {
                     isConditionTrue = !attributeValue.equalsIgnoreCase(directoryValue);
                  } else {
                     isConditionTrue = true;
                  }
                  break;
               case "contains":
                  if (directoryValue != null) {
                     isConditionTrue = directoryValue.contains(attributeValue);
                  }
                  break;
               case "not_contains":
                  if (directoryValue != null) {
                     isConditionTrue = !directoryValue.contains(attributeValue);
                  } else {
                     isConditionTrue = true;
                  }
                  break;
               case "starts_with":
                  if (directoryValue != null) {
                     isConditionTrue = directoryValue.startsWith(attributeValue);
                  }
                  break;
               case "ends_with":
                  if (directoryValue != null) {
                     isConditionTrue = directoryValue.endsWith(attributeValue);
                  }
                  break;
               case "empty":
                  if (directoryValue == null) {
                     isConditionTrue = true;
                  }
                  break;
               case "not_empty":
                  if (directoryValue != null) {
                     isConditionTrue = true;
                  }
            }

            if (i == 0) {
               isPolicyCriteriaTrue = isConditionTrue;
            } else if ("or".equals(logicalOpr)) {
               isPolicyCriteriaTrue = isPolicyCriteriaTrue || isConditionTrue;
            } else {
               isPolicyCriteriaTrue = isPolicyCriteriaTrue && isConditionTrue;
            }

            if (i == conditions.length() - 1 && isPolicyCriteriaTrue) {
               status = true;
               jObj.put("policyId", policyID);
               jObj.put("priority", policyPriority);
            }
         }
      } catch (JSONException var33) {
         logger.log(Level.SEVERE, "Exception in checkPolicyLDAPCriteria", (Throwable)var33);
      } catch (Exception var34) {
         logger.log(Level.SEVERE, "Exception in checkPolicyLDAPCriteria", (Throwable)var34);
      } finally {
         try {
            jObj.put("status", status);
            jObj.put("PLDAPCriStatus", PLDAPCriStatus);
         } catch (Exception var32) {
            logger.log(Level.SEVERE, "Exception in checkPolicyLDAPCriteria", (Throwable)var32);
         }

         logger.fine("Exiting method: checkPolicyLDAPCriteria(policyID, domainName");
      }

      return jObj;
   }

   public static JSONArray getPolicyLDAPCriteria(long policyID) {
      logger.fine("Entering method: getPolicyLDAPCriteria(policyID)");
      JSONArray conditions = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String baseTable = "PolicyConfiguration";
         String policyLDAPCriteriaTable = "SSPPolicyLDAPCriteria";
         SelectQuery sq = new SelectQueryImpl(new Table(baseTable));
         Join ldapCritJoin = new Join(
            Table.getTable(baseTable), Table.getTable(policyLDAPCriteriaTable), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2
         );
         sq.addJoin(ldapCritJoin);
         Criteria policyIDCriteria = new Criteria(Column.getColumn(baseTable, "POLICY_ID"), policyID, 0);
         sq.setCriteria(policyIDCriteria);
         sq.addSelectColumn(Column.getColumn(policyLDAPCriteriaTable, "RELATIONAL_OPERATOR"));
         sq.addSelectColumn(Column.getColumn(policyLDAPCriteriaTable, "ATTRIB_LDAP_NAME"));
         sq.addSelectColumn(Column.getColumn(policyLDAPCriteriaTable, "ATTRIB_VALUE"));
         sq.addSelectColumn(Column.getColumn(policyLDAPCriteriaTable, "LOGICAL_OPERATOR"));
         sq.addSelectColumn(Column.getColumn(baseTable, "PRIORITY"));
         sq.addSortColumn(new SortColumn(policyLDAPCriteriaTable, "ORDER_ID", true));
         sq.addSortColumn(new SortColumn(baseTable, "PRIORITY", true));
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         dataSet = relApi.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject condition = new JSONObject();

            for (int index = 1; index <= dataSet.getColumnCount(); index++) {
               String columnName = dataSet.getColumnName(index);
               Object val = dataSet.getValue(index);
               if (val == null) {
                  val = JSONObject.NULL;
               }

               condition.put(columnName, val);
            }

            conditions.put(condition);
         }
      } catch (IllegalArgumentException var21) {
         logger.log(Level.SEVERE, "Exception in getPolicyLDAPCriteria", (Throwable)var21);
      } catch (SQLException var22) {
         logger.log(Level.SEVERE, "Exception in getPolicyLDAPCriteria", (Throwable)var22);
      } catch (QueryConstructionException var23) {
         logger.log(Level.SEVERE, "Exception in getPolicyLDAPCriteria", (Throwable)var23);
      } catch (JSONException var24) {
         logger.log(Level.SEVERE, "Exception in getPolicyLDAPCriteria", (Throwable)var24);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
         logger.fine("Exiting method: getPolicyLDAPCriteria(policyID)");
      }

      return conditions;
   }

   public static Long getPolicyId(Long loginId) {
      logger.fine("Entering method: getPolicyId(loginId)");
      Long policyId = null;

      try {
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
         String logonName = domainDetails.getProperty("LOGIN_NAME");
         if (!domainDetails.isEmpty()) {
            JSONObject policyHash = checkPermission(domainName, logonName);
            policyId = policyHash.has("policyId") ? (Long)policyHash.get("policyId") : null;
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getPolicyId", (Throwable)var9);
      } finally {
         logger.fine("Exiting method: getPolicyId(loginId)");
      }

      return policyId;
   }

   public static Long getPolicyId(String domainName, String logonName) {
      logger.fine("Entering method: getPolicyId(domainName, logonName)");
      Long policyId = null;

      try {
         JSONObject policyHash = checkPermission(domainName, logonName);
         policyId = policyHash.has("policyId") ? (Long)policyHash.get("policyId") : null;
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getPolicyId", (Throwable)var7);
      } finally {
         logger.fine("Exiting method: getPolicyId(domainName, logonName)");
      }

      return policyId;
   }

   public static JSONObject checkPermission(String domainName, String samAccName) {
      return checkPermission(domainName, samAccName, new String[0]);
   }

   public static JSONObject checkPermission(String domainName, String samAccName, String[] additionalLdapAttributes) {
      logger.fine("Entering method: checkPermission(domainName, samAccName, additionalLdapAttributes)");
      String errMsg = "";

      try {
         String[] defaultLdapAttributes = new String[]{"distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID"};
         String[] ldapAttributeArray = CommonUtil.removeDuplicateString(defaultLdapAttributes, additionalLdapAttributes);
         Properties userPro = UserUtil.getUserObjectDetails(samAccName, domainName, ldapAttributeArray, true);
         if (userPro.containsKey("ERR_MSG")) {
            errMsg = userPro.getProperty("ERR_MSG");
         }

         String userDN = ((String)((ArrayList)userPro.get("distinguishedName")).get(0)).toLowerCase();
         ArrayList userGroups = (ArrayList)userPro.get("memberOf");
         String primaryGroup = GroupUtil.getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
         if (primaryGroup != null) {
            userGroups.add(primaryGroup);
         }

         JSONObject result = checkUserPermission(domainName, userDN, userGroups);
         if (additionalLdapAttributes.length != 0) {
            for (String additionalLdapAttribute : additionalLdapAttributes) {
               result.put(additionalLdapAttribute, (String)((ArrayList)userPro.get(additionalLdapAttribute)).get(0));
            }
         }

         return result;
      } catch (NullPointerException var22) {
         var22.getMessage();
      } catch (Exception var23) {
         logger.log(Level.SEVERE, "Exception in checkPermission", (Throwable)var23);
      }

      JSONObject tmpObj = new JSONObject();

      try {
         if (errMsg.length() > 0) {
            tmpObj.put("eSTATUS", errMsg);
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception in checkPermission", (Throwable)var20);
      } finally {
         logger.fine("Exiting method: checkPermission(domainName, samAccName, additionalLdapAttributes)");
      }

      return tmpObj;
   }

   public static HashMap checkUsersPermission(String domainName, String[] samAccNames, String[] additionalLdapAttributes) {
      logger.fine("Entering method: checkUsersPermission(domainName, samAccNames, additionalLdapAttributes)");
      HashMap<String, JSONObject> usersPerimission = new HashMap<>();

      try {
         String[] defaultLdapAttributes = new String[]{"samAccountName", "distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID"};
         String[] ldapAttributeArray = CommonUtil.removeDuplicateString(defaultLdapAttributes, additionalLdapAttributes);
         ArrayList usersList = UserUtil.getUsersObjectDetails(samAccNames, domainName, ldapAttributeArray, true, "samAccountName", false);
         if (usersList != null) {
            for (int i = 0; i < usersList.size(); i++) {
               Properties userPro = (Properties)usersList.get(i);
               String userDN = ((String)((ArrayList)userPro.get("distinguishedName")).get(0)).toLowerCase();
               ArrayList userGroups = (ArrayList)userPro.get("memberOf");
               String primaryGroup = GroupUtil.getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
               if (primaryGroup != null) {
                  userGroups.add(primaryGroup);
               }

               JSONObject result = checkUserPermission(domainName, userDN, userGroups);
               if (additionalLdapAttributes.length != 0) {
                  for (String additionalLdapAttribute : additionalLdapAttributes) {
                     result.put(additionalLdapAttribute, (String)((ArrayList)userPro.get(additionalLdapAttribute)).get(0));
                  }
               }

               usersPerimission.put(((ArrayList)userPro.get("samAccountName")).get(0).toString(), result);
            }
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception in checkPermission", (Throwable)var20);
      } finally {
         logger.fine("Exiting method: checkUsersPermission(domainName, samAccNames, additionalLdapAttributes)");
      }

      return usersPerimission;
   }

   public static boolean isSSOPAllowed(Long policyId, String operation) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", operation), "true", 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("PolicyConfiguration", criteria);
         return !dataobject.isEmpty();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isSSOPAllowed", (Throwable)var4);
         return false;
      }
   }

   public static Boolean isUserRestricted(String objGuid) {
      try {
         Criteria crit = new Criteria(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"), objGuid, 0, false);
         DataObject obj = CommonUtil.getPersistence().get("StaleAccountUsers", crit);
         if (!obj.isEmpty()) {
            logger.log(Level.INFO, objGuid + " is a restricted USER.");
            return true;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in isUserRestricted", (Throwable)var3);
      }

      return false;
   }

   public static JSONArray getAllPolicies() {
      return getAllPolicies((Criteria)null);
   }

   public static JSONArray getAllPolicies(Criteria criteria) {
      return getAllPoliciesByColumnsAndCriteria(null, criteria, false);
   }

   public static JSONArray getAllPoliciesByColumnsAndCriteria(List<String> columns, Criteria criteria, Boolean isLocalUserPolicyNeeded) {
      JSONArray policyarray = new JSONArray();
      String tableName = "PolicyConfiguration";

      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            Criteria c = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0, false);
            criteria = criteria == null ? c : criteria.and(c);
            criteria = isLocalUserPolicyNeeded
               ? criteria.or(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), getLocalUserPolicyID(), 0, false))
               : criteria;
         } else if (isLocalUserPolicyNeeded) {
            Criteria technicinaCriteria = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), "SystemPolicy", 1, false);
            criteria = criteria == null ? technicinaCriteria : criteria.and(technicinaCriteria);
         } else {
            criteria = criteria == null ? getExcludedPoliciesCriteria() : criteria.and(getExcludedPoliciesCriteria());
         }

         DataObject dataobject = CommonUtil.getPersistence().get(tableName, criteria);
         dataobject.sortRows(
            tableName,
            new SortColumn[]{new SortColumn(Column.getColumn(tableName, "DOMAIN_NAME"), true), new SortColumn(Column.getColumn(tableName, "PRIORITY"), true)}
         );
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows(tableName);

            while (it.hasNext()) {
               JSONObject policy = new JSONObject();
               Row r = (Row)it.next();
               Long policyId = (Long)r.get("POLICY_ID");
               List<String> columnList = columns == null ? r.getColumns() : columns;

               for (int j = 0; j < columnList.size(); j++) {
                  String columnName = columnList.get(j);
                  if (isLocalUserPolicyNeeded && columnName.equalsIgnoreCase("DOMAIN_NAME") && isLocalUserPolicyID(policyId)) {
                     policy.put(columnName, "localusers.domain");
                  } else {
                     policy.put(columnName, r.get(columnList.get(j)));
                  }
               }

               policyarray.put(policy);
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getAllPolicies", (Throwable)var15);
      }

      return policyarray;
   }

   public static ArrayList getAllDomainPolicyIds() {
      ArrayList list = new ArrayList();

      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         Criteria c = null;
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            c = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         } else {
            c = getExcludedPoliciesCriteria();
         }

         DataObject dataobject = CommonUtil.getPersistence().get("PolicyConfiguration", c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("PolicyConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long policyId = (Long)r.get("POLICY_ID");
               list.add(policyId);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getAllDomainPolicyIds", (Throwable)var8);
      }

      return list;
   }

   public static ArrayList getAllPolicyIds() {
      ArrayList list = new ArrayList();

      try {
         DataObject dataobject = CommonUtil.getPersistence().get("PolicyConfiguration", (Criteria)null);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("PolicyConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long policyId = (Long)r.get("POLICY_ID");
               list.add(policyId);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getAllPolicyIds", (Throwable)var5);
      }

      return list;
   }

   public static JSONArray getLinkedPolicies(Long appConfigId) {
      JSONArray policies = new JSONArray();

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("SSPPSPolicies");
         tablesList.add("PolicyConfiguration");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = null;
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            c = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0);
         }

         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get(query);
         Iterator<?> policyiterator = dataobject.getRows("SSPPSPolicies", new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), appConfigId, 0));

         while (policyiterator.hasNext()) {
            Row r = (Row)policyiterator.next();
            policies.put(r.get("POLICY_ID"));
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getLinkedPolicies", (Throwable)var11);
      }

      return policies;
   }

   public static boolean isRPEnabled(Long policyId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", "RESET_PASSWORD"), "true", 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("PolicyConfiguration", criteria);
         return !dataobject.isEmpty();
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in isRPEnabled -", var3.getMessage());
         return false;
      }
   }

   public static boolean isUAEnabled(Long policyId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", "UNLOCK_ACCOUNT"), "true", 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("PolicyConfiguration", criteria);
         return !dataobject.isEmpty();
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in isUAEnabled -", var3.getMessage());
         return false;
      }
   }

   public static boolean isEnrollAllowed(Long policyId) {
      try {
         SelectQuery sQuery = getSelectQueryForEnrollmentEnabledPolicies();
         Criteria criteria = sQuery.getCriteria().and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
         sQuery.setCriteria(criteria);
         DataObject dataobject = CommonUtil.getPersistence().get(sQuery);
         return !dataobject.isEmpty();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isEnrollAllowed", (Throwable)var4);
         return false;
      }
   }

   public static JSONArray getSUPolicies() {
      Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "SELF_UPDATE"), "true", 0);
      return getAllPolicies(crit);
   }

   public static Criteria getCAPCriteria(Criteria criteria) {
      logger.fine("Entering method: getCAPCriteria(criteria)");

      Criteria e;
      try {
         if (IDMThreadLocal.getCurrentRequest() != null
            && !Pattern.matches("^(/ServletAPI/configuration/).*|^(/ServletAPI/admin/).*", IDMThreadLocal.getCurrentRequest().getRequestURI())) {
            ConditionalAccessSpecifier policyAccessSpecifier = getPolicyAccessSpecifier();
            if (policyAccessSpecifier != null) {
               JSONArray allowedPolicies = (JSONArray)policyAccessSpecifier.getFeatureConfig();
               if (allowedPolicies != null) {
                  criteria = criteria.and(
                     new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), CommonUtil.jsonArrayToArrayList(allowedPolicies).toArray(), 8)
                  );
                  return criteria;
               }
            }

            return criteria;
         }

         e = criteria;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getCAPCriteria", (Throwable)var6);
         return criteria;
      } finally {
         logger.fine("Exiting method: getCAPCriteria(criteria)");
      }

      return e;
   }

   public static ConditionalAccessSpecifier getPolicyAccessSpecifier() {
      if (IDMThreadLocal.getCurrentRequest() != null) {
         ConditionalAccessSpecifier policyAccessSpecifier = (ConditionalAccessSpecifier)IDMThreadLocal.getCurrentRequest()
            .getAttribute("CAP_POLICY_ASSOCIATION_TOKEN");
         if (policyAccessSpecifier == null) {
            CAPAnalyzer analyzer = new CAPAnalyzer(IDMCAPDataProviderImpl.FEATURES.POLICY_ASSOCIATION.toString());
            policyAccessSpecifier = analyzer.getAccessToken();
            IDMThreadLocal.getCurrentRequest().setAttribute("CAP_POLICY_ASSOCIATION_TOKEN", policyAccessSpecifier);
         }

         return policyAccessSpecifier;
      } else {
         return null;
      }
   }

   public static boolean isUserExistsInPolicy(Long loginId, Long policyId) {
      try {
         Properties userDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String loginName = userDetails.getProperty("LOGIN_NAME");
         String domainName = userDetails.getProperty("LOGIN_DOMAIN_NAME");
         Long userPolicyId = CommonUtil.getPolicyId(domainName, loginName);
         return policyId.equals(userPolicyId);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isUserExistsInPolicy", (Throwable)var6);
         return false;
      }
   }

   public static String getPolicyName(Long policyId) {
      String policyName = null;

      try {
         policyName = (String)DBUtil.getColumnValue(
            "PolicyConfiguration", "POLICY_NAME", new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0)
         );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getPolicyName :: ", (Throwable)var3);
      }

      return StringUtil.isEmpty(policyName) ? "" : policyName;
   }

   public static void auditPolicyModifier(Long policyId) throws Exception {
      UpdateQuery upQuery = new UpdateQueryImpl("PolicyConfiguration");
      upQuery.setCriteria(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
      upQuery.setUpdateColumn("MODIFIED_BY", getModifiedUsername());
      upQuery.setUpdateColumn("MODIFIED_AT", System.currentTimeMillis());
      DBUtil.getPersistence().update(upQuery);
   }

   public static String getModifiedUsername() {
      String modifiedBy = "admin (ADSelfService Plus Authentication)";
      if (AuthUtil.getUserCredential() != null) {
         modifiedBy = AuthUtil.getUserCredential().getLoginName() + " (" + AuthUtil.getUserCredential().getDomainName() + ")";
      }

      return modifiedBy;
   }

   public static String[] removeUnAuthorizedPolicies(String[] policies) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         if (policies != null && policies.length != 0 && ADSSPRoleHandler.isAdminUser(loginId)) {
            String domainName = AuthUtil.getUserCredential().getDomainName();
            if (CommonUtil.isADSSPDomain(domainName)) {
               return policies;
            } else {
               JSONArray allowedPolicyIDs = getDomainPolicyIDs(domainName);
               ArrayList authorizedPolicies = new ArrayList();

               for (int i = 0; i < allowedPolicyIDs.length(); i++) {
                  if (Arrays.stream(policies).anyMatch(allowedPolicyIDs.get(i).toString()::equals)) {
                     authorizedPolicies.add(allowedPolicyIDs.get(i).toString());
                  }
               }

               return authorizedPolicies.toArray(new String[0]);
            }
         } else {
            return null;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "::Exception in the removeUnAuthorizedPolicies::" + var6.getMessage());
         return null;
      }
   }

   public static SelectQuery getSelectQueryForEnrollmentEnabledPolicies() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
      selectQuery.addJoin(new Join("PolicyConfiguration", "SSPMFASettings", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"));
      selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "IS_ENABLED"));
      selectQuery.setDistinct(true);
      Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), "SystemPolicy", 1, false);
      selectQuery.setCriteria(criteria);
      selectQuery.addSortColumn(new SortColumn("PolicyConfiguration", "DOMAIN_NAME", true));
      selectQuery.addSortColumn(new SortColumn("PolicyConfiguration", "PRIORITY", true));
      criteria = new Criteria(Column.getColumn("PolicyConfiguration", "RESET_PASSWORD"), "true", 0, false);
      criteria = criteria.or(new Criteria(Column.getColumn("PolicyConfiguration", "UNLOCK_ACCOUNT"), "true", 0, false));
      Criteria moduleCriteria = new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID, 0);
      moduleCriteria = moduleCriteria.or(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.SSO_LOGIN_MODULE_ID, 0));
      moduleCriteria = moduleCriteria.or(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.MACHINE_LOGIN_MODULE_ID, 0));
      moduleCriteria = moduleCriteria.or(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.VPN_LOGIN_MODULE_ID, 0));
      moduleCriteria = moduleCriteria.or(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.OWA_LOGIN_MODULE_ID, 0));
      moduleCriteria = moduleCriteria.or(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.OFFLINE_LOGIN_MODULE_ID, 0));
      criteria = criteria.or(new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0).and(moduleCriteria));
      selectQuery.setCriteria(criteria);
      return selectQuery;
   }

   public static JSONArray getAllPoliciesWithEnrollPermission() {
      return getAllPoliciesWithEnrollPermission(false);
   }

   public static JSONArray getAllPoliciesWithEnrollPermission(Boolean isLocalUserPolicyNeeded) {
      JSONArray policies = new JSONArray();

      try {
         SelectQuery selectQuery = getSelectQueryForEnrollmentEnabledPolicies();
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         isLocalUserPolicyNeeded = ADSSPRoleHandler.isLocalUserPermissionEnabled() && isLocalUserPolicyNeeded;
         if (cred != null) {
            if (loggedOnLoginId != null && !ADMPRoleHandler.isADSSPUser(loggedOnLoginId)) {
               Criteria criteria = selectQuery.getCriteria();
               String domainName = com.adventnet.sym.adsm.common.server.DomainHandler.getDomainName(loggedOnLoginId);
               criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false));
               if (isLocalUserPolicyNeeded) {
                  criteria = criteria.or(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), getLocalUserPolicyID(), 0));
               }

               selectQuery.setCriteria(criteria);
            } else {
               Criteria criteria = selectQuery.getCriteria();
               criteria = isLocalUserPolicyNeeded
                  ? criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), "SystemPolicy", 1, false))
                  : criteria.and(getExcludedPoliciesCriteria());
               selectQuery.setCriteria(criteria);
            }
         }

         DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistenceLite().get(selectQuery);
         Iterator it = dataObject.getRows("PolicyConfiguration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            JSONObject policy = new JSONObject();
            Long policyId = (Long)r.get("POLICY_ID");
            policy.put("POLICY_ID", policyId);
            policy.put("POLICY_NAME", r.get("POLICY_NAME"));
            policy.put("DOMAIN_NAME", isLocalUserPolicyID(policyId) ? "localusers.domain" : r.get("DOMAIN_NAME"));
            policies.put(policy);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in getAllPoliciesWithEnrollPermission" + var10.getMessage(), (Throwable)var10);
      }

      return policies;
   }

   public static ArrayList getPolicyIdsWithEnrollPermission(String domainName, Boolean isLocalUserPolicyNeeded) {
      ArrayList policyIds = new ArrayList();

      try {
         SelectQuery selectQuery = getSelectQueryForEnrollmentEnabledPolicies();
         Criteria criteria = selectQuery.getCriteria();
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false));
         if (isLocalUserPolicyNeeded) {
            criteria = criteria.or(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), getLocalUserPolicyID(), 0));
         }

         selectQuery.setCriteria(criteria);
         DataObject dataObj = DBUtil.getPersistence().get(selectQuery);
         Iterator it = dataObj.getRows("PolicyConfiguration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long policyId = (Long)r.get("POLICY_ID");
            policyIds.add(policyId);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getPolicyIdsWithEnrollPermission" + var9.getMessage(), (Throwable)var9);
      }

      return policyIds;
   }

   public static Set<String> getSUDomains() {
      Set<String> domainSet = new HashSet<>();
      String tableName = "PolicyConfiguration";

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         Criteria criteria = new Criteria(Column.getColumn(tableName, "SELF_UPDATE"), "true", 0, false);
         sq.addSelectColumn(Column.getColumn(tableName, "DOMAIN_NAME"));
         criteria = criteria.and(getExcludedPoliciesCriteria());
         sq.setCriteria(criteria);
         sq.setDistinct(true);
         sq.addSelectColumn(Column.getColumn(tableName, "POLICY_ID"));
         sq.setCriteria(criteria);
         DataObject dataObject = DBUtil.getPersistence().get(sq);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows(tableName);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               domainSet.add((String)r.get("DOMAIN_NAME"));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getAllPoliciesWithEnrollPermission" + var7.getMessage(), (Throwable)var7);
      }

      return domainSet;
   }

   public static JSONArray getDomainListForConfiguration(Long configId, String configTableName, Long authId) {
      JSONArray domainList = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery domainNameSelectQuery = new SelectQueryImpl(Table.getTable(configTableName));
         Join configJoin = new Join(
            Table.getTable(configTableName), new Table("SSPAuthConfigVsPolicies"), new String[]{"CONFIG_ID"}, new String[]{"CONFIG_ID"}, 2
         );
         Join configJoinPolicy = new Join(
            Table.getTable("SSPAuthConfigVsPolicies"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2
         );
         domainNameSelectQuery.setCriteria(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0));
         domainNameSelectQuery.addJoin(configJoin);
         domainNameSelectQuery.addJoin(configJoinPolicy);
         if (configId != null) {
            Criteria configCriteria = new Criteria(Column.getColumn(configTableName, "CONFIG_ID"), configId, 0);
            domainNameSelectQuery.setCriteria(domainNameSelectQuery.getCriteria().and(configCriteria));
         }

         domainNameSelectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"));
         domainNameSelectQuery.addGroupByColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(domainNameSelectQuery, connection);

         while (dataSet.next()) {
            if (dataSet.getValue("DOMAIN_NAME") != null) {
               String domainName = dataSet.getAsString("DOMAIN_NAME");
               domainList.put(domainName);
            }
         }
      } catch (Exception var14) {
         logger.log(Level.WARNING, "Exception in getDomainListForConfiguration" + var14.getMessage(), (Throwable)var14);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return domainList;
   }
}
