package com.manageengine.adssp.server.authorization;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class PrivilegeAuthorizer {
   private static final Logger LOGGER = Logger.getLogger("AuthorizationLogger");
   public static final String ADMP_AAA_DETAILS = "ADMP_AAA_DETAILS";
   public static final String ACTION_IDS_OF_USER = "ACTION_IDS_OF_USER";
   public static final String FEATURE_BASED_ACTION_ID = "FEATURE_BASED_ACTION_ID";
   public static String[] exemptedFromFeatureRestriction = new String[]{
      "/ServletAPI/i18n/getI18NKeys",
      "/ServletAPI/header/getHeaderElements",
      "/ServletAPI/header/getMainTabs",
      "/ServletAPI/header/getDSHeaderElements",
      "/ServletAPI/Reports/printableView"
   };

   public static boolean isAuthorizedAccess(HttpServletRequest request, String path, Long actionId) {
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      ArrayList roleActionsList = aaaDetails != null && aaaDetails.containsKey("ACTION_IDS_OF_USER")
         ? (ArrayList)aaaDetails.get("ACTION_IDS_OF_USER")
         : new ArrayList();
      ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
      Long policyId = (Long)session.getAttribute("POLICY_ID");
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      Boolean isDefaultAdmin = AuthUtil.getUserCredential() != null && ADSSPRoleHandler.isDefaultAdmin(AuthUtil.getUserCredential().getLoginId());
      String operation = request.getParameter("operation");
      if (roleActionsList.contains(actionId)
         || MobileUtil.isNativeApp(request)
            && path.equalsIgnoreCase("/RestAPI/EnrollmentAPI")
            && "enrollApp".equals(operation)
            && adsspRoles != null
            && adsspRoles.contains("SelfService Portal")
            && !StringUtil.isEmpty(request.getParameter("newAppToken"))) {
         if (!isDefaultAdmin
            && (
               path.equals("/ServletAPI/reportsData/getReportDets")
                  || path.equals("/ServletAPI/reportAction/deleteLicensedUser")
                  || path.equals("/ServletAPI/reportAction/disEnroll")
                  || path.equals("/ServletAPI/reportAction/deleteMFATrust")
            )) {
            String domainName = request.getParameter("DOMAIN_NAME");
            if (!StringUtil.isEmpty(domainName) && !ADSSPRoleHandler.isADSSPUser(loginId)) {
               Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
               if (isLocalUserDomain && !ADSSPRoleHandler.isLocalUserPermissionEnabled(adsspRoles)
                  || !isLocalUserDomain && !domainName.equalsIgnoreCase(DomainHandler.getDomainName(loginId))) {
                  LOGGER.log(Level.WARNING, "Access is not permitted for the requested Domain");
                  return false;
               }
            }
         }

         if (isDefaultAdmin
            || !path.startsWith("/ServletAPI/support/SupportAPIs/compressLogs")
               && !path.startsWith("/ServletAPI/support/SupportAPIs/getLoggersList")
               && !path.startsWith("/ServletAPI/support/SupportAPIs/getLastUploadStatus")
               && !path.startsWith("/ServletAPI/support/SupportAPIs/configuration")
               && !path.startsWith("/ServletAPI/support/SupportAPIs/basic")) {
            LOGGER.log(Level.WARNING, "Role level access is permitted");
            if (path.equalsIgnoreCase("/RestAPI/EnrollmentAPI") && "enrollApp".equals(operation)) {
               LOGGER.log(Level.WARNING, "Access is permitted for EnrollApp action");
               return true;
            } else if (path.equalsIgnoreCase("/RestAPI/ChangePasswordAPI") && "UMCP".equals(operation)) {
               LOGGER.log(Level.WARNING, "Access is permitted for UMCP action");
               return true;
            } else {
               ArrayList featueActionsList = aaaDetails != null && aaaDetails.containsKey("FEATURE_BASED_ACTION_ID")
                  ? (ArrayList)aaaDetails.get("FEATURE_BASED_ACTION_ID")
                  : null;
               if (featueActionsList == null || policyId == null || !ADSSPRoleHandler.isEndUserActions(actionId)) {
                  return true;
               } else if (!Arrays.asList(exemptedFromFeatureRestriction).contains(path) && !featueActionsList.contains(actionId)) {
                  LOGGER.log(Level.WARNING, "Feature level access is not permitted");
                  return false;
               } else {
                  LOGGER.log(Level.WARNING, "Feature level access is permitted");
                  return true;
               }
            }
         } else {
            LOGGER.log(Level.WARNING, "Access is not permitted for the requested user to do this operation");
            return false;
         }
      } else if (isDefaultAdmin && !TechnicianHandler.selfServiceActionIDs.contains(actionId)) {
         LOGGER.log(Level.WARNING, "Feature level access is permitted");
         return true;
      } else {
         if (aaaDetails == null) {
            if (path.equalsIgnoreCase("/RestAPI/EnrollmentAPI") && "enrollApp".equals(operation)) {
               LOGGER.log(Level.WARNING, "Access is permitted for EnrollApp action");
               return true;
            }

            if (path.equalsIgnoreCase("/RestAPI/ChangePasswordAPI") && "UMCP".equals(operation)) {
               LOGGER.log(Level.WARNING, "Access is permitted for UMCP action");
               return true;
            }
         }

         LOGGER.log(Level.WARNING, "Role level access is not permitted");
         return false;
      }
   }

   public static List getAllowedActionsIdsForPolicy(Long policyId) {
      List actionList = DBUtil.getColumnValues(
         "ADSSPActionsVsPolicies",
         "ACTION_ID",
         new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "POLICY_ID"), policyId, 0),
         PersistenceFactory.SSPPersistenceBean.Default
      );
      if (actionList == null) {
         actionList = new ArrayList();
      }

      return actionList;
   }

   public static Boolean isAuthorizedDomain(String domainName) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         if (CommonUtil.isLocalUserDomain(domainName)) {
            return ADSSPRoleHandler.isLocalUserPermissionEnabled();
         } else {
            ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(loginId);
            return allowedDomainList.contains(domainName);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, " :: Exception message in isAuthorizedDomain :: " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static boolean isAuthorizedDomains(JSONArray domains) {
      try {
         ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(AuthUtil.getUserCredential().getLoginId());

         for (int i = 0; i < domains.length(); i++) {
            if (!allowedDomainList.contains(domains.get(i))) {
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }
         }

         return true;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, " :: Exception message in isAuthorizedDomains :: " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static boolean isAuthorizedForPolicy(Long[] policyIds) {
      return isAuthorizedForPolicy(policyIds, AuthUtil.getUserCredential().getLoginId(), false);
   }

   public static boolean isAuthorizedForPolicy(Long[] policyIds, boolean isLocalUserPolicyNeeded) {
      return isAuthorizedForPolicy(policyIds, AuthUtil.getUserCredential().getLoginId(), isLocalUserPolicyNeeded);
   }

   public static boolean isAuthorizedForPolicy(Long policyId) {
      return isAuthorizedForPolicy(new Long[]{policyId}, true);
   }

   private static boolean isAuthorizedForPolicy(Long[] policyIds, Long loginId, Boolean isLocalUserPolicyNeeded) {
      for (int i = 0; i < policyIds.length; i++) {
         if (PolicyHandler.isLocalUserPolicyID(policyIds[i])) {
            return isLocalUserPolicyNeeded && ADSSPRoleHandler.isLocalUserPermissionEnabled();
         }
      }

      if (ADSSPRoleHandler.isADSSPUser(loginId)) {
         return true;
      } else {
         ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(loginId);
         return isAuthorizedForPolicies(allowedDomainList, policyIds);
      }
   }

   public static boolean isAuthorizedForPolicies(String domainName, Long policyId) {
      return isAuthorizedForPolicies(domainName, new Long[]{policyId});
   }

   public static boolean isAuthorizedForPolicies(String domainName, Long[] policyIds) {
      return !isAuthorizedDomain(domainName) ? false : isAuthorizedForPolicies(new ArrayList<>(Arrays.asList(domainName)), policyIds);
   }

   public static boolean isAuthorizedForPolicies(ArrayList<String> allowedDomains, Long[] policyIds) {
      Connection connection = null;
      DataSet dataSet = null;

      boolean var9;
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         if (ADSSPRoleHandler.isADSSPUser(loginId)) {
            return true;
         }

         ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(loginId);
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID").count());
         Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), allowedDomains.toArray(), 8, false);
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyIds, 8, false));
         selectQuery.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selectQuery, connection);
         if (dataSet == null || !dataSet.next()) {
            return false;
         }

         var9 = (Integer)dataSet.getValue(1) == policyIds.length;
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, " :: Exception in isAuthorizedForPolicy :: " + var13.getMessage(), (Throwable)var13);
         return false;
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return var9;
   }

   public static Boolean isAllowedAction(List featureActionId, PrivilegeAuthorizer.PERMISSION permissionName) {
      return featureActionId.contains(PrivilegeAuthorizer.Handler.getActionId(permissionName));
   }

   public static Boolean isReportOperationAllowed(int reportId, HttpServletRequest request, List reportList) {
      if (ADSSPRoleHandler.isDefaultAdmin()) {
         return true;
      } else {
         return reportId != 109
            ? reportList.contains(reportId)
            : reportList.contains(reportId) && ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.SQA_REPORT);
      }
   }

   public static Boolean hasBackupCodePrivileges(Long policyId, HttpServletRequest request) {
      Boolean isPrivileged = false;

      try {
         Boolean isBackupVCEnabled = MFAUtil.getRequiredPCValue(policyId, "BACKUP_VERIFICATION_CODE_ENABLED", "SSPSecurity").equals("1");
         HttpSession session = request.getSession();
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         if (enrollmentToken == null) {
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, new JSONObject());
         }

         if (enrollmentToken != null && isBackupVCEnabled && enrollmentToken.getEnrolledAuths().size() > 0) {
            isPrivileged = true;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, " :: Exception message in hasBackupCodePrivileges :: " + var7.getMessage(), (Throwable)var7);
      }

      return isPrivileged;
   }

   public static class Handler {
      public static void setPrivilegeAccess(PrivilegeAuthorizer.PERMISSION permissionName, Long poliycId, Boolean... isEnabled) {
         try {
            Long actionId = getActionId(permissionName.getActionName());
            if (isEnabled != null && isEnabled[0]) {
               addFeatureLevelPermission(poliycId, actionId);
            } else {
               removePrivilegeAccess(poliycId, actionId);
            }
         } catch (Exception var4) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in setPrivilegeAccess :: " + var4.getMessage(), (Throwable)var4);
         }
      }

      public static void setPrivilegeAccess(PrivilegeAuthorizer.PERMISSION permissionName, List policiesList, Boolean... isEnabled) {
         try {
            Long actionId = getActionId(permissionName.getActionName());
            if (isEnabled != null && isEnabled[0]) {
               addFeatureLevelPermissions(policiesList, actionId);
            } else {
               removePrivilegeAccess(policiesList, actionId);
            }
         } catch (Exception var4) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in setPrivilegeAccess :: " + var4.getMessage(), (Throwable)var4);
         }
      }

      public static List getFeatureLevelPermissions(Long policyId) {
         List actionIdList = new ArrayList();

         try {
            actionIdList = DBUtil.getColumnValues(
               "ADSSPActionsVsPolicies",
               "ACTION_ID",
               new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "POLICY_ID"), policyId, 0),
               PersistenceFactory.SSPPersistenceBean.Default
            );
         } catch (Exception var3) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in getFeatureLevelPermissions :: " + var3.getMessage(), (Throwable)var3);
         }

         return actionIdList;
      }

      public static void addFeatureLevelPermission(Long policyId, Long actionsID) {
         try {
            List actionIdList = getFeatureLevelPermissions(policyId);
            if (actionIdList == null || !actionIdList.contains(actionsID)) {
               DataObject addDataObject = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).constructDataObject();
               Row r = new Row("ADSSPActionsVsPolicies");
               r.set("POLICY_ID", policyId);
               r.set("ACTION_ID", actionsID);
               addDataObject.addRow(r);
               com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).add(addDataObject);
            }
         } catch (Exception var5) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in addFeatureLevelPermission :: " + var5.getMessage(), (Throwable)var5);
         }
      }

      public static void addFeatureLevelPermissions(Long policyId, List actionsIDList) {
         try {
            List actionIdList = getFeatureLevelPermissions(policyId);
            DataObject addDataObject = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).constructDataObject();

            for (int i = 0; i < actionsIDList.size(); i++) {
               Long actionsID = (Long)actionsIDList.get(i);
               if (actionIdList == null || !actionIdList.contains(actionsID)) {
                  Row r = new Row("ADSSPActionsVsPolicies");
                  r.set("POLICY_ID", policyId);
                  r.set("ACTION_ID", actionsID);
                  addDataObject.addRow(r);
               }
            }

            if (!addDataObject.isEmpty()) {
               com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).add(addDataObject);
            }
         } catch (Exception var7) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in addFeatureLevelPermissions :: " + var7.getMessage(), (Throwable)var7);
         }
      }

      public static void addFeatureLevelPermissions(List policiesId, Long actionsID) {
         try {
            DataObject addDataObject = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).constructDataObject();

            for (int i = 0; i < policiesId.size(); i++) {
               Long policyId = (Long)policiesId.get(i);
               List actionIdList = getFeatureLevelPermissions(policyId);
               if (actionIdList == null || !actionIdList.contains(actionsID)) {
                  Row r = new Row("ADSSPActionsVsPolicies");
                  r.set("ACTION_ID", actionsID);
                  r.set("POLICY_ID", policyId);
                  addDataObject.addRow(r);
               }
            }

            if (!addDataObject.isEmpty()) {
               com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).add(addDataObject);
            }
         } catch (Exception var7) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in addFeatureLevelPermissions :: " + var7.getMessage(), (Throwable)var7);
         }
      }

      public static void removePrivilegeAccess(Long policyId, List<Long> actionIdList) {
         try {
            Criteria delCrit = new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "POLICY_ID"), policyId, 0);
            delCrit = delCrit.and(new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "ACTION_ID"), actionIdList.toArray(), 8));
            DBUtil.delete(delCrit);
         } catch (Exception var3) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message :: " + var3.getMessage(), (Throwable)var3);
         }
      }

      public static void removePrivilegeAccess(Long policyId, Long actionId) {
         try {
            Criteria delCrit = new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "POLICY_ID"), policyId, 0);
            delCrit = delCrit.and(new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "ACTION_ID"), actionId, 0));
            DBUtil.delete(delCrit);
         } catch (Exception var3) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in removePrivilegeAccess :: " + var3.getMessage(), (Throwable)var3);
         }
      }

      public static void removePrivilegeAccess(List<Long> policyIdList, Long actionId) {
         try {
            Criteria delCrit = new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "POLICY_ID"), policyIdList, 8);
            delCrit = delCrit.and(new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "ACTION_ID"), actionId, 0));
            DBUtil.delete(delCrit);
         } catch (Exception var3) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in removePrivilegeAccess :: " + var3.getMessage(), (Throwable)var3);
         }
      }

      public static void removePrivilegeAccess(List<Long> actionIdList) {
         try {
            Criteria delCrit = new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "ACTION_ID"), actionIdList.toArray(), 8);
            DBUtil.delete(delCrit);
         } catch (Exception var2) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in removePrivilegeAccess :: " + var2.getMessage(), (Throwable)var2);
         }
      }

      public static void addPermissionInDefault(Long policyId, List<PrivilegeAuthorizer.PERMISSION> actionKeyNamesList) {
         try {
            List actionNameList = new ArrayList();

            for (PrivilegeAuthorizer.PERMISSION actionName : actionKeyNamesList) {
               actionNameList.add(actionName.getActionName());
            }

            List actionsIdList = DBUtil.getColumnValues(
               "ADSSPOperations",
               "ACTION_ID",
               new Criteria(Column.getColumn("ADSSPOperations", "ACTION_NAME"), actionNameList.toArray(), 8),
               PersistenceFactory.SSPPersistenceBean.Default
            );
            addFeatureLevelPermissions(policyId, actionsIdList);
         } catch (Exception var5) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in addPermissionInDefault :: " + var5.getMessage(), (Throwable)var5);
         }
      }

      public static void updatePolicyPermissions(Long policyId, List actionsList) {
         try {
            List actionsIdList = DBUtil.getColumnValues(
               "ADSSPOperations",
               "ACTION_ID",
               new Criteria(Column.getColumn("ADSSPOperations", "ACTION_NAME"), actionsList.toArray(), 8),
               PersistenceFactory.SSPPersistenceBean.Default
            );
            DBUtil.delete(
               new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "POLICY_ID"), policyId, 0)
                  .and(new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "ACTION_ID"), actionsIdList.toArray(), 8)),
               PersistenceFactory.SSPPersistenceBean.Default
            );
            addFeatureLevelPermissions(policyId, actionsIdList);
         } catch (Exception var3) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in updatePolicyPermissions :: " + var3.getMessage(), (Throwable)var3);
         }
      }

      public static void setIAMAccess() {
         try {
            List<Object> policiesForIAM = DBUtil.getDistinctColumnValues("SSPPSPolicies", "POLICY_ID");
            Long iamActionId = getActionId(PrivilegeAuthorizer.PERMISSION.IAM_DOMAIN_USER_ACCESS.getActionName());
            List actionIdList = new ArrayList();
            actionIdList.add(iamActionId);
            removePrivilegeAccess(actionIdList);
            setPrivilegeAccess(PrivilegeAuthorizer.PERMISSION.IAM_DOMAIN_USER_ACCESS, policiesForIAM, true);
         } catch (Exception var3) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in setIAMAccess :: " + var3.getMessage(), (Throwable)var3);
         }
      }

      public static void removeDirSearchAccess() {
         try {
            Long dirSearchActionId = getActionId(PrivilegeAuthorizer.PERMISSION.DIR_SEARCH.getActionName());
            Long dirOrgChartActionId = getActionId(PrivilegeAuthorizer.PERMISSION.DIR_ORG_CHART.getActionName());
            List actionIdList = new ArrayList();
            actionIdList.add(dirSearchActionId);
            actionIdList.add(dirOrgChartActionId);
            removePrivilegeAccess(actionIdList);
         } catch (Exception var3) {
            PrivilegeAuthorizer.LOGGER.log(Level.SEVERE, " :: Exception message in removeDirSearchAccess :: " + var3.getMessage(), (Throwable)var3);
         }
      }

      public static Long getActionId(PrivilegeAuthorizer.PERMISSION permission) {
         return (Long)DBUtil.getColumnValue(
            "ADSSPOperations",
            "ACTION_ID",
            new Criteria(Column.getColumn("ADSSPOperations", "ACTION_NAME"), permission.getActionName(), 0),
            PersistenceFactory.SSPPersistenceBean.Default
         );
      }

      public static Long getActionId(String actionName) {
         return (Long)DBUtil.getColumnValue(
            "ADSSPOperations",
            "ACTION_ID",
            new Criteria(Column.getColumn("ADSSPOperations", "ACTION_NAME"), actionName, 0),
            PersistenceFactory.SSPPersistenceBean.Default
         );
      }

      public static List<Long> getActionIdList(List actionNameList) {
         List actionsIdList = DBUtil.getColumnValues(
            "ADSSPOperations",
            "ACTION_ID",
            new Criteria(Column.getColumn("ADSSPOperations", "ACTION_NAME"), actionNameList.toArray(), 8),
            PersistenceFactory.SSPPersistenceBean.Default
         );
         if (actionsIdList == null) {
            actionsIdList = new ArrayList();
         }

         return actionsIdList;
      }

      public static Long getURLActionId(String actionURL) {
         Criteria urlMarchCrit = new Criteria(Column.getColumn("ADSSPOperationURLs", "ACTION_URL"), actionURL, 0);
         return (Long)DBUtil.getColumnValue("ADSSPOperationURLs", "ACTION_ID", urlMarchCrit, PersistenceFactory.SSPPersistenceBean.Default);
      }

      public static void removePermission(ArrayList actionList, PrivilegeAuthorizer.PERMISSION permissionName) {
         actionList.remove(getActionId(permissionName));
      }

      public static void addPermission(ArrayList actionList, PrivilegeAuthorizer.PERMISSION permissionName) {
         Long actionId = getActionId(permissionName);
         if (!actionList.contains(actionId)) {
            actionList.add(actionId);
         }
      }

      public static void addOrRemoveDirSearchPermission(HttpServletRequest request, Boolean addPermission) {
         addOrRemovePermission(request, PrivilegeAuthorizer.PERMISSION.DIR_SEARCH, addPermission);
         addOrRemovePermission(request, PrivilegeAuthorizer.PERMISSION.DIR_ORG_CHART, addPermission);
      }

      public static void addOrRemovePermission(HttpServletRequest request, PrivilegeAuthorizer.PERMISSION permissionName, Boolean addPermission) {
         HttpSession session = request.getSession();
         if (session != null) {
            addOrRemovePermission((Hashtable)session.getAttribute("ADMP_AAA_DETAILS"), permissionName, addPermission);
         }
      }

      public static void addOrRemovePermission(Hashtable aaaDetails, PrivilegeAuthorizer.PERMISSION permissionName, Boolean addPermission) {
         if (aaaDetails != null) {
            ArrayList actionsIdList = aaaDetails.containsKey("FEATURE_BASED_ACTION_ID") ? (ArrayList)aaaDetails.get("FEATURE_BASED_ACTION_ID") : null;
            if (actionsIdList != null) {
               if (addPermission) {
                  addPermission(actionsIdList, permissionName);
               } else {
                  removePermission(actionsIdList, permissionName);
               }
            }

            actionsIdList = aaaDetails.containsKey("ACTION_IDS_OF_USER") ? (ArrayList)aaaDetails.get("ACTION_IDS_OF_USER") : null;
            if (actionsIdList != null && actionsIdList.size() > 0) {
               if (addPermission) {
                  addPermission(actionsIdList, permissionName);
               } else {
                  removePermission(actionsIdList, permissionName);
               }
            }
         }
      }

      public static Boolean isAllowedAction(PrivilegeAuthorizer.PERMISSION permissionName) {
         Long actionId = getActionId(permissionName);
         return DBUtil.isRowExist(
            "ADSSPActionsVsPolicies",
            new Criteria(Column.getColumn("ADSSPActionsVsPolicies", "ACTION_ID"), actionId, 0),
            PersistenceFactory.SSPPersistenceBean.Default
         );
      }
   }

   public static enum PERMISSION {
      CHANGE_PASSWORD("adssp.domain_user.action.change_password"),
      SELF_UPDATE("adssp.domain_user.action.self_update"),
      PHOTO_UPDATE("adssp.domain_user.action.photo_update"),
      ENROLLMENT("adssp.domain_user.action.enrollment"),
      GROUP_SUB("adssp.domain_user.action.my_group_sub"),
      PERSONALIZE("adssp.domain_user.action.personalize"),
      WORKFLOW_REQUEST("adssp.domain_user.action.my_request"),
      IAM_DOMAIN_USER_ACCESS("adssp.domain_user.action.iam"),
      DIR_SEARCH("adssp.domain_user.action.directory_search"),
      DIR_ORG_CHART("adssp.domain_user.action.dir_org_chart"),
      BACKUP_CODE("adssp.mfa.admin.backupcode.backup_code"),
      USER_DISCLAIMER("adssp.domain_user.action.disclaimer"),
      ADMIN_PASSWORD("adssp.common.text.personalize");

      private String actionName;

      private PERMISSION(String permissionName) {
         this.actionName = permissionName;
      }

      public String getActionName() {
         return this.actionName;
      }

      public static Boolean has(String enumName) {
         try {
            valueOf(enumName);
            return true;
         } catch (Exception var2) {
            return false;
         }
      }
   }
}
