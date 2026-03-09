package com.manageengine.adssp.server.authorization;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.webclient.LoginUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.api.idmf.IDMCAPDataProviderImpl;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.layout.SULayoutHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.TabCustomization;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.workflow.WorkFlowRequestHandler;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSSPRoleHandler {
   public static final String SUPER_ADMIN = "Super Admin";
   private static Logger logger = Logger.getLogger(ADSSPRoleHandler.class.getName());
   private static Long defaultAdminLoginId = null;
   public static final int SELF_SERVICE_TAB = 27;
   public static final int SUPPORT_TAB = 21;
   public static final String ADMP_TOTAL_TABS_TABLE = "ADMPTotalTabs";
   public static final String ADSSP_ROLE_PERMISSION_TABLE = "ADSSPRolePermissions";
   public static final String ADSSP_OPERATIONS_TABLE = "ADSSPOperations";
   public static final String ACTION_VS_POLICIES_TABLE = "ADSSPActionsVsPolicies";
   public static final String ROLE_SELF_SERVICE = "SelfService Portal";
   public static final String ROLE_OPERATOR = "Operator";
   public static final String ROLE_SUPER_ADMIN = "Super Admin";
   public static final String ACTION_ID = "ACTION_ID";
   public static final Long SUPER_ADMIN_ROLE_ID = 1L;
   public static final Long OPERATOR_ROLE_ID = 2L;
   public static final Long DOMAIN_USER_ROLE_ID = 10000L;
   public static final String DEFAULT_ADMIN_NAME = "admin";

   public static boolean isAdminUser(Long loginId) {
      ArrayList adsspRoles = TechnicianUtil.getRolesForId(loginId);
      return adsspRoles.contains("Super Admin");
   }

   public static boolean isTechnician(ArrayList adsspRoles) {
      return adsspRoles.contains("Super Admin") || adsspRoles.contains("Operator");
   }

   public static boolean isOperator(ArrayList adsspRoles) {
      return adsspRoles.contains("Operator");
   }

   public static boolean isSuperAdmin(ArrayList adsspRoles) {
      return adsspRoles.contains("Super Admin");
   }

   public static boolean isDomainUser(ArrayList adsspRoles) {
      return adsspRoles.contains("SelfService Portal");
   }

   public static boolean isLocalUserPermissionEnabled() {
      HttpSession session = IDMThreadLocal.getCurrentRequest().getSession();
      return isLocalUserPermissionEnabled((ArrayList)session.getAttribute("ROLES"));
   }

   public static boolean isLocalUserPermissionEnabled(ArrayList adsspRoles) {
      return ADSSPPersUtil.isLocalUserFeatureEnabled() && adsspRoles != null && adsspRoles.contains("localusers.domain");
   }

   public static boolean isTechnician(String loginName, String domainName) {
      Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
      return isTechnician(loginId);
   }

   public static boolean isTechnician(Long loginId) {
      Criteria loginIDMatchCrit = new Criteria(new Column("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
      loginIDMatchCrit = loginIDMatchCrit.and(new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), getRoleIdForRole("SelfService Portal"), 1));
      return DBUtil.isRowExist("ADMPUsersRoleMapping", loginIDMatchCrit, PersistenceFactory.SSPPersistenceBean.Cached);
   }

   public static boolean isADSSPUser(Long loginId) {
      try {
         if (loginId == null) {
            return false;
         }

         logger.log(Level.INFO, "isADSSPUser Called , loginId is " + loginId);
         Criteria criteria = new Criteria(new Column("AaaLogin", "LOGIN_ID"), loginId, 0);
         criteria = criteria.and(new Criteria(new Column("AaaLogin", "DOMAINNAME"), "ADSelfService Plus Authentication", 0));
         DataObject dbobj = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", criteria);
         if (!dbobj.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      logger.log(Level.INFO, "It is not adssp user");
      return false;
   }

   public static Boolean isDefaultAdmin(Long loginId) {
      try {
         if (defaultAdminLoginId == null) {
            Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), TechnicianUtil.getDefaultAdminName(), 0, false)
               .and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), "ADSelfService Plus Authentication", 0, false));
            Row row = DBUtil.getFirstRow("AaaLogin", c);
            if (row != null) {
               defaultAdminLoginId = (Long)row.get("LOGIN_ID");
            }
         }

         return defaultAdminLoginId.equals(loginId);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the isDefaultAdmin::" + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static boolean isDomainUserTechnician(Long loginId, String domainName, ArrayList adsspRoles) {
      try {
         if (domainName == null || domainName.equals("")) {
            domainName = DomainHandler.getDomainName(loginId, "LOGIN_ID");
         }

         if (domainName != null && !domainName.equals("ADSelfService Plus Authentication")) {
            if (adsspRoles != null && adsspRoles.size() != 0) {
               return isTechnician(adsspRoles);
            }

            return isDomainUserTechnician(loginId, domainName);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return false;
   }

   public static boolean isDomainUser(Long loginId) {
      try {
         Criteria loginIDMatchCrit = new Criteria(new Column("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
         loginIDMatchCrit = loginIDMatchCrit.and(new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), getRoleIdForRole("SelfService Portal"), 0));
         return DBUtil.isRowExist("ADMPUsersRoleMapping", loginIDMatchCrit, PersistenceFactory.SSPPersistenceBean.Cached);
      } catch (Exception var2) {
         var2.printStackTrace();
         return false;
      }
   }

   public static Boolean isDefaultAdmin() {
      return isDefaultAdmin(AuthUtil.getUserCredential().getLoginId());
   }

   public static JSONArray getTabsForRole(Long loginId) {
      return getTabsForRole(loginId, null);
   }

   public static JSONArray getTabsForRole(Long loginId, Long policyId) {
      JSONArray tabList = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         Properties productDetails = LicenseUtil.getProductDetails();
         String domainName = DomainHandler.getDomainName(loginId, "LOGIN_ID");
         Table table = new Table("ADMPTotalTabs");
         Table joinTable = new Table("ADSSPRolePermissions");
         Table userRolesTable = new Table("ADMPUsersRoleMapping");
         Join join = new Join(table, joinTable, new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2);
         Join roleJoin = new Join(joinTable, userRolesTable, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         SelectQuery query = new SelectQueryImpl(table);
         Column idColumn = new Column("ADMPUsersRoleMapping", "LOGIN_ID");
         Column tabsPriorityColumn = new Column("ADMPTotalTabs", "PRIORITY_ID");
         Criteria criteria = new Criteria(idColumn, loginId, 0);
         if (domainName == null || domainName.equals("ADSelfService Plus Authentication") || policyId == null || policyId == -1L) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADMPTotalTabs", "ACTION_ID"), 27, 1));
            if (Boolean.parseBoolean(productDetails.getProperty("product.rebranding_enabled", "false"))) {
               criteria = criteria.and(new Criteria(Column.getColumn("ADMPTotalTabs", "ACTION_ID"), 21, 1));
            }
         }

         query.setCriteria(criteria);
         query.addJoin(join);
         query.addJoin(roleJoin);
         query.addSelectColumn(idColumn);
         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_ID"));
         query.addSelectColumn(tabsPriorityColumn);
         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_DISPLAY_NAME"));
         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_URL"));
         query.addSortColumn(new SortColumn(tabsPriorityColumn, true));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject tabDetail = new JSONObject();
            tabDetail.put("TAB_DISPLAY_NAME", rb.getString(dataSet.getValue("TAB_DISPLAY_NAME").toString()));
            tabDetail.put("TAB_ID", dataSet.getValue("TAB_ID").toString());
            tabDetail.put("TAB_URL", dataSet.getValue("TAB_URL").toString());
            tabList.put(tabDetail);
         }

         tabList = arrangeTabs(tabList);
      } catch (Exception var22) {
         var22.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return tabList;
   }

   public static JSONArray getTabsForRole(Long loginId, Long policyId, ArrayList adsspRoles) {
      try {
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         if (localeId == -1L && !loginId.equals(1L)) {
            localeId = ResourceBundleMgr.getInstance().getUserLocaleId(1L);
         }

         if (localeId == -1L) {
            localeId = 0L;
         }

         Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
         return getTabsForRole(loginId, policyId, adsspRoles, rb);
      } catch (Exception var6) {
         var6.printStackTrace();
         return null;
      }
   }

   public static JSONArray getTabsForRole(Long loginId, Long policyId, ArrayList adsspRoles, ADSSPResourceBundle rb) {
      JSONArray tabList = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Properties productDetails = LicenseUtil.getProductDetails();
         String domainName = DomainHandler.getDomainName(loginId, "LOGIN_ID");
         Table table = new Table("ADMPTotalTabs");
         Table joinTable = new Table("ADSSPRolePermissions");
         SelectQuery query = new SelectQueryImpl(table);
         Join join = new Join(table, joinTable, new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2);
         query.addJoin(join);
         Criteria criteria = null;
         if (adsspRoles != null && adsspRoles.size() != 0) {
            Table rolesTable = new Table("ADMPRoles");
            Join roleJoin = new Join(joinTable, rolesTable, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
            query.addJoin(roleJoin);
            Column roleNameColumn = new Column("ADMPRoles", "ADMP_ROLE_NAME");
            criteria = new Criteria(roleNameColumn, adsspRoles.toArray(), 8);
            query.addSelectColumn(roleNameColumn);
         } else {
            Table userRolesTable = new Table("ADMPUsersRoleMapping");
            Join roleJoin = new Join(joinTable, userRolesTable, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
            query.addJoin(roleJoin);
            Column idColumn = new Column("ADMPUsersRoleMapping", "LOGIN_ID");
            criteria = new Criteria(idColumn, loginId, 0);
            query.addSelectColumn(idColumn);
         }

         Column tabsPriorityColumn;
         if (LicenseUtil.isFreeToolModule()) {
            tabsPriorityColumn = new Column("ADMPTotalTabs", "FREE_TOOL_PRIORITY_ID");
            criteria = criteria.and(new Criteria(Column.getColumn("ADMPTotalTabs", "SHOW_IN_FREE_TOOL"), true, 0));
         } else {
            tabsPriorityColumn = new Column("ADMPTotalTabs", "PRIORITY_ID");
         }

         if (domainName == null || domainName.equals("ADSelfService Plus Authentication") || policyId == null || policyId == -1L) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADMPTotalTabs", "ACTION_ID"), 27, 1));
            if (Boolean.parseBoolean(productDetails.getProperty("product.rebranding_enabled", "false"))) {
               criteria = criteria.and(new Criteria(Column.getColumn("ADMPTotalTabs", "ACTION_ID"), 21, 1));
            }
         }

         query.setCriteria(criteria);
         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_ID"));
         query.addSelectColumn(tabsPriorityColumn);
         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_DISPLAY_NAME"));
         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_URL"));
         query.addSortColumn(new SortColumn(tabsPriorityColumn, true));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject tabDetail = new JSONObject();
            tabDetail.put("TAB_DISPLAY_NAME", dataSet.getValue("TAB_DISPLAY_NAME").toString());
            tabDetail.put("TAB_ID", dataSet.getValue("TAB_ID").toString());
            tabDetail.put("TAB_URL", dataSet.getValue("TAB_URL").toString());
            tabList.put(tabDetail);
         }

         tabList = arrangeTabs(tabList);
      } catch (Exception var20) {
         var20.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return tabList;
   }

   public static JSONArray arrangeTabs(JSONArray tabList) {
      JSONArray newTabList = new JSONArray();

      try {
         ArrayList<String> compList = LicenseManager.getInstance().getPurchasedComponentsList();
         if (LicenseManager.getInstance().isFreeTool() && compList != null && compList.size() == 1 && compList.get(0).equalsIgnoreCase("ExpiryNotifier")) {
            String[] tabOrder = new String[]{"dashboard", "configuration", "reports", "admin", "idm-applications", "support"};

            for (String tabName : tabOrder) {
               for (int i = 0; i < tabList.length(); i++) {
                  JSONObject tabProp = tabList.getJSONObject(i);
                  if (tabProp.optString("TAB_ID").equals(tabName)) {
                     newTabList.put(tabProp);
                     break;
                  }
               }
            }
         } else {
            newTabList = tabList;
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return newTabList;
   }

   public static List getRoleIdForUser(Long loginId) {
      List roleIDList = null;

      try {
         Criteria criteria = new Criteria(new Column("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
         roleIDList = DBUtil.getColumnValues("ADMPUsersRoleMapping", "ADMP_ROLE_ID", criteria);
         if (roleIDList == null) {
            roleIDList.add(1L);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return roleIDList;
   }

   public static JSONArray getSelfServiceTabs(JSONObject requestObject, Hashtable aaaDetails) {
      JSONArray tabs = new JSONArray();

      try {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         String priority = "0";
         String isDefault = "true";
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         if (policyId != null) {
            HttpServletRequest request = SecurityUtil.getCurrentRequest() != null
               ? SecurityUtil.getCurrentRequest()
               : (IDMThreadLocal.getCurrentRequest() != null ? IDMThreadLocal.getCurrentRequest() : null);
            boolean isMobile = request == null
               ? false
               : request.getHeader("User-Agent") != null && MobileUtil.isUserAgentMobile(request.getHeader("User-Agent").toLowerCase())
                  || MobileUtil.isMobileAccess(request);
            JSONObject permit = PolicyHandler.getUserPermissionsfromPId(policyId, loginId, isMobile);
            Boolean grpSubscribe = false;
            Boolean linkAccounts = false;
            Boolean selfUpdate = false;
            Boolean changePwd = false;
            if (permit != null) {
               policyId = (Long)permit.get("POLICY_ID");
               selfUpdate = (Boolean)permit.get("SELF_UPDATE");
               changePwd = (Boolean)permit.get("CHANGE_PASSWORD");
               grpSubscribe = (Boolean)permit.get("MY_GROUP");
               linkAccounts = (Boolean)permit.get("MAPPED_APP_ACCOUNTS");
            }

            ArrayList<String> priorityList = new ArrayList<>();
            JSONObject jsonProp = TabCustomization.getTabDetailsForPolicy(policyId);
            JSONObject json = new JSONObject();
            boolean isDefaultAvailable = false;
            boolean isTabReorderEnabled = jsonProp.length() > 0;
            if (!isTabReorderEnabled) {
               jsonProp = TabCustomization.getDUTabs();
            }

            boolean isDUPurchased = LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate");
            Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
            if (selfUpdate && isDUPurchased && isUserLicensed) {
               isDefaultAvailable = jsonProp.getJSONObject(Long.toString(TabCustomization.MYINFO_TAB_ID)).optBoolean("IS_DEFAULT");
               priority = Long.toString(jsonProp.getJSONObject(Long.toString(TabCustomization.MYINFO_TAB_ID)).optLong("PRIORITY"));
               json.put(priority, TabCustomization.MYINFO_TAB_ID);
               priorityList.add(priority);
               if ((Boolean)session.getAttribute("isPhotoEnabled")) {
                  Long actionId = PrivilegeAuthorizer.Handler.getActionId(PrivilegeAuthorizer.PERMISSION.PHOTO_UPDATE);
                  if (actionId != null) {
                     List featureBasedActionIds = (List)aaaDetails.get("FEATURE_BASED_ACTION_ID");
                     featureBasedActionIds.add(actionId);
                  }
               }
            }

            if (changePwd && isDUPurchased && isUserLicensed) {
               isDefaultAvailable = isDefaultAvailable || jsonProp.getJSONObject(Long.toString(TabCustomization.CHANGE_PWD_TAB_ID)).optBoolean("IS_DEFAULT");
               priority = Long.toString(jsonProp.getJSONObject(Long.toString(TabCustomization.CHANGE_PWD_TAB_ID)).optLong("PRIORITY"));
               json.put(priority, TabCustomization.CHANGE_PWD_TAB_ID);
               priorityList.add(priority);
            }

            new JSONObject();
            if (LicenseUtil.isPSSModulePurchased() && EnrollmentHandler.isEnrollmentEnabled(policyId, loginId)) {
               JSONObject jobject = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "ENROLLMENT");
               Long permitQAR = new Long((String)jobject.get("PERMIT_QA_CONFIG"));
               EnrollmentToken prodEnrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, requestObject);
               if (permitQAR == 0L || prodEnrollmentToken != null && !prodEnrollmentToken.isEnrolled()) {
                  isDefaultAvailable = isDefaultAvailable || jsonProp.getJSONObject(Long.toString(TabCustomization.ENROLLMENT_TAB_ID)).optBoolean("IS_DEFAULT");
                  priority = Long.toString(jsonProp.getJSONObject(Long.toString(TabCustomization.ENROLLMENT_TAB_ID)).optLong("PRIORITY"));
                  json.put(priority, TabCustomization.ENROLLMENT_TAB_ID);
                  priorityList.add(priority);
               }
            }

            if (grpSubscribe && LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate") && isUserLicensed) {
               isDefaultAvailable = isDefaultAvailable || jsonProp.getJSONObject(Long.toString(TabCustomization.MY_GROUP_TAB_ID)).optBoolean("IS_DEFAULT");
               priority = Long.toString(jsonProp.getJSONObject(Long.toString(TabCustomization.MY_GROUP_TAB_ID)).optLong("PRIORITY"));
               json.put(priority, TabCustomization.MY_GROUP_TAB_ID);
               priorityList.add(priority);
               Long actionId = PrivilegeAuthorizer.Handler.getActionId(PrivilegeAuthorizer.PERMISSION.GROUP_SUB);
               if (actionId != null) {
                  List featureBasedActionIds = (List)aaaDetails.get("FEATURE_BASED_ACTION_ID");
                  featureBasedActionIds.add(actionId);
               }
            }

            if (linkAccounts && LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId)).length() > 0) {
               isDefaultAvailable = isDefaultAvailable || jsonProp.getJSONObject(Long.toString(TabCustomization.LINK_ACCOUNT_TAB_ID)).optBoolean("IS_DEFAULT");
               priority = Long.toString(jsonProp.getJSONObject(Long.toString(TabCustomization.LINK_ACCOUNT_TAB_ID)).optLong("PRIORITY"));
               json.put(priority, TabCustomization.LINK_ACCOUNT_TAB_ID);
               priorityList.add(priority);
               Long actionId = PrivilegeAuthorizer.Handler.getActionId(PrivilegeAuthorizer.PERMISSION.IAM_DOMAIN_USER_ACCESS);
               if (actionId != null) {
                  List featureBasedActionIds = (List)aaaDetails.get("FEATURE_BASED_ACTION_ID");
                  featureBasedActionIds.add(actionId);
               }
            }

            JSONObject workflowConfig = WorkflowConfigHandler.getWorkflowConfiguration(policyId, null);
            if (workflowConfig.has("configurations") && WorkFlowRequestHandler.hasRequests(loginId) && isUserLicensed) {
               priority = Long.toString(8L);
               json.put(priority, TabCustomization.MY_REQUEST_TAB_ID);
               JSONObject tabDetails = new JSONObject();
               tabDetails.put("TAB_DISPLAY_NAME", "adssp.domain_user.requests.heading");
               tabDetails.put("IS_DEFAULT", false);
               tabDetails.put("DU_TAB_URL", "selfservice.my-request");
               tabDetails.put("PRIORITY", priority);
               tabDetails.put("TECHNICIAN_TAB_URL", "selfservice.my-request");
               tabDetails.put("TAB_NAME", "MyRequest");
               tabDetails.put("TAB_ID", TabCustomization.MY_REQUEST_TAB_ID);
               jsonProp.put(Long.toString(TabCustomization.MY_REQUEST_TAB_ID), tabDetails);
               priorityList.add(priority);
            }

            Collections.sort(priorityList);

            for (String key : priorityList) {
               String value = String.valueOf(json.getLong(key));
               JSONObject tabDetails = (JSONObject)jsonProp.get(value);
               JSONObject prop = new JSONObject();
               prop.put("TAB_ID", tabDetails.optString("DU_TAB_URL", null));
               prop.put("TAB_DISPLAY_NAME", tabDetails.optString("TAB_DISPLAY_NAME", null));
               prop.put("SELF_SERVICE_TAB_ID", tabDetails.optString("TAB_ID"));
               prop.put("IS_DEFAULT", isDefaultAvailable ? tabDetails.optString("IS_DEFAULT", null) : isDefault);
               tabs.put(prop);
               isDefault = "false";
            }
         }
      } catch (Exception var29) {
         var29.printStackTrace();
      }

      return tabs;
   }

   public static Hashtable getAAADetails(Row row, ADSSPResourceBundle rb, Long policyId, HttpSession session) {
      Hashtable aaaDetails = new Hashtable();

      try {
         Long loginId = (Long)row.get("LOGIN_ID");
         ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
         String domainName = (String)session.getAttribute("DOMAIN_NAME");
         Boolean isDomainUser = isDomainUser(loginId);
         Boolean isDomainUserTechnician = isDomainUserTechnician(loginId, domainName, adsspRoles);
         boolean isUserHasEnrollPermission = false;
         if (isDomainUser && session.getAttribute("HAS_ENROLLMENT_PERMISSION") != null) {
            isUserHasEnrollPermission = (Boolean)session.getAttribute("HAS_ENROLLMENT_PERMISSION");
         }

         if (isDomainUser || isDomainUserTechnician) {
            setSUProps(loginId, policyId, domainName, aaaDetails, session, rb);
         }

         new ArrayList();
         JSONArray tabList = getTabsForRole(loginId, policyId, adsspRoles, rb);
         Long[] ids = null;
         new ArrayList();
         ArrayList actionIdsForRole;
         if (adsspRoles != null && adsspRoles.size() != 0) {
            actionIdsForRole = TechnicianUtil.getActionIdsOfRoles(adsspRoles);
         } else {
            actionIdsForRole = TechnicianUtil.getActionIdsOfRoles(loginId);
         }

         if (!isDomainUser && !isDomainUserTechnician) {
            DirectorySearchHandler dirSearchInstance = DirectorySearchHandler.getInstance();
            if (!dirSearchInstance.isSearchProfileEnabled(1L)) {
               aaaDetails.put("DIR_SEARCH_ENABLED", false);
               Long actionId = PrivilegeAuthorizer.Handler.getActionId(PrivilegeAuthorizer.PERMISSION.DIR_SEARCH);
               actionIdsForRole.remove(actionId);
            } else {
               aaaDetails.put("DIR_SEARCH_ENABLED", true);
            }

            boolean isTFAEnabled = (!isDefaultAdmin(loginId) || !IDMCAPDataProviderImpl.isDefaultAdminMFAByPassEnabled())
               && !MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGIN", "PRODUCT", true).isEmpty();
            if (isTFAEnabled) {
               JSONObject requestObject = new JSONObject();
               EnrollmentToken prodEnrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, requestObject);
               session.setAttribute("ENROLLMENT_TOKEN", prodEnrollmentToken);
            }
         } else {
            List featureBasedActionIds = PrivilegeAuthorizer.getAllowedActionsIdsForPolicy(policyId);
            if (featureBasedActionIds == null) {
               featureBasedActionIds = new ArrayList();
            }

            Long actionId = PrivilegeAuthorizer.Handler.getActionId(PrivilegeAuthorizer.PERMISSION.ENROLLMENT);
            if (!isUserHasEnrollPermission) {
               featureBasedActionIds.remove(actionId);
               actionIdsForRole.remove(actionId);
            } else if (!featureBasedActionIds.contains(actionId)) {
               featureBasedActionIds.add(actionId);
            }

            if (Boolean.valueOf(String.valueOf(session.getAttribute("USER_DISCLAIMER_ENABLE_STATUS")))) {
               Long actionIdUD = PrivilegeAuthorizer.Handler.getActionId(PrivilegeAuthorizer.PERMISSION.USER_DISCLAIMER);
               if (actionIdUD != null) {
                  featureBasedActionIds.add(actionIdUD);
               }
            }

            aaaDetails.put("FEATURE_BASED_ACTION_ID", featureBasedActionIds);
            if (adsspRoles.contains("SelfService Portal")) {
               JSONObject requestObject = new JSONObject();
               if (loginId != null) {
                  requestObject.put("ADMP_SESSION_LOGIN_ID", loginId);
               }

               requestObject.put("SESSION", session);
               JSONArray availableSSTabs = getSelfServiceTabs(requestObject, aaaDetails);
               aaaDetails.put("AVAILABLE_SS_TABS", availableSSTabs);
               session.setAttribute("IS_DOMAIN_USER", true);
            }
         }

         if (!com.manageengine.adssp.server.util.CommonUtil.isADSSPDomain(domainName)) {
            Long actionIdx = PrivilegeAuthorizer.Handler.getActionId(PrivilegeAuthorizer.PERMISSION.ADMIN_PASSWORD);
            actionIdsForRole.remove(actionIdx);
         }

         if (session.getAttribute("AUTH_MODE") != null && session.getAttribute("AUTH_MODE").equals("MDM")) {
            actionIdsForRole.retainAll(Arrays.asList(105L));
         }

         aaaDetails.put("AVAILABLE_TABS", tabList);
         aaaDetails.put("ACTION_IDS_OF_USER", actionIdsForRole);
         aaaDetails.put("OUs", new ArrayList());
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return aaaDetails;
   }

   public static void setSUProps(Long loginId, Long policyId, String domainName, Hashtable aaaDetails, HttpSession session, ADSSPResourceBundle rb) {
      try {
         Long[] ids = null;
         boolean forceUpdate = false;
         ArrayList list = new ArrayList();
         new JSONObject();
         Long layoutId = SULayoutHandler.getLayoutID(policyId);
         if (layoutId != 0L) {
            JSONObject layoutProps = new JSONObject();
            layoutProps.put("LAYOUT_ID", layoutId);
            layoutProps.put("ADMIN_VIEW", false);
            layoutProps.put("DOMAIN_NAME", domainName);
            layoutProps.put("LOGIN_ID", loginId);
            JSONObject layoutDetails = SULayoutHandler.getLayoutDetails(layoutProps, rb);
            JSONArray acList = layoutDetails.optJSONArray("actionList");
            JSONObject nonCustomFields = layoutDetails.getJSONObject("nonCustomFields");
            forceUpdate = nonCustomFields.has(Integer.valueOf(1958).toString());
            String jpegPhotoAttrib = Integer.toString(1957);
            boolean isJPEGPhoto = nonCustomFields.has(jpegPhotoAttrib);
            String photoAttrib = isJPEGPhoto && nonCustomFields.optString(jpegPhotoAttrib, null).equals("1") ? "jpegPhoto" : "thumbnailPhoto";
            boolean isPhotoEnabled = nonCustomFields.has(Integer.toString(1956));
            session.setAttribute("photoAttrib", photoAttrib);
            session.setAttribute("isPhotoEnabled", isPhotoEnabled);
            ids = new Long[acList.length()];

            for (int i = 0; i < acList.length(); i++) {
               ids[i] = (Long)acList.get(i);
            }

            aaaDetails.put("ACTION_TEXT", ids);

            for (Hashtable hash : UserUtil.getAttributeDetailsForActionIds(
               com.manageengine.adssp.server.util.CommonUtil.jsonArrayToArrayList(layoutDetails.optJSONArray("mandatoryAttribs"))
            )) {
               String ldapName = (String)hash.get("ATTRIB_LDAP_NAME");
               list.add(ldapName);
            }

            aaaDetails.put("LAYOUTDETAILS", layoutDetails);
            aaaDetails.put("MANDATORY_FIELDS", list);
            if (session != null) {
               String forceSelfUpdate = "false";
               String userDN = (String)session.getAttribute("USER_DN");
               if (forceUpdate) {
                  Properties userDetails = ADHandler.getObjectProperties(domainName, 1L, userDN, list);

                  for (Object value : list) {
                     ArrayList vlist = (ArrayList)userDetails.get(value);
                     if (vlist == null) {
                        forceSelfUpdate = "true";
                        break;
                     }
                  }
               }

               session.setAttribute("FORCE_UPDATE", forceSelfUpdate);
            }

            aaaDetails.put("IS_FORCE_UPDATE_ENABLED", forceUpdate);
         }
      } catch (Exception var25) {
         var25.printStackTrace();
      }
   }

   public static Long[] getModifyIds(Long roleId, Integer[] bets) {
      Long[] ids = null;
      ArrayList<Long> list = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(new Column("ADMPRolePermissions", "ADMP_ROLE_ID"), roleId, 0);
         criteria = criteria.and(new Criteria(new Column("ADMPRolePermissions", "ACTION_ID"), bets, 14));
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADMPRolePermissions", criteria);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADMPRolePermissions");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long id = (Long)r.get("ACTION_ID");
               list.add(id);
            }
         }

         ids = list.toArray(new Long[list.size()]);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return ids;
   }

   public static Long[] getActions(Long policyId, ArrayList<Hashtable> methodDetailsList, String tableName, String columnName) {
      Long[] ret = new Long[0];

      try {
         Criteria criteria = new Criteria(new Column(tableName, columnName), policyId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tableName, criteria);
         if (!dataObject.isEmpty()) {
            ArrayList list = new ArrayList();
            Iterator iterator = dataObject.getRows(tableName);

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Hashtable hashtable = new Hashtable();
               hashtable.put("ACTION_ID", row.get("ACTION_ID"));
               methodDetailsList.add(hashtable);
               list.add(row.get("ACTION_ID"));
            }

            ret = new Long[list.size()];

            for (int i = 0; i < list.size(); i++) {
               ret[i] = (Long)list.get(i);
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return ret;
   }

   public static Long getRoleIdForRole(String roleName) {
      return (Long)DBUtil.getColumnValue("ADMPRoles", "ADMP_ROLE_ID", new Criteria(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"), roleName, 0));
   }

   public static boolean isDomainUserTechnician(Long loginId) {
      String domainName = DomainHandler.getDomainName(loginId, "LOGIN_ID");
      return isDomainUserTechnician(loginId, domainName);
   }

   public static boolean isDomainUserTechnician(Long loginId, String domainName) {
      try {
         if (domainName != null && !domainName.equals("ADSelfService Plus Authentication")) {
            Criteria loginIDMatchCrit = new Criteria(new Column("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
            loginIDMatchCrit = loginIDMatchCrit.and(new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), getRoleIdForRole("SelfService Portal"), 1));
            return DBUtil.isRowExist("ADMPUsersRoleMapping", loginIDMatchCrit, PersistenceFactory.SSPPersistenceBean.Cached);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static boolean isEndUserActions(Long actionId) {
      Criteria actionIDMatchCrit = new Criteria(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"), actionId, 0);
      actionIDMatchCrit = actionIDMatchCrit.and(
         new Criteria(Column.getColumn("ADSSPRolePermissions", "ADMP_ROLE_ID"), getRoleIdForRole("SelfService Portal"), 0)
      );
      return DBUtil.isRowExist("ADSSPRolePermissions", actionIDMatchCrit, PersistenceFactory.SSPPersistenceBean.Cached);
   }

   public static boolean isOperationAllowed(Long policyId) {
      try {
         Long currentLoginId = AuthUtil.getUserCredential().getLoginId();
         if (isADSSPUser(currentLoginId)) {
            return true;
         }

         if (policyId != null) {
            String domainName = DomainHandler.getDomainNameFromPolicyId(policyId);
            return domainName != null && domainName.equalsIgnoreCase(DomainHandler.getDomainName(currentLoginId));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static boolean isOperationAllowed(String domainName) {
      try {
         Long currentLoginId = AuthUtil.getUserCredential().getLoginId();
         Boolean isLocalUserDomain = com.manageengine.adssp.server.util.CommonUtil.isLocalUserDomain(domainName);
         return isLocalUserDomain && isLocalUserPermissionEnabled()
            || !isLocalUserDomain && isADSSPUser(currentLoginId)
            || domainName != null && domainName.equalsIgnoreCase(DomainHandler.getDomainName(currentLoginId));
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static ArrayList getRoles(HttpServletRequest request, Long policyId, String samAccName, String domainName, ArrayList groupsGUID) throws ADSSPException {
      logger.fine("Entering method: getRoles");
      ArrayList list = TechnicianUtil.getRolesForDomainUser(samAccName, domainName, groupsGUID);
      Boolean isUserAllowedToAccessAdminPage = LoginUtil.isUserAllowedToAccessAdminPage(request, null);

      try {
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
         boolean isAccessRestricted = adsobject.getProductDataProviderImpl().isAccessRestricted(samAccName, domainName);
         boolean isIPRestricted = "true".equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("IP_RESTRICT_ADMIN_LOGIN")) && !isUserAllowedToAccessAdminPage;
         logger.log(Level.INFO, "getRoles Called , isUserAllowedToAccessAdminPage : " + isUserAllowedToAccessAdminPage);
         if (MobileUtil.isMobile(request) || MobileUtil.isMobileRequest(request) || isIPRestricted || isAccessRestricted) {
            logger.log(Level.INFO, "getRoles Called , going to remove roles");
            list.remove("Super Admin");
            list.remove("Operator");
            list.remove("localusers.domain");
         }

         if (policyId == null) {
            list.remove("SelfService Portal");
         }

         if (list.size() == 0) {
            if (isAccessRestricted && !isIPRestricted) {
               throw new ADSSPException("adssp.login.page.complete_admin_security_actions");
            }

            throw new ADSSPException("adssp.login.restricted");
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in the getRoles" + var13.getMessage());
         throw new ADSSPException(var13.getMessage());
      } finally {
         logger.fine("Exiting method: getRoles");
      }

      return list;
   }

   public static ArrayList getRoleActions(HttpServletRequest request) {
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      return aaaDetails != null && aaaDetails.containsKey("ACTION_IDS_OF_USER") ? (ArrayList)aaaDetails.get("ACTION_IDS_OF_USER") : new ArrayList();
   }

   public static boolean isActionIdPresentForUser(HttpServletRequest request, Long actionId) {
      if (isDefaultAdmin()) {
         return true;
      } else {
         List actionsIdList = getRoleActions(request);
         return actionsIdList.contains(actionId);
      }
   }

   public static boolean isActionIdPresentForRole(Long roleId, Long actionId) {
      Criteria permissionCrit = new Criteria(Column.getColumn("ADSSPRolePermissions", "ADMP_ROLE_ID"), roleId, 0);
      permissionCrit = permissionCrit.and(new Criteria(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"), actionId, 0));
      return DBUtil.isRowExist("ADSSPRolePermissions", permissionCrit);
   }

   public static Long getRoleId(HttpServletRequest request) {
      Long roleId = null;
      ArrayList roles = (ArrayList)request.getSession().getAttribute("ROLES");
      if (isOperator(roles)) {
         roleId = getRoleIdForRole("Operator");
      } else if (isSuperAdmin(roles)) {
         roleId = getRoleIdForRole("Super Admin");
      } else if (isDomainUser(roles)) {
         roleId = getRoleIdForRole("SelfService Portal");
      }

      return roleId;
   }

   public static void removeFromAvailableTabs(Long tabId, JSONArray availableTabs) {
      for (int i = 0; i < availableTabs.length(); i++) {
         JSONObject tab = availableTabs.getJSONObject(i);
         if (tabId.equals(tab.optLong("SELF_SERVICE_TAB_ID"))) {
            availableTabs.remove(i);
         }
      }
   }

   public static void addToAvailableTabs(Long policyId, Long tabId, JSONArray availableTabs) {
      JSONObject tabDetails = TabCustomization.getTabDetailsForPolicy(policyId).getJSONObject(Long.toString(tabId));
      JSONObject tab = new JSONObject();
      tab.put("TAB_ID", tabDetails.optString("DU_TAB_URL", null));
      tab.put("TAB_DISPLAY_NAME", tabDetails.optString("TAB_DISPLAY_NAME", null));
      tab.put("SELF_SERVICE_TAB_ID", tabDetails.optString("TAB_ID"));
      tab.put("IS_DEFAULT", tabDetails.optString("IS_DEFAULT", null));
      availableTabs.put(tab);
   }

   public static void updateTabsForCurrentUser(HttpServletRequest request) {
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      JSONArray availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_TABS");
      if (availableTabs != null && availableTabs.length() > 0) {
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
         aaaDetails.put("AVAILABLE_TABS", getTabsForRole(loginId, policyId, adsspRoles));
         aaaDetails.remove("AVAILABLE_LHS_MENUS");
         session.setAttribute("ADMP_AAA_DETAILS", aaaDetails);
      }
   }
}
