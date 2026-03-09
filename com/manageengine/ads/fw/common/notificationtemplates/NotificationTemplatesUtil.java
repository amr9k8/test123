package com.manageengine.ads.fw.common.notificationtemplates;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.collections4.bidimap.DualTreeBidiMap;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotificationTemplatesUtil {
   private static final Logger LOGGER = Logger.getLogger(NotificationTemplatesUtil.class.getName());
   private static Hashtable<String, String> notificationTemplatesParameters = null;
   private static Hashtable<Long, Hashtable<String, String>> notificationTemplatesModulesParameters = null;
   private static JSONArray notificationTemplatesAttachmentFormats = null;
   private static Map<String, Long> notificationTemplateTypesMap = null;
   private static DualTreeBidiMap<Long, String> notificationTemplatesConfig = null;
   private static Map<String, Long> configIdMap = null;

   public static Hashtable getNotificationTemplatesParams() {
      if (notificationTemplatesParameters != null) {
         return notificationTemplatesParameters;
      } else {
         try {
            DataObject dataObject = DBHandler.getPersistenceLiteObject().get("ADSNotificationTemplatesParams", (Criteria)null);
            if (!dataObject.isEmpty()) {
               notificationTemplatesParameters = new Hashtable<>();
               Iterator rows = dataObject.getRows("ADSNotificationTemplatesParams");

               while (rows.hasNext()) {
                  Row row = (Row)rows.next();
                  String paramName = (String)row.get("PARAM_NAME");
                  String paramValue = (String)row.get("PARAM_VALUE");
                  notificationTemplatesParameters.put(paramName, paramValue);
               }
            }
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "getNotificationTemplatesParams:: Exception:: ", (Throwable)var5);
         }

         return notificationTemplatesParameters;
      }
   }

   public static JSONArray getNotificationTemplateAttachmentFormats() {
      if (notificationTemplatesAttachmentFormats != null) {
         return notificationTemplatesAttachmentFormats;
      } else {
         try {
            DataObject dataObject = DBHandler.getPersistenceLiteObject().get("ADSNotificationTemplateFileFormats", (Criteria)null);
            SortColumn sortColumn = new SortColumn(Column.getColumn("ADSNotificationTemplateFileFormats", "PRIORITY"), true);
            dataObject.sortRows("ADSNotificationTemplateFileFormats", new SortColumn[]{sortColumn});
            if (!dataObject.isEmpty()) {
               notificationTemplatesAttachmentFormats = new JSONArray();
               Iterator rows = dataObject.getRows("ADSNotificationTemplateFileFormats");

               while (rows.hasNext()) {
                  Row row = (Row)rows.next();
                  String format = (String)row.get("FILE_FORMAT_NAME");
                  String displayValue = (String)row.get("FILE_FORMAT_DISPLAY_VALUE");
                  JSONObject fileFormat = new JSONObject();
                  fileFormat.put("SERVER_VALUE", format);
                  fileFormat.put("CLIENT_VALUE", displayValue);
                  notificationTemplatesAttachmentFormats.put(fileFormat);
               }
            }
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, "getNotificationTemplateFileFormats:: Exception: ", (Throwable)var7);
         }

         return notificationTemplatesAttachmentFormats;
      }
   }

   public static Map<String, Long> getNotificationTemplateTypesMap() {
      if (notificationTemplateTypesMap != null) {
         return notificationTemplateTypesMap;
      } else {
         try {
            DataObject dataObject = DBHandler.getPersistenceLiteObject().get("ADSNotificationTemplateTypes", (Criteria)null);
            if (!dataObject.isEmpty()) {
               notificationTemplateTypesMap = new HashMap<>();
               Iterator rows = dataObject.getRows("ADSNotificationTemplateTypes");

               while (rows.hasNext()) {
                  Row row = (Row)rows.next();
                  notificationTemplateTypesMap.put((String)row.get("NOTIFICATION_TEMPLATE_TYPE_NAME"), (Long)row.get("NOTIFICATION_TEMPLATE_TYPE_ID"));
               }
            }
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "getNotificationTemplateTypesMap:: Exception:: ", (Throwable)var3);
         }

         return notificationTemplateTypesMap;
      }
   }

   public static DualTreeBidiMap<Long, String> getNotificationTemplatesConfig() {
      if (notificationTemplatesConfig != null) {
         return notificationTemplatesConfig;
      } else {
         try {
            DataObject dataObject = DBHandler.getPersistenceLiteObject().get("ADSNotificationTemplatesConfig", (Criteria)null);
            if (!dataObject.isEmpty()) {
               notificationTemplatesConfig = new DualTreeBidiMap();
               Iterator rows = dataObject.getRows("ADSNotificationTemplatesConfig");

               while (rows.hasNext()) {
                  Row row = (Row)rows.next();
                  notificationTemplatesConfig.put((Long)row.get("CONFIG_ID"), (String)row.get("CONFIG_NAME"));
               }
            }
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "getNotificationTemplatesConfig:: Exception:: ", (Throwable)var3);
         }

         return notificationTemplatesConfig;
      }
   }

   public static String getTemplateName(Long templateId) {
      String templateName = null;

      try {
         Row row = DBUtil.getRowFromTable(
            "ADSNotificationTemplates", new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0)
         );
         if (row != null) {
            templateName = (String)row.get("TEMPLATE_NAME");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "getNotificationTemplateName:: Exception:: ", (Throwable)var3);
      }

      return templateName;
   }

   public static String getTemplateModuleName(Long templateId) {
      String moduleName = null;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSNotificationTemplates"));
         selectQuery.addJoin(new Join("ADSNotificationTemplates", "ADSNotificationTemplatesModules", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1));
         selectQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "MODULE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_NAME"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0));
         DataObject dataObject = DBHandler.getPersistenceLiteObject().get(selectQuery);
         Row row = dataObject.getRow("ADSNotificationTemplatesModules");
         moduleName = (String)row.get("MODULE_NAME");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "getNotificationTemplateModuleName:: Exception:: ", (Throwable)var5);
      }

      return moduleName;
   }
}
