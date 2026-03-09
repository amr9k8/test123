package com.manageengine.adssp.server.selfservice.provision;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UnionQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMAppUser;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMHandler;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMConstants.ProvisioningStatus;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMHandler.SCIM_OPERATION;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMUtils.ErrorRemarks;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class UserProvisioningHandler {
   private static Logger logger = Logger.getLogger(UserProvisioningHandler.class.getName());
   private static final String SCIM_AUDIT_TABLE = "SSPAppUserProvisionDetails";
   private static final String PROVISIONING_RETRY_LIMIT = "USER_PROVISIONING_RETRY_LIMIT";
   private static final String USER_PROVISIONING_RETRY_LIMIT_TIME_FRAME = "USER_PROVISIONING_RETRY_LIMIT_TIME_FRAME";
   private static int maxRetryLimit;
   private static long retryTimeFrame;

   public static void initiateUserProvisioning(
      HttpServletRequest request, Long appConfigId, Long loginId, Long policyId, String loginName, String domainName, boolean isUserProvisionedCheckNeeded
   ) {
      try {
         JSONObject scimDetails = IDMAppHandler.getConfigProps(appConfigId);
         Boolean isEnabled = Boolean.parseBoolean(scimDetails.optString("IS_SCIM_ENABLED", "false"));
         Boolean isVerified = Boolean.parseBoolean(scimDetails.optString("IS_SCIM_VERIFIED", "false"));
         if (isEnabled && isVerified && (!isUserProvisionedCheckNeeded || !IDMSCIMHandler.isUserProvisionedForApp(appConfigId, loginId))) {
            doUserProvisioning(request, appConfigId, loginId, policyId, loginName, domainName, scimDetails);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in initiateUserProvisioning method" + var10.getMessage(), (Throwable)var10);
      }
   }

   public static void doUserProvisioning(
      HttpServletRequest request, Long appConfigId, Long loginId, Long policyId, String loginName, String domainName, JSONObject scimDetails
   ) {
      try {
         if (!isProvisioningRetryLimitReached(appConfigId, loginName, domainName)) {
            if (!isProvisioningLicenseLimitReached(appConfigId, scimDetails.optLong("MAX_LICENSE_COUNT", -1L))) {
               JSONObject userProps = fillUserProvisioningProps(appConfigId, loginId, loginName);
               IDMSCIMAppUser provisionedUser = IDMSCIMHandler.handleCreateUser(appConfigId, scimDetails, userProps);
               JSONObject statusProps = new JSONObject();
               statusProps.put(
                  "IS_SUCCESS",
                  provisionedUser.getProvisioningStatus() == ProvisioningStatus.SUCCESS
                     || provisionedUser.getProvisioningStatus() == ProvisioningStatus.USER_EXISTS
               );
               statusProps.put("STATUS", provisionedUser.getProvisioningRemarks());
               auditProvisioningOperation(request, appConfigId, loginId, loginName, domainName, policyId, statusProps);
            } else {
               JSONObject statusProps = new JSONObject();
               statusProps.put("IS_SUCCESS", false);
               statusProps.put("STATUS", ErrorRemarks.SCIM_MAX_LICENSE_REACHED.getRemarks());
               auditProvisioningOperation(request, appConfigId, loginId, loginName, domainName, policyId, statusProps);
            }
         } else {
            JSONObject statusProps = new JSONObject();
            statusProps.put("IS_SUCCESS", false);
            statusProps.put("STATUS", ErrorRemarks.SCIM_USER_RETRY_LIMIT_REACHED.getRemarks());
            auditProvisioningOperation(request, appConfigId, loginId, loginName, domainName, policyId, statusProps);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in doUserProvisioning method" + var10.getMessage(), (Throwable)var10);
      }
   }

   public static void handleBulkUserProvisioning(HttpServletRequest request, JSONArray mappedAppList, Long loginId, Long policyId) {
      ExecutorService executors = Executors.newFixedThreadPool(5);

      try {
         ArrayList<Future<JSONObject>> futureArrayList = new ArrayList<>();
         Properties userProps = ADAuthHandler.getLoginUserDetails(loginId);
         String loginName = userProps.getProperty("LOGIN_NAME");
         String domainName = userProps.getProperty("LOGIN_DOMAIN_NAME");
         ArrayList<Long> userProvisionedConfigIds = IDMSCIMHandler.getProvisionedConfigIdsForUser(loginId);

         for (int index = 0; index < mappedAppList.length(); index++) {
            JSONObject mappedAppObject = mappedAppList.getJSONObject(index);
            Long appConfigId = mappedAppObject.optLong("APP_CONFIG_ID");
            if (mappedAppObject.optBoolean("IS_SCIM_ENABLED") && !userProvisionedConfigIds.contains(appConfigId)) {
               Future<JSONObject> future = executors.submit(
                  new UserProvisioningHandler.UserProvisioningAction(request, appConfigId, loginId, policyId, loginName, domainName)
               );
               futureArrayList.add(future);
            }
         }

         for (Future future : futureArrayList) {
            JSONObject result = (JSONObject)future.get();
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in handleBulkUserProvisioning method " + var17.getMessage(), (Throwable)var17);
      } finally {
         executors.shutdown();
      }
   }

   public static JSONObject fillUserProvisioningProps(Long appConfigId, Long loginId, String loginName) {
      JSONObject userProps = new JSONObject();

      try {
         JSONObject userValues = new JSONObject();
         userValues.put("LOGIN_ID", loginId);
         userValues.put("LOGIN_NAME", loginName);
         IDMAPIFactory.getInstance();
         userValues.put("DIRECTORY_TYPE_ID", IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId());
         userValues.put("DIRECTORY_ID", -1L);
         userProps.put("USER_ID", loginId);
         IDMSCIMHandler.fillSCIMUserProvisioning(appConfigId, userValues, userProps);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in fillUserProvisioningProps method" + var5.getMessage(), (Throwable)var5);
      }

      return userProps;
   }

   public static void auditProvisioningOperation(
      HttpServletRequest request, Long appConfigId, Long loginId, String loginName, String domainName, Long policyId, JSONObject statusProps
   ) {
      try {
         JSONObject hostDetails = CommonUtil.getHostDetails(CommonUtil.getIPAddress(request));
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("SSPAppUserProvisionDetails");
         row.set("APP_CONFIG_ID", appConfigId);
         row.set("APPLICATION_NAME", IDMAppHandler.getAppConfigProperty(appConfigId, "APPLICATION_NAME"));
         row.set("POLICY_ID", policyId);
         row.set("POLICY_NAME", PolicyHandler.getPolicyName(policyId));
         row.set("LOGIN_ID", loginId);
         row.set("LOGIN_NAME", loginName);
         row.set("DOMAIN_NAME", domainName);
         row.set("IS_SUCCESS", statusProps.optBoolean("IS_SUCCESS"));
         row.set("STATUS", statusProps.optString("STATUS"));
         row.set("TIMESTAMP", System.currentTimeMillis());
         row.set("PROVISION_OPERATION", SCIM_OPERATION.CREATE_USER);
         row.set("ACCESS_MODE", CommonUtil.getSSPAccessMode(request));
         row.set("IP", hostDetails.optString("ip"));
         row.set("HOST", hostDetails.optString("host"));
         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Error while adding audit in auditSCIMOperation method: " + var10.getMessage(), (Throwable)var10);
      }
   }

   public static boolean isProvisioningLicenseLimitReached(Long appConfigId, Long maxLicenseCount) {
      return maxLicenseCount == -1L ? false : IDMSCIMHandler.getProvisionedUsersCount(appConfigId) >= maxLicenseCount;
   }

   public static boolean isProvisioningRetryLimitReached(Long appConfigId, String loginName, String domainName) {
      maxRetryLimit = Integer.parseInt(ADSSPPersUtil.getSyMParameter("USER_PROVISIONING_RETRY_LIMIT"));
      if (maxRetryLimit == -1) {
         return false;
      } else {
         int failedCount = 0;
         retryTimeFrame = Long.parseLong(ADSSPPersUtil.getSyMParameter("USER_PROVISIONING_RETRY_LIMIT_TIME_FRAME"));
         Long toTime = System.currentTimeMillis();
         Long fromTime = toTime - retryTimeFrame * 60L * 1000L;

         try {
            UnionQuery unionQuery = null;
            SelectQuery baseTableSQ = (SelectQuery)getRetryLimitReachedSubQuery(
               "SSPAppUserProvisionDetails", fromTime, toTime, appConfigId, loginName, domainName
            );
            failedCount += QueryUtil.getQueryResultCount(baseTableSQ);
            Query query = baseTableSQ;
            DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPAppUserProvisionDetails"));
            if (!dataObject.isEmpty()) {
               Iterator itr = dataObject.getRows("SSPMETATABLE");

               while (itr.hasNext()) {
                  Row row = (Row)itr.next();
                  String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                     Query lookUpTableSQ = getRetryLimitReachedSubQuery(lookUpTableName, fromTime, toTime, appConfigId, loginName, domainName);
                     failedCount += QueryUtil.getQueryResultCount((SelectQuery)lookUpTableSQ);
                     UnionQuery var15 = new UnionQueryImpl(query, lookUpTableSQ, true);
                     query = var15;
                  }
               }
            }
         } catch (Exception var14) {
            logger.log(Level.SEVERE, "Exception in isProvisioningRetryLimitReached method: " + var14.getMessage(), (Throwable)var14);
         }

         return failedCount >= maxRetryLimit;
      }
   }

   public static Query getRetryLimitReachedSubQuery(String tableName, Long fromTime, Long toTime, Long appConfigId, String loginName, String domainName) {
      Criteria retryLimitCriteria = new Criteria(Column.getColumn(tableName, "APP_CONFIG_ID"), appConfigId, 0);
      retryLimitCriteria = retryLimitCriteria.and(new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0));
      retryLimitCriteria = retryLimitCriteria.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
      retryLimitCriteria = retryLimitCriteria.and(new Criteria(Column.getColumn(tableName, "PROVISION_OPERATION"), SCIM_OPERATION.CREATE_USER, 0));
      retryLimitCriteria = retryLimitCriteria.and(new Criteria(Column.getColumn(tableName, "IS_SUCCESS"), false, 0));
      retryLimitCriteria = retryLimitCriteria.and(
         new Criteria(Column.getColumn(tableName, "STATUS"), ErrorRemarks.SCIM_USER_RETRY_LIMIT_REACHED.getRemarks(), 1)
      );
      retryLimitCriteria = retryLimitCriteria.and(new Criteria(Column.getColumn(tableName, "TIMESTAMP"), new Long[]{fromTime, toTime}, 14));
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
      selectQuery.setCriteria(retryLimitCriteria);
      selectQuery.addSelectColumn(Column.getColumn(tableName, "LOGIN_NAME"));
      return selectQuery;
   }

   static class UserProvisioningAction implements Callable<JSONObject> {
      private HttpServletRequest request;
      private long appConfigId;
      private long loginId;
      private long policyId;
      private String loginName;
      private String domainName;

      public UserProvisioningAction(HttpServletRequest request, long appConfigId, long loginId, long policyId, String loginName, String domainName) {
         this.request = request;
         this.appConfigId = appConfigId;
         this.loginId = loginId;
         this.policyId = policyId;
         this.loginName = loginName;
         this.domainName = domainName;
      }

      public JSONObject call() {
         UserProvisioningHandler.initiateUserProvisioning(this.request, this.appConfigId, this.loginId, this.policyId, this.loginName, this.domainName, false);
         return new JSONObject().put("STATUS", "SUCCESS");
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object call() throws Exception {
         return this.call();
      }
   }
}
