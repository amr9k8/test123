package com.manageengine.adssp.server.configuration;

import com.adventnet.authentication.util.AuthUtil;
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
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.audit.AuditOperation;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.common.FileAttachmentHandler;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.io.FileInputStream;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class SoonToExpireHandler {
   public static final int DAILY = 1;
   public static final int WEEKLY = 2;
   public static final int ON_SPECIFIC_DAYS = 3;
   public static final int NOTIFY_VIA_MAIL = 1;
   public static final int NOTIFY_VIA_SMS = 2;
   public static final int NOTIFY_VIA_PN = 4;
   public static JSONObject notifyModesObj = null;
   private static SoonToExpireHandler instance = null;
   private static Logger logger = Logger.getLogger(SoonToExpireHandler.class.getName());
   private static final String MAIL_ATTACHMENT_PATH = "mail_attachments\\\\scheduler\\\\";
   public static final String SOON_TO_EXPIRE_MODULE = "SoonToExpire";

   private SoonToExpireHandler() {
      try {
         notifyModesObj = new JSONObject(
            "{'1':{'DESC':'MAIL', 'ATTRIB_ID':50001,\t'DISP':'adssp.reports.audit_report.notification_delivery_report.mail',\t'EXPORT_COLUMN':'adssp.admin.policies.scheduler.soon_to_expire_delivery_status_mail'}, '2':{'DESC':'SMS', 'ATTRIB_ID':50002, \t'DISP':'adssp.reports.audit_report.notification_delivery_report.sms',\t'EXPORT_COLUMN':'adssp.admin.policies.scheduler.soon_to_expire_delivery_status_sms'}, '4':{'DESC':'PushNotification',  'ATTRIB_ID':50003,\t'DISP':'adssp.reports.audit_report.notification_delivery_report.pn','EXPORT_COLUMN':'adssp.admin.policies.scheduler.soon_to_expire_delivery_status_pn'}}"
         );
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in SoonToExpireHandler initialize ", (Throwable)var2);
      }
   }

   public static SoonToExpireHandler getInstance() {
      if (instance == null) {
         synchronized (SoonToExpireHandler.class) {
            instance = new SoonToExpireHandler();
         }
      }

      return instance;
   }

   public static JSONArray getSTENotificationProps(JSONObject searchDetails, JSONObject navigationDetails, JSONObject sortDetails) {
      return getSTENotificationProps(searchDetails, navigationDetails, sortDetails, false, false);
   }

   public static JSONArray getSTENotificationProps(JSONObject searchDetails, JSONObject navigationDetails, JSONObject sortDetails, boolean fetchObjectMapping) {
      return getSTENotificationProps(searchDetails, navigationDetails, sortDetails, true, fetchObjectMapping);
   }

   public static JSONArray getSTENotificationProps(
      JSONObject searchDetails, JSONObject navigationDetails, JSONObject sortDetails, Boolean isEditScheduler, boolean fetchObjectMapping
   ) {
      JSONArray overAllDetails = new JSONArray();
      Boolean allowedSchedule = true;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         Boolean isDefaultSchedule = false;
         SelectQuery sq = new SelectQueryImpl(new Table("SSPSTENotifications"));
         sq.addJoin(new Join(new Table("SSPSTENotifications"), new Table("SSPSchedulerReportOUs"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
         sq.addSelectColumn(Column.getColumn("SSPSTENotifications", "*"));
         DataObject dO = CommonUtil.getPersistence().get(sq);
         if (!dO.isEmpty()) {
            isDefaultSchedule = true;
         }

         Long loginId = AuthUtil.getUserCredential().getLoginId();
         SelectQuery query = new SelectQueryImpl(new Table("SSPSTENotifications"));
         query.addJoin(new Join(new Table("SSPSTENotifications"), new Table("Schedule"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
         Criteria crit = null;
         if (!ADSSPRoleHandler.isADSSPUser(loginId) && isDefaultSchedule) {
            String domainName = DomainHandler.getDomainName(loginId);
            query.addJoin(
               new Join(new Table("SSPSTENotifications"), new Table("SSPSchedulerReportOUs"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2)
            );
            crit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"), domainName, 0);
         }

         if (searchDetails != null && searchDetails.length() != 0) {
            String[] searchColumns = new String[]{"SCHEDULE_ID", "SCHEDULE_NAME"};

            for (String column : searchColumns) {
               String searchData = searchDetails.optString(column, "");
               if (!searchData.equalsIgnoreCase("")) {
                  String tableName = "Schedule";
                  int queryConstant = 12;
                  if (column.equalsIgnoreCase("SCHEDULE_ID")) {
                     queryConstant = 0;
                  }

                  Criteria searchcrit = new Criteria(Column.getColumn(tableName, column), QueryUtil.mickeyCriteriaEscape(searchData), queryConstant, false);
                  if (crit != null) {
                     crit = crit.and(searchcrit);
                  } else {
                     crit = searchcrit;
                  }
               }
            }
         }

         if (sortDetails != null && sortDetails.length() != 0) {
            String tableNamex = "Schedule";
            String columnx = "SCHEDULE_NAME";
            if (sortDetails.has(columnx)) {
               Boolean isAscending = sortDetails.getBoolean(columnx);
               query.addSortColumn(new SortColumn(Column.getColumn(tableNamex, columnx), isAscending));
            }
         } else {
            query.addSortColumn(new SortColumn(Column.getColumn("Schedule", "SCHEDULE_NAME"), true));
         }

         query.setCriteria(crit);
         if (navigationDetails != null && navigationDetails.length() != 0) {
            int totalRecords = QueryUtil.getQueryResultCount(query);
            CommonUtil.getRangeforNavData(navigationDetails, totalRecords);
            query.setRange(new Range(navigationDetails.getInt("START_COUNT"), navigationDetails.getInt("RECORDS_PER_PAGE")));
         }

         query.addSelectColumn(Column.getColumn("SSPSTENotifications", "*"));
         query.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_NAME"));
         DataObject obj = CommonUtil.getPersistence().get(query);
         int endCount = 0;
         if (!obj.isEmpty()) {
            for (Iterator iterator = obj.getRows("SSPSTENotifications"); iterator.hasNext(); endCount++) {
               JSONObject props = new JSONObject();
               Row r = (Row)iterator.next();
               Long scheduleId = (Long)r.get("SCHEDULE_ID");
               String notifyAdmin = (String)r.get("NOTIFY_ADMIN");
               props.put("SCHEDULE_ID", scheduleId);
               props.put("NOTIFY_ADMIN", notifyAdmin);
               props.put("NOTIFY_TYPE_ID", (Long)r.get("NOTIFY_TYPE_ID"));
               props.put("SCHEDULE_TYPE_ID", (Long)r.get("SCHEDULE_TYPE_ID"));
               props.put("NOTIFY_ENROLLED", (String)r.get("NOTIFY_ENROLLED"));
               props.put("EXCLUDE_DISABLED_USERS", (String)r.get("EXCLUDE_DISABLED_USERS"));
               props.put("EXCLUDE_SMARTCARD_USERS", (String)r.get("EXCLUDE_SMARTCARD_USERS"));
               props.put("RETRY_NOTIFICATION", (String)r.get("RETRY_NOTIFICATION"));
               props.put("CREATED_TIME", (Long)r.get("CREATED_TIME"));
               props.put("MODIFIED_TIME", (Long)r.get("MODIFIED_TIME"));
               props.put("NOTIFY_MANAGER", (String)r.get("NOTIFY_MANAGER"));
               props.put("NOTIFY_VIA", Integer.parseInt(r.get("NOTIFY_VIA").toString()));
               props.put("NOTIFY_PWD_EXPIRED_USERS", (String)r.get("NOTIFY_PWD_EXPIRED_USERS"));
               JSONObject customDateFormat = TimeZoneUtil.getCustomDateFormat(loginId);
               Long lastRunTime = (Long)r.get("LAST_RUN_TIME");
               props.put("LAST_RUN_TIME", lastRunTime);
               String formattedValue = lastRunTime != 0L ? TimeZoneUtil.getTimeInCustomFormat(lastRunTime, customDateFormat, rb) : "-";
               props.put("FORMATTED_LAST_RUN_TIME", formattedValue);
               String uniqueGenId = (String)r.get("UNIQUE_GENERATION_ID");
               props.put("UNIQUE_GENERATION_ID", uniqueGenId);
               Boolean isReportAvailable = AuditOperation.getInstance(AuditOperation.AUDIT_TABLES.STEP_AUDIT.getName()).isAuditReportAvailable(uniqueGenId);
               props.put("IS_REPORT_AVAILABLE", isReportAvailable);
               props.put("SCHEDULER_STATUS", SchedulerHandler.getInstance().isSchedulerRunning(scheduleId.toString(), null));
               props.put("GROUP_SELECTION", true);
               SchedulerHandler.getInstance();
               props = SchedulerHandler.getSchedulerProps(scheduleId, props, fetchObjectMapping);
               fillSTEMailDetails(scheduleId, props, isEditScheduler);
               if (LicenseUtil.isFreeToolModule() && !ADSSPRoleHandler.isADSSPUser(loginId)) {
                  JSONArray scheduledDomains = props.getJSONArray("SCHEDULED_DOMAINS");
                  String userDomainName = DomainHandler.getDomainName(loginId);

                  for (int i = 0; i < scheduledDomains.length(); i++) {
                     if (userDomainName.equalsIgnoreCase(scheduledDomains.getString(i))) {
                        allowedSchedule = true;
                        break;
                     }

                     allowedSchedule = false;
                  }
               }

               if (props.has("STORAGE_PATH")) {
                  props.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(props.getString("STORAGE_PATH")));
               }

               if (allowedSchedule) {
                  overAllDetails.put(props);
               }
            }
         }

         if (navigationDetails != null) {
            CommonUtil.setEndCntForNavData(navigationDetails, endCount);
         }
      } catch (Exception var29) {
         logger.log(Level.SEVERE, "Exception in getSTENotificationProps method ", (Throwable)var29);
      }

      return overAllDetails;
   }

   public static int totalRecords() {
      int totalRecords = 0;

      try {
         Criteria crit = null;
         SelectQuery query = new SelectQueryImpl(new Table("SSPSTENotifications"));
         query.addSelectColumn(Column.getColumn("SSPSTENotifications", "*"));
         query.setCriteria(crit);
         totalRecords = QueryUtil.getQueryResultCount(query);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in totalRecords method ", (Throwable)var3);
      }

      return totalRecords;
   }

   public static void fillSTEMailDetails(Long scheduleId, JSONObject props, Boolean isEditScheduler) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Criteria crit = new Criteria(Column.getColumn("SSPSTEMailDetails", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSTEMailDetails", crit);
         if (!obj.isEmpty()) {
            ArrayList expiryMailDets = new ArrayList();
            JSONObject expiredMailDets = new JSONObject();
            Iterator iterator = obj.getRows("SSPSTEMailDetails");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               String mailPath = (String)r.get("MAIL_ATT_PATH") != null ? (String)r.get("MAIL_ATT_PATH") : "-";
               String folderName = !"-".equals(mailPath) ? mailPath.replace("mail_attachments\\\\scheduler\\\\", "") : "";
               Long prevFolderUniqueID = null;
               if ((Long)r.get("NO_OF_DAYS") == -1L) {
                  expiredMailDets.put("EXPIRED_MAIL_SUBJECT", (String)r.get("MAIL_SUBJECT"));
                  expiredMailDets.put("EXPIRED_MAIL_CONTENT", (String)r.get("MAIL_CONTENT"));
                  expiredMailDets.put("MAIL_PRIORITY", (String)r.get("MAIL_PRIORITY"));
                  expiredMailDets.put("UNIQUE_ID", (Long)r.get("UNIQUE_ID"));
                  if (!StringUtil.isEmpty(folderName) && isEditScheduler) {
                     prevFolderUniqueID = FileAttachmentHandler.createMailAttachmentIdentifier(loginId, folderName);
                     expiredMailDets.put("PREVIOUS_FOLDER_PATH", prevFolderUniqueID);
                  }

                  setMailAttachments(expiredMailDets, mailPath);
               } else {
                  JSONObject det = new JSONObject();
                  det.put("NO_OF_DAYS", (Long)r.get("NO_OF_DAYS"));
                  det.put("MAIL_SUBJECT", (String)r.get("MAIL_SUBJECT"));
                  det.put("MAIL_CONTENT", (String)r.get("MAIL_CONTENT"));
                  det.put("MAIL_PRIORITY", (String)r.get("MAIL_PRIORITY"));
                  det.put("UNIQUE_ID", (Long)r.get("UNIQUE_ID"));
                  if (!StringUtil.isEmpty(folderName) && isEditScheduler) {
                     prevFolderUniqueID = FileAttachmentHandler.createMailAttachmentIdentifier(loginId, folderName);
                     det.put("PREVIOUS_FOLDER_PATH", prevFolderUniqueID);
                  }

                  setMailAttachments(det, mailPath);
                  expiryMailDets.add(det);
               }
            }

            props.put("EXPIRY_MAIL_DETAILS", expiryMailDets);
            props.put("EXPIRED_MAIL_DETAILS", expiredMailDets);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in fillSTEMailDetails method ", (Throwable)var14);
      }
   }

   private static void setMailAttachments(JSONObject props, String mailPath) {
      try {
         JSONArray tmpFilesArray = new JSONArray();
         if (!mailPath.equals("-")) {
            mailPath = new File(System.getProperty("server.home")).getAbsolutePath().replaceFirst("\\\\bin\\\\..", "\\\\webapps\\\\adssp\\\\" + mailPath);

            try {
               File cpFile = new File(mailPath);
               File[] fList = cpFile.listFiles();

               for (int j = 0; j < fList.length; j++) {
                  JSONObject tmFiles = new JSONObject();
                  String attachName = fList[j].getName();
                  long fileSize = fList[j].length();
                  tmFiles.put("CLIENT_FILE_NAME", attachName);
                  tmFiles.put("ATTACHMENT_SIZE", fileSize);
                  tmFiles.put("SERVER_FILE_NAME", attachName);
                  tmFiles.put("FOLDER_NAME", props.optString("FOLDER_NAME", null));
                  tmpFilesArray.put(tmFiles);
               }
            } catch (Exception var10) {
               logger.log(Level.SEVERE, "Invalid mail_attr_path ");
            }
         }

         if (tmpFilesArray.length() != 0) {
            props.put("MAIL_ATT_FILES", tmpFilesArray);
         } else {
            JSONArray attFiles = new JSONArray();
            props.put("MAIL_ATT_FILES", attFiles);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in setMailAttachments method ", (Throwable)var11);
      }
   }

   public static void saveSTENotificationProps(JSONObject props, HttpServletRequest request) throws Exception {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         props.put("LOGIN_ID", loginId);
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         String isCreate = request.getParameter("IS_CREATE");
         if ("true".equals(isCreate)) {
            props.put("CREATED_TIME", System.currentTimeMillis());
         }

         if (props.getBoolean("NOTIFY_ADMIN") || props.getBoolean("NOTIFY_MANAGER")) {
            props.put("MAIL_SUBJECT", props.optString("ADMIN_MAIL_SUBJECT", null));
            props.put("MAIL_CONTENT", props.optString("ADMIN_MAIL_CONTENT", null));
         }

         props.put("TASK_ID", SchedulerHandler.getTaskID("com.manageengine.adssp.server.taskengine.SoonToExpTask"));
         props.put("DESCRIPTION", "-");
         if (props.has("STORAGE_PATH")) {
            props.put("STORAGE_PATH", FileUtil.unmaskInstallationDir(props.getString("STORAGE_PATH")));
         }

         ArrayList<String> processedBufferIDs = new ArrayList<>();
         JSONObject attachedFiles = new JSONObject();
         JSONArray mailAttPathArray = new JSONArray();
         JSONArray savedFolders = props.getJSONArray("ATTACHED_FILES_ARRAY");
         JSONArray mailAttIdArray = props.getJSONArray("MAIL_ATT_PATH");
         JSONArray prevMailAttIdArray = props.getJSONArray("PREVIOUS_MAIL_ATT_PATH");

         for (int index = 0; index < mailAttIdArray.length(); index++) {
            JSONArray savedAttArray = savedFolders.getJSONArray(index);
            String mailAttId = mailAttIdArray.getString(index);
            String prevAttId = prevMailAttIdArray.getString(index);
            mailAttPathArray.put(index, computeMailAttachmentDetails(mailAttId, prevAttId, savedAttArray, attachedFiles, processedBufferIDs, loginId));
         }

         props.put("MAIL_ATT_PATH", mailAttPathArray);
         JSONArray expiredAttArray = props.getJSONArray("EXPIRED_ATTACHED_FILES_ARRAY");
         String expiredAttId = props.getString("EXPIRED_MAIL_ATT_PATH");
         String prevExpiredAttId = props.getString("PREVIOUS_EXPIRED_MAIL_ATT_PATH");
         props.put(
            "EXPIRED_MAIL_ATT_PATH", computeMailAttachmentDetails(expiredAttId, prevExpiredAttId, expiredAttArray, attachedFiles, processedBufferIDs, loginId)
         );
         props.put("SCHEDULER_MODULE", "SoonToExpire");
         SchedulerHandler.getInstance();
         Object schId = SchedulerHandler.updateReportScheduler(request, props, false);
         setSTENotifications(props, obj, schId);
         setSTEMailDetails(props, obj, schId);
         CommonUtil.getPersistence().add(obj);
         copySTEAttachmentsToCluster(props.getJSONArray("MAIL_ATT_PATH"));
         if (props.getBoolean("NOTIFY_PWD_EXPIRED_USERS")) {
            copySTEAttachmentsToCluster(new JSONArray().put(props.optString("EXPIRED_MAIL_ATT_PATH", null)));
         }

         FileAttachmentHandler.removeUnusedMailAttachments("scheduler", attachedFiles);
         FileAttachmentHandler.deleteBufferEntries(processedBufferIDs, loginId);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in saveSTENotificationProps method ", (Throwable)var15);
      }
   }

   public static String computeMailAttachmentDetails(
      String tempAttachmentId,
      String currentAttachmentFolderId,
      JSONArray savedFilesArray,
      JSONObject attachedFiles,
      ArrayList processedBufferIDs,
      Long loginId
   ) {
      String sourcePath = "";
      String destinationPath = "-";

      try {
         String sourceFolder = FileAttachmentHandler.getBufferTableData(tempAttachmentId, loginId);
         String destinationFolder = FileAttachmentHandler.getBufferTableData(currentAttachmentFolderId, loginId);
         if (!StringUtil.isEmpty(sourceFolder)) {
            if (StringUtil.isEmpty(destinationFolder)) {
               destinationFolder = sourceFolder;
            }

            sourcePath = "temp\\\\mail_attachments\\\\" + sourceFolder;
            destinationPath = "mail_attachments\\\\scheduler\\\\" + destinationFolder;
            FileAttachmentHandler.moveTempFileToMailAttachDirectory(sourcePath, destinationPath);
            processedBufferIDs.add(tempAttachmentId);
         } else if (!StringUtil.isEmpty(destinationFolder) && !savedFilesArray.isEmpty()) {
            destinationPath = "mail_attachments\\\\scheduler\\\\" + destinationFolder;
         }

         if (!savedFilesArray.isEmpty()) {
            attachedFiles.put(destinationFolder, savedFilesArray);
         }

         if (!StringUtil.isEmpty(currentAttachmentFolderId) && !currentAttachmentFolderId.equals("-")) {
            processedBufferIDs.add(currentAttachmentFolderId);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in getMailAttachmentPath method ", (Throwable)var10);
      }

      return destinationPath;
   }

   public static void setSTENotifications(JSONObject props, DataObject obj, Object scheduleId) {
      try {
         Row r = new Row("SSPSTENotifications");
         r.set("SCHEDULE_ID", scheduleId);
         r.set("NOTIFY_ADMIN", props.optString("NOTIFY_ADMIN", null));
         r.set("NOTIFY_TYPE_ID", props.getLong("NOTIFY_TYPE_ID"));
         r.set("SCHEDULE_TYPE_ID", props.getLong("SCHEDULE_TYPE_ID"));
         r.set("NOTIFY_ENROLLED", props.optString("NOTIFY_ENROLLED", null));
         r.set("EXCLUDE_DISABLED_USERS", props.optString("EXCLUDE_DISABLED_USERS", null));
         r.set("EXCLUDE_SMARTCARD_USERS", props.optString("EXCLUDE_SMARTCARD_USERS", null));
         r.set("RETRY_NOTIFICATION", props.optString("RETRY_NOTIFICATION", null));
         r.set("CREATED_TIME", props.getLong("CREATED_TIME"));
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         r.set("NOTIFY_MANAGER", props.optString("NOTIFY_MANAGER", null));
         r.set("NOTIFY_VIA", props.getInt("NOTIFY_VIA"));
         r.set("NOTIFY_PWD_EXPIRED_USERS", props.optString("NOTIFY_PWD_EXPIRED_USERS", null));
         r.set("LAST_RUN_TIME", props.getLong("LAST_RUN_TIME"));
         r.set("UNIQUE_GENERATION_ID", props.optString("UNIQUE_GENERATION_ID", null));
         obj.addRow(r);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in setSTENotifications method ", (Throwable)var4);
      }
   }

   public static void setSTEMailDetails(JSONObject props, DataObject obj, Object scheduleId) throws Exception {
      try {
         JSONArray uSubs = props.getJSONArray("USER_MAIL_SUBJECT");
         JSONArray uMsgs = props.getJSONArray("USER_MAIL_CONTENT");
         JSONArray noOfDays = props.getJSONArray("NO_OF_DAYS");
         JSONArray mailAttachmentPaths = props.getJSONArray("MAIL_ATT_PATH");
         JSONArray mailPriority = props.getJSONArray("MAIL_PRIORITY");
         Long scheduleTypeId = props.getLong("SCHEDULE_TYPE_ID");
         Integer length = scheduleTypeId == 3L ? uSubs.length() : 1;

         for (int i = 0; i < length; i++) {
            Row r = new Row("SSPSTEMailDetails");
            r.set("SCHEDULE_ID", scheduleId);
            r.set("NO_OF_DAYS", Long.parseLong(noOfDays.optString(i)));
            r.set("MAIL_SUBJECT", uSubs.get(i));
            r.set("MAIL_CONTENT", uMsgs.get(i));
            r.set("MAIL_ATT_PATH", mailAttachmentPaths.get(i));
            r.set("MAIL_PRIORITY", mailPriority.get(i));
            obj.addRow(r);
         }

         if (props.getBoolean("NOTIFY_PWD_EXPIRED_USERS")) {
            String expSub = props.optString("EXPIRED_MAIL_SUBJECT", null);
            String expContent = props.optString("EXPIRED_MAIL_CONTENT", null);
            String expAttPath = props.optString("EXPIRED_MAIL_ATT_PATH", null);
            String expPriority = props.optString("EXPIRED_MAIL_PRIORITY", null);
            Row r = new Row("SSPSTEMailDetails");
            r.set("SCHEDULE_ID", scheduleId);
            r.set("NO_OF_DAYS", -1L);
            r.set("MAIL_SUBJECT", expSub);
            r.set("MAIL_CONTENT", expContent);
            r.set("MAIL_ATT_PATH", expAttPath);
            r.set("MAIL_PRIORITY", expPriority);
            obj.addRow(r);
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in setSTEMailDetails method ", (Throwable)var15);
      }
   }

   public static void deleteScheduler(Long scheduleId) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         List<String> authorizedDomains = DomainHandler.getAllowedDomainList(loginId);
         FileAttachmentHandler.deleteUnUsedFolders("scheduler", getSavedFolders(scheduleId));
         if (SchedulerHandler.containsUnAuthorizedDomains(scheduleId)) {
            SchedulerHandler.deleteScheduler(scheduleId, authorizedDomains);
         } else if (totalRecords() > 1) {
            SchedulerHandler.deleteScheduler(scheduleId);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in deleteScheduler method ", (Throwable)var3);
      }
   }

   public static void deleteSTEPScheduler(String domainName) {
      try {
         String[] defaultSchedulersForDomain = new String[]{
            "adssp.xml.schedule.name.adupdate",
            "adssp.xml.schedule.name.dashboard_lockedoutuser",
            "adssp.xml.schedule.name.dashboard_pwdexpireduser",
            "adssp.xml.schedule.name.dashboard_soontoexpireuser"
         };
         Criteria c = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"), domainName, 0, false);
         DataObject dataObj = CommonUtil.getPersistence().get("SSPSchedulerReportOUs", c);
         if (!dataObj.isEmpty()) {
            Iterator iterator = dataObj.getRows("SSPSchedulerReportOUs");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Long schedulerId = (Long)r.get("SCHEDULE_ID");
               c = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), schedulerId, 0, false);
               DataObject dO = CommonUtil.getPersistence().get("SSPSchedulerReportOUs", c);
               if (!dO.isEmpty() && dO.size("SSPSchedulerReportOUs") == 1) {
                  Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), schedulerId, 0);
                  Criteria schCrit = crit.and(new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), defaultSchedulersForDomain, 9));
                  CommonUtil.getPersistence().delete(schCrit);
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in deleteSTEPScheduler method ", (Throwable)var10);
      }
   }

   public static boolean isSTEPSchedule(Long scheduleId) {
      Criteria criteria = new Criteria(Column.getColumn("SSPSTENotifications", "SCHEDULE_ID"), scheduleId, 0);
      return DBUtil.isRowExist("SSPSTENotifications", criteria, PersistenceFactory.SSPPersistenceBean.Cached);
   }

   public static void setNotifyMailProps(Long scheduleId, JSONObject notifyMailProps) {
      try {
         Long schTypeId = null;
         Criteria c = new Criteria(Column.getColumn("SSPSTENotifications", "SCHEDULE_ID"), scheduleId, 0);
         DataObject o = CommonUtil.getPersistence().get("SSPSTENotifications", c);
         if (!o.isEmpty()) {
            Row r = o.getRow("SSPSTENotifications");
            schTypeId = (Long)r.get("SCHEDULE_TYPE_ID");
            Long nTypeId = (Long)r.get("NOTIFY_TYPE_ID");
            String nAdmin = (String)r.get("NOTIFY_ADMIN");
            notifyMailProps.put("SCHEDULE_TYPE_ID", schTypeId);
            notifyMailProps.put("NOTIFY_TYPE_ID", nTypeId);
            notifyMailProps.put("NOTIFY_ADMIN", nAdmin);
            notifyMailProps.put("NOTIFY_ENROLLED", (String)r.get("NOTIFY_ENROLLED"));
            notifyMailProps.put("EXCLUDE_DISABLED_USERS", (String)r.get("EXCLUDE_DISABLED_USERS"));
            notifyMailProps.put("EXCLUDE_SMARTCARD_USERS", (String)r.get("EXCLUDE_SMARTCARD_USERS"));
            notifyMailProps.put("RETRY_NOTIFICATION", (String)r.get("RETRY_NOTIFICATION"));
            notifyMailProps.put("NOTIFY_MANAGER", (String)r.get("NOTIFY_MANAGER"));
            notifyMailProps.put("NOTIFY_VIA", Integer.parseInt(r.get("NOTIFY_VIA").toString()));
            notifyMailProps.put("NOTIFY_PWD_EXPIRED_USERS", (String)r.get("NOTIFY_PWD_EXPIRED_USERS"));
            Criteria crit = new Criteria(Column.getColumn("SSPSTEMailDetails", "SCHEDULE_ID"), scheduleId, 0);
            SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPSTEMailDetails"));
            sq.addSelectColumn(Column.getColumn("SSPSTEMailDetails", "*"));
            sq.addSortColumn(new SortColumn(Column.getColumn("SSPSTEMailDetails", "NO_OF_DAYS"), false));
            sq.setCriteria(crit);
            DataObject obj = CommonUtil.getPersistence().get(sq);
            int count = 0;

            for (Iterator iterator = obj.getRows("SSPSTEMailDetails"); iterator.hasNext(); count++) {
               r = (Row)iterator.next();
               Long noOfDay = (Long)r.get("NO_OF_DAYS");
               String sub = (String)r.get("MAIL_SUBJECT");
               String msg = (String)r.get("MAIL_CONTENT");
               String att = (String)r.get("MAIL_ATT_PATH");
               att = new File(System.getProperty("server.home")).getAbsolutePath().replaceFirst("\\\\bin\\\\..", "\\\\webapps\\\\adssp\\\\" + att);
               String prt = (String)r.get("MAIL_PRIORITY");
               if (noOfDay == -1L) {
                  notifyMailProps.put("EXPIRED_MAIL_SUBJECT", (String)r.get("MAIL_SUBJECT"));
                  notifyMailProps.put("EXPIRED_MAIL_CONTENT", (String)r.get("MAIL_CONTENT"));
                  notifyMailProps.put("EXPIRED_MAIL_ATT_PATH", att);
                  notifyMailProps.put("EXPIRED_MAIL_PRIORITY", (String)r.get("MAIL_PRIORITY"));
               } else if (schTypeId == 3L) {
                  Hashtable p = new Hashtable();
                  p.put("USER_MAIL_SUBJECT", sub);
                  p.put("USER_MAIL_CONTENT", msg);
                  p.put("MAIL_ATT_PATH", att);
                  p.put("MAIL_PRIORITY", prt);
                  notifyMailProps.put(noOfDay.toString(), p);
               } else {
                  notifyMailProps.put("NO_OF_DAYS", noOfDay);
                  notifyMailProps.put("USER_MAIL_SUBJECT", sub);
                  notifyMailProps.put("USER_MAIL_CONTENT", msg);
                  notifyMailProps.put("MAIL_ATT_PATH", att);
                  notifyMailProps.put("MAIL_PRIORITY", prt);
               }

               if (count == 0) {
                  if (noOfDay == 0L) {
                     notifyMailProps.put("MAX_CONFIG_DAYS", 1L);
                     notifyMailProps.put("EXPIRES_TODAY_ONLY", "true");
                  } else {
                     notifyMailProps.put("MAX_CONFIG_DAYS", noOfDay + 1L);
                     notifyMailProps.put("EXPIRES_TODAY_ONLY", "false");
                  }
               }
            }

            if (nAdmin.equals("true") || "true".equals(notifyMailProps.get("NOTIFY_MANAGER"))) {
               SchedulerHandler.getInstance();
               SchedulerHandler.fillSchedulerNotification(scheduleId, notifyMailProps);
            }
         }
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "Exception in setNotifyMailProps method ", (Throwable)var19);
      }
   }

   public ArrayList getselectedNotifyModes(int notifyMode) {
      ArrayList notifyModes = new ArrayList();

      try {
         Iterator it = notifyModesObj.keys();

         while (it.hasNext()) {
            Object key = it.next();
            int notifyId = Integer.parseInt(key.toString());
            if ((notifyId & notifyMode) == notifyId) {
               notifyModes.add(notifyModesObj.getJSONObject(key.toString()).optString("DESC", null));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getselectedNotifyModes method ", (Throwable)var6);
      }

      return notifyModes;
   }

   public static Boolean isAlreadyMailSent(String objectGuid, Long maxExpireDay, Long mailSentTime, String actionName) {
      return isAlreadyNotificationSent(objectGuid, maxExpireDay, mailSentTime, "adssp.reports.audit_report.notification_delivery_report.mail", actionName);
   }

   public static Boolean isAlreadySMSSent(String objectGuid, Long maxExpireDay, Long mailSentTime, String actionName) {
      return isAlreadyNotificationSent(objectGuid, maxExpireDay, mailSentTime, "adssp.reports.audit_report.notification_delivery_report.sms", actionName);
   }

   public static Boolean isAlreadyPNSent(String objectGuid, Long maxExpireDay, Long mailSentTime, String actionName) {
      return isAlreadyNotificationSent(
            objectGuid, maxExpireDay, mailSentTime, "adssp.reports.audit_report.notification_delivery_report.ios.push_notification", actionName
         )
         || isAlreadyNotificationSent(
            objectGuid, maxExpireDay, mailSentTime, "adssp.reports.audit_report.notification_delivery_report.android.push_notification", actionName
         );
   }

   public static Boolean isAlreadyNotificationSent(String objectGuid, Long maxExpireDay, Long mailSentTime, String nType, String actionName) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         String table = "SSPSTEDeliveryStatus";
         Criteria crit = new Criteria(Column.getColumn(table, "OBJECT_GUID"), objectGuid, 0);
         crit = crit.and(new Criteria(Column.getColumn(table, "NOTIFICATION_TYPE"), nType, 0));
         crit = crit.and(new Criteria(Column.getColumn(table, "ACTION_NAME"), actionName, 0));
         DataObject obj = CommonUtil.getPersistence().get(table, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow(table);
            Long lastDelTime = (Long)r.get("LAST_DELIVERED_TIME");
            JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
            Long calculatedTime = lastDelTime + maxExpireDay * 24L * 60L * 60L * 1000L;
            String lastDelDate = TimeZoneUtil.getTimeInCustomFormat(lastDelTime, dateFormatMap, rb);
            if (lastDelTime != -1L && (calculatedTime >= mailSentTime || lastDelDate.toLowerCase().contains("today"))) {
               return true;
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in isAlreadyNotificationSent method ", (Throwable)var14);
      }

      return false;
   }

   public static void addSTEDeliveryReport(Hashtable deliveryProps) {
      try {
         String tableName = "SSPSTEMailAudit";
         Enumeration e = deliveryProps.keys();

         while (e.hasMoreElements()) {
            String objectGuid = (String)e.nextElement();
            Hashtable mailProps = (Hashtable)deliveryProps.get(objectGuid);
            String domainName = (String)mailProps.get("DOMAIN_NAME");
            String statusMsg = (String)mailProps.get("STATUS");
            JSONObject sentToObjects = (JSONObject)mailProps.get("NOTIFICATION_SENT_TO");
            Long mailSentTime = (Long)mailProps.get("MAIL_SENT_TIME");
            String actionName = (String)mailProps.get("ACTION_NAME");
            String nType = (String)mailProps.get("NOTIFICATION_TYPE");
            String name = (String)mailProps.get("NAME");
            Long deliveredTime = new Long(-1L);
            String uuid = (String)mailProps.get("UNIQUE_GENERATION_ID");
            String scheduleName = mailProps.getOrDefault("SCHEDULE_NAME", "");
            if (mailProps.get("DELIVERED_TIME") != null) {
               deliveredTime = (Long)mailProps.get("DELIVERED_TIME");
            }

            Object userUniqueId = null;
            Criteria crit = new Criteria(Column.getColumn("SSPSTEDeliveryStatus", "OBJECT_GUID"), objectGuid, 0);
            crit = crit.and(new Criteria(Column.getColumn("SSPSTEDeliveryStatus", "NOTIFICATION_TYPE"), nType, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPSTEDeliveryStatus", "ACTION_NAME"), actionName, 0));
            DataObject obj = DBUtil.getPersistenceLite().get("SSPSTEDeliveryStatus", crit);
            if (obj.isEmpty()) {
               Row r = new Row("SSPSTEDeliveryStatus");
               r.set("OBJECT_GUID", objectGuid);
               r.set("DOMAIN_NAME", domainName);
               r.set("NOTIFICATION_TYPE", nType);
               r.set("ACTION_NAME", actionName);
               if (statusMsg.equals("adssp.common.text.success")) {
                  r.set("LAST_DELIVERED_TIME", deliveredTime);
               }

               obj.addRow(r);
               userUniqueId = r.get("USER_UNIQUE_ID");
            } else {
               Row r = obj.getRow("SSPSTEDeliveryStatus");
               userUniqueId = r.get("USER_UNIQUE_ID");
               if (!statusMsg.equals("adssp.reports.ste_delivery_rep_mail_already_sent")
                  && !statusMsg.equals("adssp.reports.ste_delivery_rep_sms_already_sent")) {
                  r.set("LAST_DELIVERED_TIME", deliveredTime);
                  obj.updateRow(r);
               }
            }

            HashMap<String, Object> steMailAuditProps = new HashMap<>();
            steMailAuditProps.put("USER_UNIQUE_ID", userUniqueId);
            steMailAuditProps.put("ACTION_NAME", actionName);
            steMailAuditProps.put("NOTIFICATION_CATEGORY", "adssp.reports.audit_report.notification_delivery_report.category.enduser");
            steMailAuditProps.put("NOTIFICATION_TYPE", nType);
            steMailAuditProps.put("DOMAIN_NAME", domainName);
            steMailAuditProps.put("OBJECT_GUID", objectGuid);
            steMailAuditProps.put("NAME", name);
            steMailAuditProps.put("TIME", mailSentTime);
            steMailAuditProps.put("DELIVERED_TIME", deliveredTime);
            steMailAuditProps.put("SCHEDULE_NAME", scheduleName);
            steMailAuditProps.put("UNIQUE_GENERATION_ID", uuid);
            if (statusMsg.equals("adssp.common.text.success")) {
               steMailAuditProps.put("STATUS", 1);
            } else {
               steMailAuditProps.put("STATUS", 0);
            }

            if (statusMsg.equalsIgnoreCase("550 5.4.6")) {
               statusMsg = "adssp.common.text.unusual_activity";
            }

            steMailAuditProps.put("ERROR_MESSAGE", statusMsg);
            if (sentToObjects != null && !sentToObjects.isEmpty()) {
               Iterator statusKey = sentToObjects.keys();

               while (statusKey.hasNext()) {
                  String key = (String)statusKey.next();
                  ArrayList sentTo = (ArrayList)sentToObjects.get(key);
                  if (key.equals("adssp.common.text.success")) {
                     steMailAuditProps.put("STATUS", 1);
                  } else {
                     steMailAuditProps.put("STATUS", 0);
                  }

                  if (statusMsg.equalsIgnoreCase("550 5.4.6")) {
                     key = "adssp.common.text.unusual_activity";
                  }

                  steMailAuditProps.put("NOTIFICATION_SENT_TO", String.join(",", sentTo));
                  steMailAuditProps.put("ERROR_MESSAGE", StringUtil.scriptEscape(key));
                  AuditOperation.getInstance(tableName).addAudit(steMailAuditProps, obj);
                  JSONObject jsonLog = AuditAPI.getInstance()
                     .setNotificationAuditProps(name, domainName, actionName, nType, mailSentTime, deliveredTime, statusMsg, "", String.join(",", sentTo));
                  logger.log(Level.INFO, "calling LogForwarderAPI : " + jsonLog.toString());
                  LogForwarderAPI.getInstance().sendMessage(jsonLog);
               }
            } else {
               AuditOperation.getInstance(tableName).addAudit(steMailAuditProps, obj);
               JSONObject jsonLog = AuditAPI.getInstance()
                  .setNotificationAuditProps(name, domainName, actionName, nType, mailSentTime, deliveredTime, statusMsg, "", "-");
               logger.log(Level.INFO, "calling LogForwarderAPI : " + jsonLog.toString());
               LogForwarderAPI.getInstance().sendMessage(jsonLog);
            }
         }
      } catch (Exception var23) {
         logger.log(Level.SEVERE, "Exception in addSTEDeliveryReport method ", (Throwable)var23);
      }
   }

   public static void addSTEPushNotificationDeliveryReport(Hashtable deliveryProps) {
      try {
         String tableName = "SSPSTEMailAudit";
         Enumeration e = deliveryProps.keys();

         while (e.hasMoreElements()) {
            String deviceToken = (String)e.nextElement();
            Hashtable pnProps = (Hashtable)deliveryProps.get(deviceToken);
            String domainName = (String)pnProps.get("DOMAIN_NAME");
            String statusMsg = (String)pnProps.get("STATUS");
            Long mailSentTime = (Long)pnProps.get("MAIL_SENT_TIME");
            String actionName = (String)pnProps.get("ACTION_NAME");
            String nType = (String)pnProps.get("NOTIFICATION_TYPE");
            String name = (String)pnProps.get("NAME");
            Long deliveredTime = new Long(-1L);
            String uuid = (String)pnProps.get("UNIQUE_GENERATION_ID");
            JSONObject sentToObject = (JSONObject)pnProps.get("NOTIFICATION_SENT_TO");
            String scheduleName = (String)pnProps.get("SCHEDULE_NAME");
            if (pnProps.get("DELIVERED_TIME") != null) {
               deliveredTime = (Long)pnProps.get("DELIVERED_TIME");
            }

            String objectGuid = UserUtil.getUserObjectGUIDFromName(name, domainName);
            Object userUniqueId = null;
            if (objectGuid != null) {
               Criteria crit = new Criteria(Column.getColumn("SSPSTEDeliveryStatus", "OBJECT_GUID"), objectGuid, 0);
               crit = crit.and(new Criteria(Column.getColumn("SSPSTEDeliveryStatus", "NOTIFICATION_TYPE"), nType, 0));
               crit = crit.and(new Criteria(Column.getColumn("SSPSTEDeliveryStatus", "ACTION_NAME"), actionName, 0));
               DataObject obj = CommonUtil.getPersistence().get("SSPSTEDeliveryStatus", crit);
               if (obj.isEmpty()) {
                  Row r = new Row("SSPSTEDeliveryStatus");
                  r.set("OBJECT_GUID", objectGuid);
                  r.set("DOMAIN_NAME", domainName);
                  r.set("NOTIFICATION_TYPE", nType);
                  r.set("ACTION_NAME", actionName);
                  if (statusMsg.equals("adssp.common.text.success")) {
                     r.set("LAST_DELIVERED_TIME", deliveredTime);
                  }

                  obj.addRow(r);
                  userUniqueId = r.get("USER_UNIQUE_ID");
               } else {
                  Row r = obj.getRow("SSPSTEDeliveryStatus");
                  userUniqueId = r.get("USER_UNIQUE_ID");
                  if (!statusMsg.equals("adssp.reports.ste_delivery_rep_mail_already_sent")) {
                     r.set("LAST_DELIVERED_TIME", deliveredTime);
                     obj.updateRow(r);
                  }
               }

               HashMap<String, Object> steMailAuditProps = new HashMap<>();
               steMailAuditProps.put("USER_UNIQUE_ID", userUniqueId);
               steMailAuditProps.put("ACTION_NAME", actionName);
               steMailAuditProps.put("NOTIFICATION_TYPE", nType);
               steMailAuditProps.put("DOMAIN_NAME", domainName);
               steMailAuditProps.put("OBJECT_GUID", objectGuid);
               steMailAuditProps.put("NAME", name);
               steMailAuditProps.put("TIME", mailSentTime);
               steMailAuditProps.put("DELIVERED_TIME", deliveredTime);
               steMailAuditProps.put("UNIQUE_GENERATION_ID", uuid);
               steMailAuditProps.put("NOTIFICATION_SENT_TO", String.join(",", (ArrayList)sentToObject.opt(statusMsg)));
               steMailAuditProps.put("SCHEDULE_NAME", scheduleName);
               if (statusMsg.equals("adssp.common.text.success")) {
                  steMailAuditProps.put("STATUS", 1);
               } else {
                  steMailAuditProps.put("STATUS", 0);
               }

               steMailAuditProps.put("ERROR_MESSAGE", statusMsg);
               AuditOperation.getInstance(tableName).addAudit(steMailAuditProps, obj);
               JSONObject jsonLog = AuditAPI.getInstance()
                  .setNotificationAuditProps(name, domainName, actionName, nType, mailSentTime, deliveredTime, statusMsg, "", "-");
               LogForwarderAPI.getInstance().sendMessage(jsonLog);
            }
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Exception in addSTEPushNotificationDeliveryReport method ", (Throwable)var21);
      }
   }

   public static void updateLastRunTimeAndUUID(Long scheduleId, Long mailSentTime, String uuid) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSTENotifications", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSTENotifications", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPSTENotifications");
            r.set("LAST_RUN_TIME", mailSentTime);
            r.set("UNIQUE_GENERATION_ID", uuid);
            obj.updateRow(r);
         }

         CommonUtil.getPersistence().update(obj);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in updateLastRunTimeAndUUID method ", (Throwable)var6);
      }
   }

   public static JSONObject getPasswordExpReportDetails(String uuId, JSONObject navigation, String tableName, List<String> authorizedDomains) throws Exception {
      JSONObject dataModel = new JSONObject();
      DataSet dataSet = null;
      Connection connection = null;
      String[] columnList = null;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "UNIQUE_GENERATION_ID"), uuId, 0);
         int recPerPage = 25;
         int pageNav = 1;
         int startCount = 0;
         int endCount = 0;
         int selectedCount = 0;
         boolean isExport = false;
         if (authorizedDomains != null) {
            crit = crit.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), authorizedDomains.toArray(), 8));
         }

         if (navigation != null) {
            JSONObject searchQuery = navigation.has("SEARCH_QUERY") ? navigation.optJSONObject("SEARCH_QUERY") : null;
            columnList = new String[]{
               "NAME",
               "DOMAIN_NAME",
               "NOTIFICATION_TYPE",
               "ACTION_NAME",
               "TIME",
               "DELIVERED_TIME",
               "ERROR_MESSAGE",
               "NOTIFICATION_SENT_TO",
               "NOTIFICATION_CATEGORY"
            };
            ArrayList<String> searchAllColList = new ArrayList<>();
            searchAllColList.add("NOTIFICATION_TYPE");
            searchAllColList.add("ACTION_NAME");
            searchAllColList.add("ERROR_MESSAGE");
            if (navigation.has("IS_EXPORT")) {
               isExport = true;
            }

            if (searchQuery != null && columnList != null) {
               for (String column : columnList) {
                  if (searchQuery.has(column) && !searchQuery.optString(column, null).equalsIgnoreCase("")) {
                     String searchVal = searchQuery.optString(column, null);
                     if (!searchVal.equals("-") || !searchAllColList.contains(column)) {
                        if (column.equalsIgnoreCase("ERROR_MESSAGE")) {
                           if (searchVal.equalsIgnoreCase("adssp.common.text.success")) {
                              crit = crit.and(
                                 new Criteria(
                                    Column.getColumn(tableName, column),
                                    new String[]{"adssp.common.text.success", "ads.push_notification.pn_sent_success_txt"},
                                    8,
                                    false
                                 )
                              );
                           } else {
                              crit = crit.and(
                                 new Criteria(
                                    Column.getColumn(tableName, column),
                                    new String[]{"adssp.common.text.success", "ads.push_notification.pn_sent_success_txt"},
                                    9,
                                    false
                                 )
                              );
                           }
                        } else {
                           String searchValue = QueryUtil.mickeyCriteriaEscape(searchQuery.optString(column, null));
                           crit = crit.and(new Criteria(Column.getColumn(tableName, column), searchValue, 12, false));
                        }
                     }
                  }
               }
            }
         }

         SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
         if (navigation.has("IS_SORTED")) {
            SortColumn sortCol = new SortColumn(Column.getColumn(tableName, navigation.optString("SORT_COLUMN", null)), navigation.optBoolean("IS_SORTED"));
            query.addSortColumn(sortCol);
            navigation.put(navigation.optString("SORT_COLUMN", null), true);
         }

         query.setCriteria(crit);
         query.addSelectColumns(getSelectColumnList(tableName, columnList));
         int totalUsers = QueryUtil.getQueryResultCount(query);
         if (!isExport) {
            recPerPage = navigation.has("RECORDS_PER_PAGE") ? Integer.parseInt(navigation.optString("RECORDS_PER_PAGE", null)) : recPerPage;
            pageNav = navigation.has("PAGE_NAVIGATION") ? Integer.parseInt(navigation.optString("PAGE_NAVIGATION", null)) : pageNav;
            int maxPageNav = totalUsers / recPerPage;
            if (pageNav == -1 || pageNav > maxPageNav) {
               pageNav = totalUsers % recPerPage == 0 ? maxPageNav : maxPageNav + 1;
            }

            startCount = 1 + recPerPage * pageNav - recPerPage;
            if (pageNav <= 0) {
               pageNav = 1;
               startCount = 0;
            }

            query.setRange(new Range(startCount, recPerPage));
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         ArrayList reports;
         for (reports = new ArrayList(); dataSet.next(); endCount++) {
            JSONObject usersDetails = new JSONObject();

            for (String aColumnList : columnList) {
               if (aColumnList.equals("TIME")) {
                  Long value = (Long)dataSet.getValue(aColumnList);
                  Long loginId = AuthUtil.getUserCredential().getLoginId();
                  JSONObject customDateFormat = TimeZoneUtil.getCustomDateFormat(loginId);
                  String formattedValue = value != -1L
                     ? TimeZoneUtil.getTimeInCustomFormat(value, customDateFormat, rb)
                     : rb.getString("adssp.configuration.step.not_delivered");
                  if (isExport) {
                     usersDetails.put("TIME", formattedValue);
                  } else {
                     usersDetails.put(aColumnList, formattedValue);
                  }
               } else {
                  Object val = dataSet.getValue(aColumnList);
                  if (isExport
                     && (
                        navigation.get("REPORT_TYPE").equals("csv")
                           || navigation.get("REPORT_TYPE").equals("csvde")
                           || navigation.get("REPORT_TYPE").equals("xls")
                           || navigation.get("REPORT_TYPE").equals("xlsx")
                     )) {
                     usersDetails.put(
                        aColumnList, val != null && !val.equals("") ? StringUtil.escapeFormulaInjection(String.valueOf(dataSet.getValue(aColumnList))) : "-"
                     );
                  } else {
                     usersDetails.put(aColumnList, val != null && !val.equals("") ? dataSet.getValue(aColumnList) : "-");
                  }
               }
            }

            reports.add(usersDetails);
         }

         navigation.put("START_COUNT", startCount);
         navigation.put("END_COUNT", recPerPage * pageNav - recPerPage + endCount);
         navigation.put("TOTAL_COUNT", totalUsers);
         navigation.put("RECORDS_PER_PAGE", recPerPage);
         navigation.put("PAGE_NAVIGATION", pageNav);
         dataModel.put("NAVIGATION", navigation);
         dataModel.put("TABLE_NAME", tableName);
         dataModel.put("UNIQUE_GENERATION_ID", uuId);
         dataModel.putOpt("REPORT_DETAILS", reports);
         dataModel.put("SELECTED_COUNT", selectedCount);
      } catch (Exception var32) {
         logger.log(Level.SEVERE, "Exception in getPasswordExpReportDetails method ", (Throwable)var32);
      } finally {
         QueryUtil.safeClose(connection, dataSet);
      }

      return dataModel;
   }

   public static ArrayList<Column> getSelectColumnList(String tableName, String[] columnLists) throws Exception {
      ArrayList<Column> addSelectColumnList = new ArrayList<>();

      for (int i = 0; i < columnLists.length; i++) {
         addSelectColumnList.add(Column.getColumn(tableName, columnLists[i]));
      }

      return addSelectColumnList;
   }

   public JSONObject getNotifyModesObj(int notifyMode) {
      JSONObject notifyModesObject = new JSONObject();

      try {
         notifyModesObject = new JSONObject(notifyModesObj.toString());
         Iterator it = notifyModesObject.keys();

         while (it.hasNext()) {
            Object key = it.next();
            int notifyId = Integer.parseInt(key.toString());
            JSONObject obj = notifyModesObject.getJSONObject(key.toString());
            obj.put("SELECTED", false);
            if ((notifyId & notifyMode) == notifyId) {
               obj.put("SELECTED", true);
            }

            notifyModesObject.put(key.toString(), obj);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getNotifyModesObj method ", (Throwable)var7);
      }

      return notifyModesObject;
   }

   private static void copySTEAttachmentsToCluster(JSONArray mailAttPath) {
      FileInputStream fis = null;
      byte[] bytes = null;

      try {
         if (ClusterUtil.isClusteringEnabledAndActive()) {
            for (int i = 0; i < mailAttPath.length(); i++) {
               String path = File.separator + "webapps" + File.separator + "adssp" + File.separator + mailAttPath.getString(i);
               File file = new File(System.getProperty("server.dir") + path);
               File[] files = file.listFiles();

               for (int j = 0; files != null && j < files.length; j++) {
                  fis = new FileInputStream(files[j]);
                  bytes = new byte[fis.available()];
                  fis.read(bytes);
                  fis.close();
                  HashMap<String, byte[]> filesMap = new HashMap<>();
                  filesMap.put(path + File.separator + files[j].getName(), bytes);
                  HashMap<String, Object> data = new HashMap<>();
                  data.put("OPERATION", "UPDATE_FILES");
                  data.put("FILES", filesMap);
                  ClusterManager.getInstance().sendMessage(data, (List)null, -1L);
               }
            }

            return;
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in copySTEAttachmentsToCluster method ", (Throwable)var13);
         return;
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.closeSilently(new AutoCloseable[]{fis});
      }
   }

   public static ArrayList<String> getSavedFolders() {
      return getSavedFolders(null);
   }

   public static ArrayList<String> getSavedFolders(Long scheduleId) {
      ArrayList<String> savedFolders = new ArrayList<>();

      try {
         Criteria criteria = null;
         if (scheduleId != null) {
            criteria = new Criteria(Column.getColumn("SSPSTEMailDetails", "SCHEDULE_ID"), scheduleId, 0);
         }

         DataObject obj = DBUtil.getPersistence().get("SSPSTEMailDetails", criteria);
         Iterator iterator = obj.getRows("SSPSTEMailDetails");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String path = (String)row.get("MAIL_ATT_PATH");
            if (path != null) {
               String[] filePath = path.split("\\\\");
               String folderName = filePath[filePath.length - 1];
               savedFolders.add(folderName);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getSavedFolders method ", (Throwable)var9);
      }

      return savedFolders;
   }

   public static JSONArray removeUnsafeScriptInSTEPSchedulerProps(HttpServletRequest request, JSONArray stepSchedulerProps) {
      for (int i = 0; i < stepSchedulerProps.length(); i++) {
         JSONObject props = stepSchedulerProps.getJSONObject(i);
         JSONArray expiryMailDetails = props.getJSONArray("EXPIRY_MAIL_DETAILS");

         for (int j = 0; j < expiryMailDetails.length(); j++) {
            JSONObject expiryMailDetailsProps = expiryMailDetails.getJSONObject(j);
            expiryMailDetailsProps.put("MAIL_CONTENT", CommonUtil.removeUnsafeScripts(request, expiryMailDetailsProps.getString("MAIL_CONTENT")));
            expiryMailDetails.put(j, expiryMailDetailsProps);
         }

         props.put("EXPIRY_MAIL_DETAILS", expiryMailDetails);
         stepSchedulerProps.put(i, props);
      }

      return stepSchedulerProps;
   }
}
