package com.manageengine.adssp.server.mfa.audit;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.audit.AuditOperation;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;
import ua_parser.Parser;
import ua_parser.UserAgent;

public class MFAAudit {
   private static Logger logger = Logger.getLogger(MFAAudit.class.getName());
   public static boolean isMigrationRunning = false;

   public static int getMFAAccessModeId(JSONObject requestObj) {
      try {
         String accessMode = getMFAAccessMode(requestObj);
         return getMFAAccessModeId(accessMode);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, " Exception in getMFAAccessModeId method ", (Throwable)var2);
         return 0;
      }
   }

   public static String getMFAAccessMode(JSONObject requestObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject pssProps = (JSONObject)session.getAttribute("PSS_PROPS");
      boolean isSystemMFA = MFAUtil.hasSystemMFASession(session);
      if (requestObject.optBoolean("IS_NATIVE_APP", false)) {
         return requestObject.optString("MOBILE_PROVIDER");
      } else if (requestObject.optBoolean("IS_MOBILE", false)) {
         return "MWebApp";
      } else if ("adsspnpsextension".equals(requestObject.optString("USER_AGENT"))) {
         return "RadiusApp_VPN";
      } else if (pssProps == null && !isSystemMFA) {
         return "Desktop";
      } else {
         String isGina = pssProps != null ? pssProps.optString("IS_GINA") : null;
         String userAgent = requestObject.optString("USER_AGENT", "");
         Boolean isMac = userAgent.toLowerCase().contains("macintosh");
         Boolean isLinux = userAgent.toLowerCase().contains("linux");
         if (isGina != null && (isGina.equalsIgnoreCase("yes") || isGina.equalsIgnoreCase("true")) || isSystemMFA && !MFAUtil.hasOWATFASession(session)) {
            if (isMac) {
               return "MACAgent";
            } else {
               return isLinux ? "LinuxAgent" : "WinAgent";
            }
         } else {
            return "Desktop";
         }
      }
   }

   public static int getMFAAccessModeId(String accessMode) {
      try {
         return (Integer)DBUtil.getColumnValue(
            "SSPMFAAccessMode",
            "ACCESS_MODE_ID",
            new Criteria(Column.getColumn("SSPMFAAccessMode", "ACCESS_MODE_NAME"), accessMode, 0),
            PersistenceFactory.SSPPersistenceBean.Lite
         );
      } catch (Exception var2) {
         logger.log(Level.SEVERE, " Exception in getMFAAccessModeId method ", (Throwable)var2);
         return 0;
      }
   }

   public static JSONObject getMFAAccessModeNameVSModeIdMap() {
      try {
         return DBUtil.getKeyVsValueObjectFromDB(
            "SSPMFAAccessMode", "ACCESS_MODE_NAME", "ACCESS_MODE_ID", null, DBUtil.getDataObject("SSPMFAAccessMode", (Criteria)null)
         );
      } catch (Exception var1) {
         var1.printStackTrace();
         return new JSONObject();
      }
   }

   public static JSONObject getMFAAuthNameVSAuthIdMap() {
      JSONObject mfAuthNameVsAuthId = new JSONObject();

      try {
         String tableName = "SSPAuthenticators";
         DataObject obj = DBUtil.getDataObject(tableName, null);
         Iterator it = obj.getRows(tableName);

         while (it.hasNext()) {
            Row row = (Row)it.next();
            mfAuthNameVsAuthId.put((String)row.get("AUTHENTICATOR_NAME"), (Long)row.get("AUTHENTICATOR_ID"));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return mfAuthNameVsAuthId;
   }

   public static int getMFAAccessEndPointID(JSONObject requestObject) {
      return getMFAAccessEndPointID(getMFAAccessEndPoint(requestObject));
   }

   public static String getMFAAccessEndPoint(JSONObject requestObject) {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      String endPoint = "PRODUCT";
      if ("adsspnpsextension".equals(requestObject.optString("USER_AGENT"))) {
         endPoint = "VPN";
      } else if (MFAUtil.hasSSOAPPSMFASession(IDMThreadLocal.getCurrentRequest())) {
         endPoint = "SSO_APPLICATIONS";
      } else if (MFAUtil.hasOWATFASession(session)) {
         endPoint = "OWA";
      } else if (MFAUtil.hasSystemMFASession(session)) {
         endPoint = "MACHINE";
      }

      return endPoint;
   }

   public static int getMFAAccessEndPointID(String mfaEndPoint) {
      try {
         return (Integer)DBUtil.getColumnValue(
            "SSPMFAEndpoint",
            "ENDPOINT_ID",
            new Criteria(Column.getColumn("SSPMFAEndpoint", "ENDPOINT_NAME"), mfaEndPoint, 0),
            PersistenceFactory.SSPPersistenceBean.Lite
         );
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in getMFAAccessEndpointID method ", (Throwable)var2);
         return 0;
      }
   }

   public static int getMFAAccessModuleId(String moduleName, int endPointId) {
      try {
         Criteria mfaModuleIdCrit = new Criteria(Column.getColumn("SSPMFAEndpointModule", "ENDPOINT_ID"), endPointId, 0);
         mfaModuleIdCrit = mfaModuleIdCrit.and(new Criteria(Column.getColumn("SSPMFAEndpointModule", "MODULE_NAME"), moduleName, 0));
         return (Integer)DBUtil.getColumnValue("SSPMFAEndpointModule", "MODULE_ID", mfaModuleIdCrit, PersistenceFactory.SSPPersistenceBean.Lite);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getMFAAccessModuleId method ", (Throwable)var3);
         return 0;
      }
   }

   public static int getMFAEnrollmentModuleId(String moduleName, int endPointId) {
      try {
         Criteria mfaModuleIdCrit = new Criteria(Column.getColumn("SSPMFAEnrollmentAuditModule", "ENDPOINT_ID"), endPointId, 0);
         mfaModuleIdCrit = mfaModuleIdCrit.and(new Criteria(Column.getColumn("SSPMFAEnrollmentAuditModule", "MODULE_NAME"), moduleName, 0));
         return (Integer)DBUtil.getColumnValue("SSPMFAEnrollmentAuditModule", "MODULE_ID", mfaModuleIdCrit, PersistenceFactory.SSPPersistenceBean.Lite);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getMFAEnrollmentModuleId method ", (Throwable)var3);
         return 0;
      }
   }

   public static int getMFAAuditTypeId(String auditType) {
      try {
         return (Integer)DBUtil.getColumnValue(
            "SSPMFAAuditType",
            "AUDIT_TYPE_ID",
            new Criteria(Column.getColumn("SSPMFAAuditType", "AUDIT_TYPE"), auditType, 0),
            PersistenceFactory.SSPPersistenceBean.Lite
         );
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in getMFAAuditTypeId method ", (Throwable)var2);
         return 0;
      }
   }

   public static String getCurrentMFAAuditTableName() {
      HttpSession session = IDMThreadLocal.getCurrentRequest().getSession();
      String authAuditTableName = session != null && session.getAttribute("MFA_ACCESS_AUTH_AUDIT_TABLE") != null
         ? (String)session.getAttribute("MFA_ACCESS_AUTH_AUDIT_TABLE")
         : "SSPAuthenticatorAudit";
      return "SSPAuthenticatorAudit".equalsIgnoreCase(authAuditTableName)
         ? "SSPMFAAudit"
         : "SSPMFAAudit" + authAuditTableName.substring(authAuditTableName.lastIndexOf("_"));
   }

   public static void updateMFAAccessAuditAttemptData(JSONObject requestObject, Long auditId) {
      try {
         String tableName = getCurrentMFAAuditTableName();
         int sspMfaAccessModeId = getMFAAccessModeId(requestObject);
         UpdateQuery updateQuery = new UpdateQueryImpl(tableName);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "AUDIT_ID"), auditId, 0);
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("TIME", System.currentTimeMillis());
         updateQuery.setUpdateColumn("ACCESS_MODE_ID", sspMfaAccessModeId);
         DBUtil.getPersistence().update(updateQuery);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " Exception while updateMFAAccessAuditAttemptData", (Throwable)var6);
      }
   }

   public static void updateMFAAuditIdStatus(long auditId, String tableName, int statusType, String statusMessage) {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl(tableName);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "AUDIT_ID"), auditId, 0);
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("STATUS_TYPE", statusType);
         updateQuery.setUpdateColumn("STATUS_MESSAGE", statusMessage);
         DBUtil.getPersistence().update(updateQuery);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, " Exception while updateMFAAuditIdStatus", (Throwable)var15);
      } finally {
         if (1 == statusType) {
            try {
               JSONObject auditJson = JSONUtil.getTableFirstRowASJSON(tableName, new Criteria(Column.getColumn(tableName, "AUDIT_ID"), auditId, 0));
               doLogForward(auditJson);
            } catch (Exception var14) {
               logger.log(Level.SEVERE, " Exception while get audit_id data once audit attempt has been success", (Throwable)var14);
            }
         }
      }
   }

   public static Long addMFAEnrollmentLog(
      JSONObject requestObject, EnrollmentToken enrollmentToken, String operation, String enrollmentType, Long authId, int statusType, String statusMessage
   ) {
      return addMFAEnrollmentLog(
         requestObject,
         enrollmentToken,
         operation,
         enrollmentType,
         authId,
         MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(authId)).optString("AUTHENTICATOR_DISPLAY_NAME"),
         statusType,
         statusMessage
      );
   }

   public static Long addMFAEnrollmentLog(
      JSONObject requestObject,
      EnrollmentToken enrollmentToken,
      String operation,
      String enrollmentType,
      Long authId,
      String authConfigName,
      int statusType,
      String statusMessage
   ) {
      return addMFAEnrollmentLog(
         requestObject,
         enrollmentToken.getLoginName(),
         enrollmentToken.getDomainName(),
         enrollmentToken.getLoginName(),
         enrollmentToken.getDomainName(),
         enrollmentToken.getPolicyId(),
         operation,
         enrollmentType,
         authId,
         authConfigName,
         statusType,
         statusMessage
      );
   }

   public static Long addMFAEnrollmentLog(
      JSONObject requestObject,
      String userName,
      String domainName,
      String enrolledBY,
      String enrolledByDomainName,
      Long policyId,
      String operation,
      String enrollmentType,
      Long authId,
      String authConfigName,
      int statusType,
      String statusMessage
   ) {
      Long mfaAccessAuditId = null;

      try {
         int mfaAuditTypeId = getMFAAuditTypeId(enrollmentType);
         int mfaAccessEndPointId = getMFAAccessEndPointID("PRODUCT");
         int mfaAccessModuleId = getMFAEnrollmentModuleId(operation, mfaAccessEndPointId);
         int accessModeId = getMFAAccessModeId(requestObject);
         JSONObject reqHostDetails = CommonUtil.getHostDetails(requestObject.optString("IP_ADDRESS"));
         mfaAccessAuditId = addMFAEnrollmentAudit(
            userName,
            domainName,
            enrolledBY,
            enrolledByDomainName,
            PolicyHandler.getPolicyName(policyId),
            mfaAuditTypeId,
            mfaAccessModuleId,
            accessModeId,
            authId,
            authConfigName,
            System.currentTimeMillis(),
            reqHostDetails.optString("ip"),
            reqHostDetails.optString("host"),
            requestObject.optString("USER_AGENT"),
            statusType,
            statusMessage
         );
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in addMFAEnrollmentLog method ", (Throwable)var18);
      }

      return mfaAccessAuditId;
   }

   public static void initMFAAccessAudit(JSONObject requestObject) {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String mfaAccessOperation = ((JSONObject)session.getAttribute("MFA_CLIENT_PROPS")).optString("MFA_ACCESS_MODULE_NAME");
      addMFAAccessLog(requestObject, enrollmentToken, mfaAccessOperation, 4, "adssp.report.audit.mfa_initiated");
   }

   public static void addMFAAccessLog(JSONObject requestObject, EnrollmentToken enrollmentToken, String operation, int statusType, String statusMessage) {
      addMFAAccessLog(
         requestObject, enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), enrollmentToken.getPolicyId(), operation, statusType, statusMessage
      );
   }

   public static void addMFAAccessAuthenticatorAudit(Long authenticatorId, String authConfigName, int statusType, String statusMessage) {
      logger.fine("Entering method: addMFAAccessAuthenticatorAudit");

      try {
         HttpServletRequest currentRequest = IDMThreadLocal.getCurrentRequest();
         HttpSession session = currentRequest.getSession();
         String authAuditTableName = "SSPAuthenticatorAudit";
         JSONObject currentRequestObject = new JSONObject();
         MFAUtil.parseRequest(currentRequest, currentRequestObject);
         Long mfaAccessAuditId = (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID");
         int authAccessModeId = getMFAAccessModeId(currentRequestObject);
         authAuditTableName = session.getAttribute("MFA_ACCESS_AUTH_AUDIT_TABLE") != null
            ? (String)session.getAttribute("MFA_ACCESS_AUTH_AUDIT_TABLE")
            : authAuditTableName;
         JSONObject authenticatorAuditRow = new JSONObject();
         authenticatorAuditRow.put("AUDIT_ID", mfaAccessAuditId);
         authenticatorAuditRow.put("AUTHENTICATOR_ID", authenticatorId);
         authenticatorAuditRow.put("AUTHENTICATOR_CONFIG_NAME", authConfigName);
         authenticatorAuditRow.put("TIME", System.currentTimeMillis());
         authenticatorAuditRow.put("ACCESS_MODE_ID", authAccessModeId);
         authenticatorAuditRow.put("USER_AGENT", currentRequestObject.optString("USER_AGENT", "-"));
         authenticatorAuditRow.put("STATUS_TYPE", statusType);
         authenticatorAuditRow.put("STATUS_MESSAGE", statusMessage);
         JSONObject mfaInitEventAuditData = session.getAttribute("MFA_INIT_EVENT_DATA") != null
            ? (JSONObject)session.getAttribute("MFA_INIT_EVENT_DATA")
            : new JSONObject();
         currentRequestObject.put("LOG_FORWARD_JSON", mfaInitEventAuditData);
         if (authAuditTableName.equalsIgnoreCase("SSPAuthenticatorAudit")) {
            Long auditId = addMFAAudit("SSPAuthenticatorAudit", currentRequestObject, authenticatorAuditRow, false);
            Thread auditHostThread = new MFAAudit.AddMFAAuditHostDetails(
               "SSPAuthenticatorAudit", currentRequestObject.optString("IP_ADDRESS"), auditId, authenticatorAuditRow
            );
            logger.log(Level.INFO, " MFA Authenticator audit Host details initiated with thread id: {0} ", auditHostThread.getId());
            auditHostThread.start();
         } else {
            DBUtil.addRows(authAuditTableName, new JSONArray().put(authenticatorAuditRow));
            doLogForward(com.manageengine.adssp.server.util.JSONUtil.mergeJSONObject(mfaInitEventAuditData, authenticatorAuditRow));
            logger.log(Level.INFO, "Secure link audit added successfully.");
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in addMFAAccessAuthenticatorAudit method ", (Throwable)var17);
      } finally {
         logger.fine("Exiting method: addMFAAccessAuthenticatorAudit");
      }
   }

   public static Long addMFAAudit(String auditTable, JSONObject auditRequestParams, JSONObject mfaAuditRowObject, boolean isMFAInitEvent) {
      Long auditId = null;
      HttpSession session = (HttpSession)auditRequestParams.get("SESSION");
      if (session != null && isMFAInitEvent) {
         session.setAttribute("IS_AUDIT_INITIATED", true);
      }

      try {
         mfaAuditRowObject.put("ACCESS_HOST_NAME", "-");
         mfaAuditRowObject.put("ACCESS_IP", auditRequestParams.optString("IP_ADDRESS", "-"));
         auditId = AuditOperation.getInstance(auditTable).addMFAReportsAudit(auditTable, mfaAuditRowObject);
         mfaAuditRowObject.put("AUDIT_ID", auditId);
         if (session != null && isMFAInitEvent) {
            session.setAttribute("MFA_ACCESS_AUDIT_ID", auditId);
            JSONObject mfaInitEventData = constructMFAAuditInitEventObject(mfaAuditRowObject);
            session.setAttribute("MFA_INIT_EVENT_DATA", mfaInitEventData);
         } else {
            com.manageengine.adssp.server.util.JSONUtil.mergeJSONObject(mfaAuditRowObject, auditRequestParams.optJSONObject("LOG_FORWARD_JSON"));
         }

         logger.log(Level.INFO, " MFA audit initiated successfully in table :: " + auditTable + " And created audit id :: " + auditId);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in AddMFAAudit method", (Throwable)var7);
      }

      return auditId;
   }

   public static void addMFAAccessLog(
      JSONObject requestObject, String userName, String domainName, Long policyId, String moduleName, int statusType, String statusMessage
   ) {
      try {
         int mfaAuditTypeId = getMFAAuditTypeId("Identity Verification");
         int mfaAccessEndPointId = getMFAAccessEndPointID(requestObject);
         int mfaAccessModuleId = getMFAAccessModuleId(moduleName, mfaAccessEndPointId);
         int accessModeId = getMFAAccessModeId(requestObject);
         JSONObject sspMFAAuditRowObject = getSSPMFAAuditRowObject(
            userName,
            domainName,
            PolicyHandler.getPolicyName(policyId),
            mfaAuditTypeId,
            mfaAccessModuleId,
            accessModeId,
            System.currentTimeMillis(),
            requestObject.optString("USER_AGENT"),
            statusType,
            statusMessage
         );
         Long auditId = addMFAAudit("SSPMFAAudit", requestObject, sspMFAAuditRowObject, true);
         Thread auditHostThread = new MFAAudit.AddMFAAuditHostDetails("SSPMFAAudit", requestObject.optString("IP_ADDRESS"), auditId, sspMFAAuditRowObject);
         logger.log(Level.INFO, " MFA Access audit Host details initiated with thread id: {0} ", auditHostThread.getId());
         auditHostThread.start();
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception while get MFAAccess log values in addMFAAccessLog method :: ", (Throwable)var14);
      }
   }

   public static JSONObject getSSPMFAAuditRowObject(
      String userName,
      String domainName,
      String policyName,
      int auditTypeId,
      int moduleId,
      int accessModeId,
      Long time,
      String userAgent,
      int statusType,
      String statusMessage
   ) {
      JSONObject sspMFAAuditRowObject = new JSONObject();

      try {
         sspMFAAuditRowObject.put("NAME", userName);
         sspMFAAuditRowObject.put("DOMAIN_NAME", domainName);
         sspMFAAuditRowObject.put("POLICY_NAME", policyName);
         sspMFAAuditRowObject.put("AUDIT_TYPE_ID", auditTypeId);
         sspMFAAuditRowObject.put("ENDPOINT_MODULE_ID", moduleId);
         sspMFAAuditRowObject.put("ACCESS_MODE_ID", accessModeId);
         sspMFAAuditRowObject.put("TIME", time);
         sspMFAAuditRowObject.put("USER_AGENT", userAgent);
         sspMFAAuditRowObject.put("STATUS_TYPE", statusType);
         sspMFAAuditRowObject.put("STATUS_MESSAGE", statusMessage);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, " Exception while MFA Access values DB update in addMFAAccessAudit method", (Throwable)var12);
      }

      return sspMFAAuditRowObject;
   }

   public static Long addMFAEnrollmentAudit(
      String userName,
      String domainName,
      String enrolledBy,
      String enrolledByDomainName,
      int auditTypeId,
      int moduleId,
      int accessModeId,
      Long authId,
      String authConfigName,
      Long time,
      String accessIp,
      String accessHostName,
      String userAgent,
      int statusType,
      String statusMessage
   ) {
      String policyName = CommonUtil.isADSSPDomain(domainName)
         ? PolicyHandler.getPolicyName(PolicyHandler.getTechnicianPolicyID())
         : (
            CommonUtil.isLocalUserDomain(domainName)
               ? PolicyHandler.getPolicyName(PolicyHandler.getLocalUserPolicyID())
               : PolicyHandler.getPolicyName(PolicyHandler.getPolicyId(domainName, userName))
         );
      return addMFAEnrollmentAudit(
         userName,
         domainName,
         enrolledBy,
         enrolledByDomainName,
         policyName,
         auditTypeId,
         moduleId,
         accessModeId,
         authId,
         authConfigName,
         time,
         accessIp,
         accessHostName,
         userAgent,
         "-",
         statusType,
         statusMessage
      );
   }

   public static Long addMFAEnrollmentAudit(
      String userName,
      String domainName,
      String enrolledBy,
      String enrolledByDomainName,
      String policyName,
      int auditTypeId,
      int moduleId,
      int accessModeId,
      Long authId,
      String authConfigName,
      Long time,
      String accessIp,
      String accessHostName,
      String userAgent,
      int statusType,
      String statusMessage
   ) {
      return addMFAEnrollmentAudit(
         userName,
         domainName,
         enrolledBy,
         enrolledByDomainName,
         policyName,
         auditTypeId,
         moduleId,
         accessModeId,
         authId,
         authConfigName,
         time,
         accessIp,
         accessHostName,
         userAgent,
         "-",
         statusType,
         statusMessage
      );
   }

   public static Long addMFAEnrollmentAudit(
      String userName,
      String domainName,
      String enrolledBy,
      String enrolledByDomainName,
      String policyName,
      int auditTypeId,
      int moduleId,
      int accessModeId,
      Long authId,
      String authConfigName,
      Long time,
      String accessIp,
      String accessHostName,
      String userAgent,
      String schedulerName,
      int statusType,
      String statusMessage
   ) {
      try {
         JSONObject sspMFAEnrollmentAuditRow = new JSONObject();
         sspMFAEnrollmentAuditRow.put("NAME", userName);
         sspMFAEnrollmentAuditRow.put("DOMAIN_NAME", domainName);
         sspMFAEnrollmentAuditRow.put("ENROLLED_BY", enrolledBy);
         sspMFAEnrollmentAuditRow.put("ENROLLED_BY_DOMAIN_NAME", enrolledByDomainName);
         sspMFAEnrollmentAuditRow.put("POLICY_NAME", policyName);
         sspMFAEnrollmentAuditRow.put("AUDIT_TYPE_ID", auditTypeId);
         sspMFAEnrollmentAuditRow.put("MODULE_ID", moduleId);
         sspMFAEnrollmentAuditRow.put("AUTHENTICATOR_ID", authId);
         sspMFAEnrollmentAuditRow.put("AUTHENTICATOR_CONFIG_NAME", authConfigName);
         sspMFAEnrollmentAuditRow.put("ACCESS_MODE_ID", accessModeId);
         sspMFAEnrollmentAuditRow.put("TIME", time);
         sspMFAEnrollmentAuditRow.put("ACCESS_IP", accessIp);
         sspMFAEnrollmentAuditRow.put("ACCESS_HOST_NAME", accessHostName);
         sspMFAEnrollmentAuditRow.put("USER_AGENT", userAgent);
         sspMFAEnrollmentAuditRow.put("SCHEDULE_NAME", schedulerName);
         sspMFAEnrollmentAuditRow.put("STATUS_TYPE", statusType);
         sspMFAEnrollmentAuditRow.put("STATUS_MESSAGE", statusMessage);
         Long auditId = AuditOperation.getInstance(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName())
            .addMFAReportsAudit("SSPMFAEnrollmentAudit", sspMFAEnrollmentAuditRow);
         doLogForward(sspMFAEnrollmentAuditRow);
         return auditId;
      } catch (Exception var19) {
         logger.log(Level.SEVERE, " Exception while MFA enrollment values DB update in addMFAAccessAudit method", (Throwable)var19);
         return null;
      }
   }

   public static String getAuthAuditLookupTableName(boolean isMetaTableExists, Long lastLookupTableTime) {
      String authAuditTableName = null;
      String currentLookupTableName = getLastLookupTableNameFromMetatable("SSPAuthenticatorAudit");
      Long currentLookupTime = !StringUtil.isEmpty(currentLookupTableName)
         ? Long.valueOf(currentLookupTableName.substring(currentLookupTableName.lastIndexOf("_") + 1))
         : System.currentTimeMillis();
      if (!isMetaTableExists && !StringUtil.isEmpty(currentLookupTableName)) {
         authAuditTableName = currentLookupTableName;
      } else if (StringUtil.isEmpty(currentLookupTableName)) {
         authAuditTableName = "SSPAuthenticatorAudit";
      } else if (lastLookupTableTime < currentLookupTime) {
         authAuditTableName = currentLookupTableName;
      }

      return authAuditTableName;
   }

   public static String getLastLookupTableNameFromMetatable(String tableName) {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPMETATABLE"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), tableName, 0));
         selectQuery.addSelectColumn(Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"), false));
         DataObject dataObject = DBUtil.getPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            return (String)dataObject.getFirstRow("SSPMETATABLE").get("LOOKUP_TABLENAME");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception in getLastLookupTableNameFromMetatable method ", (Throwable)var3);
      }

      return "";
   }

   public static String getSystemBasedUserAgentVal() {
      return "SystemAgent/" + System.getProperty("os.name") + " " + System.getProperty("os.version");
   }

   public static void cleanupIDVFMigrationValues() {
      try {
         if (StringUtil.isEmpty(ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE"))) {
            return;
         }

         List<String> allLookupTableNames = ReportUtil.getAllLookUpTableNames("SSPAudit");
         allLookupTableNames.add("SSPAudit");
         boolean isIDVFDataAvailable = ReportUtil.isIDVFailureReportDataAvailable(allLookupTableNames);
         logger.log(Level.INFO, "Is IDVF failure data available in any lookup table or current audit table ::" + isIDVFDataAvailable);
         if (!isIDVFDataAvailable) {
            Criteria systemParamCR = new Criteria(new Column("SystemParams", "PARAM_NAME"), "MIGRATE_IDVF_STATE", 0);
            systemParamCR = systemParamCR.or(new Criteria(new Column("SystemParams", "PARAM_NAME"), "MIGRATE_IDVF_COMPLETED_AUDIT_ID", 0));
            systemParamCR = systemParamCR.or(new Criteria(new Column("SystemParams", "PARAM_NAME"), "MIGRATE_IDVF_LAST_MIGRATED_TABLE_NAME", 0));
            DBUtil.getPersistence().delete(systemParamCR);
            logger.log(Level.INFO, "IDVF values has been successfully cleaned up.");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception while cleanupIDVFMigrationValues method", (Throwable)var3);
      }
   }

   public static synchronized MFAAuditConstants.MigrationProcessStatus startMigration() {
      if (isMigrationRunning) {
         return MFAAuditConstants.MigrationProcessStatus.STARTED;
      } else {
         MFAAudit.MigrationAction migrateIDVReportAction = new MFAAudit.MigrationAction();
         migrateIDVReportAction.start();
         return MFAAuditConstants.MigrationProcessStatus.STARTED;
      }
   }

   public static synchronized void updateMigrationStatus(boolean migrationStatus) {
      isMigrationRunning = migrationStatus;
   }

   public static boolean isMigrationRunning() {
      return isMigrationRunning;
   }

   public static ArrayList<String> getSSPAuditMigrationTableNames(long fromTime) {
      ArrayList<String> tableNames = new ArrayList<>();

      try {
         String lastMigratedTableName = ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_LAST_MIGRATED_TABLE_NAME");
         SelectQuery sspAuditSelect = ReportUtil.metaDataQuery(fromTime, System.currentTimeMillis(), "SSPAudit");
         if (!StringUtil.isEmpty(lastMigratedTableName)) {
            Long updatedTime = Long.valueOf(lastMigratedTableName.substring(lastMigratedTableName.lastIndexOf("_") + 1));
            sspAuditSelect.setCriteria(sspAuditSelect.getCriteria().and(new Criteria(Column.getColumn("SSPMETATABLE", "START_TIME"), updatedTime, 4)));
         }

         DataObject dataObject = DBUtil.getPersistence().get(sspAuditSelect);
         if (!dataObject.isEmpty()) {
            dataObject.sortRows("SSPAudit", new SortColumn[]{new SortColumn(Column.getColumn("SSPMETATABLE", "END_TIME"), true)});
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               tableNames.add((String)row.get("LOOKUP_TABLENAME"));
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception while executing getSSPAuditMigrationTableNames ", (Throwable)var8);
      }

      return tableNames;
   }

   public static void doLogForward(JSONObject mfaAuditRowObject) {
      try {
         String[] columns = JSONObject.getNames(mfaAuditRowObject);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         Parser parser = new Parser();

         for (String columnName : columns) {
            Object value = mfaAuditRowObject.opt(columnName);
            switch (columnName) {
               case "AUDIT_TYPE_ID":
                  value = DBUtil.getColumnValue(
                     "SSPMFAAuditType",
                     "AUDIT_TYPE",
                     new Criteria(Column.getColumn("SSPMFAAuditType", columnName), value, 0),
                     PersistenceFactory.SSPPersistenceBean.Cached
                  );
                  break;
               case "USER_AGENT":
                  UserAgent userAgentDetails = parser.parseUserAgent(mfaAuditRowObject.optString(columnName));
                  value = userAgentDetails.family;
                  break;
               case "ACCESS_MODE_ID":
                  value = DBUtil.getColumnValue(
                     "SSPMFAAccessMode",
                     "ACCESS_MODE_DISPLAY_NAME",
                     new Criteria(Column.getColumn("SSPMFAAccessMode", columnName), value, 0),
                     PersistenceFactory.SSPPersistenceBean.Cached
                  );
                  value = Optional.ofNullable(value).map(val -> {
                     return rb.getString(val.toString());
                  }).orElse("-");
                  break;
               case "ENDPOINT_MODULE_ID":
                  value = DBUtil.getColumnValue(
                     "SSPMFAEndpointModule",
                     "MODULE_DISPLAY_NAME",
                     new Criteria(Column.getColumn("SSPMFAEndpointModule", "MODULE_ID"), value, 0),
                     PersistenceFactory.SSPPersistenceBean.Cached
                  );
                  value = Optional.ofNullable(value).map(val -> {
                     return rb.getString(val.toString());
                  }).orElse("-");
                  break;
               case "MODULE_ID":
                  value = DBUtil.getColumnValue(
                     "SSPMFAEnrollmentAuditModule",
                     "MODULE_DISPLAY_NAME",
                     new Criteria(Column.getColumn("SSPMFAEnrollmentAuditModule", "MODULE_ID"), value, 0),
                     PersistenceFactory.SSPPersistenceBean.Cached
                  );
                  value = Optional.ofNullable(value).map(val -> {
                     return rb.getString(val.toString());
                  }).orElse("-");
                  break;
               case "STATUS_MESSAGE":
               case "AUTHENTICATOR_CONFIG_NAME":
                  value = rb.getString(mfaAuditRowObject.optString(columnName));
            }

            mfaAuditRowObject.put(columnName, value);
         }

         logger.log(Level.INFO, "MFA Audit log Forwarding.." + mfaAuditRowObject);
         LogForwarderAPI.getInstance().sendMessage(mfaAuditRowObject);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception on method :: doLogForward", (Throwable)var12);
      }
   }

   public static JSONObject constructMFAAuditInitEventObject(JSONObject mfaAuditRowObject) {
      JSONObject mfaInitEventData = new JSONObject();
      mfaInitEventData.put("POLICY_NAME", mfaAuditRowObject.optString("POLICY_NAME"));
      mfaInitEventData.put("AUDIT_TYPE_ID", mfaAuditRowObject.optInt("AUDIT_TYPE_ID"));
      mfaInitEventData.put("ENDPOINT_MODULE_ID", mfaAuditRowObject.optInt("ENDPOINT_MODULE_ID"));
      mfaInitEventData.put("DOMAIN_NAME", mfaAuditRowObject.optString("DOMAIN_NAME"));
      mfaInitEventData.put("NAME", mfaAuditRowObject.optString("NAME"));
      return mfaInitEventData;
   }

   public static void deletePreviousVPNMFAAudit(String tableName, Long mfaAccessAuditId) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
      Criteria c = new Criteria(Column.getColumn(tableName, "AUDIT_ID"), mfaAccessAuditId, 0);
      c = c.and(new Criteria(Column.getColumn(tableName, "STATUS_TYPE"), 2, 0));
      selectQuery.addSortColumn(new SortColumn(tableName, "TIME", false));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "STATUS_TYPE"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "AUTH_AUDIT_ID"));
      selectQuery.setCriteria(c);
      DataObject dataObject = DBUtil.getPersistence().get(selectQuery);
      if (!dataObject.isEmpty()) {
         dataObject.deleteRow(dataObject.getFirstRow(tableName));
         DBUtil.getPersistence().update(dataObject);
      } else {
         throw new ADSSPException("NO_ROWS_FOUND");
      }
   }

   public static class AddMFAAuditHostDetails extends Thread {
      JSONObject mfaAuditRowObject;
      Long auditId;
      String ipAddress;
      String auditTable;

      public AddMFAAuditHostDetails(String tableName, String ipAddress, Long auditId, JSONObject mfaAuditRowObject) {
         this.auditTable = tableName;
         this.ipAddress = ipAddress;
         this.mfaAuditRowObject = mfaAuditRowObject;
         this.auditId = auditId;
      }

      @Override
      public void run() {
         MFAAudit.logger.fine("Entering method: AddMFAAuditHostDetails.run");

         try {
            JSONObject requestHostDetails = CommonUtil.getHostDetails(this.ipAddress);
            Criteria crit = "SSPAuthenticatorAudit".equalsIgnoreCase(this.auditTable)
               ? new Criteria(Column.getColumn(this.auditTable, "AUTH_AUDIT_ID"), this.auditId, 0)
               : new Criteria(Column.getColumn(this.auditTable, "AUDIT_ID"), this.auditId, 0);
            DataObject dataObject = DBUtil.getDataObject(this.auditTable, crit);
            if (!dataObject.isEmpty()) {
               Row matchedFirstRow = dataObject.getFirstRow(this.auditTable);
               matchedFirstRow.set("ACCESS_HOST_NAME", requestHostDetails.optString("host"));
               matchedFirstRow.set("ACCESS_IP", requestHostDetails.optString("ip"));
               dataObject.updateRow(matchedFirstRow);
               DBUtil.getPersistence().update(dataObject);
               this.mfaAuditRowObject.put("ACCESS_HOST_NAME", requestHostDetails.optString("host"));
               this.mfaAuditRowObject.put("ACCESS_IP", requestHostDetails.optString("ip"));
            }

            MFAAudit.doLogForward(this.mfaAuditRowObject);
            MFAAudit.logger
               .log(
                  Level.INFO, " MFA audit hostName updated initiated successfully in table :: " + this.auditTable + " And updated audit id :: " + this.auditId
               );
         } catch (Exception var8) {
            MFAAudit.logger.log(Level.SEVERE, "Exception in AddMFAAuditHostDetails Thread class", (Throwable)var8);
         } finally {
            MFAAudit.logger.fine("Exiting method: AddMFAAuditHostDetails.run");
         }
      }
   }

   static class MigrationAction extends Thread {
      @Override
      public void run() {
         ADSSPPersUtil.updateSyMParameter("MIGRATE_IDVF_STATE", MFAAuditConstants.MigrationProcessStatus.STARTED.getStatusMessage());
         MFAAudit.updateMigrationStatus(true);
         Connection connection = null;
         DataSet dataSet = null;

         try {
            String[] IDENTITY_VERIFICATION_FAILURES_TYPES = new String[]{
               "audit.action.security_ques",
               "audit.action.verification_code",
               "audit.action.authenticator_code",
               "audit.action.ms_authenticator_code",
               "audit.action.rsa_authentication",
               "audit.action.radius_authentication",
               "audit.action.mobile_app_auth.push",
               "audit.action.mobile_app_auth.finger_print",
               "audit.action.mobile_app_auth.qr_code",
               "audit.action.mobile_app_auth.totp",
               "audit.action.saml_idp_authentication",
               "audit.action.ad_security_ques",
               "audit.action.yk_authenticator_code",
               "audit.action.zoho_one_authenticator_code",
               "audit.action.fido_auth"
            };
            JSONObject sspAuditAMVsIDMFAuditAM = new JSONObject(
               "{'WebPage':'Desktop', 'MAC':'MACAgent', 'Linux':'LinuxAgent', 'GINA':'WinAgent', 'MApp':'MWebApp', 'NApp_Android':'NApp_Android', 'NApp_IOS':'NApp_IOS', 'RadiusApp_VPN':'RadiusApp_VPN'}"
            );
            JSONObject accessModeNameVsModeIdMap = MFAAudit.getMFAAccessModeNameVSModeIdMap();
            JSONObject idvAuthTypeVsAuthId = new JSONObject(
               "{'audit.action.security_ques':'1','audit.action.verification_code':'2','audit.action.authenticator_code':'13','audit.action.ms_authenticator_code':'14','audit.action.rsa_authentication':'5','audit.action.radius_authentication':'6','audit.action.mobile_app_auth.push':'7','audit.action.mobile_app_auth.finger_print':'8','audit.action.mobile_app_auth.qr_code':'9','audit.action.mobile_app_auth.totp':'10','audit.action.saml_idp_authentication':'11','audit.action.ad_security_ques':'12','audit.action.yk_authenticator_code':'15','audit.action.zoho_one_authenticator_code':'16', 'audit.action.fido_auth':'20'}"
            );
            JSONObject authDetails = MFAConfigurationHandler.getAuthenticatorDetails();
            Long lastUpdatedAuditId = Long.parseLong(ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_COMPLETED_AUDIT_ID"));
            Calendar calendar = Calendar.getInstance();
            calendar.setTimeInMillis(System.currentTimeMillis());
            calendar.add(2, -3);
            long fromTime = calendar.getTimeInMillis();
            ArrayList<String> auditTableNames = MFAAudit.getSSPAuditMigrationTableNames(fromTime);
            auditTableNames.add("SSPAudit");

            for (int i = 0; i < auditTableNames.size(); i++) {
               try {
                  String tableName = auditTableNames.get(i);
                  RelationalAPI relApi = RelationalAPI.getInstance();
                  connection = relApi.getConnection();
                  SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(tableName));
                  sq.addJoin(new Join(tableName, "AaaLogin", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
                  int totalRecords = DBUtil.getCount(sq);
                  sq.removeSelectColumn(0);
                  sq.addSelectColumn(Column.getColumn(tableName, "*"));
                  sq.addSelectColumn(Column.getColumn("AaaLogin", "*"));
                  sq.addSortColumn(new SortColumn(Column.getColumn(tableName, "AUDIT_ID"), true));
                  Criteria cr = new Criteria(new Column(tableName, "TYPE"), IDENTITY_VERIFICATION_FAILURES_TYPES, 8);
                  cr = cr.and(new Criteria(new Column(tableName, "STATUS"), 0, 0));
                  cr = cr.and(new Criteria(new Column(tableName, "AUDIT_ID"), lastUpdatedAuditId, 5));
                  cr = cr.and(new Criteria(new Column(tableName, "TIME"), fromTime, 4));
                  sq.setCriteria(cr);
                  int failureAuditTypeId = MFAAudit.getMFAAuditTypeId("Identity Verification");
                  int defaultEndpointModuleId = MFAAudit.getMFAAccessModuleId("DEFAULT_MODULE", MFAAudit.getMFAAccessEndPointID("PRODUCT"));
                  String sspMFAAuditTableName = "SSPMFAAudit";
                  String sspAuthenticatorAuditTableName = "SSPAuthenticatorAudit";
                  DataObject sspAuditWriteObject = DBUtil.getPersistence().constructDataObject();
                  Long count = 0L;
                  Long idvAuditId = 0L;
                  MFAAudit.logger
                     .log(
                        Level.INFO,
                        "Current audit table in Migration process is::  " + tableName + " Migration process stared  With count of :: " + totalRecords
                     );
                  dataSet = relApi.executeQuery(sq, connection);

                  while (dataSet.next()) {
                     idvAuditId = dataSet.getAsLong("AUDIT_ID");
                     String auditType = dataSet.getString("TYPE");
                     String accessMode = dataSet.getString("ACCESS_MODE");
                     Long time = dataSet.getLong("TIME");
                     String hostName = dataSet.getString("HOST");
                     String ip = dataSet.getString("IP");
                     String errorMessage = dataSet.getString("ERROR_MESSAGE");
                     accessMode = !StringUtil.isEmpty(accessMode) ? accessMode : "WebPage";
                     auditType = !StringUtil.isEmpty(auditType) ? auditType : "-";
                     if (!sspAuditAMVsIDMFAuditAM.has(accessMode) || !idvAuthTypeVsAuthId.has(auditType)) {
                        MFAAudit.logger
                           .log(
                              Level.INFO,
                              "MFA Audit - Migration from SSPAudit to SSPMFAAudit - unsupported access mode or authenticator - accessMode:  "
                                 + accessMode
                                 + " Audit Type ::"
                                 + auditType
                           );
                     }

                     long accessModeId = accessModeNameVsModeIdMap.has(sspAuditAMVsIDMFAuditAM.optString(accessMode))
                        ? accessModeNameVsModeIdMap.optLong(sspAuditAMVsIDMFAuditAM.optString(accessMode))
                        : -1L;
                     long authenticatorId = idvAuthTypeVsAuthId.optLong(auditType);
                     String authenticatorConfigName = authDetails.optJSONObject(idvAuthTypeVsAuthId.optString(auditType))
                        .optString("AUTHENTICATOR_DISPLAY_NAME");
                     if (count % 10000L == 0L && AuditOperation.getInstance(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName()).checkForBackUp()) {
                        try {
                           MFAAudit.logger.log(Level.INFO, "Table rotation operation going to run in MigrationAction Thread.");
                           AuditOperation.getInstance(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName())
                              .checkAndRotateTable(System.currentTimeMillis());
                           MFAAudit.logger.log(Level.INFO, "Table rotation operation Done.");
                        } catch (Exception var46) {
                           MFAAudit.logger.log(Level.SEVERE, "Exception while Table rotation ", (Throwable)var46);
                        }
                     }

                     if (accessModeId != -1L && authenticatorId != -1L && time != null && ip != null && hostName != null) {
                        Row sspMFAAuditRow = new Row(sspMFAAuditTableName);
                        sspMFAAuditRow.set("NAME", dataSet.getAsString("NAME"));
                        sspMFAAuditRow.set("DOMAIN_NAME", dataSet.getString("DOMAINNAME"));
                        sspMFAAuditRow.set("POLICY_NAME", "-");
                        sspMFAAuditRow.set("AUDIT_TYPE_ID", failureAuditTypeId);
                        sspMFAAuditRow.set("ENDPOINT_MODULE_ID", defaultEndpointModuleId);
                        sspMFAAuditRow.set("ACCESS_MODE_ID", accessModeId);
                        sspMFAAuditRow.set("TIME", time);
                        sspMFAAuditRow.set("ACCESS_IP", ip);
                        sspMFAAuditRow.set("ACCESS_HOST_NAME", hostName);
                        sspMFAAuditRow.set("USER_AGENT", "-");
                        sspMFAAuditRow.set("STATUS_TYPE", 0);
                        sspMFAAuditRow.set("STATUS_MESSAGE", StringUtil.isEmpty(errorMessage) ? "adssp.common.text.failure" : errorMessage);
                        sspAuditWriteObject.addRow(sspMFAAuditRow);
                        Row sspAuthenticatorAuditRow = new Row(sspAuthenticatorAuditTableName);
                        sspAuthenticatorAuditRow.set("AUDIT_ID", sspMFAAuditRow.get("AUDIT_ID"));
                        sspAuthenticatorAuditRow.set("AUTHENTICATOR_ID", authenticatorId);
                        sspAuthenticatorAuditRow.set("AUTHENTICATOR_CONFIG_NAME", authenticatorConfigName);
                        sspAuthenticatorAuditRow.set("TIME", time);
                        sspAuthenticatorAuditRow.set("ACCESS_MODE_ID", accessModeId);
                        sspAuthenticatorAuditRow.set("ACCESS_IP", ip);
                        sspAuthenticatorAuditRow.set("ACCESS_HOST_NAME", hostName);
                        sspAuthenticatorAuditRow.set("USER_AGENT", "-");
                        sspAuthenticatorAuditRow.set("STATUS_TYPE", 0);
                        sspAuthenticatorAuditRow.set("STATUS_MESSAGE", errorMessage);
                        sspAuditWriteObject.addRow(sspAuthenticatorAuditRow);
                        count = count + 1L;
                        if (count % 1000L == 0L) {
                           DBUtil.getPersistence().update(sspAuditWriteObject);
                           ADSSPPersUtil.updateSyMParameter("MIGRATE_IDVF_COMPLETED_AUDIT_ID", String.valueOf(idvAuditId));
                           sspAuditWriteObject = DBUtil.getPersistence().constructDataObject();
                        }
                     } else {
                        MFAAudit.logger
                           .log(
                              Level.INFO,
                              "MFA Audit - Migration from SSPAudit to SSPMFAAudit - some of the data is missing in SSPAudit for migration  - Access Mode Name :: "
                                 + accessMode
                                 + " Authenticator id : "
                                 + authenticatorId
                                 + " IP :: "
                                 + ip
                                 + " Host name ::"
                                 + hostName
                           );
                     }
                  }

                  if (count % 1000L != 0L) {
                     DBUtil.getPersistence().update(sspAuditWriteObject);
                     ADSSPPersUtil.updateSyMParameter("MIGRATE_IDVF_COMPLETED_AUDIT_ID", String.valueOf(idvAuditId));
                  }

                  if (!"SSPAudit".equalsIgnoreCase(tableName)) {
                     ADSSPPersUtil.updateSyMParameter("MIGRATE_IDVF_LAST_MIGRATED_TABLE_NAME", tableName);
                  }
               } catch (Exception var47) {
                  MFAAudit.logger.log(Level.SEVERE, "Exception while migrating table name ::" + auditTableNames.get(i), (Throwable)var47);
               }
            }

            ADSSPPersUtil.updateSyMParameter("MIGRATE_IDVF_STATE", MFAAuditConstants.MigrationProcessStatus.COMPLETED.getStatusMessage());
            MFAAudit.logger.log(Level.INFO, " Migration flags are deleted successfully");
         } catch (Exception var48) {
            MFAAudit.updateMigrationStatus(false);
            MFAAudit.logger.log(Level.SEVERE, "Exception while migrating SSPAudit Table data", (Throwable)var48);
            throw new RuntimeException(var48);
         } finally {
            CommonUtil.closeResources(dataSet, connection);
            MFAAudit.updateMigrationStatus(false);
         }

         MFAAudit.logger.log(Level.INFO, "Migration process ended " + System.currentTimeMillis());
         MFAAudit.logger.log(Level.INFO, "MFA Audit - Migration from SSPAudit to SSPMFAAudit Ends");
      }
   }
}
