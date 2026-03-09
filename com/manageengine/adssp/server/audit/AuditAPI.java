package com.manageengine.adssp.server.audit;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.reports.AuditLog;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.onpremise.audit.AuditInterface;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.api.MetaTableHandler;
import com.manageengine.adssp.server.db.api.QueryGeneratorFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.audit.BlockedUsersHistoryAuditReportHandler;
import com.manageengine.adssp.server.reports.querygenerator.AuditQueryGenerator;
import com.manageengine.adssp.server.reports.tableoperations.CreateAuditTable;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.workflow.WFConstants;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessPolicy;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessSpecifier;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMHandler.SCIM_OPERATION;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class AuditAPI implements WFConstants, AuditInterface {
   private static volatile AuditAPI handler = null;
   public static final List<String> AUDIT_EXCLUDE_COLUMN = Arrays.asList(
      "ERROR_MESSAGE", "STATUS", "NO_OF_ATTEMPT", "SENT_COUNT", "NOTIFICATION_SENT_TO", "NOTIFICATION_CATEGORY"
   );
   private static Logger logger = Logger.getLogger(AuditAPI.class.getName());

   public static AuditAPI getInstance() {
      if (handler == null) {
         synchronized (AuditAPI.class) {
            if (handler == null) {
               handler = new AuditAPI();
            }
         }
      }

      return handler;
   }

   public static JSONObject getAuditLogs(String actionType, JSONObject inputHash, String countColumn) {
      return getAuditLogs(actionType, inputHash, countColumn, null);
   }

   public static JSONObject getAuditLogs(String actionType, JSONObject inputHash, String countColumn, JSONObject requestObject) {
      JSONObject resultHash = new JSONObject();
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSetObj = null;
      boolean showAttempts = false;

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         Integer reportId = inputHash.optInt("REPORT_ID");
         inputHash.put("ACTION_TYPE", actionType);
         new QueryGeneratorFactory();
         AuditQueryGenerator qgObj = QueryGeneratorFactory.getInstance();
         String framedQuery = null;
         Future countFeature = null;
         statement = connection.createStatement();
         boolean export = (Boolean)inputHash.get("EXPORT");
         String reportType = "";
         if (requestObject != null) {
            reportType = requestObject.optString("REPORT_TYPE", "");
            inputHash.put("INHERIT_CHILD_OUS", !requestObject.optBoolean("DONT_INHERIT_OUS", false));
         } else {
            reportType = inputHash.optString("FILE_FORMAT", "-");
         }

         if (export) {
            if ("MFA_USAGE".equalsIgnoreCase(actionType) && 118 != inputHash.optInt("REPORT_ID")) {
               framedQuery = qgObj.generateQuery(actionType, inputHash);
            } else {
               framedQuery = qgObj.exportAuditQuery(actionType, inputHash);
            }
         } else {
            framedQuery = qgObj.generateQuery(actionType, inputHash);
            printLog("COUNT QUERY :::: ", framedQuery);
            if (!StringUtil.isEmpty(framedQuery)) {
               countFeature = Executors.newSingleThreadExecutor().submit(new AuditAPI.AuditAPIAction(framedQuery));
               int startIndex = inputHash.optInt("START_INDEX", 0);
               int numOfObjects = inputHash.optInt("END_INDEX", 25);
               String sortColumn = inputHash.optString("SORT_COLUMN");
               framedQuery = qgObj.getNavigationQuery(framedQuery, numOfObjects, startIndex, sortColumn);
            }
         }

         logger.log(Level.INFO, "Current Report Id is :: " + reportId);
         printLog("FRAMED QUERY EXEC :::::::::::::: ", framedQuery);
         Map statusMap = new HashMap();
         if (!export) {
            qgObj.getStatusMessage(framedQuery, statusMap, actionType, inputHash);
         }

         ArrayList resultList = new ArrayList();
         if (!StringUtil.isEmpty(framedQuery)) {
            resultSetObj = QueryUtil.executeQuery("Getting value from tables", statement, framedQuery, false);
            ResultSetMetaData rsmd = resultSetObj.getMetaData();
            JSONArray columnList = inputHash.optJSONArray("COLUMN_LIST");

            while (resultSetObj.next()) {
               Long time = 0L;
               JSONObject result = new JSONObject();

               for (int i = 0; i < columnList.length(); i++) {
                  String columnName = columnList.optJSONObject(i).optString("ATTRIB_COLUMN_NAME");
                  Long auditId = resultSetObj.getLong("AUDIT_ID");
                  Object value = null;

                  try {
                     if (!statusMap.isEmpty()) {
                        if ("ERROR_MESSAGE".equalsIgnoreCase(columnName)) {
                           if (actionType.equalsIgnoreCase("NOTIFICATION")) {
                              JSONObject notifyType = (JSONObject)statusMap.get(auditId);
                              value = notifyType.optJSONArray(resultSetObj.getString("ACTION_NAME")).get(0);
                           } else if (!actionType.equalsIgnoreCase("APPLICATION_ACCESS") && !actionType.equalsIgnoreCase("USER_PROVISIONING")) {
                              ArrayList statusList = (ArrayList)statusMap.get(auditId);
                              if (statusList != null) {
                                 value = statusList.get(0);
                                 Object statusType = statusList.get(1);
                                 if (value.toString().equalsIgnoreCase("adssp.login.common.error.no_such_account_for_choosen_domain")) {
                                    value = "adssp.login.error.invalid_user";
                                 }

                                 result.put("STATUS", statusType != null ? statusType : value.equals("adssp.common.text.success") ? 1 : 0);
                              }
                           } else {
                              ArrayList statusList = (ArrayList)statusMap.get(auditId);
                              if (!(Boolean)statusList.get(1)) {
                                 value = !StringUtil.isEmpty((String)statusList.get(0)) ? (String)statusList.get(0) : "adssp.common.text.failed";
                                 result.put("STATUS", 0);
                              } else {
                                 value = !StringUtil.isEmpty((String)statusList.get(0)) ? (String)statusList.get(0) : "adssp.common.text.success";
                                 result.put("STATUS", 1);
                              }
                           }
                        } else if ("STATUS".equalsIgnoreCase(columnName)
                           && (
                              actionType.equalsIgnoreCase("SSP_ACTION")
                                 || actionType.equalsIgnoreCase("USER_ATTEMPTS")
                                 || actionType.equalsIgnoreCase("NOTIFICATION")
                           )) {
                           if (!actionType.equalsIgnoreCase("SSP_ACTION") && !actionType.equalsIgnoreCase("USER_ATTEMPTS")) {
                              if (actionType.equalsIgnoreCase("NOTIFICATION")) {
                                 JSONObject notifyType = (JSONObject)statusMap.get(auditId);
                                 value = notifyType.optJSONArray(resultSetObj.getString("ACTION_NAME")).get(0);
                                 value = !((String)value).equalsIgnoreCase("adssp.common.text.success")
                                       && !((String)value).equalsIgnoreCase("ads.push_notification.pn_sent_success_txt")
                                       && !((String)value).equalsIgnoreCase("adssp.reports.ste_delivery_rep_success")
                                    ? 0
                                    : 1;
                              }
                           } else {
                              ArrayList statusList = (ArrayList)statusMap.get(auditId);
                              if (statusList != null) {
                                 value = statusList.get(1);
                              }
                           }
                        } else if ("NOTIFICATION_SENT_TO".equalsIgnoreCase(columnName) && actionType.equalsIgnoreCase("NOTIFICATION")) {
                           JSONObject notifyType = (JSONObject)statusMap.get(auditId);
                           value = notifyType.optJSONArray(resultSetObj.getString("ACTION_NAME")).get(1);
                        }
                     }

                     if (columnName.equalsIgnoreCase("SENT_COUNT") && inputHash.optBoolean("EXPORT", false)
                        || "MFA_USAGE".equalsIgnoreCase(actionType)
                           && "AUTHENTICATOR_CONFIG_NAME".equalsIgnoreCase(columnName)
                           && 118 != inputHash.optInt("REPORT_ID")) {
                        continue;
                     }

                     if ("STATUS_MESSAGE".equalsIgnoreCase(columnName) && !export && 118 == inputHash.optInt("REPORT_ID")) {
                        value = ((JSONObject)statusMap.get(String.valueOf(auditId))).optString(resultSetObj.getString("AUTHENTICATOR_ID"));
                        result.put("STATUS", value.equals("adssp.common.text.success") ? 1 : 0);
                     } else if ("STATUS_MESSAGE".equalsIgnoreCase(columnName)) {
                        ArrayList statusList = (ArrayList)statusMap.get(auditId);
                        if (statusList != null) {
                           value = statusList.get(0);
                           result.put("STATUS", statusList.get(1));
                        } else {
                           value = resultSetObj.getString(columnName);
                           result.put("STATUS", value.equals("adssp.common.text.success") ? 1 : 0);
                        }
                     } else if ((!columnName.equalsIgnoreCase("NO_OF_ATTEMPT") || resultSetObj.getLong("NO_OF_ATTEMPT") <= 1L)
                        && (!columnName.equalsIgnoreCase("SENT_COUNT") || resultSetObj.getLong("SENT_COUNT") <= 1L)) {
                        if (columnName.equalsIgnoreCase("POLICY_NAME")
                           || columnName.equalsIgnoreCase("CA_RULE_NAME")
                           || columnName.equalsIgnoreCase("NOTIFICATION_CATEGORY")
                           || columnName.equalsIgnoreCase("SCHEDULE_NAME")) {
                           String policyName = resultSetObj.getString(columnName.toUpperCase());
                           value = policyName != null && !policyName.isEmpty() ? policyName : "-";
                        } else if ("TIME".equalsIgnoreCase(columnName)) {
                           time = resultSetObj.getLong("TIME");
                           value = requestObject != null
                              ? TimeZoneUtil.getTimeInCustomFormat(time, requestObject)
                              : TimeZoneUtil.getTimeInCustomFormat(time, TimeZoneUtil.getCustomDateFormat(1L), rb);
                        } else if (columnName.equalsIgnoreCase("ENROLLED_BY")
                           && ("BACKUP_CODE_USAGE".equalsIgnoreCase(actionType) || "MFA_ENROLLMENT".equalsIgnoreCase(actionType))) {
                           String domainName = CommonUtil.isADSSPDomain(resultSetObj.getString("ENROLLED_BY_DOMAIN_NAME"))
                              ? rb.getString("adssp.common.text.adssp_authentication")
                              : resultSetObj.getString("ENROLLED_BY_DOMAIN_NAME");
                           value = resultSetObj.getString(columnName)
                              + (
                                 !StringUtil.isEmpty(resultSetObj.getString("ENROLLED_BY_DOMAIN_NAME"))
                                       && (
                                          !"MFA_ENROLLMENT".equalsIgnoreCase(actionType)
                                             || CommonUtil.isADSSPDomain(resultSetObj.getString("ENROLLED_BY_DOMAIN_NAME"))
                                       )
                                    ? " (" + domainName + ")"
                                    : ""
                              );
                        } else if (columnName.equalsIgnoreCase("AUTHENTICATOR_CONFIG_NAME")) {
                           value = resultSetObj.getString(columnName);
                           if (value == null) {
                              value = "-";
                           }

                           if (MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID.equals(resultSetObj.getLong("AUTHENTICATOR_ID"))
                              && !value.toString().equalsIgnoreCase("adssp.domain.enrollment.custom_totp_auth.heading")) {
                              value = rb.getString("adss.mfa.module.authenticator.custom_totp_prefix") + value;
                           } else if (MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID.equals(resultSetObj.getLong("AUTHENTICATOR_ID"))) {
                              value = rb.getString("adss.mfa.module.authenticator.custom_saml_prefix") + rb.getString(value.toString());
                           }
                        } else if ("IS_IDP_INITIATED".equalsIgnoreCase(columnName)) {
                           value = resultSetObj.getBoolean("IS_IDP_INITIATED") ? "idm.iamapps.custom.saml.idp_sso" : "idm.iamapps.custom.saml.sp_sso";
                        } else if ("PROVISION_OPERATION".equalsIgnoreCase(columnName)) {
                           value = resultSetObj.getLong("PROVISION_OPERATION") == SCIM_OPERATION.CREATE_USER
                              ? "adssp.reports.common.text_provisioning_create"
                              : "-";
                        } else if (AUDIT_EXCLUDE_COLUMN.contains(columnName) && value != null) {
                           value = CommonUtil.convertToType(value.toString(), 2000);
                        } else {
                           int colType = rsmd.getColumnType(resultSetObj.findColumn(columnName));
                           value = CommonUtil.convertToType(resultSetObj.getString(columnName), colType);
                        }
                     } else {
                        result.put("SHOW_ATTEMPTS", true);
                        showAttempts = true;
                     }

                     if ((actionType.equals("USER_ATTEMPTS") || actionType.equals("SSP_ACTION")) && columnName.equals("DOMAIN_NAME")) {
                        Object domainDisplayName = CommonUtil.isADSSPDomain(value.toString()) ? rb.getString("adssp.common.text.adssp_authentication") : value;
                        value = export ? domainDisplayName : value;
                        result.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
                     }

                     if (actionType.equalsIgnoreCase("NOTIFICATION") && columnName.equals("DOMAIN_NAME")) {
                        value = CommonUtil.isADSSPDomain(value.toString()) ? rb.getString("adssp.common.text.adssp_authentication") : value;
                     }
                  } catch (SQLException var35) {
                     printLog("SQL Exception occured while iterating result set objects.....", var35.getMessage());
                  }

                  if (value != null) {
                     if (!reportType.equalsIgnoreCase("xls")
                        && !reportType.equalsIgnoreCase("csv")
                        && !reportType.equalsIgnoreCase("csvde")
                        && !reportType.equalsIgnoreCase("xlsx")) {
                        result.put(columnName, value.toString());
                     } else {
                        result.put(columnName, StringUtil.escapeFormulaInjection(value.toString()));
                     }
                  }

                  if ("SSP_ACTION".equalsIgnoreCase(actionType)) {
                     result.put("LOGIN_ID", resultSetObj.getLong("LOGIN_ID"));
                     result.put("USER_ID", resultSetObj.getLong("USER_ID"));
                  }

                  if (103 == reportId || 403 == reportId || 404 == reportId) {
                     result.put("TYPE", resultSetObj.getString("TYPE"));
                  }

                  if (130 == inputHash.optInt("REPORT_ID") && !inputHash.optBoolean("EXPORT")) {
                     result.put("NO_OF_ATTEMPT", resultSetObj.getInt("NO_OF_ATTEMPT"));
                     if (resultSetObj.getLong("NO_OF_ATTEMPT") > 1L) {
                        result.put("SHOW_ATTEMPTS", true);
                        showAttempts = true;
                     }
                  }
               }

               if (AuditMgmtUtil.AUTH_DETAILS_AVAILABLE_REPORTS.contains(inputHash.optInt("REPORT_ID")) && inputHash.optBoolean("EXPORT")) {
                  result.put("AUTHENTICATOR_CONFIG_NAME", getAuthenticatorDetailsForExport(resultSetObj.getLong("AUDIT_ID"), resultSetObj, rb));
               } else if (AuditMgmtUtil.AUTH_DETAILS_AVAILABLE_REPORTS.contains(inputHash.optInt("REPORT_ID"))) {
                  JSONArray authDetails = getMFAUsageAuthenticatorDetails(resultSetObj.getLong("AUDIT_ID"), resultSetObj, rb);
                  result.put("AUTHENTICATOR_AUDIT_DETAILS", authDetails);
                  result.put(
                     "AUTH_COLUMNS_LIST",
                     new JSONArray()
                        .put(
                           new JSONObject()
                              .put("ATTRIB_COLUMN_NAME", "AUTHENTICATOR_CONFIG_NAME")
                              .put("ATTRIB_DISP_NAME", "adssp.reports.mfa_audit.authenticator")
                        )
                        .put(new JSONObject().put("ATTRIB_COLUMN_NAME", "TIME").put("ATTRIB_DISP_NAME", "adssp.reports.mfa_audit.access_time"))
                        .put(
                           new JSONObject()
                              .put("ATTRIB_COLUMN_NAME", "ACCESS_MODE_DISPLAY_NAME")
                              .put("ATTRIB_DISP_NAME", "adssp.reports.mfa_audit.endpoint_type")
                        )
                        .put(new JSONObject().put("ATTRIB_COLUMN_NAME", "ACCESS_IP").put("ATTRIB_DISP_NAME", "adssp.reports.agent_report.ip"))
                        .put(new JSONObject().put("ATTRIB_COLUMN_NAME", "ACCESS_HOST_NAME").put("ATTRIB_DISP_NAME", "adssp.reports.mfa_audit.attemptedfrom"))
                        .put(new JSONObject().put("ATTRIB_COLUMN_NAME", "STATUS_MESSAGE").put("ATTRIB_DISP_NAME", "adssp.reports.mfa_audit.status_message"))
                  );
               }

               Long countOccurence = 1L;

               try {
                  countOccurence = resultSetObj.getLong(countColumn);
               } catch (SQLException var34) {
                  printLog("SQL Exception occured while iterating result set objects.....", var34.getMessage());
               }

               result.put(countColumn, countOccurence.toString());
               resultList.add(result);
            }

            resultHash.put("SHOW_ATTEMPTS", showAttempts);
         }

         resultHash.putOpt("RESULTLIST", resultList);
         resultHash.put("TOTALCOUNT", !StringUtil.isEmpty(framedQuery) && countFeature != null && countFeature.get() != null ? countFeature.get() : 0);
      } catch (Exception var36) {
         logger.log(Level.SEVERE, "Exception while getting audit logs", (Throwable)var36);
      } finally {
         DBUtil.closeQuietly(connection, resultSetObj, statement);
      }

      return resultHash;
   }

   private static void printLog(String printName, String printValue) {
      String logLevel = ADSSPPersUtil.getSyMParameter("LogLevel");
      if (logLevel.equalsIgnoreCase("DEBUG")) {
         logger.log(Level.INFO, printName + " :: " + printValue);
      }
   }

   public static void addNotificationAuditLogs(Hashtable deliveryProps) {
      logger.log(Level.FINEST, "Audit Logs for Mail notification" + deliveryProps);

      class Action extends Thread {
         Hashtable deliveryProps;

         Action(Hashtable deliveryProps) {
            this.deliveryProps = deliveryProps;
         }

         @Override
         public void run() {
            try {
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
               String tableName = "SSPNotificationAudit";
               if (!ReportUtil.isAuditTableExist(tableName) && !CreateAuditTable.create(tableName)) {
                  return;
               }

               Enumeration e = this.deliveryProps.keys();

               while (e.hasMoreElements()) {
                  String objectGuid = (String)e.nextElement();
                  Hashtable mailProps = (Hashtable)this.deliveryProps.get(objectGuid);
                  Long deliveredTime = (Long)mailProps.get("DELIVERED_TIME");
                  if (deliveredTime == null) {
                     deliveredTime = -1L;
                  }

                  HashMap<String, Object> notificationAuditProps = new HashMap<>();
                  notificationAuditProps.put("DOMAIN_NAME", (String)mailProps.get("DOMAIN_NAME"));
                  notificationAuditProps.put("NAME", (String)mailProps.get("NAME"));
                  notificationAuditProps.put("ACTION_NAME", (String)mailProps.get("ACTION_NAME"));
                  notificationAuditProps.put(
                     "NOTIFICATION_CATEGORY",
                     mailProps.getOrDefault("NOTIFICATION_CATEGORY", "adssp.reports.audit_report.notification_delivery_report.category.enduser")
                  );
                  notificationAuditProps.put("NOTIFICATION_TYPE", (String)mailProps.get("NOTIFICATION_TYPE"));
                  notificationAuditProps.put("TIME", (Long)mailProps.get("MAIL_SENT_TIME"));
                  notificationAuditProps.put("DELIVERED_TIME", deliveredTime);
                  notificationAuditProps.put("SCHEDULE_NAME", mailProps.getOrDefault("SCHEDULE_NAME", ""));
                  String domainList = "";
                  if (mailProps.get("DOMAIN_LIST") != null && !((String)mailProps.get("DOMAIN_LIST")).equalsIgnoreCase("")) {
                     domainList = (String)mailProps.get("DOMAIN_LIST");
                  }

                  String status = (String)mailProps.get("STATUS");
                  if (status.equals("550 5.4.6")) {
                     mailProps.put("STATUS", "adssp.common.text.unusual_activity");
                  }

                  if (!status.equals("adssp.common.text.success") && !status.equals("ads.push_notification.pn_sent_success_txt")) {
                     notificationAuditProps.put("ERROR_MESSAGE", StringUtil.scriptEscape(status));
                  } else {
                     notificationAuditProps.put("ERROR_MESSAGE", StringUtil.scriptEscape(status));
                  }

                  JSONObject sentToObjects = (JSONObject)mailProps.get("NOTIFICATION_SENT_TO");
                  if (sentToObjects != null && !sentToObjects.isEmpty()) {
                     Iterator statusKey = sentToObjects.keys();

                     while (statusKey.hasNext()) {
                        String key = (String)statusKey.next();
                        ArrayList sentTo = (ArrayList)sentToObjects.get(key);
                        if (key.equals("550 5.4.6")) {
                           key = "adssp.common.text.unusual_activity";
                        }

                        notificationAuditProps.put("NOTIFICATION_SENT_TO", String.join(",", sentTo));
                        notificationAuditProps.put("ERROR_MESSAGE", StringUtil.scriptEscape(key));
                        AuditOperation.getInstance(tableName).addAudit(notificationAuditProps);
                        JSONObject jsonLog = AuditAPI.getInstance()
                           .setNotificationAuditProps(
                              (String)mailProps.get("NAME"),
                              (String)mailProps.get("DOMAIN_NAME"),
                              (String)mailProps.get("ACTION_NAME"),
                              (String)mailProps.get("NOTIFICATION_TYPE"),
                              (Long)mailProps.get("MAIL_SENT_TIME"),
                              deliveredTime,
                              (String)mailProps.get("STATUS"),
                              domainList,
                              String.join(",", sentTo)
                           );
                        LogForwarderAPI.getInstance().sendMessage(jsonLog);
                     }
                  } else {
                     AuditOperation.getInstance(tableName).addAudit(notificationAuditProps);
                     JSONObject jsonLog = AuditAPI.getInstance()
                        .setNotificationAuditProps(
                           (String)mailProps.get("NAME"),
                           (String)mailProps.get("DOMAIN_NAME"),
                           (String)mailProps.get("ACTION_NAME"),
                           (String)mailProps.get("NOTIFICATION_TYPE"),
                           (Long)mailProps.get("MAIL_SENT_TIME"),
                           deliveredTime,
                           (String)mailProps.get("STATUS"),
                           domainList,
                           "-"
                        );
                     LogForwarderAPI.getInstance().sendMessage(jsonLog);
                  }
               }
            } catch (Exception var15) {
               AuditAPI.logger.log(Level.SEVERE, "Exception while adding audit logs", (Throwable)var15);
            }
         }
      }

      Action acn = new Action(deliveryProps);
      acn.start();
   }

   public static void notifyDeliveryReport(
      String loginName, String domainName, String objectGUID, String actionName, String notificationCategory, String type, String errMsg, String contact
   ) {
      notifyDeliveryReport(loginName, domainName, objectGUID, actionName, notificationCategory, type, errMsg, contact, null);
   }

   public static void notifyDeliveryReport(
      String loginName,
      String domainName,
      String objectGUID,
      String actionName,
      String notificationCategory,
      String type,
      String errMsg,
      String contact,
      String scheduleName
   ) {
      Hashtable auditLogs = new Hashtable();
      Hashtable auditProps = new Hashtable();

      try {
         JSONObject sentToObject = new JSONObject();
         if (contact != null) {
            getInstance().updateNotificationDeliveryStatusDetails(sentToObject, errMsg, contact);
         }

         auditProps.put("ACTION_NAME", actionName);
         auditProps.put("NOTIFICATION_CATEGORY", notificationCategory);
         auditProps.put("DOMAIN_NAME", domainName);
         auditProps.put("NOTIFICATION_TYPE", type);
         auditProps.put("MAIL_SENT_TIME", System.currentTimeMillis());
         auditProps.put("STATUS", errMsg);
         auditProps.put("NAME", loginName);
         auditProps.put("NOTIFICATION_SENT_TO", sentToObject);
         if (!StringUtil.isEmpty(scheduleName)) {
            auditProps.put("SCHEDULE_NAME", scheduleName);
         }

         auditLogs.put(objectGUID, auditProps);
         getInstance();
         addNotificationAuditLogs(auditLogs);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in notifyDeliveryReport method :: " + var12.getMessage(), (Throwable)var12);
      }
   }

   public void addAuditLog(Long loginId, Long userId, String action, long time, String host, String ip, Hashtable props, Integer status, String statusMessage) {
      this.addAuditLog(loginId, userId, action, time, host, ip, props, status, statusMessage, null);
   }

   public void addAuditLog(
      Long loginId, Long userId, String action, long time, String host, String ip, Hashtable props, Integer status, String statusMessage, String accessMode
   ) {
      logger.log(Level.INFO, "Entered into addAuditLog !!");

      class Action extends Thread {
         Long loginId;
         Long userId;
         String action;
         long time;
         String host;
         String ip;
         Hashtable props;
         Integer status;
         String statusMessage;
         String accessMode;

         Action(
            Long loginId,
            Long userId,
            String action,
            long time,
            String host,
            String ip,
            Hashtable props,
            Integer status,
            String statusMessage,
            String accessMode
         ) {
            this.loginId = loginId;
            this.userId = userId;
            this.action = action;
            this.time = time;
            this.host = host;
            this.ip = ip;
            this.props = props;
            this.status = status;
            this.statusMessage = statusMessage;
            this.accessMode = accessMode;
         }

         @Override
         public void run() {
            try {
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
               new HashMap();
               String tableName = "SSPAudit";
               if (!AuditAPI.this.checkAndCreateAuditTable(tableName)) {
                  return;
               }

               HashMap<String, Object> sspAuditProps = new HashMap<>();
               sspAuditProps.put("LOGIN_ID", this.loginId);
               sspAuditProps.put("USER_ID", this.userId);
               sspAuditProps.put("TIME", this.time);
               sspAuditProps.put("TYPE", this.action);
               Map result = (HashMap)AccessURLHandler.getHostDetails(this.ip);
               sspAuditProps.put("HOST", (String)result.get("host"));
               sspAuditProps.put("IP", (String)result.get("ip"));
               sspAuditProps.put("STATUS", this.status);
               if (this.accessMode != null) {
                  sspAuditProps.put("ACCESS_MODE", this.accessMode);
               } else {
                  sspAuditProps.put("ACCESS_MODE", "NULL");
               }

               if (this.statusMessage.equals("adssp.common.text.success")) {
                  sspAuditProps.put("ERROR_MESSAGE", StringUtil.scriptEscape(this.statusMessage));
               } else {
                  sspAuditProps.put("ERROR_MESSAGE", StringUtil.scriptEscape(this.statusMessage));
               }

               AuditOperation.getInstance(tableName).addAudit(sspAuditProps);
               Properties loginProp = com.manageengine.ads.fw.util.CommonUtil.getLoginProperties(this.userId, "USER_ID");
               JSONObject jsonLog = AuditAPI.getInstance()
                  .setAuditProps(
                     loginProp.getProperty("NAME"),
                     loginProp.getProperty("DOMAINNAME"),
                     this.time,
                     this.action,
                     this.ip,
                     (String)result.get("host"),
                     this.accessMode,
                     rb.getString(StringUtil.scriptEscape(this.statusMessage))
                  );
               if (this.props != null && !this.props.isEmpty()) {
                  jsonLog.put("UPDATED_ATTRIBUTES", this.props.toString());
               }

               AuditAPI.logger.log(Level.INFO, "calling logForwarder : " + jsonLog.toString());
               LogForwarderAPI.getInstance().sendMessage(jsonLog);
            } catch (Exception var7) {
               AuditAPI.logger.log(Level.SEVERE, "Exception in addAuditLog thread", (Throwable)var7);
            }

            AuditAPI.logger.log(Level.INFO, "End of addAuditLog !!");
         }
      }

      Action acn = new Action(loginId, userId, action, time, host, ip, props, status, statusMessage, accessMode);
      acn.start();
   }

   public synchronized boolean checkAndCreateAuditTable(String tableName) {
      return !ReportUtil.isAuditTableExist(tableName) ? CreateAuditTable.create(tableName) : true;
   }

   public JSONObject setAuditProps(
      String loginName, String domainName, long time, String action, String ip, String hostname, String accessMode, String statusMessage
   ) {
      JSONObject jsonLog = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         jsonLog.put("LOGIN NAME", loginName);
         jsonLog.put("DOMAIN NAME", domainName);
         jsonLog.put("TIME", time);
         jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime(new JSONObject(), null));
         jsonLog.put("ACTION_NAME", rb.getString(action));
         if (hostname.equalsIgnoreCase("")) {
            Map result = (HashMap)AccessURLHandler.getHostDetails(ip);
            ip = (String)result.get("ip");
            hostname = (String)result.get("host");
         }

         jsonLog.put("HOST", hostname);
         jsonLog.put("IP", ip);
         if (accessMode != null && !accessMode.equalsIgnoreCase("")) {
            if (accessMode.equalsIgnoreCase("NApp_Android")) {
               accessMode = rb.getString("adssp.reports.access_mode.android_app");
            } else if (accessMode.equalsIgnoreCase("MApp")) {
               accessMode = rb.getString("adssp.reports.access_mode.mobile_site");
            } else if (accessMode.equalsIgnoreCase("NApp_IOS")) {
               accessMode = rb.getString("adssp.reports.audit_report.notification.ios");
            } else if (accessMode.equalsIgnoreCase("WebPage")) {
               accessMode = rb.getString("adssp.reports.access_mode.webpage");
            } else if ("SyncAgent".equalsIgnoreCase(accessMode)) {
               accessMode = rb.getString("adssp.reports.access_mode.syncAgent");
            }

            jsonLog.put("ACCESS_MODE", accessMode);
         }

         jsonLog.put("STATUS", rb.getString(statusMessage));
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception while setting auditProps", (Throwable)var13);
      }

      return jsonLog;
   }

   public JSONObject setNotificationAuditProps(
      String loginName,
      String domainName,
      String actionName,
      String notificationType,
      Long mailSentTime,
      Long deliveredTime,
      String status,
      String domainList,
      String sentTo
   ) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONObject jsonLog = new JSONObject();

      try {
         if (domainList.equalsIgnoreCase("")) {
            jsonLog.put("DOMAIN_NAME", domainName);
         } else {
            jsonLog.put("DOMAIN_LIST", domainList);
         }

         jsonLog.put("NAME", loginName);
         jsonLog.put("ACTION_NAME", rb.getString(actionName));
         jsonLog.put("NOTIFICATION_TYPE", rb.getString(notificationType));
         jsonLog.put("TIME", mailSentTime);
         jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime(new JSONObject(), null));
         jsonLog.put("DELIVERED_TIME", deliveredTime);
         jsonLog.put("NOTIFICATION_SENT_TO", sentTo);
         jsonLog.put("STATUS", StringUtil.scriptEscape(rb.getString(status)));
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception while setting notification audit props", (Throwable)var13);
      }

      return jsonLog;
   }

   public JSONObject setBulkAuditProps(String dName, String usersList, String actionName, long currentTimeMillis) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONObject jsonLog = new JSONObject();

      try {
         jsonLog.put("DOMAIN_NAME", dName);
         jsonLog.put("USERS_LIST", usersList.toString());
         jsonLog.put("ACTION_NAME", rb.getString(actionName));
         jsonLog.put("TIME", System.currentTimeMillis());
         jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime(new JSONObject(), null));
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while setting bulk audit props", (Throwable)var9);
      }

      return jsonLog;
   }

   public void addUserAttemptsAuditLog(
      String ip, String accessMode, String loginName, String domainName, String auditType, String errMsg, int status, Long policyId
   ) {
      this.addUserAttemptsAuditLog(ip, accessMode, loginName, domainName, auditType, errMsg, System.currentTimeMillis(), status, policyId);
   }

   public void addUserAttemptsAuditLog(
      String ip, String accessMode, String loginName, String domainName, String auditType, String errMsg, Long time, int status, Long policyId
   ) {
      try {
         logger.log(
            Level.INFO,
            "User attempts Audit :: LoginName : " + loginName + " DomainName : " + domainName + " AuditType : " + auditType + " ErrorMessage : " + errMsg
         );
         String policyName = "-";
         String CARuleName = "-";
         if (policyId == null) {
            Long auditPolicyId = null;
            if ("ADSelfService Plus Authentication".equals(domainName)) {
               auditPolicyId = PolicyHandler.getTechnicianPolicyID();
            } else {
               auditPolicyId = PolicyHandler.getPolicyId(domainName, loginName);
            }

            policyName = auditPolicyId != null ? PolicyHandler.getPolicyName(auditPolicyId) : policyName;
         } else if (policyId > 0L) {
            policyName = PolicyHandler.getPolicyName(policyId);
         }

         if (CAPUtil.isCondtionalAccessEnabled()) {
            ConditionalAccessSpecifier CASpecifier = PolicyHandler.getPolicyAccessSpecifier();
            if (CASpecifier != null) {
               ConditionalAccessPolicy CAPolicy = CASpecifier.getConditionalAccessPolicy();
               CARuleName = CAPolicy.getPolicyName();
            }
         }

         AuditLog.addUserAttemptsAuditLog(loginName, domainName, auditType, errMsg, time, status, ip, accessMode, policyName, CARuleName);
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception while adding user attempt audit log", (Throwable)var17);
      } finally {
         logger.log(Level.INFO, "End of addUserAttemptsAuditLog !!");
      }
   }

   public static void updateWorkflowAudit(JSONArray updatedRequests) {
      try {
         if (updatedRequests != null) {
            for (int i = 0; i < updatedRequests.length(); i++) {
               JSONObject request = updatedRequests.getJSONObject(i);
               String previousRequestStatus = request.has("REQUEST_STATUS_PREVIOUS") ? request.optString("REQUEST_STATUS_PREVIOUS", null) : "";
               String workflowStatus = request.optString("WORKFLOW_STATUS", null);
               String requestStatus = request.optString("REQUEST_STATUS", null);
               if (request.optString("REQUEST_ACTION_TYPE", null).equals("adssp.config.admin_tools.helpdesk.action_self_update")
                  && !previousRequestStatus.equalsIgnoreCase(requestStatus)) {
                  Long loginId = request.getLong("LOGIN_ID");
                  Long userId = SelfServiceHandler.getUserId(loginId);
                  JSONObject providerDetail = WorkflowConfigHandler.getProviderDetail(request.optString("WF_PROVIDER_ACTION_ID", null));
                  String host = providerDetail != null && providerDetail.has("HOST") ? providerDetail.optString("HOST", null) : "";
                  if (requestStatus.equals("adssp.workflow.request_status.closed")
                     && workflowStatus.equalsIgnoreCase("adssp.workflow.workflow_status.commited")) {
                     getInstance()
                        .addAuditLog(
                           loginId,
                           userId,
                           "audit.action.self_update",
                           request.getLong("UPDATED_TIME"),
                           host,
                           host,
                           new Hashtable(),
                           1,
                           "adssp.common.text.success",
                           "WebPage"
                        );
                  } else if (requestStatus.equals("adssp.workflow.request_status.rejected")) {
                     getInstance()
                        .addAuditLog(
                           loginId,
                           userId,
                           "audit.action.self_update",
                           request.getLong("UPDATED_TIME"),
                           host,
                           host,
                           new Hashtable(),
                           -1,
                           "adssp.common.text.rejected",
                           "WebPage"
                        );
                  }
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
      }
   }

   public static JSONArray getMFAUsageAuthenticatorDetails(Long auditId, ResultSet auditResultSet, ADSSPResourceBundle rb) {
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSetObj = null;
      StringBuffer sql = new StringBuffer();
      JSONArray authDetailsArray = new JSONArray();

      try {
         String baseTableName = auditResultSet.getString("BASE_TABLE");
         String authTableName = "SSPAuthenticatorAudit" + (baseTableName.contains("_") ? baseTableName.substring(baseTableName.lastIndexOf("_")) : "");
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         statement = connection.createStatement();
         sql.append("SELECT ");

         for (int i = 0; i < AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS.length; i++) {
            if ("ACCESS_MODE_DISPLAY_NAME".equalsIgnoreCase(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i])) {
               sql.append("SSPMFAAccessMode." + AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i]);
            } else {
               sql.append(authTableName + "." + AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i]);
            }

            sql.append(", ");
         }

         sql.delete(sql.lastIndexOf(","), sql.length());
         sql.append(" FROM " + authTableName);
         sql.append(" INNER JOIN " + baseTableName + " on " + baseTableName + "." + "AUDIT_ID" + " = " + authTableName + "." + "AUDIT_ID");
         sql.append(" INNER JOIN SSPMFAAccessMode on " + authTableName + "." + "ACCESS_MODE_ID" + " = " + "SSPMFAAccessMode" + "." + "ACCESS_MODE_ID");
         sql.append(" WHERE " + baseTableName + "." + "AUDIT_ID" + " = '").append(auditId).append("'");
         sql.append(" ORDER BY " + authTableName + ".TIME ASC");
         resultSetObj = QueryUtil.executeQuery("Getting Auth details for a audit ", statement, sql.toString(), false);

         while (resultSetObj.next()) {
            JSONObject authDetails = new JSONObject();

            for (String columnName : AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS) {
               if ("TIME".equalsIgnoreCase(columnName)) {
                  authDetails.put(
                     columnName,
                     TimeZoneUtil.getTimeInCustomFormat(
                        resultSetObj.getLong("TIME"), TimeZoneUtil.getCustomDateFormat(1L), ResourceBundleMgr.getInstance().getBundle()
                     )
                  );
               } else if ("AUTHENTICATOR_CONFIG_NAME".equalsIgnoreCase(columnName)) {
                  String authName = resultSetObj.getString(columnName);
                  if (MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID.equals(resultSetObj.getLong(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[0]))) {
                     authName = rb.getString("adss.mfa.module.authenticator.custom_totp_prefix") + authName;
                  }

                  if (MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID.equals(resultSetObj.getLong(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[0]))) {
                     authName = rb.getString("adss.mfa.module.authenticator.custom_saml_prefix") + rb.getString(authName);
                  }

                  authDetails.put(columnName, authName);
               } else {
                  authDetails.put(columnName, resultSetObj.getString(columnName));
               }
            }

            authDetailsArray.put(authDetails);
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, " Exception in getMFAUsageAuthenticatorDetails ", (Throwable)var20);
      } finally {
         DBUtil.closeQuietly(connection, resultSetObj, statement);
      }

      return authDetailsArray;
   }

   public static String getAuthenticatorDetailsForExport(Long auditId, ResultSet auditResultSet, ADSSPResourceBundle rb) {
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSetObj = null;
      StringBuffer sql = new StringBuffer();
      StringBuffer authDetails = new StringBuffer();

      try {
         String baseTableName = auditResultSet.getString("BASE_TABLE");
         String authTableName = "SSPAuthenticatorAudit" + (baseTableName.contains("_") ? baseTableName.substring(baseTableName.lastIndexOf("_")) : "");
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         statement = connection.createStatement();
         sql.append("SELECT ");

         for (int i = 0; i < AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS.length; i++) {
            if ("ACCESS_MODE_DISPLAY_NAME".equalsIgnoreCase(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i])) {
               sql.append("SSPMFAAccessMode." + AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i]);
            } else {
               sql.append(authTableName + "." + AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i]);
            }

            sql.append(", ");
         }

         sql.delete(sql.lastIndexOf(","), sql.length());
         sql.append(" FROM " + authTableName);
         sql.append(" INNER JOIN " + baseTableName + " on " + baseTableName + "." + "AUDIT_ID" + " = " + authTableName + "." + "AUDIT_ID");
         sql.append(" INNER JOIN SSPMFAAccessMode on " + authTableName + "." + "ACCESS_MODE_ID" + " = " + "SSPMFAAccessMode" + "." + "ACCESS_MODE_ID");
         sql.append(" WHERE " + baseTableName + ".AUDIT_ID = '").append(auditId).append("'");
         resultSetObj = QueryUtil.executeQuery("Getting Auth details for a audit ", statement, sql.toString(), false);

         while (resultSetObj.next()) {
            for (int i = 1; i < AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS.length; i++) {
               if (!AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i].equalsIgnoreCase("STATUS_TYPE")) {
                  if ("TIME".equalsIgnoreCase(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i])) {
                     authDetails.append(
                        TimeZoneUtil.getTimeInCustomFormat(
                           resultSetObj.getLong("TIME"), TimeZoneUtil.getCustomDateFormat(1L), ResourceBundleMgr.getInstance().getBundle()
                        )
                     );
                  } else if (!"AUTHENTICATOR_CONFIG_NAME".equalsIgnoreCase(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i])
                     && !"STATUS_MESSAGE".equalsIgnoreCase(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i])
                     && !"ACCESS_MODE_DISPLAY_NAME".equalsIgnoreCase(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i])) {
                     authDetails.append(resultSetObj.getString(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i]));
                  } else {
                     authDetails.append(rb.getString(resultSetObj.getString(AuditMgmtUtil.MFA_USAGE_AUTH_DETAILS_COLUMNS[i])));
                  }

                  authDetails.append(" - ");
               }
            }

            authDetails.delete(authDetails.lastIndexOf(" - "), authDetails.length());
            if (!resultSetObj.isLast()) {
               authDetails.append("\n\n");
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, " Exception in getAuthenticatorAuditResultSet method ", (Throwable)var15);
      } finally {
         DBUtil.closeQuietly(connection, resultSetObj, statement);
      }

      return authDetails.toString();
   }

   public void addBlockedUserAudit(Long loginId, Long policyId, Long blockedTime, Long unblockTime, int badAttemptsCount, Long resetAttemptsTime) {
      class Action extends Thread {
         private final Long loginId;
         private final Long policyId;
         private final Long blockedTime;
         private final Long unblockTime;
         private final int badAttemptsCount;
         private final Long resetAttemptsTime;

         Action(Long loginId, Long policyId, Long blockedTime, Long unblockTime, int badAttemptsCount, Long resetAttemptsTime) {
            this.loginId = loginId;
            this.policyId = policyId;
            this.blockedTime = blockedTime;
            this.unblockTime = unblockTime;
            this.badAttemptsCount = badAttemptsCount + 1;
            this.resetAttemptsTime = resetAttemptsTime;
         }

         @Override
         public void run() {
            try {
               String tableName = BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName();
               if (!ReportUtil.isAuditTableExist(tableName) && !CreateAuditTable.create(tableName)) {
                  return;
               }

               Hashtable user = ADSSPUserHandler.getUser(this.loginId);
               String loginName = (String)user.get("NAME");
               String domainName = (String)user.get("DOMAIN_NAME");
               String policyName = PolicyHandler.getPolicyName(this.policyId);
               DataObject dO = DBUtil.getPersistence().constructDataObject();
               Row row = new Row(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName());
               row.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName(), loginName);
               row.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName(), domainName);
               row.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.POLICY_NAME.getName(), policyName);
               row.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName(), this.blockedTime);
               row.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName(), this.unblockTime);
               row.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BAD_ATTEMPTS_COUNT.getName(), this.badAttemptsCount);
               row.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.ATTEMPTS_RESET_TIME.getName(), this.resetAttemptsTime);
               dO.addRow(row);
               DBUtil.getPersistence().update(dO);
            } catch (Exception var8) {
               AuditAPI.logger.log(Level.SEVERE, "Exception while adding userBlockingLog: " + var8.getMessage(), (Throwable)var8);
            }
         }
      }

      Action action = new Action(loginId, policyId, blockedTime, unblockTime, badAttemptsCount, resetAttemptsTime);
      action.start();
   }

   public void addUserUnblockedAudit(final String technician, List<Map<String, String>> usersToBeUnblocked) {
      class Action extends Thread {
         private final List<Map<String, String>> usersToBeUnblocked;

         Action(List<Map<String, String>> usersToBeUnblocked) {
            this.usersToBeUnblocked = usersToBeUnblocked;
         }

         @Override
         public void run() {
            try {
               String tableName = BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName();
               RelationalAPI relationalAPI = RelationalAPI.getInstance();
               List<Map<String, String>> allUsersList = new ArrayList<>();
               Connection connection = null;

               try {
                  Map<String, List<Map<String, String>>> domainGroupedUsers = new HashMap<>();

                  for (Map<String, String> user : this.usersToBeUnblocked) {
                     String domain = user.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName());
                     domainGroupedUsers.computeIfAbsent(domain, k -> {
                        return new ArrayList<>();
                     }).add(user);
                  }

                  connection = relationalAPI.getConnection();

                  for (Entry<String, List<Map<String, String>>> entry : domainGroupedUsers.entrySet()) {
                     String domainName = entry.getKey();
                     List<Map<String, String>> usersInDomain = entry.getValue();
                     long currentSystemTime = System.currentTimeMillis();
                     int batchSize = 500;

                     for (int i = 0; i < usersInDomain.size(); i += batchSize) {
                        List<String> userNames = new ArrayList<>();
                        int length = Math.min(i + batchSize, usersInDomain.size());

                        for (int j = i; j < length; j++) {
                           Map<String, String> curUser = usersInDomain.get(j);
                           allUsersList.add(curUser);
                           userNames.add(curUser.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName()));
                        }

                        Criteria userNameCriteria = new Criteria(
                           new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName()),
                           userNames.toArray(new String[0]),
                           8
                        );
                        Criteria domainNameCriteria = new Criteria(
                           new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName()), domainName, 0
                        );
                        Criteria unblockTimeCriteria = new Criteria(
                           new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName()),
                           currentSystemTime,
                           5
                        );
                        userNameCriteria = userNameCriteria.and(domainNameCriteria).and(unblockTimeCriteria);
                        DataObject dataObject = DBUtil.getDataObject(tableName, userNameCriteria);
                        Iterator itr = dataObject.getRows(tableName);

                        while (itr.hasNext()) {
                           Row currentRow = (Row)itr.next();
                           String userName = String.valueOf(
                              currentRow.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName())
                           );

                           for (Map user : allUsersList) {
                              if (user.get("LOGIN_NAME").equals(userName)) {
                                 allUsersList.remove(user);
                                 break;
                              }
                           }

                           currentRow.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCKED_BY.getName(), technician);
                           currentRow.set(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName(), currentSystemTime);
                           dataObject.updateRow(currentRow);
                        }

                        DBUtil.getPersistence().update(dataObject);
                     }
                  }
               } catch (Exception var29) {
                  AuditAPI.logger.log(Level.SEVERE, "Exception occurred in construction of batch update statement while unblocking users ", (Throwable)var29);
               } finally {
                  CommonUtil.closeResources(connection);
               }

               for (Map<String, String> userx : allUsersList) {
                  String loginName = userx.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName());
                  Long unblockTime = Long.valueOf(userx.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName()));
                  Long blockedTime = Long.valueOf(userx.get("INVALID_ANS_TIME"));
                  String domainName = userx.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName());
                  JSONObject properties = new JSONObject();
                  JSONArray columns = new JSONArray();
                  properties.put("TABLE_NAME", tableName);
                  properties.put("FROM_TIME", blockedTime);
                  properties.put("TO_TIME", unblockTime);
                  JSONObject criteria1 = new JSONObject();
                  criteria1.put("COLUMN_NAME", BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName());
                  criteria1.put("COLUMN_VALUE", blockedTime);
                  criteria1.put("COMPARATOR", 0);
                  JSONObject criteria2 = new JSONObject();
                  criteria2.put("COLUMN_NAME", BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName());
                  criteria2.put("COLUMN_VALUE", loginName);
                  criteria2.put("COMPARATOR", 0);
                  JSONObject criteria3 = new JSONObject();
                  criteria3.put("COLUMN_NAME", BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName());
                  criteria3.put("COLUMN_VALUE", domainName);
                  criteria3.put("COMPARATOR", 0);
                  columns.put(criteria1);
                  columns.put(criteria2);
                  columns.put(criteria3);
                  properties.put("COLUMNS", columns);
                  List<String> tableNames = MetaTableHandler.getLookUpTableNames(properties);
                  if (!tableNames.isEmpty()) {
                     tableName = tableNames.get(tableNames.size() - 1);
                  }

                  AuditAPI.logger.log(Level.INFO, "Unblocking blocked user {0} present in the table: {1}", new Object[]{loginName + domainName, tableName});
                  UpdateQuery updateQuery = new UpdateQueryImpl(tableName);
                  Criteria crit = new Criteria(
                     new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName()), blockedTime, 0
                  );
                  Criteria crit1 = new Criteria(
                     new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName()), loginName, 0
                  );
                  Criteria crit2 = new Criteria(
                     new Column(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName()), domainName, 0
                  );
                  crit = crit.and(crit1).and(crit2);
                  updateQuery.setCriteria(crit);
                  updateQuery.setUpdateColumn(
                     BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName(), System.currentTimeMillis()
                  );
                  updateQuery.setUpdateColumn(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCKED_BY.getName(), technician);
                  DBUtil.getPersistence().update(updateQuery);
               }
            } catch (Exception var31) {
               AuditAPI.logger.log(Level.SEVERE, "Exception while adding unblock user audit " + var31.getMessage() + " " + var31);
            }
         }
      }

      Action action = new Action(usersToBeUnblocked);
      action.start();
   }

   public static void forwardLog(String loginName, String domainName, String dateTime, String actionName, String statusMsg) {
      Long currentTime = System.currentTimeMillis();
      JSONObject jsonLog = new JSONObject();
      jsonLog.put("LOGIN_NAME", loginName);
      jsonLog.put("DOMAIN_NAME", domainName);
      jsonLog.put("TIME", currentTime);
      jsonLog.put("DATE_TIME", dateTime);
      jsonLog.put("ACTION_NAME", actionName);
      jsonLog.put("STATUS", statusMsg);
      LogForwarderAPI.getInstance().sendMessage(jsonLog);
   }

   public int[] getAuditCount(Map countQueryMap, boolean includeOUs) {
      Statement stmt = null;
      ResultSet rsltSet = null;
      Connection connect = null;
      List<String> reportType = Arrays.asList(
         "'audit.action.reset_pwd'",
         "'audit.action.unlocked'",
         "'audit.action.self_update'",
         "'MFA_VERIFICATION_FAILURE'",
         "'audit.action.change_pwd','adssp.audit.change_pwd.umcp'"
      );
      int[] reportIds = new int[]{101, 102, 103, 106, 106, 106, 108};
      int[] reportCount = new int[reportType.size()];
      String cntQuery = "";

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connect = relationalAPI.getConnection();
         stmt = connect.createStatement();
         DatabaseMetaData dbm = connect.getMetaData();
         int dbVersion = dbm.getDatabaseMajorVersion();
         String dbName = dbm.getDatabaseProductName();
         String domainName = (String)countQueryMap.get("domain");

         for (int i = 0; i < reportType.size(); i++) {
            countQueryMap.put("reportType", reportType.get(i));
            if (includeOUs && countQueryMap.containsKey("LOGIN_ID")) {
               Long loginId = Long.valueOf(String.valueOf(countQueryMap.get("LOGIN_ID")));
               boolean inheritChildOus = ReportHandler.isChildOUsInherited(loginId, (long)reportIds[i], domainName);
               ArrayList techOuList = com.adventnet.sym.adsm.common.server.reports.ReportHandler.getUserVsReportOUMapping(
                  loginId, reportIds[i], String.valueOf(countQueryMap.get("domain"))
               );
               if (techOuList != null && !techOuList.isEmpty()) {
                  techOuList = inheritChildOus ? OUUtil.getParentOUs(techOuList) : techOuList;
               }

               countQueryMap.put("OULIST", techOuList);
               countQueryMap.put("INHERIT_CHILD_OUS", inheritChildOus);
            }

            new QueryGeneratorFactory();
            AuditQueryGenerator cntObj = QueryGeneratorFactory.getInstance();
            cntQuery = cntObj.getCountQuery(countQueryMap);
            if (cntQuery.equals("")) {
               reportCount[i] = 0;
            } else {
               rsltSet = com.adventnet.sym.adsm.common.server.util.QueryUtil.executeQuery("Getting count from tables", stmt, cntQuery);
               ResultSetMetaData rsmd = rsltSet.getMetaData();
               String firstColumnName = rsmd.getColumnName(1);
               rsltSet.next();
               if ("MySQL".equalsIgnoreCase(dbName) && dbVersion < 5) {
                  int reportCnt = 0;
                  rsltSet.previous();

                  while (rsltSet.next()) {
                     reportCnt++;
                  }

                  reportCount[i] = reportCnt;
               } else {
                  reportCount[i] = Integer.parseInt(rsltSet.getString(1));
               }
            }
         }
      } catch (Exception var28) {
         var28.printStackTrace();
      } finally {
         try {
            if (stmt != null) {
               stmt.close();
            }

            if (rsltSet != null) {
               rsltSet.close();
            }

            if (connect != null) {
               connect.close();
            }
         } catch (Exception var27) {
            var27.printStackTrace();
         }
      }

      return reportCount;
   }

   public void addUserAttemptsAuditLog(
      HttpServletRequest request, String loginName, String domainName, String auditType, String errMsg, int status, Long policyId
   ) throws OutOfMemoryError {
      try {
         logger.log(
            Level.INFO,
            "User attempts Audit :: LoginName : " + loginName + " DomainName : " + domainName + " AuditType : " + auditType + " ErrorMessage : " + errMsg
         );
         String ipAddress = com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request);
         String accessMode = ReportUtil.getSSPAccessMode(request);
         String policyName = "-";
         String CARuleName = "-";
         if (policyId == null) {
            Long auditPolicyId = PolicyHandler.getPolicyId(domainName, loginName);
            policyName = auditPolicyId != null ? PolicyHandler.getPolicyName(auditPolicyId) : policyName;
         } else if (policyId > 0L) {
            policyName = PolicyHandler.getPolicyName(policyId);
         }

         if (CAPUtil.isCondtionalAccessEnabled()) {
            ConditionalAccessSpecifier CASpecifier = PolicyHandler.getPolicyAccessSpecifier();
            if (CASpecifier != null) {
               ConditionalAccessPolicy CAPolicy = CASpecifier.getConditionalAccessPolicy();
               CARuleName = CAPolicy.getPolicyName();
            }
         }

         AuditLog.addUserAttemptsAuditLog(loginName, domainName, auditType, errMsg, status, ipAddress, accessMode, policyName, CARuleName);
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public void updateNotificationDeliveryStatusDetails(JSONObject sentToObject, String status, String contact) {
      if (status.equalsIgnoreCase("adssp.common.text.mail_sent_success") || status.equalsIgnoreCase("adssp.common.text.smssent")) {
         status = "adssp.common.text.success";
      }

      ArrayList sentToContacts = sentToObject.has(status) ? (ArrayList)sentToObject.opt(status) : new ArrayList();
      if (!sentToContacts.contains(contact)) {
         sentToContacts.add(contact);
      }

      sentToObject.putOpt(status, sentToContacts);
   }

   public JSONObject getNotificationTypes() {
      JSONObject notificationTypes = new JSONObject();
      notificationTypes.put("MAIL", "adssp.reports.audit_report.notification_delivery_report.mail");
      notificationTypes.put("SMS", "adssp.reports.audit_report.notification_delivery_report.sms");
      notificationTypes.put("PUSH", "adssp.reports.audit_report.notification_delivery_report.push_notification");
      return notificationTypes;
   }

   public void updateAuditDetails(String featureName, HttpServletRequest request, JSONObject auditProps) {
      if ("MDM_NOTIFICATION".equalsIgnoreCase(featureName)) {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         auditProps.put("NOTIFICATION_NAME", "adssp.mdm.installation.notification_name");
         auditProps.put("SCHEDULE_NAME", rb.getString(auditProps.optString("SCHEDULE_NAME")));
         this.addNotificationAudit(auditProps);
      }
   }

   public void addNotificationAudit(JSONObject auditDetails) {
      String statusMessage = auditDetails.has("error") ? auditDetails.optJSONObject("error").optString("error") : "adssp.common.text.success";
      JSONObject notificationTypes = this.getNotificationTypes();
      String mailIds = null;
      String toAddress = auditDetails.optString("TO_ADDRESSES");
      if (StringUtil.isValidEmailID(auditDetails.optString("TO_ADDRESSES"))) {
         mailIds = toAddress;
      }

      if (mailIds == null && (StringUtil.isEmpty(toAddress) || "-".equalsIgnoreCase(toAddress))) {
         statusMessage = "adssp.reports.delivery_rep_invalid_contact.email";
      }

      String nType = auditDetails.optString("NOTIFICATION_TYPE");
      notifyDeliveryReport(
         auditDetails.optString("NAME"),
         auditDetails.optString("DOMAIN_NAME"),
         auditDetails.optString("OBJECT_GUID"),
         auditDetails.optString("NOTIFICATION_NAME"),
         "adssp.reports.audit_report.notification_delivery_report.category.enduser",
         notificationTypes.optString(nType),
         statusMessage,
         mailIds,
         auditDetails.optString("SCHEDULE_NAME")
      );
   }

   public static class AuditAPIAction implements Callable {
      String queryToBeExecuted;
      Long rowCount = 0L;

      AuditAPIAction(String query) {
         this.queryToBeExecuted = new String(query);
      }

      public Long call() throws Exception {
         Connection con = RelationalAPI.getInstance().getConnection();
         Statement statement = con.createStatement();
         ResultSet resultSetObj = null;

         try {
            resultSetObj = QueryUtil.executeQuery("Audit Data Count", statement, this.queryToBeExecuted, false);

            while (resultSetObj.next()) {
               Long e = this.rowCount;
               Long var5 = this.rowCount = this.rowCount + 1L;
            }
         } catch (Exception var9) {
            AuditAPI.logger.log(Level.SEVERE, "Exception while getting row count", (Throwable)var9);
         } finally {
            com.manageengine.ads.fw.util.CommonUtil.closeSilently(new AutoCloseable[]{con, statement, resultSetObj});
         }

         AuditAPI.logger.log(Level.INFO, "Current Audit Report Count :: " + this.rowCount);
         return this.rowCount;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object call() throws Exception {
         return this.call();
      }
   }
}
