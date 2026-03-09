package com.manageengine.adssp.server.api.idmf;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPExceptionParser;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.idmf.fw.conditionalaccess.CAPGeoLocationDataCollector;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPDataProviderInterface;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPFactors;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessPolicy;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessRequestWrapper;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessRequestWrapper.CONTEXT_HEADERS;
import com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers.CAPFactorAnalyzerInterface;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMCAPDataProviderImpl implements CAPDataProviderInterface {
   private static final Logger LOGGER = Logger.getLogger(IDMCAPDataProviderImpl.class.getName());
   private static final String SSP_CA_AUDTI_TABLE = "SSPCAAuditReport";
   private static final String CREATED_BY = "CREATED_BY";
   private static final String MODIFIED_BY = "MODIFIED_BY";
   private static final String CREATED_USER_NAME = "CREATED_USER_NAME";
   private static final String CREATED_DOMAIN_NAME = "CREATED_DOMAIN_NAME";
   private static final String MODIFIED_USER_NAME = "MODIFIED_USER_NAME";
   private static final String MODIFIED_DOMAIN_NAME = "MODIFIED_DOMAIN_NAME";
   private static final String REQUEST_WRAPPER_IMPL_CLASS = "com.manageengine.adssp.server.api.idmf.CAEndPointRequestWrapper";
   private static final HashSet<String> CUSTOM_IP_BASED_URLS = new HashSet<>();
   private static final ConditionalAccessPolicy DEFAULT_ADMIN_MFA_TRUST_POLICY = new ConditionalAccessPolicy("5", "5", new CAPFactors(0, constructFactorsMap()));

   public Hashtable getAssociatedUserDetails(HttpServletRequest request) {
      Hashtable userDetails = new Hashtable();

      try {
         String domainName = (String)request.getAttribute("CA_DOMAIN_NAME");
         String userOUDN = (String)request.getAttribute("CA_USER_OU_DN");
         ArrayList groupsDN = (ArrayList)request.getAttribute("CA_GROUPS_DN");
         if (domainName != null) {
            userDetails.put("DIRECTORY_NAME", domainName);
            userDetails.put(CAPPolicyAssignment.UI_CONSTANTS.USER_POLICIES.toString(), getAvailablePolicies(userOUDN, groupsDN, domainName).toArray());
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getAssociatedUserDetails method ::" + var6.getMessage(), (Throwable)var6);
      }

      return userDetails;
   }

   public TimeZone getTimeZone(HttpServletRequest request) {
      try {
         return TimeZoneUtil.getTimeZone(1L);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getTimeZone method ::" + var3.getMessage(), (Throwable)var3);
         return TimeZone.getDefault();
      }
   }

   public JSONArray getExtendedReportColumns() {
      JSONArray extendedColumns = new JSONArray();

      try {
         extendedColumns.put(
            new JSONObject().put("COLUMN_NAME", "MODIFIED_BY").put("DISPLAY_NAME", "idmf.coditional_access.configuration.report_view.modified_by")
         );
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getExtendedReportColumns method ::" + var3.getMessage(), (Throwable)var3);
      }

      return extendedColumns;
   }

   public void constructExtendedColumnsQuery(SelectQuery selectQuery) {
      Join join = new Join("IDMFConditionalAccessPolicies", "SSPCAAuditReport", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
      selectQuery.addJoin(join);
      this.constructQuery(selectQuery);
   }

   private void constructQuery(SelectQuery selectQuery) {
      Credential userCredential = AuthUtil.getUserCredential();
      if (userCredential != null) {
         Long loginId = userCredential.getLoginId();
         if (loginId != null && ADSSPRoleHandler.isAdminUser(loginId) && !ADSSPRoleHandler.isADSSPUser(loginId)) {
            Criteria criteria = selectQuery.getCriteria();
            Criteria userCriteria = new Criteria(Column.getColumn("SSPCAAuditReport", "CREATED_BY"), loginId, 0);
            selectQuery.setCriteria(criteria == null ? userCriteria : criteria.and(userCriteria));
         }
      }

      selectQuery.addSelectColumn(Column.getColumn("SSPCAAuditReport", "POLICY_ID", "CA_AUDIT_POLICY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("SSPCAAuditReport", "CREATED_BY"));
      selectQuery.addSelectColumn(Column.getColumn("SSPCAAuditReport", "CREATED_USER_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("SSPCAAuditReport", "CREATED_DOMAIN_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("SSPCAAuditReport", "MODIFIED_BY"));
      selectQuery.addSelectColumn(Column.getColumn("SSPCAAuditReport", "MODIFIED_USER_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("SSPCAAuditReport", "MODIFIED_DOMAIN_NAME"));
   }

   public DataObject getExtendedColumnsDataObject(int policyId) {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPCAAuditReport"));
         this.constructQuery(selectQuery);
         return CommonUtil.getPersistenceLite().get(selectQuery);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getExtendedColumnsDataObject method ::" + var3.getMessage(), (Throwable)var3);
         return null;
      }
   }

   public JSONObject getExtendedColumnsData(int policyId, DataObject dataObject, JSONObject policyDetail) {
      JSONObject extendedColumnsData = new JSONObject();

      try {
         Criteria policyCriteria = new Criteria(Column.getColumn("SSPCAAuditReport", "POLICY_ID"), policyId, 0);
         Row row = dataObject.getRow("SSPCAAuditReport", policyCriteria);
         if (row != null) {
            String modifiedUserName = (String)row.get("MODIFIED_USER_NAME");
            String modifiedDomainName = (String)row.get("MODIFIED_DOMAIN_NAME");
            extendedColumnsData.put("MODIFIED_BY", modifiedUserName + " (" + CommonUtil.adSelfServiceUserDomainNameTranslation(modifiedDomainName) + ")");
            policyDetail.put("MODIFIED_TIME", this.getParsedTime(policyDetail.getLong("MODIFIED_TIME")));
            policyDetail.put("CREATED_TIME", this.getParsedTime(policyDetail.getLong("CREATED_TIME")));
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in getExtendedColumnsData method ::" + var9.getMessage(), (Throwable)var9);
      }

      return extendedColumnsData;
   }

   public boolean hasUpdatePermission(int policyId) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         if (ADSSPRoleHandler.isADSSPUser(loginId)) {
            return true;
         } else {
            Criteria userCriteria = new Criteria(Column.getColumn("SSPCAAuditReport", "CREATED_BY"), loginId, 0);
            userCriteria = userCriteria.and(new Criteria(Column.getColumn("SSPCAAuditReport", "POLICY_ID"), policyId, 0));
            return DBUtil.isRowExist("SSPCAAuditReport", userCriteria);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in hasUpdatePermission method ::" + var4.getMessage(), (Throwable)var4);
         return false;
      }
   }

   public boolean isReorderAllowed() {
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      return ADSSPRoleHandler.isADSSPUser(loginId) && ADSSPRoleHandler.isAdminUser(loginId);
   }

   private String getParsedTime(Long time) {
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
      return TimeZoneUtil.getTimeInCustomFormat(time, loginId, ResourceBundleMgr.getInstance().getLocale(localeId));
   }

   public void setExtendedColumnsData(Object policyId, boolean isCreate) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         String loginName = AuthUtil.getUserCredential().getLoginName();
         String domainName = AuthUtil.getUserCredential().getDomainName();
         DataObject dataObject;
         Row row;
         if (isCreate) {
            dataObject = new WritableDataObject();
            row = new Row("SSPCAAuditReport");
            row.set("POLICY_ID", policyId);
            row.set("CREATED_BY", loginId);
            row.set("CREATED_USER_NAME", loginName);
            row.set("CREATED_DOMAIN_NAME", domainName);
         } else {
            Criteria rowCriteria = new Criteria(Column.getColumn("SSPCAAuditReport", "POLICY_ID"), policyId, 0);
            dataObject = DBUtil.getDataObject("SSPCAAuditReport", rowCriteria);
            row = dataObject.getFirstRow("SSPCAAuditReport");
         }

         row.set("MODIFIED_BY", loginId);
         row.set("MODIFIED_USER_NAME", loginName);
         row.set("MODIFIED_DOMAIN_NAME", domainName);
         if (isCreate) {
            dataObject.addRow(row);
            CommonUtil.getPersistence().add(dataObject);
         } else {
            dataObject.updateRow(row);
            CommonUtil.getPersistence().update(dataObject);
         }

         checkAndRunIPThreatAndGeoScheduler();
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in setExtendedColumnsData method ::" + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void setUserInfo(String domainName, String userOUDN, ArrayList groupsDN) {
      try {
         HttpServletRequest currentRequest = IDMThreadLocal.getCurrentRequest();
         if (currentRequest != null) {
            currentRequest.setAttribute("CA_DOMAIN_NAME", domainName);
            currentRequest.setAttribute("CA_USER_OU_DN", userOUDN);
            currentRequest.setAttribute("CA_GROUPS_DN", groupsDN);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in setUserInfo method ::" + var4.getMessage(), (Throwable)var4);
      }
   }

   private static List<Long> getAvailablePolicies(String userOUDN, ArrayList userGroups, String domainName) {
      List<Long> availablePolicies = new ArrayList<>();
      Set<Long> matchedPolicies = new HashSet<>();
      matchedPolicies.addAll(getOUMatchedPolicies(userOUDN, domainName));
      matchedPolicies.addAll(getGroupMatchedPolicies(userGroups, domainName));

      for (Long policyId : matchedPolicies) {
         JSONObject ldapCriteriaStatus = PolicyHandler.checkPolicyLDAPCriteria(policyId, domainName, userOUDN);
         if (!ldapCriteriaStatus.optBoolean("PLDAPCriStatus") || ldapCriteriaStatus.optBoolean("status")) {
            availablePolicies.add(policyId);
         }
      }

      return availablePolicies;
   }

   private static Set<Long> getOUMatchedPolicies(String userOUDN, String domainName) {
      Set<Long> matchedPolicies = new HashSet<>();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"), "OU", 0, false));
         Join j = new Join(Table.getTable("PolicyCriteria"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         query.addJoin(j);
         query.setCriteria(crit);
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn("PolicyConfiguration", "PRIORITY", true));
         DataObject polConDO = CommonUtil.getPersistenceLite().get(query);
         DataObject polGenDO = CommonUtil.getPersistenceLite().get("SSPPolicyGeneral", (Criteria)null);
         if (!polGenDO.isEmpty()) {
            Iterator it = polConDO.getRows("PolicyCriteria");

            while (it.hasNext()) {
               Row polCriRow = (Row)it.next();
               Long policyId = (Long)polCriRow.get("POLICY_ID");
               String ou = ((String)polCriRow.get("DISTINGUISHED_NAME")).toLowerCase();
               Row polGenRow = polGenDO.getRow("SSPPolicyGeneral", new Criteria(Column.getColumn("SSPPolicyGeneral", "POLICY_ID"), policyId, 0));
               if (PolicyHandler.isUserDNPermitted(ou, userOUDN, !polGenRow.get("DONT_INHERIT_OUS").equals("1"))) {
                  matchedPolicies.add(policyId);
               }
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getOUMatchedPolicies method ::" + var13.getMessage(), (Throwable)var13);
      }

      return matchedPolicies;
   }

   private static Set<Long> getGroupMatchedPolicies(ArrayList userGroups, String domainName) {
      Set<Long> matchedPolicies = new HashSet<>();

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "DISTINGUISHED_NAME"), userGroups.toArray(new String[userGroups.size()]), 8, false));
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"), "GROUP", 0, false));
         Join j = new Join(Table.getTable("PolicyCriteria"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         SelectQuery query = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         query.setCriteria(crit);
         query.addSelectColumn(Column.getColumn("PolicyCriteria", "POLICY_ID"));
         query.addSelectColumn(Column.getColumn("PolicyCriteria", "OBJECT_GUID"));
         query.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         query.addSortColumn(new SortColumn("PolicyConfiguration", "PRIORITY", true));
         query.addJoin(j);
         DataObject dataObject = CommonUtil.getPersistenceLite().get(query);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("PolicyCriteria");

            while (it.hasNext()) {
               Row polCriRow = (Row)it.next();
               matchedPolicies.add((Long)polCriRow.get("POLICY_ID"));
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in getGroupMatchedPolicies method ::" + var9.getMessage(), (Throwable)var9);
      }

      return matchedPolicies;
   }

   public JSONObject getFeatureLicenseDetails() {
      JSONObject licenseDetails = new JSONObject();

      try {
         ResourceBundleMgr rbMgr = ResourceBundleMgr.getInstance();
         ADSSPResourceBundle adsspResourceBundle = rbMgr.getBundle(rbMgr.getLocale(rbMgr.getUserLocaleId(AuthUtil.getUserCredential().getLoginId())));
         LicenseManager licenseManager = LicenseManager.getInstance();
         if (!licenseManager.isTrial() && licenseManager.isModuleLicensed("ConditionalAccess")) {
            licenseDetails.put("SHOW_WARNING", false);
         } else {
            String licenseWarning = licenseManager.isTrial()
               ? adsspResourceBundle.getString("adssp.common.text.eval_profess")
               : adsspResourceBundle.getString("adssp.license.std.agent_logon_customization_tooltip");
            licenseDetails.put("LICENSE_WARNING", licenseWarning);
            licenseDetails.put("LICENSE_BUTTON_TEXT", adsspResourceBundle.getString("adssp.common.button.buy_now"));
            licenseDetails.put("SHOW_WARNING", true);
         }

         licenseDetails.put("LICENSE_BUTTON_LINK", "adssp.common.text.buynow_details_link");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getFeatureLicenseDetails method ::" + var6.getMessage(), (Throwable)var6);
      }

      return licenseDetails;
   }

   public boolean isPermissionCheckNeeded(HttpServletRequest request, Integer featureId, String accessURI) {
      try {
         HttpSession session = request.getSession();
         if (AuthUtil.getUserCredential() != null || session.getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
            return false;
         }

         if (accessURI.startsWith("/servlet/UpdateProductDetails") && "remove".equals(request.getParameter("UPDATE_TYPE"))) {
            return false;
         }

         String useAgent = request.getHeader(CONTEXT_HEADERS.USER_AGENT.toString());
         if (accessURI.startsWith("/RestAPI/WindowsLogonTFA") || accessURI.startsWith("/RestAPI/logonagent/mfa/preauth")) {
            return false;
         }

         if (accessURI.startsWith("/RestAPI/PasswordSelfServiceAPI")
            && (useAgent == null || useAgent.equalsIgnoreCase("PwdSyncAgent") || useAgent.equalsIgnoreCase("ADSSPClientSoftware"))) {
            return false;
         }

         if ((
               accessURI.startsWith("/RestAPI/AuthenticationAPI") && request.getParameter("operation").equalsIgnoreCase("isServerAlive")
                  || accessURI.contains("RestAPIResponse.jsp")
            )
            && useAgent == null) {
            return false;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in isPermissionCheckNeeded method ::" + var6.getMessage(), (Throwable)var6);
      }

      return true;
   }

   public boolean isFeatureLicensed(Integer featureId) {
      LicenseManager licenseManager = LicenseManager.getInstance();
      return licenseManager.isTrial() || licenseManager.isModuleLicensed("ConditionalAccess");
   }

   public void handleErrorResponse(HttpServletRequest request, HttpServletResponse response, Integer featureId, String accessURI) {
      try {
         HttpSession session = request.getSession();
         String requestID = MFAUtil.getRequestIdFromSession(session);
         if (requestID != null && accessURI.startsWith("/ServletAPI/accounts/checkStatus")) {
            MobileOneAuthHandler.deleteRequest(requestID);
         }

         request.setAttribute("javax.servlet.error.exception", new IDMException(IDMErrorCode.ACCESS_DENIED));
         ADSSPExceptionParser parser = new ADSSPExceptionParser();
         parser.service(request, response);
         request.removeAttribute("javax.servlet.error.exception");
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in handleErrorResponse method ::" + var8.getMessage(), (Throwable)var8);
      }
   }

   public ConditionalAccessRequestWrapper getRequestWrapper(HttpServletRequest req) {
      return isCustomIPBasedUrl(req) ? new CAEndPointRequestWrapper(IDMThreadLocal.getCurrentRequest()) : null;
   }

   private static boolean isCustomIPBasedUrl(HttpServletRequest req) {
      try {
         String contextPath = req.getContextPath() != null ? req.getContextPath() : "";
         String requestURI = req.getRequestURI();

         for (String url : CUSTOM_IP_BASED_URLS) {
            if (requestURI != null && (requestURI.equals(url) || requestURI.equals(contextPath + url))) {
               return true;
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in isCustomIPBasedUrl method ::" + var5.getMessage(), (Throwable)var5);
      }

      return false;
   }

   public boolean isAuthorizedForAccessDevice(JSONObject attributes) {
      try {
         JSONArray selectedDomains = new JSONArray();
         JSONArray selectedDeviceTags = attributes.getJSONObject("FACTORS").getJSONObject("2").getJSONArray("TAGS");

         for (int i = 0; i < selectedDeviceTags.length(); i++) {
            JSONObject selectedDeviceGroups = selectedDeviceTags.getJSONObject(i).optJSONObject("SELECTED_DEVICE_GROUPS");
            if (selectedDeviceGroups != null) {
               for (String key : selectedDeviceGroups.keySet()) {
                  selectedDomains.put(selectedDeviceGroups.getJSONObject(key).getString("DOMAIN_NAME"));
               }
            }
         }

         if (PrivilegeAuthorizer.isAuthorizedDomains(selectedDomains)) {
            return true;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, ":: Exception in isAuthorizedForAccessDevice method ::" + var8.getMessage(), (Throwable)var8);
      }

      return false;
   }

   private static HashMap<Integer, List<CAPFactorAnalyzerInterface>> constructFactorsMap() {
      HashMap<Integer, List<CAPFactorAnalyzerInterface>> mappedFactors = new HashMap<>();
      List<CAPFactorAnalyzerInterface> factorGroups = new ArrayList<>();
      factorGroups.add(
         (CAPFactorAnalyzerInterface)CAPUtil.getInstance(
            "com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers.CAPLoopBackAddressAnalyzer", new Class[]{Integer.class}, new Object[]{5}
         )
      );
      mappedFactors.put(5, factorGroups);
      return mappedFactors;
   }

   public static ConditionalAccessPolicy getDefaultAdminMFATrustPolicy() {
      return DEFAULT_ADMIN_MFA_TRUST_POLICY;
   }

   public static boolean isDefaultAdminMFAByPassEnabled() {
      String paramValue = ADSSPPersUtil.getSyMParameter("ADSSP_DEFAULT_ADMIN_MFA_BYPASS_ENABLED");
      boolean isMFAByPassEnabled = StrUtil.isEmpty(paramValue) ? true : Boolean.parseBoolean(paramValue);
      return isMFAByPassEnabled && IDMThreadLocal.getCurrentRequest() != null ? getDefaultAdminMFATrustPolicy().isMatches() : false;
   }

   public static void checkAndRunIPThreatAndGeoScheduler() {
      Long ipThreatAndGeoSchedulerId = SchedulerHandler.getSchedulerID("ThreatAndGeoDataUpdateSchedule");
      if (!CAPGeoLocationDataCollector.isGeoLocationEnabledForAnyPolicy()) {
         SchedulerHandler.disableScheduler(ipThreatAndGeoSchedulerId);
      } else if (SchedulerHandler.getTaskInputAdminStatus("ThreatAndGeoDataUpdateSchedule") == SchedulerHandler.ADMIN_STATUS_DISABLED) {
         SchedulerHandler.enableDisable(ipThreatAndGeoSchedulerId);
         SchedulerHandler.getInstance().removeAsyncSchedulerEntry(ipThreatAndGeoSchedulerId.toString());
         initiateUpdateTask(ipThreatAndGeoSchedulerId);
      }
   }

   public static void initiateUpdateTask(Long ipThreatAndGeoSchedulerId) {
      try {
         SchedulerHandler.getInstance().run(ipThreatAndGeoSchedulerId);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while initiating ip threat scheduler" + var2.getMessage(), (Throwable)var2);
      }
   }

   static {
      try {
         CUSTOM_IP_BASED_URLS.add("/owa/RestAPI/WindowsLogonTFA");
         CUSTOM_IP_BASED_URLS.add("/ServletAPI/mfa/radius/preauth");
         CUSTOM_IP_BASED_URLS.add("/ServletAPI/mfa/radius/auth");
         CUSTOM_IP_BASED_URLS.add("/ServletAPI/mfa/radius/authstatus");
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "IDMCAPDataProviderImpl :: CUSTOM_IP_BASED_URLS : Exception ::" + var1.getMessage(), (Throwable)var1);
      }
   }

   public static enum FEATURES {
      POLICY_ASSOCIATION,
      NTLM_AUTH,
      PRODUCT_ACCESS_RESTRICTION;
   }
}
