package com.manageengine.adssp.server.mfa.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class EnrollmentSyncUpdate implements Runnable {
   private static volatile EnrollmentSyncUpdate instance = null;
   private static Logger logger = Logger.getLogger(EnrollmentSyncUpdate.class.getName());
   private static final Integer USER_LIMIT = 300;
   private Long successCount = new Long(0L);
   private Long failCount = new Long(0L);
   private HashMap<String, Boolean> policyVsHardwareToken = new HashMap<>();
   private JSONObject policyVsEnrollmentModule = new JSONObject();
   private Set<Long> configList = null;
   private JSONArray domainsList = null;
   private Long authId = null;
   public static final String SSPUSER_ENROLLMENT_UPDATE_BUFFER_TABLE = "SSPUserEnrollmentUpdateBuffer";

   public EnrollmentSyncUpdate(Set<Long> configList, JSONArray domainsList, Long authId) {
      this.configList = configList;
      this.domainsList = domainsList;
      this.authId = authId;
   }

   @Override
   public void run() {
      Connection connection = null;
      synchronized (this) {
         try {
            this.domainsList.put("ADSelfService Plus Authentication");

            for (int j = 0; j < this.domainsList.length(); j++) {
               String domainName = this.domainsList.getString(j);
               if (!domainName.equals("ADSelfService Plus Authentication") && !ADHandler.CheckServerStatus(domainName, TechnicianUtil.getDefaultAdminLoginId())
                  )
                {
                  logger.log(Level.INFO, "Skipping the domain: " + domainName + " because the domain is unreachable");
               } else {
                  SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
                  sq.addSelectColumn(new Column("AaaLogin", "LOGIN_ID").count());
                  Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
                  Join roleJoin = new Join(
                     Table.getTable("AaaLogin"), Table.getTable("SSPUserEnrollmentUpdateBuffer"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2
                  );
                  sq.setCriteria(criteria);
                  sq.addJoin(roleJoin);
                  if (this.configList != null) {
                     Criteria enrollmentCriteria = new Criteria(
                        Column.getColumn("SSPUserEnrollmentUpdateBuffer", "AUTH_CONFIG_ID"), this.configList.toArray(), 8
                     );
                     sq.setCriteria(sq.getCriteria().and(enrollmentCriteria));
                  }

                  if (this.authId != null) {
                     Criteria authIDCriteria = new Criteria(Column.getColumn("SSPUserEnrollmentUpdateBuffer", "AUTHENTICATOR_ID"), this.authId, 0);
                     sq.setCriteria(sq.getCriteria().and(authIDCriteria));
                  }

                  Integer totalUserCount = DBUtil.getCount(sq);
                  logger.log(Level.INFO, "Total users of '" + domainName + "' Domain: " + totalUserCount + "Users");
                  Integer noOfBatches = (int)Math.ceil((double)totalUserCount.intValue() / USER_LIMIT.intValue());
                  SelectQuery query = new SelectQueryImpl(new Table("AaaLogin"));
                  query.addSelectColumn(new Column("AaaLogin", "LOGIN_ID"));
                  query.addSelectColumn(new Column("AaaLogin", "NAME"));
                  query.addSelectColumn(new Column("AaaLogin", "DOMAINNAME"));
                  query.addSortColumn(new SortColumn(new Column("AaaLogin", "LOGIN_ID"), true));
                  query.setCriteria(criteria);
                  query.addJoin(roleJoin);
                  if (this.configList != null) {
                     Criteria enrollmentCriteria = new Criteria(
                        Column.getColumn("SSPUserEnrollmentUpdateBuffer", "AUTH_CONFIG_ID"), this.configList.toArray(), 8
                     );
                     query.setCriteria(query.getCriteria().and(enrollmentCriteria));
                  }

                  if (this.authId != null) {
                     Criteria authIDCriteria = new Criteria(Column.getColumn("SSPUserEnrollmentUpdateBuffer", "AUTHENTICATOR_ID"), this.authId, 0);
                     query.setCriteria(query.getCriteria().and(authIDCriteria));
                  }

                  Integer startIndex = 1;

                  for (int i = 1; i <= noOfBatches; i++) {
                     Integer noOfObj = startIndex + USER_LIMIT - 1 < totalUserCount ? USER_LIMIT : totalUserCount - startIndex + 1;

                     try {
                        query.setRange(new Range(startIndex, noOfObj));
                        RelationalAPI relationalAPI = RelationalAPI.getInstance();
                        connection = relationalAPI.getConnection();
                        DataSet dataSet = relationalAPI.executeQuery(query, connection);
                        JSONArray batchValues = new JSONArray();
                        String[] loginNames = new String[noOfObj];

                        for (int index = 0; dataSet.next(); index++) {
                           JSONObject userDetails = new JSONObject();
                           userDetails.put("NAME", dataSet.getAsString("NAME"));
                           userDetails.put("LOGIN_ID", dataSet.getAsString("LOGIN_ID"));
                           batchValues.put(userDetails);
                           loginNames[index] = dataSet.getAsString("NAME");
                        }

                        DBUtil.closeQuietly(null, dataSet);
                        IDMThreadLocal.clean();
                        this.EnrollSyncAction(batchValues, domainName, loginNames);
                     } catch (Exception var31) {
                        logger.log(Level.INFO, "::Exception message:: " + var31.getMessage(), (Throwable)var31);
                     }

                     startIndex = startIndex + noOfObj;
                  }
               }
            }
         } catch (Exception var32) {
            logger.log(Level.INFO, "::Exception message:: " + var32.getMessage(), (Throwable)var32);
         } finally {
            try {
               DBUtil.delete(
                  "SSPUserEnrollmentUpdateBuffer",
                  new String[]{"AUTH_CONFIG_ID", "AUTHENTICATOR_ID"},
                  new Object[]{this.configList.toArray(), this.authId},
                  new int[]{8, 0},
                  new boolean[]{true}
               );
            } catch (Exception var30) {
               logger.log(Level.INFO, "Exception occured when deleting Rows in SSPUserEnrollmentUpdateBuffer: ", (Throwable)var30);
            }

            DBUtil.closeQuietly(connection, (DataSet)null);
            logger.log(
               Level.INFO,
               "The EnrollmentSyncUpdate thread successfully synchronized data for "
                  + this.successCount
                  + " users, encountering "
                  + this.failCount
                  + " failures."
            );
         }
      }
   }

   public synchronized void EnrollSyncAction(JSONArray batchValues, String domainName, String[] loginNameList) {
      try {
         String loginName = "";
         JSONObject usersEnrollmentDetails = new JSONObject();
         ArrayList batchUsers = new ArrayList();
         Boolean isTechnicianDomain = domainName.equals("ADSelfService Plus Authentication");
         HashMap<String, JSONObject> usersPolicyDetails = new HashMap<>();
         if (!isTechnicianDomain) {
            usersPolicyDetails = PolicyHandler.checkUsersPermission(domainName, loginNameList, new String[]{"objectGUID"});
         }

         for (int i = 0; i < batchValues.length(); i++) {
            try {
               loginName = loginNameList[i];
               new JSONObject();
               String policyId = "";
               JSONObject requestObject = new JSONObject();
               JSONObject userDetails = batchValues.getJSONObject(i);
               JSONObject enrollmentTokenDetails = new JSONObject();
               if (!isTechnicianDomain) {
                  JSONObject e = usersPolicyDetails.get(loginName);
                  requestObject.put("objectGUID", e.optString("objectGUID"));
                  policyId = e.optString("policyId");
               } else {
                  policyId = PolicyHandler.getTechnicianPolicyID().toString();
               }

               Long loginId = userDetails.optLong("LOGIN_ID");
               if (policyId != null && !policyId.isEmpty()) {
                  if (!this.policyVsHardwareToken.containsKey(policyId)) {
                     this.policyVsHardwareToken.put(policyId, TOTPUtil.isHardwareToken(Long.valueOf(policyId)));
                  }

                  if (this.policyVsEnrollmentModule.has(policyId)) {
                     requestObject.put("ENROLL_MODULES", this.policyVsEnrollmentModule.optJSONArray(policyId));
                  }

                  requestObject.put("HAS_HARDWARE_TOKEN", this.policyVsHardwareToken.get(policyId));
                  requestObject.put("IS_ENROLLMENT_UPDATE_SCHEDULE", true);
                  EnrollmentToken enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(
                     loginId, loginName, domainName, Long.valueOf(policyId), requestObject
                  );
                  if (enrollmentToken != null) {
                     enrollmentTokenDetails.put("ENROLLMENT_TYPE", enrollmentToken.getEnrollmentType())
                        .put("IS_ENROLLED", enrollmentToken.isEnrolled())
                        .put("TOKEN_GENERATED_TIME", System.currentTimeMillis());
                     usersEnrollmentDetails.put(String.valueOf(loginId), enrollmentTokenDetails);
                     if (!this.policyVsEnrollmentModule.has(policyId)) {
                        this.policyVsEnrollmentModule.put(policyId, requestObject.optJSONArray("ENROLL_MODULES"));
                     }

                     batchUsers.add(loginId);
                  }

                  Long var26 = this.successCount;
                  Long var18 = this.successCount = this.successCount + 1L;
               } else {
                  Long enrollmentToken = this.failCount;
                  Long var17 = this.failCount = this.failCount + 1L;
               }

               usersPolicyDetails.remove(loginName);
            } catch (Exception var19) {
               logger.log(Level.INFO, "Exception occurred while updating enrollment status ::Exception message::" + var19.getMessage(), (Throwable)var19);
               Long policyIdx = this.failCount;
               Long requestObjectx = this.failCount = this.failCount + 1L;
            }
         }

         EnrollmentHandler.updateBulkEnrollmentType(usersEnrollmentDetails, batchUsers);
      } catch (Exception var20) {
         logger.log(Level.INFO, "::Exception message:: " + var20.getMessage(), (Throwable)var20);
      }
   }
}
