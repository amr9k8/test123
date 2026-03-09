package com.manageengine.adssp.server.configuration.mfa;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.reports.audit.BlockedUsersHistoryAuditReportHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class MFAUtil {
   public static final String TFATRUST_TABLE = "SSPTFATrust";
   public static final String AGENT_UNIQUE_MAPPING_ID = "AGENT_UNIQUE_MAPPING_ID";
   public static final String TFA_COOKIE_VALIDITY = "TFA_COOKIE_VALIDITY";
   public static final String ENDPOINT_MFA_TRUST_VALIDITY = "ENDPOINT_MFA_TRUST_VALIDITY";
   public static final String SSO_APPS_MFA_TRUST_VALIDITY = "SSO_APPS_MFA_TRUST_VALIDITY";
   public static final String ENDPOINT_MFA_TRUST_VALIDITY_TYPE = "ENDPOINT_MFA_TRUST_VALIDITY_TYPE";
   public static final String OWA_MFA_TRUST_VALIDITY = "OWA_MFA_TRUST_VALIDITY";
   public static final String OWA_MFA_TRUST_VALIDITY_TYPE = "OWA_MFA_TRUST_VALIDITY_TYPE";
   public static final String OWA_MFA_BYPASS_NOTENROLLED = "OWA_MFA_BYPASS_NOTENROLLED";
   public static final String TFA_COOKIE_TRUST_VALIDITY_TYPE = "TFA_COOKIE_VALIDITY_TYPE";
   public static final String SSO_APPS_MFA_TRUST_VALIDITY_TYPE = "SSO_APPS_MFA_TRUST_VALIDITY_TYPE";
   public static final String SSPSECURITY_TABLE = "SSPSecurity";
   public static final String TFA_STRICT_MODE_DISABLED = "TFA_STRICT_MODE_DISABLED";
   public static final String TFA_VC_CODE_LENGTH = "TFA_VC_CODE_LENGTH";
   public static final String TFA_ENABLE_TRUST_BY_DEFAULT = "TFA_ENABLE_TRUST_BY_DEFAULT";
   public static final String EXCLUDE_TFA_FOR_SAML = "EXCLUDE_TFA_FOR_SAML";
   public static final String EXCLUDE_TFA_FOR_OAUTH = "EXCLUDE_TFA_FOR_OAUTH";
   public static final int TFA_DUOWEB_AKEY_LEN = 40;
   public static final String TFA_DUOWEB_ERR_USER = "adssp.login.tfa.tfa_not_configured";
   public static final String TFA_DUOWEB_ERR_IKEY = "adssp.login.tfa.duoweb_ikey_error";
   public static final String TFA_DUOWEB_ERR_SKEY = "adssp.login.tfa.duoweb_skey_error";
   public static final String TFA_DUOWEB_ERR_AKEY = "adssp.login.tfa.duoweb_akey_error";
   public static final String TFA_DUOWEB_ERR_UNKNOWN = "adssp.login.tfa.duoweb_unknown_error";
   public static final String SUPPORTED_SERVER_PROTOCOL = "[\"PAP\",\"CHAP\",\"MSCHAP\",\"MSCHAP2\"]";
   public static final String SUPPORTED_AUTH_RETRIES = "[\"1\",\"2\",\"5\"]";
   public static final String SUPPORTED_TIME_OUT = "[\"5\",\"10\",\"15\",\"20\"]";
   public static final String SUPPORTED_RADIUS_USER_PREFIX_SUFIX = "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\"]";
   public static final String SUPPORTED_RADIUS_USER_PREFIX_SUFIX_LABEL = "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\"]";
   public static final String SUPPORTED_RADIUS_USER_INFIX = "[\"%\\\\%\",\"%@%\",\"%%\"]";
   public static final String SUPPORTED_RADIUS_USER_INFIX_LABEL = "[\"\\\\\",\"@\",\"EMPTY\"]";
   public static final String HOURS = "HOURS";
   public static final String MINUTES = "MINUTES";
   public static final String DAYS = "DAYS";
   public static final String DEFAULT_TRUST_VALIDITY_PERIOD = "180";
   public static final int DENY_SYSTEM_MFA_LOGIN = 1;
   public static final int ALLOW_SYSTEM_MFA_LOGIN = 2;
   public static final int FORCE_ENROLL_SYSTEM_MFA = 3;
   public static final Long TRUST_MODE_WEBPORTAL_LOGIN = 1L;
   public static final Long TRUST_MODE_SYSTEM_MFA = 99999L;
   public static final Long TRUST_MODE_SSO_APPS_MFA = 99998L;
   public static final Long TRUST_MODE_OWA_LOGIN = 99997L;
   private static final Logger LOGGER = Logger.getLogger(MFAUtil.class.getName());

   public static JSONObject getRequiredPCValues(Long policyId, JSONArray columnNames, String tableName) {
      JSONObject ret = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         DataObject obj = DBUtil.getPersistence().get(tableName, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow(tableName);

            for (int i = 0; i < columnNames.length(); i++) {
               if (r.get(columnNames.getString(i)) != null) {
                  ret.put(columnNames.getString(i), r.get(columnNames.getString(i)).toString());
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getRequiredPCValues: ", (Throwable)var8);
      }

      return ret;
   }

   public static void setRequestedPCValues(Long policyId, String tableName, JSONObject data) {
      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         DataObject obj = DBUtil.getPersistence().get(tableName, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow(tableName);
            Iterator it = data.keys();

            while (it.hasNext()) {
               String col = (String)it.next();
               if (data.get(col) == JSONObject.NULL) {
                  r.set(col, null);
               } else {
                  r.set(col, data.get(col));
               }
            }

            obj.updateRow(r);
            DBUtil.getPersistence().update(obj);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in setRequestedPCValues: ", (Throwable)var8);
      }
   }

   public static DerivedColumn getDerivedColumnForDisenrollment(String domainName, String[] users, Long loginID) throws DataAccessException {
      DerivedColumn userIDColumn = null;
      if (users != null && users.length > 0) {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(Column.getColumn("AaaLogin", "NAME"), users, 8, false);
         crit = crit.and(Column.getColumn("AaaLogin", "LOGIN_ID"), new Object[]{loginID}, 9, false);
         selectQuery.setCriteria(crit);
         userIDColumn = new DerivedColumn("LOGIN_ID", selectQuery);
         userIDColumn.setDataType("BIGINT");
      }

      return userIDColumn;
   }

   public static JSONObject getPolNotVals(Long policyId, String[] notIds) {
      return getPolNotVals(policyId, notIds, new String[]{"NOTIFICATION_ID", "NOTIFICATION_TYPE", "SUBJECT", "MAIL_CONTENT", "ENABLED"});
   }

   public static JSONObject getPolNotVals(Long policyId, String[] notIds, String[] selectedColumns) {
      JSONObject ret = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), notIds, 8));
         DataObject obj = DBUtil.getPersistence().get("PolicyNotifications", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyNotifications");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               JSONObject kv = new JSONObject();

               for (String column : selectedColumns) {
                  kv.put(column, row.get(column));
               }

               ret.put(Long.toString((Long)row.get("NOTIFICATION_ID")), kv);
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getPolNotVals ::" + var13.getMessage(), (Throwable)var13);
      }

      return ret;
   }

   public static String getAlgorithm(Long policyId) {
      String tableName = "SSPQASettings";
      Criteria c = null;
      String algorithm = "";

      try {
         c = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0, false);
         DataObject dataobject = DBUtil.getPersistence().get(tableName, c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow(tableName);
            algorithm = r.get("ALGORITHM").toString();
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getAlgorithm: ", (Throwable)var6);
      }

      return algorithm;
   }

   public static JSONArray getEncryptionAlgorithms() {
      JSONArray algorithmArray = new JSONArray();
      String tableName = "SSPEncryptionAlgorithms";
      Criteria c = null;

      try {
         DataObject dataobject = DBUtil.getPersistence().get(tableName, c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows(tableName);

            while (it.hasNext()) {
               JSONObject algorithm = new JSONObject();
               Row r = (Row)it.next();
               algorithm.put("ALGORITHM_ID", r.get("ALGORITHM_ID"));
               algorithm.put("ALGORITHM_DISPLAY_NAME", r.get("ALGORITHM_DISPLAY_NAME"));
               algorithm.put("ALGORITHM", r.get("ALGORITHM"));
               algorithmArray.put(algorithm);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getEncryptionAlgorithms: ", (Throwable)var7);
      }

      return algorithmArray;
   }

   public static void setPolNotVals(Long policyId, JSONObject kv) {
      try {
         String[] notIds = (String[])kv.get("NOTIFICATION_IDS");
         Criteria c = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), notIds, 8));
         DataObject obj = DBUtil.getPersistence().get("PolicyNotifications", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyNotifications");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               JSONObject det = kv.getJSONObject(Long.toString((Long)row.get("NOTIFICATION_ID")));
               Iterator e = det.keys();

               while (e.hasNext()) {
                  String col = (String)e.next();
                  row.set(col, det.get(col));
               }

               obj.updateRow(row);
            }

            DBUtil.getPersistence().update(obj);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in setPolNotVals: ", (Throwable)var10);
      }
   }

   public static boolean isUserBlocked(Long policyId, Long loginId) {
      JSONObject userBlockedDetails = getUserBlockedDetails(policyId, loginId);
      return userBlockedDetails.optBoolean("blockStatus");
   }

   public static boolean isModuleEnabled(Long policyId, Integer moduleBit) {
      Boolean isModuleEnabled = false;

      try {
         Criteria crit = new Criteria(new Column("SSPBlocking", "POLICY_ID"), policyId, 0);
         Long blockingDisabledModulesBit = (Long)DBUtil.getColumnValue("SSPBlocking", "BLOCKING_DISABLED_MODULES_BIT_MASK", crit);
         if (blockingDisabledModulesBit != null) {
            isModuleEnabled = (blockingDisabledModulesBit & moduleBit.intValue()) == 0L;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in isModuleEnabled: ", (Throwable)var5);
      }

      return isModuleEnabled;
   }

   public static JSONObject getUserBlockedDetails(Long policyId, Long loginId) {
      JSONObject userBlockedDetails = new JSONObject();
      Boolean blockStatus = false;

      try {
         Criteria crit = new Criteria(new Column("SSPBlocking", "POLICY_ID"), policyId, 0);
         DataObject o = DBUtil.getPersistence().get("SSPBlocking", crit);
         Row blockingRow = null;
         Long unblockTime = null;
         if (!o.isEmpty()) {
            blockingRow = o.getFirstRow("SSPBlocking");
         }

         Criteria c = new Criteria(new Column("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = DBUtil.getPersistence().get("SSPUserPropertyMap", c);
         Row userProRow = null;
         if (!obj.isEmpty()) {
            userProRow = obj.getFirstRow("SSPUserPropertyMap");
            Long bStatus = new Long(userProRow.get("BLOCKING_STATUS").toString());
            Long cT = System.currentTimeMillis();
            unblockTime = (Long)userProRow.get("UNBLOCK_TIME");
            Long bTime = (Long)userProRow.get("INVALID_ANS_TIME");
            Long blockDur = (Long)blockingRow.get("BLOCKING_DURATION");
            if (bStatus == 1L && unblockTime == 0L) {
               unblockTime = bTime + blockDur * 60L * 1000L;
            }

            if (bStatus == 1L) {
               blockStatus = true;
               if (cT > unblockTime && unblockTime != -1L) {
                  userProRow.set("BLOCKING_STATUS", new Long(0L));
                  obj.updateRow(userProRow);
                  DBUtil.getPersistence().update(obj);
                  blockStatus = false;
               }
            }

            Long resetAtt = (Long)blockingRow.get("RESET_ATTEMPTS");
            resetAtt = bTime + resetAtt * 60L * 1000L;
            Long attemptsRemaining = (Long)blockingRow.get("MAX_ATTEMPTS") - (Long)userProRow.get("INVALID_ANS_COUNT");
            if (!blockStatus && attemptsRemaining <= 5L && attemptsRemaining >= 0L && cT < resetAtt) {
               userBlockedDetails.put("attemptsRemaining", attemptsRemaining);
            }
         }

         userBlockedDetails.put("blockStatus", blockStatus);
         userBlockedDetails.put("blockingRow", blockingRow);
         userBlockedDetails.put("userPropertyObject", obj);
         userBlockedDetails.put("userProRow", userProRow);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in isUserBlocked: ", (Throwable)var17);
      }

      return userBlockedDetails;
   }

   public static JSONObject enrollBlocking(Long loginId, Long policyId, Boolean valAns, JSONObject request) {
      JSONObject ret = new JSONObject();
      String statusMsg = "";
      Boolean status = false;

      try {
         HttpSession session = (HttpSession)request.get("SESSION");
         Integer blockedDuring = session.getAttribute("BLOCKING_MODULE_TYPE") != null
            ? (Integer)session.getAttribute("BLOCKING_MODULE_TYPE")
            : MFAConstants.BlockingModule.NONE.getBitValue();
         JSONObject userBlockedDetails = getUserBlockedDetails(policyId, loginId);
         Row blockingRow = (Row)userBlockedDetails.get("blockingRow");
         Long maxAtt = (Long)blockingRow.get("MAX_ATTEMPTS");
         Long resetAtt = (Long)blockingRow.get("RESET_ATTEMPTS");
         Long blockDur = (Long)blockingRow.get("BLOCKING_DURATION");
         Integer attemptBlockingType = (Integer)blockingRow.get("UNBLOCK_MODE");
         DataObject obj = (DataObject)userBlockedDetails.get("userPropertyObject");
         Row userProRow = (Row)userBlockedDetails.get("userProRow");
         Long bStatus = new Long(userProRow.get("BLOCKING_STATUS").toString());
         Long bCount = (Long)userProRow.get("INVALID_ANS_COUNT");
         Long bTime = (Long)userProRow.get("INVALID_ANS_TIME");
         Long unblockTime = (Long)userProRow.get("UNBLOCK_TIME");
         Long cT = System.currentTimeMillis();
         Long expectedUnblockTime = -1L;
         LOGGER.log(Level.INFO, "Current Time ::: " + new SimpleDateFormat("yyyy/MM/dd HH:mm:ss").format(cT));
         LOGGER.log(Level.INFO, "DB Time ::: " + new SimpleDateFormat("yyyy/MM/dd HH:mm:ss").format(bTime));
         if (attemptBlockingType.equals(MFAConstants.TIMEOUT_UNBLOCK)) {
            expectedUnblockTime = cT + blockDur * 60L * 1000L;
            LOGGER.log(Level.INFO, "expectedUnblockTime ::: " + new SimpleDateFormat("yyyy/MM/dd HH:mm:ss").format(expectedUnblockTime));
         } else {
            blockDur = -1L;
            LOGGER.log(Level.INFO, "blockDur ::: User can Only be unblocked by Technician/Admin");
         }

         resetAtt = bTime + resetAtt * 60L * 1000L;
         LOGGER.log(Level.INFO, "resetAtt ::: " + new SimpleDateFormat("yyyy/MM/dd HH:mm:ss").format(resetAtt));
         if (bStatus == 1L) {
            if (cT > unblockTime && unblockTime != -1L) {
               if (!valAns) {
                  if (maxAtt == 1L) {
                     userProRow.set("INVALID_ANS_COUNT", new Long(0L));
                     userProRow.set("INVALID_ANS_TIME", cT);
                     userProRow.set("BLOCKING_STATUS", new Long(1L));
                     userProRow.set("UNBLOCK_TIME", expectedUnblockTime);
                     userProRow.set("BLOCKED_DURING", blockedDuring);
                     AuditAPI.getInstance().addBlockedUserAudit(loginId, policyId, cT, expectedUnblockTime, Math.toIntExact(bCount), resetAtt);
                     request.put("blockingDuration", blockDur);
                     sendBlockedUserNotification(policyId, loginId, request);
                     statusMsg = "adssp.security.que.rp.ua.page.account.blocked";
                  } else {
                     userProRow.set("INVALID_ANS_COUNT", new Long(1L));
                     userProRow.set("INVALID_ANS_TIME", cT);
                     userProRow.set("BLOCKING_STATUS", new Long(0L));
                     statusMsg = "adssp.security.que.rp.ua.page.invalid.answer";
                  }
               } else {
                  userProRow.set("INVALID_ANS_COUNT", new Long(0L));
                  userProRow.set("INVALID_ANS_TIME", new Long(0L));
                  userProRow.set("BLOCKING_STATUS", new Long(0L));
                  userProRow.set("BLOCKED_DURING", null);
                  status = true;
               }

               obj.updateRow(userProRow);
            } else {
               statusMsg = "adssp.security.que.rp.ua.page.account.blocked";
            }
         } else if (!valAns) {
            if (cT < resetAtt) {
               if (bCount + 1L < maxAtt) {
                  userProRow.set("INVALID_ANS_COUNT", bCount + 1L);
                  userProRow.set("BLOCKING_STATUS", new Long(0L));
                  if (bTime == 0L) {
                     userProRow.set("INVALID_ANS_TIME", cT);
                  }

                  obj.updateRow(userProRow);
                  statusMsg = "adssp.security.que.rp.ua.page.invalid.answer";
               } else {
                  userProRow.set("INVALID_ANS_COUNT", new Long(0L));
                  userProRow.set("INVALID_ANS_TIME", cT);
                  userProRow.set("BLOCKING_STATUS", new Long(1L));
                  userProRow.set("BLOCKED_DURING", blockedDuring);
                  userProRow.set("UNBLOCK_TIME", expectedUnblockTime);
                  obj.updateRow(userProRow);
                  if (bCount + 1L > maxAtt) {
                     bCount = maxAtt - 1L;
                  }

                  AuditAPI.getInstance().addBlockedUserAudit(loginId, policyId, cT, expectedUnblockTime, Math.toIntExact(bCount), resetAtt);
                  request.put("blockingDuration", blockDur);
                  sendBlockedUserNotification(policyId, loginId, request);
                  statusMsg = "adssp.security.que.rp.ua.page.account.blocked";
               }
            } else if (maxAtt == 1L) {
               userProRow.set("INVALID_ANS_COUNT", new Long(0L));
               userProRow.set("INVALID_ANS_TIME", cT);
               userProRow.set("BLOCKING_STATUS", new Long(1L));
               userProRow.set("BLOCKED_DURING", blockedDuring);
               userProRow.set("UNBLOCK_TIME", expectedUnblockTime);
               obj.updateRow(userProRow);
               AuditAPI.getInstance().addBlockedUserAudit(loginId, policyId, cT, expectedUnblockTime, Math.toIntExact(bCount), resetAtt);
               request.put("blockingDuration", blockDur);
               sendBlockedUserNotification(policyId, loginId, request);
               statusMsg = "adssp.security.que.rp.ua.page.account.blocked";
            } else {
               userProRow.set("INVALID_ANS_COUNT", new Long(1L));
               userProRow.set("INVALID_ANS_TIME", cT);
               userProRow.set("BLOCKING_STATUS", new Long(0L));
               userProRow.set("BLOCKED_DURING", null);
               obj.updateRow(userProRow);
               statusMsg = "adssp.security.que.rp.ua.page.invalid.answer";
            }
         } else {
            status = true;
         }

         DBUtil.getPersistence().update(obj);
         Long updatedInvalidAnsCount = (Long)userProRow.get("INVALID_ANS_COUNT");
         Long updatedResetAtt = (Long)blockingRow.get("RESET_ATTEMPTS");
         updatedResetAtt = (Long)userProRow.get("INVALID_ANS_TIME") + updatedResetAtt * 60L * 1000L;
         if (updatedInvalidAnsCount != 0L && cT < updatedResetAtt) {
            Long attemptsRemaining = (Long)blockingRow.get("MAX_ATTEMPTS") - updatedInvalidAnsCount;
            if (attemptsRemaining <= 5L && attemptsRemaining >= 0L) {
               ret.put("attemptsRemaining", attemptsRemaining);
            }
         }
      } catch (Exception var30) {
         LOGGER.log(Level.SEVERE, "Exception in enrollBlocking: ", (Throwable)var30);
      } finally {
         ret.put("STATUS", status);
         ret.put("statusMsg", statusMsg);
      }

      return ret;
   }

   public static Boolean isBackupVerificationEnabledForVPN(HttpSession session, Boolean isBackUpVerificationConfigured, String mfaCode) {
      return ((Integer)session.getAttribute("BLOCKING_MODULE_TYPE")).equals(MFAConstants.BlockingModule.EPVPN_MFA.getBitValue())
         ? isBackUpVerificationConfigured && mfaCode.length() > 0
         : false;
   }

   public static void sendBlockedUserNotification(Long policyId, Long loginId, JSONObject request) {
      try {
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, null));
         String ipAddress = request.optString("IP_ADDRESS", null);
         JSONObject result = CommonUtil.getHostDetails(request, ipAddress);
         keyPairValue.put("hostName", result.get("host"));
         keyPairValue.put("ipAddress", result.get("ip"));
         keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         keyPairValue.put(
            "blockingDuration",
            request.optLong("blockingDuration") == -1L
               ? rb.getString("adssp.general.attempt_blocking_type.admin_unblock")
               : rb.getString("adssp.general.attempt_blocking_type.for_minutes") + " " + request.optLong("blockingDuration")
         );
         List<Long> authId = new ArrayList<>();
         if (request.has("AUTH_ID")) {
            authId.add(request.optLong("AUTH_ID"));
         } else if (request.has("CURR_AUTH_ID")) {
            authId.add(request.optLong("CURR_AUTH_ID"));
         }

         String authenticatorName = EnrollmentHandler.constructAuthDisplayName(EnrollmentHandler.getLocalizedAuthenticatorNames(authId, policyId, rb));
         keyPairValue.put("authenticatorName", authenticatorName);
         String domainName = PolicyHandler.isLocalUserPolicyID(policyId) ? "localusers.domain" : DomainHandler.getDomainName(loginId);
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String loginName = domainDetails.getProperty("LOGIN_NAME");
         ArrayList nIds = new ArrayList();
         nIds.add(17L);
         nIds.add(18L);
         nIds.add(20L);
         if (request.optBoolean("IS_NATIVE_APP", false) && request.has("DEVICE_ID")) {
            keyPairValue.put("EXEMPTED_DEVICE", request.optString("DEVICE_ID", null));
         }

         PolicyNotifications.sendNotification(domainName, loginName, policyId, nIds, keyPairValue);
         ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
         keyPairValue.put("action", adminRb.getString("adssp.notification.actio.block_user_action"));
         keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.block_user"));
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
         JSONObject jsonLog = AuditAPI.getInstance()
            .setAuditProps(
               loginName,
               domainName,
               System.currentTimeMillis(),
               "adssp.notification.actio.block_user",
               (String)result.get("ip"),
               (String)result.get("host"),
               "",
               "adssp.reports.audit_report.user_attempts.error.user_blocked"
            );
         LOGGER.log(Level.INFO, "calling LogForwarderAPI : " + jsonLog.toString());
         LogForwarderAPI.getInstance().sendMessage(jsonLog);
         PolicyNotifications.sendMailToAdmin(domainName, loginName, policyId, keyPairValue, "BLOCKED_USER", false);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in sendBlockedUserNotification: ", (Throwable)var15);
      }
   }

   public static void resetBlockCount(long policyId, long loginId) {
      try {
         JSONObject userBlockedDetails = getUserBlockedDetails(policyId, loginId);
         DataObject obj = (DataObject)userBlockedDetails.get("userPropertyObject");
         Row userProRow = (Row)userBlockedDetails.get("userProRow");
         userProRow.set("INVALID_ANS_COUNT", 0L);
         userProRow.set("INVALID_ANS_TIME", 0L);
         userProRow.set("BLOCKING_STATUS", 0L);
         obj.updateRow(userProRow);
         DBUtil.getPersistence().update(obj);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in resetBlockCount ", (Throwable)var7);
      }
   }

   public static void unblockDefaultAdmin() {
      try {
         String technician = "adssp.reports.enroll_rep.blocked_user_audit.batch_unblock";
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), TechnicianUtil.getDefaultAdminLoginId(), 0);
         criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), "ADSelfService Plus Authentication", 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "BLOCKING_STATUS"), 1L, 0));
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2);
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "BLOCKING_STATUS"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "INVALID_ANS_COUNT"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "INVALID_ANS_TIME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "UNBLOCK_TIME"));
         selectQuery.addJoin(join);
         selectQuery.setCriteria(criteria);
         DataObject defaultAdminDO = DBUtil.getPersistence().get(selectQuery);
         if (!defaultAdminDO.isEmpty()) {
            Iterator it = defaultAdminDO.getRows("SSPUserPropertyMap");
            String historyTableName = BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName();
            Long blockedTime = null;

            while (it.hasNext()) {
               Row sspPropertyRow = (Row)it.next();
               sspPropertyRow.set("BLOCKING_STATUS", 0);
               sspPropertyRow.set("UNBLOCK_TIME", 0);
               defaultAdminDO.updateRow(sspPropertyRow);
               blockedTime = (Long)sspPropertyRow.get("INVALID_ANS_TIME");
            }

            DBUtil.getPersistence().update(defaultAdminDO);
            String tableName = BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName();
            UpdateQuery updateQuery = new UpdateQueryImpl(tableName);
            Criteria crit = new Criteria(
               new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName()), blockedTime, 0
            );
            Criteria crit1 = new Criteria(
               new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName()),
               TechnicianUtil.getDefaultAdminName(),
               0
            );
            Criteria crit2 = new Criteria(
               new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName()),
               "ADSelfService Plus Authentication",
               0
            );
            crit = crit.and(crit1).and(crit2);
            updateQuery.setCriteria(crit);
            updateQuery.setUpdateColumn(
               BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName(), System.currentTimeMillis()
            );
            updateQuery.setUpdateColumn(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCKED_BY.getName(), technician);
            DBUtil.getPersistence().update(updateQuery);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in unblockDefaultAdmin ", (Throwable)var13);
      }
   }

   public static long getExpiryTimeByPeriod(Long validityPeriod, String validityType) throws Exception {
      long expiryTimePeriodInMilliSeconds = 0L;
      String var4 = validityType.toUpperCase();
      switch (var4) {
         case "HOURS":
            expiryTimePeriodInMilliSeconds = validityPeriod * 60L * 60L * 1000L;
            break;
         case "MINUTES":
            expiryTimePeriodInMilliSeconds = validityPeriod * 60L * 1000L;
            break;
         default:
            expiryTimePeriodInMilliSeconds = validityPeriod * 24L * 60L * 60L * 1000L;
      }

      return expiryTimePeriodInMilliSeconds;
   }

   public static long getMFACookieValidity(Long policyID, Long modeId) throws Exception {
      String validityType = "DAYS";
      Long validityPeriod = 180L;
      new JSONObject();
      long expiryTimePeriod = 0L;

      try {
         if (TRUST_MODE_SSO_APPS_MFA.equals(modeId)) {
            JSONObject ssoAppsTrustValidity = getTFACookieValidity(
               policyID, new JSONArray(new Object[]{"SSO_APPS_MFA_TRUST_VALIDITY", "SSO_APPS_MFA_TRUST_VALIDITY_TYPE"})
            );
            validityType = ssoAppsTrustValidity.optString("SSO_APPS_MFA_TRUST_VALIDITY_TYPE", "DAYS");
            validityPeriod = Long.valueOf(ssoAppsTrustValidity.optString("SSO_APPS_MFA_TRUST_VALIDITY", "180"));
         } else if (TRUST_MODE_OWA_LOGIN.equals(modeId)) {
            JSONObject var11 = getTFACookieValidity(policyID, new JSONArray(new Object[]{"OWA_MFA_TRUST_VALIDITY", "OWA_MFA_TRUST_VALIDITY_TYPE"}));
            validityType = var11.optString("OWA_MFA_TRUST_VALIDITY_TYPE", "DAYS");
            validityPeriod = Long.valueOf(var11.optString("OWA_MFA_TRUST_VALIDITY", "180"));
         } else {
            JSONObject var12 = getTFACookieValidity(policyID, new JSONArray(new Object[]{"TFA_COOKIE_VALIDITY", "TFA_COOKIE_VALIDITY_TYPE"}));
            validityType = var12.optString("TFA_COOKIE_VALIDITY_TYPE", "DAYS");
            validityPeriod = Long.valueOf(var12.optString("TFA_COOKIE_VALIDITY", "180"));
         }

         expiryTimePeriod = getExpiryTimeByPeriod(validityPeriod, validityType);
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Exception in getMFACookieValidity Method   ", (Throwable)var8);
      }

      return expiryTimePeriod;
   }

   public static Cookie createADSSPTFACookie(HttpServletRequest request, String loginName, String domainName, Long policyId, Long modeId) {
      try {
         JSONObject requestObject = new JSONObject();
         parseRequest(request, requestObject);
         String ip = request.getRemoteAddr();
         String userAgent = request.getHeader("user-agent");
         Long time = System.currentTimeMillis();
         JSONObject reqHostDetails = CommonUtil.getHostDetails(requestObject.getString("IP_ADDRESS"));
         int accessModuleId = MFAAudit.getMFAAccessModuleId("LOGIN", MFAAudit.getMFAAccessEndPointID(requestObject));
         Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "IP"), ip, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "USER_AGENT"), userAgent, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), modeId, 0));
         if (!CommonUtil.isADSSPDomain(domainName)) {
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
         } else {
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), null, 0));
         }

         DBUtil.getPersistence().delete(crit);
         long expiryTimePeriod = getMFACookieValidity(policyId, modeId);
         Long userLoginId = ADSSPUserHandler.getLoginId(loginName, domainName);
         LOGGER.log(
            Level.INFO,
            "Entered in createADSSPTFACookie Method :: Login Id :: "
               + userLoginId
               + "  Policy Id ::"
               + policyId
               + "  MFA Type ::"
               + (TRUST_MODE_SSO_APPS_MFA.equals(modeId) ? "ADSSPSSOMFA" : "ADSSPTFA")
               + "    Host:: "
               + request.getRemoteHost()
               + "   User Agent ::"
               + userAgent
         );
         DataObject obj = DBUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPTFATrust");
         r.set("MODE_ID", modeId);
         r.set("LOGIN_NAME", loginName);
         if (!CommonUtil.isADSSPDomain(domainName)) {
            r.set("DOMAIN_NAME", domainName);
         } else {
            r.set("DOMAIN_NAME", null);
         }

         r.set("IP", ip);
         r.set("HOST", reqHostDetails.optString("host", "-"));
         r.set("USER_AGENT", userAgent);
         r.set("TIME", time);
         r.set("MODULE_ID", accessModuleId);
         r.set("ACCESS_MODE_ID", MFAAudit.getMFAAccessModeId(requestObject));
         r.set("EXPIRY_TIME", System.currentTimeMillis() + expiryTimePeriod);
         obj.addRow(r);
         DBUtil.getPersistence().update(obj);
         JSONObject cookieParams = new JSONObject();
         cookieParams.put("MODE_ID", modeId);
         cookieParams.put("LOGIN_NAME", loginName);
         cookieParams.put("DOMAIN_NAME", domainName);
         cookieParams.put("IP", ip);
         cookieParams.put("USER_AGENT", userAgent);
         Cookie cookie = new Cookie(
            TRUST_MODE_SSO_APPS_MFA.equals(modeId) ? "ADSSPSSOMFA" : "ADSSPTFA",
            AuthUtil.getEncryptedPassword(cookieParams.toString(), String.valueOf(time), "MD5")
         );
         cookie.setPath("/");
         if (request.isSecure()) {
            cookie.setSecure(true);
         }

         int expiryTimePeriodInt = new Long(expiryTimePeriod / 1000L).intValue();
         cookie.setMaxAge(expiryTimePeriodInt);
         return cookie;
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception in createADSSPTFACookie Method ", (Throwable)var20);
         return null;
      }
   }

   public static Boolean isValidCookiePresent(HttpServletRequest request, String loginName, String domainName, Long policyId, Long modeId) {
      try {
         String tfaCookie = UserUtil.getCookieValue(request, TRUST_MODE_SSO_APPS_MFA.equals(modeId) ? "ADSSPSSOMFA" : "ADSSPTFA");
         if (tfaCookie != null && !tfaCookie.equals("")) {
            String ip = request.getRemoteAddr();
            String userAgent = request.getHeader("user-agent");
            Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
            if (!CommonUtil.isADSSPDomain(domainName)) {
               crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
            }

            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "IP"), ip, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "USER_AGENT"), userAgent, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), modeId, 0));
            DataObject trustDO = DBUtil.getPersistence().get("SSPTFATrust", crit);
            if (!trustDO.isEmpty()) {
               Row r = trustDO.getRow("SSPTFATrust");
               String time = String.valueOf(r.get("TIME"));
               JSONObject cookieParams = new JSONObject();
               cookieParams.put("MODE_ID", r.get("MODE_ID"));
               cookieParams.put("LOGIN_NAME", loginName);
               cookieParams.put("DOMAIN_NAME", domainName);
               cookieParams.put("IP", ip);
               cookieParams.put("USER_AGENT", userAgent);
               if (tfaCookie.equals(AuthUtil.getEncryptedPassword(cookieParams.toString(), time, "MD5"))) {
                  return true;
               }
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in isValidCookiePresent: ", (Throwable)var13);
      }

      return false;
   }

   public static String getRequiredPCValue(Long policyId, String columnName, String tableName) {
      String ret = "";

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         DataObject obj = DBUtil.getPersistence().get(tableName, crit);
         if (obj.isEmpty()) {
            return Column.getColumn(tableName, columnName).getDefinition().getDefaultValue().toString();
         }

         Row r = obj.getRow(tableName);
         ret = r.get(columnName).toString();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getRequiredPCValue: ", (Throwable)var7);
      }

      return ret;
   }

   public static void clearRequestObject(JSONObject requestObject) {
      String[] neededKeys = new String[]{
         "IS_NATIVE_APP",
         "IS_MOBILE",
         "IS_MOBILE_ACCESS",
         "MOBILE_PROVIDER",
         "USER_AGENT",
         "IS_MFA_SUPPORTED",
         "NON_SUPPORTED_LIST",
         "SESSION",
         "IP_ADDRESS",
         "HOST",
         "REQUEST_URI",
         "APP_VERSION",
         "SERVER_PORT",
         "REQUEST_SCHEME",
         "CONTEXT_PATH",
         "ADMP_SESSION_LOGIN_ID",
         "SESSION",
         "LOCALE",
         "TFA_TRUST",
         "DUO_A_KEY",
         "REQUEST_URL"
      };
      List<String> keysList = Arrays.asList(neededKeys);
      List<String> unMatcedKeys = new ArrayList<>();

      try {
         Iterator iterator = requestObject.keys();

         while (iterator.hasNext()) {
            String key = (String)iterator.next();
            if (!keysList.contains(key)) {
               unMatcedKeys.add(key);
            }
         }

         for (String unMatchedKey : unMatcedKeys) {
            requestObject.remove(unMatchedKey);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in clearRequestObject: ", (Throwable)var6);
      }
   }

   public static JSONObject getTFACookieValidity(Long policyId, JSONArray columns) {
      return getRequiredPCValues(policyId, columns, "SSPSecurity");
   }

   public static String getRequestIdFromSession(HttpSession session) {
      if (session.getAttribute("MFA_PROPS") != null) {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         return mfaProps.optString("REQUEST_ID");
      } else {
         return session.getAttribute("REQUEST_ID") != null ? (String)session.getAttribute("REQUEST_ID") : null;
      }
   }

   public static JSONObject getDefaultCaptchaBitValues() {
      JSONObject captchaBitValues = new JSONObject();

      try {
         JSONObject mfaAuthenticatorDetails = MFAConfigurationHandler.getAuthenticatorDetails();
         captchaBitValues.put("CHOOSE_VERIFICATION_PAGE", MFAConstants.CHOOSE_VERIFICATION_PAGE_CAPTCHA_BIT);
         captchaBitValues.put(
            "VC_AUTHENTICATOR_PAGE",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "SQA_AUTHENTICATOR", mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "RSA_AUTHENTICATOR", mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.RSA_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "RADIUS_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.RADIUS_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "TOTP_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.TOTP_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "ADSQA_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "MICROSOFT_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "YUBIKEY_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "ZOHO_ONE_AUTH_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "CUSTOM_TOTP_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put(
            "AZURE_NPS_MFA_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
         captchaBitValues.put("BACKUP_CODE_VERIFICATION_AUTHENTICATOR", MFAConstants.BACKUP_CODE_VERIFICATION_PAGE_CAPTCHA_BIT);
         captchaBitValues.put(
            "SMARTCARD_AUTHENTICATOR",
            mfaAuthenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID)).getLong("CAPTCHA_BIT_VALUE")
         );
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "Exception in getDefaultCaptchaBitValues Method ", (Throwable)var2);
      }

      return captchaBitValues;
   }

   public static Boolean hasWinTFARequest(HttpServletRequest request) {
      return request.getParameter("isWinLogTFA") != null;
   }

   public static Boolean hasMacTFARequest(HttpServletRequest request) {
      return request.getParameter("isMACLogonTFA") != null;
   }

   public static Boolean hasLinuxTFARequest(HttpServletRequest request) {
      return request.getParameter("isLinuxLogonTFA") != null;
   }

   public static Boolean hasOWATFARequest(HttpServletRequest request) {
      return request.getParameter("isOWALogonTFA") != null;
   }

   public static Boolean hasWinTFASession(HttpSession session) {
      return session != null && session.getAttribute("isWinLogTFA") != null;
   }

   public static Boolean hasMacTFASession(HttpSession session) {
      return session != null && session.getAttribute("isMACLogonTFA") != null;
   }

   public static Boolean hasLinuxTFASession(HttpSession session) {
      return session != null && session.getAttribute("isLinuxLogonTFA") != null;
   }

   public static Boolean hasOWATFASession(HttpSession session) {
      return session != null && session.getAttribute("isOWALogonTFA") != null;
   }

   public static Boolean hasSystemMFARequest(HttpServletRequest request) {
      return hasWinTFARequest(request) || hasMacTFARequest(request) || hasLinuxTFARequest(request);
   }

   public static Boolean hasSystemMFASession(HttpSession session) {
      return hasWinTFASession(session) || hasMacTFASession(session) || hasLinuxTFASession(session) || hasOWATFASession(session);
   }

   public static Boolean hasNoSystemMFASession(HttpSession session) {
      return !hasWinTFASession(session) && !hasMacTFASession(session) && !hasLinuxTFASession(session);
   }

   public static Boolean isNewSystemMFARequest(HttpServletRequest request, HttpSession session) {
      return hasWinTFARequest(request) && !hasWinTFASession(session)
         || hasMacTFARequest(request) && !hasMacTFASession(session)
         || hasLinuxTFARequest(request) && !hasLinuxTFASession(session)
         || hasOWATFARequest(request) && !hasOWATFASession(session);
   }

   public static void setSystemMFASession(HttpServletRequest request, HttpSession session) {
      if (hasWinTFARequest(request)) {
         session.setAttribute("isWinLogTFA", true);
      } else if (hasMacTFARequest(request)) {
         session.setAttribute("isMACLogonTFA", true);
      } else if (hasLinuxTFARequest(request)) {
         session.setAttribute("isLinuxLogonTFA", true);
      } else if (hasOWATFARequest(request)) {
         session.setAttribute("isOWALogonTFA", true);
      }

      if (request.getParameter("machineName") != null) {
         session.setAttribute("machineName", request.getParameter("machineName"));
      }

      if (request.getParameter("machineDomainName") != null) {
         String machineDomainName = StringUtil.base64Decode(request.getParameter("machineDomainName"));
         JSONObject domainDetails = DomainHandler.getDomainDetails(machineDomainName);
         machineDomainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : machineDomainName;
         session.setAttribute("machineDomainName", machineDomainName);
      }

      if (request.getParameter("parent") != null) {
         session.setAttribute("parent", request.getParameter("parent"));
      }

      if (request.getParameter("machineMFAUsageScenario") != null) {
         session.setAttribute("machineMFAUsageScenario", request.getParameter("machineMFAUsageScenario"));
      }

      session.setAttribute(
         "SYSTEM_MFA_KEY", encodeAgentMFAKey(request.getParameter("key") != null ? request.getParameter("key") : request.getParameter("userName"))
      );
   }

   public static String getSystemMFATypeFromSession(HttpSession session) {
      String sysMFAType = null;
      if (hasWinTFASession(session)) {
         sysMFAType = new String("Windows");
      } else if (hasMacTFASession(session)) {
         sysMFAType = new String("macOS");
      } else if (hasLinuxTFASession(session)) {
         sysMFAType = new String("Linux");
      } else if (hasOWATFASession(session)) {
         sysMFAType = new String("OWA");
      } else if (session.getAttribute("SSPR_LOGONAGENT_PROPS") != null) {
         sysMFAType = ((JSONObject)session.getAttribute("SSPR_LOGONAGENT_PROPS")).optString("OS_TYPE");
      }

      return sysMFAType != null ? sysMFAType : "";
   }

   public static String getSystemMFAAuditType(HttpSession session) {
      String mfaType = getSystemMFATypeFromSession(session);
      String machineMFAUsageScenario = (String)session.getAttribute("machineMFAUsageScenario");
      return getSystemMFAAuditType(mfaType, machineMFAUsageScenario);
   }

   public static String getSystemMFAAuditType(String mfaType, String machineMfaUsageScenario) {
      try {
         machineMfaUsageScenario = machineMfaUsageScenario != null ? machineMfaUsageScenario.toUpperCase() : "";
         if (mfaType.equalsIgnoreCase("Windows")) {
            switch (machineMfaUsageScenario) {
               case "UNLOCK":
                  return "adssp.reports.audit_report.user_attempts.type_windows_unlock_text";
               case "UAC":
                  return "adssp.reports.audit_report.user_attempts.type_windows_uac_text";
               case "RDP":
                  return "adssp.reports.audit_report.user_attempts.type_windows_rdp_text";
               case "RDP_CLIENT":
                  return "adssp.reports.audit_report.user_attempts.type_windows_rdp_client_text";
               default:
                  return "adssp.reports.audit_report.user_attempts.type_windows_login_text";
            }
         }

         if (mfaType.equalsIgnoreCase("macOS")) {
            return "adssp.reports.audit_report.user_attempts.type_mac_login_text";
         }

         if (mfaType.equalsIgnoreCase("Linux")) {
            return "adssp.reports.audit_report.user_attempts.type_linux_login_text";
         }

         if (mfaType.equalsIgnoreCase("OWA")) {
            return "adssp.reports.audit_report.user_attempts.type_owa_login_text";
         }
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "MFAUtil :: getSystemMFAAuditType :: Excetpion - ", (Throwable)var4);
      }

      return "adssp.reports.audit_report.user_attempts.type_windows_login_text";
   }

   public static Boolean isSendLimit(Long sendCount) {
      Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null
            && Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT")) >= 0L
         ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT"))
         : 5L;
      return resendLimit >= sendCount;
   }

   public static void addSystemMFATrust(String loginName, String domainName, String machineName, Long policyId, HttpServletRequest request) {
      try {
         JSONObject requestObj = new JSONObject();
         parseRequest(request, requestObj);
         Long timePeriod = getSystemMFATrustExpiryTime(policyId);
         Long currentTime = System.currentTimeMillis();
         String ip = com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request);
         String userAgent = request.getHeader("User-Agent");
         HttpSession session = request.getSession();
         Boolean isLocalUserMFA = session.getAttribute("IS_LOCAL_USER_MFA") != null && (Boolean)request.getSession().getAttribute("IS_LOCAL_USER_MFA");
         Long uniqueMappingId = (Long)session.getAttribute("UNIQUE_MAPPING_ID");
         String moduleName = session.getAttribute("machineMFAUsageScenario") == null
            ? MFAConstants.MachineMFAUsageScenario.LOGON.name()
            : (String)session.getAttribute("machineMFAUsageScenario");
         int accessModuleId = MFAAudit.getMFAAccessModuleId(moduleName, MFAAudit.getMFAAccessEndPointID(requestObj));
         Integer machineMFAUsageScenarioBitVal = getBitValueForScenario((String)request.getSession().getAttribute("machineMFAUsageScenario"));
         machineMFAUsageScenarioBitVal = machineMFAUsageScenarioBitVal != null
               && machineMFAUsageScenarioBitVal == MFAConstants.MachineMFAUsageScenario.RDP_CLIENT.getBitValue()
            ? machineMFAUsageScenarioBitVal
            : null;
         Table baseTable = new Table("SSPTFATrust");
         SelectQuery sspTrustQuery = new SelectQueryImpl(baseTable);
         sspTrustQuery.addSelectColumn(new Column(null, "*"));
         sspTrustQuery.addJoin(
            new Join(baseTable, new Table("AgentComputerDetails"), new String[]{"AGENT_UNIQUE_MAPPING_ID"}, new String[]{"UNIQUE_MAPPING_ID"}, 2)
         );
         Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
         crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "UNIQUE_MAPPING_ID"), uniqueMappingId, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "HOST"), machineName, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), TRUST_MODE_SYSTEM_MFA, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "TRUSTED_MACHINE_MFA_USAGE_SCENARIO"), machineMFAUsageScenarioBitVal, 0));
         sspTrustQuery.setCriteria(crit);
         DataObject dataObject = DBUtil.getPersistence().get(sspTrustQuery);
         Long userLoginId = ADSSPUserHandler.getLoginId(loginName, domainName);
         LOGGER.log(
            Level.INFO,
            "Entered in addSystemMFATrust Method ::  Policy Id ::"
               + policyId
               + "\tLogin Id ::"
               + userLoginId
               + "  MFA Type :: SystemMFA     Host ::"
               + machineName
               + "   User Agent ::"
               + userAgent
         );
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPTFATrust");
            row.set("IP", ip);
            row.set("USER_AGENT", userAgent);
            row.set("TIME", currentTime);
            row.set("EXPIRY_TIME", currentTime + timePeriod);
            row.set("MODULE_ID", accessModuleId);
            row.set("ACCESS_MODE_ID", MFAAudit.getMFAAccessModeId(requestObj));
            dataObject.updateRow(row);
         } else {
            Row row = new Row("SSPTFATrust");
            row.set("MODE_ID", TRUST_MODE_SYSTEM_MFA);
            row.set("LOGIN_NAME", loginName);
            row.set("DOMAIN_NAME", isLocalUserMFA ? "localusers.domain" : domainName);
            row.set("AGENT_UNIQUE_MAPPING_ID", uniqueMappingId);
            row.set("HOST", machineName);
            row.set("IP", ip);
            row.set("USER_AGENT", userAgent);
            row.set("TIME", currentTime);
            row.set("EXPIRY_TIME", currentTime + timePeriod);
            row.set("MODULE_ID", accessModuleId);
            row.set("ACCESS_MODE_ID", MFAAudit.getMFAAccessModeId(requestObj));
            row.set("TRUSTED_MACHINE_MFA_USAGE_SCENARIO", machineMFAUsageScenarioBitVal);
            dataObject = DBUtil.getPersistence().constructDataObject();
            dataObject.addRow(row);
         }

         DBUtil.getPersistence().update(dataObject);
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception in addSystemMFATrust: ", (Throwable)var22);
      }
   }

   public static void removeSystemMFATrust(String loginName, String domainName, String machineName, Integer machineMFAUsageScenarioBitVal) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPTFATrust");
         Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "HOST"), machineName, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), TRUST_MODE_SYSTEM_MFA, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "TRUSTED_MACHINE_MFA_USAGE_SCENARIO"), machineMFAUsageScenarioBitVal, 0));
         deleteQuery.setCriteria(crit);
         DBUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "MFAUtil :: removeSystemMFATrust :: Excetpion - ", (Throwable)var6);
      }
   }

   private static Long getSystemMFATrustExpiryTime(Long policyId) throws Exception {
      Long timePeriod = Long.valueOf(getRequiredPCValue(policyId, "ENDPOINT_MFA_TRUST_VALIDITY", "SSPSecurity"));
      String timePeriodType = getRequiredPCValue(policyId, "ENDPOINT_MFA_TRUST_VALIDITY_TYPE", "SSPSecurity");
      return getExpiryTimeByPeriod(timePeriod, timePeriodType);
   }

   public static Boolean isSystemTrustedForMFA(String loginName, String domainName, String uniqueMappingId, Integer mfaUsageScenarioBitVal) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "AGENT_UNIQUE_MAPPING_ID"), uniqueMappingId, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), TRUST_MODE_SYSTEM_MFA, 0));
         if (mfaUsageScenarioBitVal != null) {
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "TRUSTED_MACHINE_MFA_USAGE_SCENARIO"), mfaUsageScenarioBitVal, 0));
         }

         JSONObject trustDo = DBUtil.getColumnsValue("SSPTFATrust", new String[]{"EXPIRY_TIME", "ID"}, crit);
         if (trustDo == null) {
            return false;
         }

         if (System.currentTimeMillis() < trustDo.getLong("EXPIRY_TIME")) {
            return true;
         }

         Criteria delCrit = new Criteria(Column.getColumn("SSPTFATrust", "ID"), trustDo.getLong("ID"), 0);
         DBUtil.delete(delCrit);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in isSystemTrustedForMFA: ", (Throwable)var7);
      }

      return false;
   }

   public static void clearMFATrustDetails(String domainName, String[] users, boolean usersQueryConstantIsIn) {
      clearMFATrustDetails(domainName, users, usersQueryConstantIsIn, null);
   }

   public static void clearMFATrustDetails(String domainName, String[] users, boolean usersQueryConstantIsIn, Long[] modeIds) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPTFATrust");
         Criteria crit = null;
         if (!CommonUtil.isADSSPDomain(domainName)) {
            crit = new Criteria(
               Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), CommonUtil.isLocalUserDomain(domainName) ? "localusers.domain" : domainName, 0, false
            );
         } else {
            crit = new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), null, 0, false);
         }

         int usersQueryConstant = usersQueryConstantIsIn ? 8 : 9;
         if (users.length != 0) {
            crit = crit.and(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), users, usersQueryConstant, false);
         }

         if (modeIds != null) {
            crit = crit.and(Column.getColumn("SSPTFATrust", "MODE_ID"), modeIds, 8);
         }

         deleteQuery.setCriteria(crit);
         DBUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in clearMFATrustDetails method ", (Throwable)var7);
      }
   }

   public static JSONObject getResendLimitTimeFrame() {
      long defaultTimeFrame = 30L;

      try {
         String resendLimitTimeFrame = ADSSPPersUtil.getSyMParameter("SMS_MAIL_RESEND_LIMIT_TIME_FRAME");
         defaultTimeFrame = resendLimitTimeFrame == null || Long.parseLong(resendLimitTimeFrame) <= 0L && Long.parseLong(resendLimitTimeFrame) != -1L
            ? 30L
            : Long.parseLong(resendLimitTimeFrame);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception at - getResendLimitTimeFrame " + var3.getMessage(), (Throwable)var3);
      }

      return new JSONObject().put("RESEND_LIMIT_MILLISECONDS", defaultTimeFrame * 1000L).put("RESEND_LIMIT_MINUTES", defaultTimeFrame);
   }

   private static void clearMFABackUpCodeDetails(DerivedColumn userIdsColumn, boolean isIN) {
      try {
         int queryConstant = isIN ? 8 : 9;
         Criteria criteria = new Criteria(Column.getColumn("IDMFMFABackupCode", "LOGIN_ID"), userIdsColumn, queryConstant);
         DBUtil.getPersistence().delete(criteria);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in clearMFABackUpCodeDetails method :: ", (Throwable)var4);
      }
   }

   public static void clearMFABackUpCodeDetails(String domainName, String[] usersName) {
      try {
         if (usersName != null && usersName.length > 0) {
            clearMFABackUpCodeDetails(domainName, new Criteria(Column.getColumn("AaaLogin", "NAME"), usersName, 8, false));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "Exception in :: ", (Throwable)var3);
      }
   }

   private static void clearMFABackUpCodeDetails(String domainName, Criteria criteria) {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
      selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
      Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
      if (criteria != null) {
         crit = crit.and(criteria);
      }

      selectQuery.setCriteria(crit);
      DerivedColumn loginId = new DerivedColumn("LOGIN_ID", selectQuery);
      loginId.setDataType("BIGINT");
      clearMFABackUpCodeDetails(loginId, true);
   }

   public static void clearMFABackUpCodeDetails(String domainName) {
      try {
         clearMFABackUpCodeDetails(domainName, (Criteria)null);
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "Exception in :: ", (Throwable)var2);
      }
   }

   public static void parseRequest(HttpServletRequest request, JSONObject requestObject) {
      try {
         if (request != null) {
            requestObject.put("IS_NATIVE_APP", MobileUtil.isNativeApp(request));
            requestObject.put("IS_MOBILE", MobileUtil.isMobileForward(request));
            requestObject.put("IS_MOBILE_ACCESS", MobileUtil.isMobileAccess(request));
            requestObject.put("MOBILE_PROVIDER", MobileUtil.getMobileProvider(request));
            requestObject.put("USER_AGENT", request.getHeader("User-Agent"));
            requestObject.put("IS_MFA_SUPPORTED", MobileUtil.isMFASupportedApp(request));
            requestObject.put("NON_SUPPORTED_LIST", MobileUtil.getNonSupportedList(request));
            requestObject.put("SESSION", request.getSession());
            requestObject.put("IP_ADDRESS", com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request));
            requestObject.put("HOST", request.getRemoteHost());
            requestObject.put("REQUEST_URI", request.getRequestURI());
            requestObject.put("APP_VERSION", request.getHeader("App-Version"));
            requestObject.put("SERVER_PORT", request.getServerPort());
            requestObject.put("REQUEST_SCHEME", request.getScheme());
            requestObject.put("CONTEXT_PATH", request.getContextPath());
            requestObject.put("IS_NATIVE_ADSQA_SUPPORT", MobileUtil.isADSQASupported(request));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in parseRequest: ", (Throwable)var3);
      }
   }

   public static void parseRequestForMFA(HttpServletRequest request, JSONObject requestObject) {
      try {
         requestObject.put("IS_NATIVE_APP", MobileUtil.isNativeApp(request));
         requestObject.put("IS_MOBILE", MobileUtil.isMobileForward(request));
         requestObject.put("IS_MOBILE_ACCESS", MobileUtil.isMobileAccess(request));
         requestObject.put("MOBILE_PROVIDER", MobileUtil.getMobileProvider(request));
         requestObject.put("USER_AGENT", request.getHeader("User-Agent"));
         requestObject.put("IS_MFA_SUPPORTED", MobileUtil.isMFASupportedApp(request));
         requestObject.put("NON_SUPPORTED_LIST", MobileUtil.getNonSupportedList(request));
         requestObject.put("SESSION", request.getSession());
         requestObject.put("IP_ADDRESS", com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request));
         requestObject.put("HOST", request.getRemoteHost());
         requestObject.put("REQUEST_URI", request.getRequestURI());
         requestObject.put("APP_VERSION", request.getHeader("App-Version"));
         requestObject.put("SERVER_PORT", request.getServerPort());
         requestObject.put("REQUEST_SCHEME", request.getScheme());
         requestObject.put("CONTEXT_PATH", request.getContextPath());
         requestObject.put("REQUEST_URL", CommonUtil.getRequestURL(request));
         requestObject.put("IS_NATIVE_ADSQA_SUPPORT", MobileUtil.isADSQASupported(request));
         if ("true".equalsIgnoreCase(requestObject.optString("init"))
            || MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID.equals(requestObject.optLong("CHOSEN_AUTH_ID"))
               && request.getAttribute("javax.servlet.request.X509Certificate") != null) {
            requestObject.put("CLIENT_AUTH_CERT", request.getAttribute("javax.servlet.request.X509Certificate"));
         }

         if (request.getHeader("X-Request-Date") != null && requestObject.optBoolean("isGina")) {
            requestObject.put("X-Request-Date", request.getHeader("X-Request-Date"));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in parseRequestForMFA: ", (Throwable)var3);
      }
   }

   public static Boolean hasSSOAPPSMFASession(HttpServletRequest request) {
      HttpSession session = request.getSession();
      String oAuthSSOCookieValue = CommonUtil.getCookieValue(request, "OAUTH_REQUEST_ID");
      String samlReqId = CommonUtil.getCookieValue(request, "SAML_REQ_ID");
      return session != null && !StringUtil.isEmpty(samlReqId) || !StringUtil.isEmpty(oAuthSSOCookieValue);
   }

   public static String getAccessMode(JSONObject requestObject) {
      return requestObject.optBoolean("IS_NATIVE_APP") ? "NATIVE_APP" : (requestObject.optBoolean("IS_MOBILE") ? "MOBILE_SITE" : "WEB_CONSOLE");
   }

   public static boolean isProductPwdlessLoginEnabledForAnyPolicy() {
      return isPwdlessLoginEnabled("SSPSecurity", "PRODUCT_MFA_PWDLESS_LOGIN");
   }

   public static boolean isSSOAppsPwdlessLoginEnabledForAnyPolicy() {
      return isPwdlessLoginEnabled("SSPSecurity", "SSO_APPS_MFA_PWDLESS_LOGIN");
   }

   public static boolean isPwdlessLoginEnabled(String tableName, String colName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, colName), true, 0);
         return DBUtil.isRowExist(tableName, criteria);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in isPwdlessLoginEnabled: ", (Throwable)var3);
         return false;
      }
   }

   public static boolean isMachineMFAEnabledForUsageScenario(Long policyId, Integer mfaUsageScenarioBitVal) {
      boolean result = true;

      try {
         if (mfaUsageScenarioBitVal != null) {
            int mfaBitMaskValue = getRequiredPCValues(policyId, new JSONArray().put("MACHINE_MFA_USAGE_SCENARIO_MASK"), "SSPSecurity")
               .getInt("MACHINE_MFA_USAGE_SCENARIO_MASK");
            result = (mfaBitMaskValue & mfaUsageScenarioBitVal) != 0;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "MFAUtil :: IsMachineMFAEnabledForUsageScenario :: Exception - ", (Throwable)var4);
      }

      return result;
   }

   public static boolean isMachineMFAEnabledForUsageScenario(Integer mfaUsageScenarioBitVal) {
      boolean result = true;

      try {
         if (mfaUsageScenarioBitVal != null) {
            int mfaBitMaskValue = (Integer)AgentSchedulerHandler.getCustomPropValue("MACHINE_MFA_USAGE_SCENARIO_MASK");
            result = (mfaBitMaskValue & mfaUsageScenarioBitVal) != 0;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "MFAUtil :: isMachineMFAEnabledForUsageScenario :: Exception - ", (Throwable)var3);
      }

      return result;
   }

   public static void removeUnsafeScriptInMailContent(HttpServletRequest request, JSONObject authResponseObject) {
      if (authResponseObject.has("MAIL_PROPS")) {
         JSONArray mailProps = authResponseObject.getJSONArray("MAIL_PROPS");

         for (int i = 0; i < mailProps.length(); i++) {
            JSONObject props = mailProps.getJSONObject(i);
            props.put("MAIL_CONTENT", CommonUtil.removeUnsafeScripts(request, props.getString("MAIL_CONTENT")));
            mailProps.put(i, props);
         }

         authResponseObject.put("MAIL_PROPS", mailProps);
      }
   }

   private static JSONObject getDefaultMFABitValues() {
      JSONObject mfaBitValues = new JSONObject();

      try {
         for (String scenario : Stream.of(MFAConstants.MachineMFAUsageScenario.values()).map(Enum::name).collect(Collectors.toList())) {
            mfaBitValues.put(scenario, MFAConstants.MachineMFAUsageScenario.valueOf(scenario).getBitValue());
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "MFAUtil :: getDefaultMFABitValues :: Exception - ", (Throwable)var4);
      }

      return mfaBitValues;
   }

   public static JSONObject getMachineMFAScenarioDetails(int mfaBitMaskValue) {
      JSONObject mfaEnforcedDetails = new JSONObject();
      JSONObject defaultBitValues = getDefaultMFABitValues();

      try {
         for (String key : defaultBitValues.keySet()) {
            if ((mfaBitMaskValue & defaultBitValues.getInt(key)) != 0) {
               mfaEnforcedDetails.put(key, true);
            } else {
               mfaEnforcedDetails.put(key, false);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "MFAUtil :: getMachineMFAScenarioDetails :: Exception - ", (Throwable)var5);
      }

      return mfaEnforcedDetails;
   }

   public static int updateMFABitValueMask(MFAConstants.MachineMFAUsageScenario scenario, boolean isEnabled, int mfaBitValueMask) {
      int scenarioBitValue = scenario.getBitValue();
      if (isEnabled && (mfaBitValueMask & scenarioBitValue) == 0) {
         mfaBitValueMask += scenario.getBitValue();
      } else if (!isEnabled && (mfaBitValueMask & scenarioBitValue) != 0) {
         mfaBitValueMask -= scenario.getBitValue();
      }

      return mfaBitValueMask;
   }

   public static Integer getBitValueForScenario(String scenario) {
      Integer usageScenarioBitVal = null;
      if (!StringUtil.isEmpty(scenario)) {
         try {
            usageScenarioBitVal = MFAConstants.MachineMFAUsageScenario.valueOf(scenario.toUpperCase()).getBitValue();
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "MFAUtil :: getBitValueForScenario :: Exception - ", (Throwable)var3);
         }
      }

      return usageScenarioBitVal;
   }

   public static String getMFAErrorCode(String preAuthResult) {
      return MFAConstants.MFA_ERROR_CODES_MAP.containsKey(preAuthResult)
         ? MFAConstants.MFA_ERROR_CODES_MAP.get(preAuthResult)
         : MFAConstants.MFA_ERROR_CODES_MAP.get("MFA_NOT_CONFIGURED");
   }

   public static String getMFAErrorMsg(String mfaErrorCode) {
      return mfaErrorCode == "AD_UNREACHABLE"
         ? "adssp.configuration.mfa.computer.error.mfa_ad_unreach_err"
         : "adssp.configuration.mfa.computer.error.mfa_default_err";
   }

   public static String processMFAResult(String preAuthResult, ADSSPResourceBundle rb) {
      String mfaErrorCode = getMFAErrorCode(preAuthResult);
      String mfaErrorMessage = getMFAErrorMsg(mfaErrorCode);
      return String.format("%s\n\n%s : %s", rb.getString(mfaErrorMessage), rb.getString("adssp.common.text.error_code"), mfaErrorCode);
   }

   private static String encodeAgentMFAKey(String agentMFAKey) {
      return agentMFAKey.replaceAll("\\+", "%2B");
   }

   public static List<Long> getDisableAuthsForMFA(
      String moduleDisabledAuthsColumn, List<Long> mandatoryAuths, List<Long> optionalAuths, Long loginId, int noOfFactors
   ) {
      List<Long> userDisabledAuths = MFAConfigurationHandler.getUserDisabledAuths(loginId, moduleDisabledAuthsColumn);

      try {
         if (userDisabledAuths.size() > 0) {
            List<Long> authsToBeEnabledForUser = new ArrayList<>();
            if (!Collections.disjoint(userDisabledAuths, mandatoryAuths)) {
               authsToBeEnabledForUser.addAll(mandatoryAuths);
            }

            int pendingOptionalNoOfFactors = noOfFactors - mandatoryAuths.size();
            List<Long> nonDisabledOptionalAuthsList = new ArrayList<>(optionalAuths);
            nonDisabledOptionalAuthsList.removeAll(userDisabledAuths);
            if (pendingOptionalNoOfFactors > 0 && pendingOptionalNoOfFactors > nonDisabledOptionalAuthsList.size()) {
               authsToBeEnabledForUser.addAll(optionalAuths);
            }

            if (authsToBeEnabledForUser.size() > 0) {
               userDisabledAuths.removeAll(authsToBeEnabledForUser);
               Long disabledTFAModes = 0L;
               if (userDisabledAuths.size() > 0) {
                  for (int i = 0; i < userDisabledAuths.size(); i++) {
                     long authId = userDisabledAuths.get(i);
                     if (authId > 0L && authId <= 20L) {
                        disabledTFAModes = disabledTFAModes | EnrollmentHandler.authIdVsEnrollment[(int)authId];
                     }
                  }

                  EnrollmentHandler.updateDisabledModes(loginId, moduleDisabledAuthsColumn, disabledTFAModes);
                  LOGGER.log(
                     Level.INFO,
                     "we are enabling authenticator because of criteria is not matching with admin configuration. Module Name ::  "
                        + moduleDisabledAuthsColumn
                        + " Login ID :  "
                        + loginId
                        + " List of auths that enabled for user is :: "
                        + authsToBeEnabledForUser
                  );
               }
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception while getDisableAuthsForMFA" + var13.getMessage(), (Throwable)var13);
      }

      return userDisabledAuths;
   }

   public static ArrayList<String> getAuthNames(Long policyId, List authArray) {
      ArrayList<String> authParams = new ArrayList<>();

      for (int i = 0; i < authArray.size(); i++) {
         Long authId = (Long)authArray.get(i);
         String authName;
         if (authId == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) {
            authName = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
               .optString("AUTHENTICATOR_NAME", null);
         } else {
            authName = MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(authId)).optString("AUTHENTICATOR_DISPLAY_NAME", null);
         }

         authParams.add(StrUtil.encodeURIComponent(authName));
      }

      return authParams;
   }

   public static Long getSQAAndCustomTOTPEnrollmentCount(Long policyId) {
      return getSQAEnrollmentCount(policyId) + getCustomTOTPEnrollmentCount(policyId);
   }

   public static Long getSQAEnrollmentCount(Long policyId) {
      Long sqaCount = 0L;

      try {
         SelectQueryImpl sqaAuthConfigQuery = new SelectQueryImpl(Table.getTable("SSPSecretQues"));
         sqaAuthConfigQuery.addJoin(
            new Join(Table.getTable("SSPSecretQues"), Table.getTable("SSPBuildInQAMap"), new String[]{"QUESTION_ID"}, new String[]{"QUESTION_ID"}, 2)
         );
         sqaAuthConfigQuery.addJoin(
            new Join(Table.getTable("SSPBuildInQAMap"), Table.getTable("SSPUserPropertyMap"), new String[]{"USER_LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2)
         );
         sqaAuthConfigQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         sqaAuthConfigQuery.setCriteria(new Criteria(Column.getColumn("SSPSecretQues", "POLICY_ID"), policyId, 0));
         sqaAuthConfigQuery.setDistinct(true);
         DerivedTable finalQueryDerivedTable = new DerivedTable("SSPUserPropertyMap", sqaAuthConfigQuery);
         SelectQueryImpl finalSelectQuery = new SelectQueryImpl(finalQueryDerivedTable);
         sqaCount = DBUtil.getCount(finalSelectQuery).longValue();
         LOGGER.log(Level.INFO, "SQA enrolled users count :: " + sqaCount);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting enrolled users count for SQA ::" + var5.getMessage(), (Throwable)var5);
      }

      return sqaCount;
   }

   public static Long getCustomTOTPEnrollmentCount(Long policyId) {
      Long customTOTPCount = 0L;

      try {
         JSONObject customTOTPDetails = getConfigVsPolicyCountMap(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId);
         if (customTOTPDetails.getLong("COUNT") == 1L) {
            SelectQueryImpl customTOTPAuthConfigQuery = new SelectQueryImpl(Table.getTable("SSPCustomTOTPEnrollment"));
            customTOTPAuthConfigQuery.addSelectColumn(Column.getColumn("SSPCustomTOTPEnrollment", "LOGIN_ID"));
            customTOTPAuthConfigQuery.setCriteria(
               new Criteria(Column.getColumn("SSPCustomTOTPEnrollment", "CONFIG_ID"), customTOTPDetails.optLong("CONFIG_ID"), 0)
            );
            DerivedTable finalQueryDerivedTable = new DerivedTable("SSPCustomTOTPEnrollment", customTOTPAuthConfigQuery);
            SelectQueryImpl finalSelectQuery = new SelectQueryImpl(finalQueryDerivedTable);
            customTOTPCount = DBUtil.getCount(finalSelectQuery).longValue();
            LOGGER.log(Level.INFO, "CustomTOTP enrolled users count :: " + customTOTPCount);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting enrolled users count for cutomTOTP ::" + var6.getMessage(), (Throwable)var6);
      }

      return customTOTPCount;
   }

   public static JSONObject getConfigVsPolicyCountMap(Long authId, Long policyId) {
      Long count = 0L;
      JSONObject configIdDetails = new JSONObject();

      try {
         Long configId = MFAConfigurationHandler.getConfigId(authId, policyId);
         if (configId != null) {
            count = getPolicyCountForConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, configId);
         }

         configIdDetails.put("CONFIG_ID", configId);
         configIdDetails.put("COUNT", count);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting config Info in getConfigInfo in MFAUtil::" + var5.getMessage(), (Throwable)var5);
      }

      return configIdDetails;
   }

   public static Long getPolicyCountForConfigId(Long authId, Long configId) {
      Long count = 0L;

      try {
         SelectQuery authConfigQuery = new SelectQueryImpl(Table.getTable("SSPAuthConfigVsPolicies"));
         Criteria authConfigCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "CONFIG_ID"), configId, 0);
         authConfigQuery.setCriteria(authConfigCriteria);
         Integer configIdcount = DBUtil.getCount(authConfigQuery);
         if (configIdcount != null) {
            count = configIdcount.longValue();
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting count of config Id in getPolicyCountForConfigId in MFAUtil::" + var6.getMessage(), (Throwable)var6);
      }

      return count;
   }

   public static Boolean isEMFALicensed(Long userLoginId) throws ADSSPException {
      LicenseManager licenseManager = LicenseManager.getInstance();
      boolean isEMFAModuleLicensed = licenseManager.isModuleLicensed("ENDPOINT_MFA");

      try {
         if (!isEMFAModuleLicensed) {
            LOGGER.log(Level.INFO, "isEMFALicensed : EMFA addon not purchased");
            throw new ADSSPException("EMFA_ADDON_NOT_PURCHASED");
         } else {
            if (licenseManager.getLicenseProductVersion(null) < 6.0) {
               try {
                  if (userLoginId == null || userLoginId <= 0L) {
                     LicenseUtil.isSSPRUserCountExceeded();
                  }
               } catch (ADSSPException var5) {
                  LOGGER.log(Level.INFO, "isEMFALicensed : Product licenced Users Limit Exceeded - " + var5.getMessage());
                  throw new ADSSPException("PRODUCT_LICENSE_LIMIT_EXCEEDED");
               }
            }

            try {
               Boolean isUserLicensedForEMFA = userLoginId != null && userLoginId > 0L
                  ? LicenseComponentUtil.isUserLicensedForComponent(userLoginId, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId())
                  : false;
               if (!isUserLicensedForEMFA) {
                  LicenseUtil.isEMFAUserCountExceeded();
               }
            } catch (ADSSPException var4) {
               LOGGER.log(Level.INFO, "isEMFALicensed : EMFA - Licenced Users Limit Exceeded - " + var4.getMessage());
               throw new ADSSPException("EMFA_LICENSE_LIMIT_EXCEEDED");
            }

            return true;
         }
      } catch (Exception var6) {
         throw new ADSSPException(var6.getMessage());
      }
   }

   public static Long consumeEMFALicenseIfNot(Long userLoginId, String userName, String userDomainName) throws Exception {
      LicenseManager licenseManager = LicenseManager.getInstance();
      Boolean isEMFAModuleLicensed = licenseManager.isModuleLicensed("ENDPOINT_MFA");

      try {
         if (!isEMFAModuleLicensed) {
            LOGGER.log(Level.INFO, "consumeEMFALicense : EMFA addon not purchased");
            throw new ADSSPException("EMFA_ADDON_NOT_PURCHASED");
         } else {
            if (userLoginId == null || userLoginId <= 0L) {
               try {
                  userLoginId = ADSSPUserHandler.addDomainUser(
                     userName,
                     userDomainName,
                     licenseManager.getLicenseProductVersion(null) >= 6.0 ? LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() : null
                  );
                  LOGGER.log(
                     Level.INFO, "consumeEMFALicense - Product license consumed for the userName ::" + StringUtil.maskValue(userName) + "@" + userDomainName
                  );
               } catch (Exception var7) {
                  LOGGER.log(Level.INFO, "Error in adding user to product license :: " + userName + "@" + userDomainName, (Throwable)var7);
                  throw new ADSSPException("PRODUCT_LICENSE_LIMIT_EXCEEDED");
               }
            }

            if (!ADSSPRoleHandler.isDefaultAdmin(userLoginId)
               && userLoginId != null
               && userLoginId > 0L
               && !LicenseComponentUtil.isUserLicensedForComponent(userLoginId, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId())) {
               try {
                  if (!LicenseUtil.isEMFAUserCountExceeded()) {
                     LicenseComponentUtil.assignLicenseComponentToUser(userLoginId, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
                     LOGGER.log(Level.INFO, "consumeEMFALicense - EMFA license consumed for the user");
                  }
               } catch (Exception var6) {
                  LOGGER.log(Level.INFO, "Error in adding user to EMFA license ");
                  throw new ADSSPException("EMFA_LICENSE_LIMIT_EXCEEDED");
               }
            }

            return userLoginId;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "consumeEMFALicense : Exception - " + var8.getMessage());
         throw new ADSSPException(var8.getMessage());
      }
   }

   public static void handleLogonAgentCompatibilityForEnrollmentModule(
      String agentOS, String agentVersion, Hashtable<Long, Object> supportedAuths, JSONObject enrollmodule
   ) throws Exception {
      JSONArray authDetails = enrollmodule.optJSONArray("AUTH_DETAILS");
      int noOfFactors = enrollmodule.optInt("NO_OF_FACTORS", 1);

      for (int i = 0; i < authDetails.length(); i++) {
         JSONObject authObject = authDetails.getJSONObject(i);
         Long authId = authObject.optLong("AUTHENTICATOR_ID");
         Boolean isMandatory = authObject.optBoolean("IS_MANDATORY");
         if (supportedAuths.containsKey(authId)) {
            HashMap<String, String> supportedMfaMap = null;
            boolean isSupported = false;
            HashMap<String, Object> hash = (HashMap<String, Object>)supportedAuths.get(authId);
            if (agentOS != null && hash.containsKey(agentOS)) {
               supportedMfaMap = (HashMap<String, String>)hash.get(agentOS);
               isSupported = Boolean.parseBoolean(supportedMfaMap.get("IS_SUPPORTED"));
               if (isSupported && agentVersion != null) {
                  String supportedAgentVersion = supportedMfaMap.get("version");
                  int[] versionMapInt = LogonAgentInstallationHandler.parseAgentVersion(agentVersion);
                  int[] supportedMapInt = LogonAgentInstallationHandler.parseAgentVersion(supportedAgentVersion);
                  boolean isMFASupported = LogonAgentInstallationHandler.isAgentVersionSupported(versionMapInt, supportedMapInt);
                  if (!isMFASupported) {
                     LOGGER.log(
                        Level.INFO,
                        "MFAUtil::handleLogonAgentCompatibilityForEnrollmentModule - Agent version "
                           + agentVersion
                           + " not supported for MFA verification. Required Agent version: "
                           + supportedAgentVersion
                           + " : Unsupported MFA: "
                           + authId
                     );
                     authDetails.remove(i);
                     isSupported = false;
                  }
               } else {
                  LOGGER.log(
                     Level.INFO,
                     "MFAUtil::handleLogonAgentCompatibilityForEnrollmentModule - Configured MFA is not supported for "
                        + agentOS
                        + " : Unsupported AuthId: "
                        + authId
                  );
                  authDetails.remove(i);
                  isSupported = false;
               }
            } else {
               LOGGER.log(
                  Level.INFO,
                  "MFAUtil::handleLogonAgentCompatibilityForEnrollmentModule - Agent OS is null / not available to perform Agent compatibility check"
               );
               authDetails.remove(i);
            }

            if (!isSupported && (isMandatory || authDetails.length() < noOfFactors)) {
               throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
            }
         }
      }
   }

   public static int getBufferedSessionExpiryTime(int sessionExpiryTimeInSeconds) {
      return sessionExpiryTimeInSeconds + 10;
   }

   public static boolean isSecMailMobileLimitExceeds(Long policyId, Long loginId, String type, JSONObject requestObject) {
      Boolean isLimitExceeds = false;
      String colName = type.equals("MAIL") ? "SEC_MAIL_MAX_LIMIT" : "SEC_MOBILE_MAX_LIMIT";
      JSONArray secMail = UserUtil.getMailMobileData(loginId, type, false);
      Integer mailMobileMaxCount = (Integer)DBUtil.getColumnValue("SSPSecurity", colName, new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0));
      if (mailMobileMaxCount != -1 && mailMobileMaxCount <= secMail.length()) {
         isLimitExceeds = true;
         requestObject.put(colName, mailMobileMaxCount);
      }

      return isLimitExceeds;
   }

   public static int getMFAAccessModuleId(String moduleName, String endPointName) {
      try {
         Criteria mfaModuleIdCrit = new Criteria(Column.getColumn("SSPMFAEndpoint", "ENDPOINT_NAME"), endPointName, 0);
         mfaModuleIdCrit = mfaModuleIdCrit.and(new Criteria(Column.getColumn("SSPMFAEndpointModule", "MODULE_NAME"), moduleName, 0));
         DataObject dataObject = DBUtil.getDataObject("SSPMFAEndpointModule", mfaModuleIdCrit);
         if (!dataObject.isEmpty()) {
            return (Integer)dataObject.getFirstValue("SSPMFAEndpointModule", "MODULE_ID");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getMFAAccessModuleId method ", (Throwable)var4);
      }

      return 0;
   }
}
