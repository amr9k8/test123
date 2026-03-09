package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.audit.AuditOperation;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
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

   private SoonToExpireHandler() {
      try {
         notifyModesObj = new JSONObject(
            "{'1':{'DESC':'MAIL', 'ATTRIB_ID':50001,\t'DISP':'adssp.reports.audit_report.notification_delivery_report.mail',\t'EXPORT_COLUMN':'adssp.admin.policies.scheduler.soon_to_expire_delivery_status_mail'}, '2':{'DESC':'SMS', 'ATTRIB_ID':50002, \t'DISP':'adssp.reports.audit_report.notification_delivery_report.sms',\t'EXPORT_COLUMN':'adssp.admin.policies.scheduler.soon_to_expire_delivery_status_sms'}, '4':{'DESC':'PushNotification',  'ATTRIB_ID':50003,\t'DISP':'adssp.reports.audit_report.notification_delivery_report.pn','EXPORT_COLUMN':'adssp.admin.policies.scheduler.soon_to_expire_delivery_status_pn'}}"
         );
      } catch (Exception var2) {
         var2.printStackTrace();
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

   public static void setNotifyMailProps(Long scheduleId, Hashtable notifyMailProps) {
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
         var19.printStackTrace();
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
            if (pnProps.get("DELIVERED_TIME") != null) {
               deliveredTime = (Long)pnProps.get("DELIVERED_TIME");
            }

            String objectGuid = UserUtil.getUserObjectGUIDFromName(name);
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
               if (statusMsg.equals("adssp.common.text.success")) {
                  steMailAuditProps.put("STATUS", 1);
               } else {
                  steMailAuditProps.put("STATUS", 0);
               }

               steMailAuditProps.put("ERROR_MESSAGE", statusMsg);
               AuditOperation.getInstance(tableName).addAudit(steMailAuditProps);
               CommonUtil.getPersistence().update(obj);
               AdventNetResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
               JSONObject jsonLog = AuditAPI.getInstance()
                  .setNotificationAuditProps(name, domainName, actionName, nType, mailSentTime, deliveredTime, statusMsg, "", "-");
               logger.log(Level.INFO, "calling LogForwarderAPI : " + jsonLog.toString());
               LogForwarderAPI.getInstance().sendMessage(jsonLog);
            }
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      }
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
            Long mailSentTime = (Long)mailProps.get("MAIL_SENT_TIME");
            String actionName = (String)mailProps.get("ACTION_NAME");
            String nType = (String)mailProps.get("NOTIFICATION_TYPE");
            String name = (String)mailProps.get("NAME");
            Long deliveredTime = new Long(-1L);
            String uuid = (String)mailProps.get("UNIQUE_GENERATION_ID");
            if (mailProps.get("DELIVERED_TIME") != null) {
               deliveredTime = (Long)mailProps.get("DELIVERED_TIME");
            }

            Object userUniqueId = null;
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
               if (!statusMsg.equals("adssp.reports.ste_delivery_rep_mail_already_sent")
                  && !statusMsg.equals("adssp.reports.ste_delivery_rep_sms_already_sent")) {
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
            if (statusMsg.equals("adssp.common.text.success")) {
               steMailAuditProps.put("STATUS", 1);
            } else {
               steMailAuditProps.put("STATUS", 0);
            }

            if (statusMsg.equalsIgnoreCase("550 5.4.6")) {
               statusMsg = "adssp.common.text.unusual_activity";
            }

            steMailAuditProps.put("ERROR_MESSAGE", statusMsg);
            AuditOperation.getInstance(tableName).addAudit(steMailAuditProps);
            JSONObject jsonLog = AuditAPI.getInstance()
               .setNotificationAuditProps(name, domainName, actionName, nType, mailSentTime, deliveredTime, statusMsg, "", "-");
            LogForwarderAPI.getInstance().sendMessage(jsonLog);
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }
   }

   public static void updateLastRunTimeAndUUID(Long scheduleId, Long mailSentTime, String uuid) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSTENotifications", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("SSPSTENotifications", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPSTENotifications");
            r.set("LAST_RUN_TIME", mailSentTime);
            r.set("UNIQUE_GENERATION_ID", uuid);
            obj.updateRow(r);
         }

         com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).update(obj);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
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
      try {
         String table = "SSPSTEDeliveryStatus";
         Criteria crit = new Criteria(Column.getColumn(table, "OBJECT_GUID"), objectGuid, 0);
         crit = crit.and(new Criteria(Column.getColumn(table, "NOTIFICATION_TYPE"), nType, 0));
         crit = crit.and(new Criteria(Column.getColumn(table, "ACTION_NAME"), actionName, 0));
         DataObject obj = CommonUtil.getPersistence().get(table, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow(table);
            Long lastDelTime = (Long)r.get("LAST_DELIVERED_TIME");
            HashMap dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
            AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            Long calculatedTime = lastDelTime + maxExpireDay * 24L * 60L * 60L * 1000L;
            String lastDelDate = TimeZoneUtil.getTimeInCustomFormat(lastDelTime, dateFormatMap, rb);
            if (lastDelTime != -1L && (calculatedTime >= mailSentTime || lastDelDate.toLowerCase().contains("today"))) {
               return true;
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return false;
   }

   public static void deleteScheduler(Long scheduleId) {
      try {
         SchedulerHandler.getInstance();
         SchedulerHandler.deleteScheduler(scheduleId);
         deleteMailAttFolder();
      } catch (Exception var2) {
         var2.printStackTrace();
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
         var6.printStackTrace();
      }

      return notifyModes;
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
         var7.printStackTrace();
      }

      return notifyModesObject;
   }

   public static void deleteMailAttFolder() {
      try {
         Criteria mailPathCrit = new Criteria(Column.getColumn("SSPSTEMailDetails", "MAIL_ATT_PATH"), null, 1);
         DataObject obj = CommonUtil.getPersistence().get("SSPSTEMailDetails", mailPathCrit);
         Row r = obj.getRow("SSPSTEMailDetails");
         Collection<String> prFolders = new ArrayList<>();
         Iterator iterator = obj.getRows("SSPSTEMailDetails");

         while (iterator.hasNext()) {
            r = (Row)iterator.next();
            String path = (String)r.get("MAIL_ATT_PATH");
            String[] filePath = path.split("\\\\");
            String folderName = filePath[filePath.length - 1];
            prFolders.add(folderName);
         }

         String resource = new File(System.getProperty("server.home")).getAbsolutePath();
         String var20 = resource.replaceFirst("\\\\bin\\\\..", "\\\\webapps\\\\adssp\\\\mail_attachments\\\\scheduler\\\\");
         Collection<String> tmFiles = new ArrayList<>();
         if (!var20.equals("-")) {
            File cpFile = new File(var20);
            File[] fList = cpFile.listFiles();
            if (fList != null) {
               for (int k = 0; k < fList.length; k++) {
                  String attachName = fList[k].getName();
                  tmFiles.add(attachName);
               }
            }
         }

         ArrayList<String> destinationList = new ArrayList<>(tmFiles);
         destinationList.removeAll(prFolders);
         File file = new File(var20);
         File[] fList = file.listFiles();
         if (fList != null) {
            for (int i = 0; i < destinationList.size(); i++) {
               for (int j = 0; j < fList.length; j++) {
                  if (fList[j].getName().contains(destinationList.get(i))) {
                     String[] entries = fList[j].list();

                     for (String s : entries) {
                        File currentFile = new File(fList[j].getPath(), s);
                        currentFile.delete();
                     }

                     fList[j].delete();
                     break;
                  }
               }
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }
}
