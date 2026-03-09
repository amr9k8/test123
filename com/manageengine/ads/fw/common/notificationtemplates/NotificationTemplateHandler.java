package com.manageengine.ads.fw.common.notificationtemplates;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.google.common.collect.Sets;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.collections4.bidimap.DualTreeBidiMap;
import org.apache.commons.lang3.StringEscapeUtils;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotificationTemplateHandler {
   private static final Logger LOGGER = Logger.getLogger(NotificationTemplateHandler.class.getName());
   private String relativeEmberAppDir;
   private String webAppContext;
   private static volatile NotificationTemplateHandler notificationTemplateHandler = null;

   public String getRelativeEmberAppDirectory() {
      return this.relativeEmberAppDir;
   }

   public String getWebAppContext() {
      return this.webAppContext;
   }

   public void setRelativeEmberAppDir(String relativeEmberAppDir) {
      this.relativeEmberAppDir = relativeEmberAppDir;
   }

   public void setWebAppContext(String webAppContext) {
      this.webAppContext = webAppContext;
   }

   public static NotificationTemplateHandler getInstance() {
      if (notificationTemplateHandler == null) {
         try {
            synchronized (NotificationTemplateHandler.class) {
               if (notificationTemplateHandler == null) {
                  String className = ObjectFactory.getImplClass("NOTIFICATION_TEMPLATES");
                  notificationTemplateHandler = StringUtils.isNotBlank(className)
                     ? (NotificationTemplateHandler)Class.forName(className).newInstance()
                     : new NotificationTemplateHandler();
               }
            }
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, "Exception while creating notification template handler", (Throwable)var4);
         }
      }

      return notificationTemplateHandler;
   }

   public JSONObject getTemplate(Long templateId, boolean getAssignedCriteria, Long userId, boolean isEdit) {
      JSONObject template = new JSONObject();

      try {
         ADSResourceBundle rb;
         if (userId != null) {
            rb = I18N.getInstance().getBundle(userId);
         } else {
            rb = I18N.getInstance().getBundle();
         }

         Criteria criteria = new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         SelectQuery query = getInstance().getNotificationTemplateSelectQuery();
         query.setCriteria(criteria);
         DataObject obj = DBHandler.getPersistenceLiteObject().get(query);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("ADSNotificationTemplates");
            Integer mode = (Integer)row.get("NOTIFICATION_MODE");
            Long module = (Long)row.get("MODULE_ID");
            String templateName = (String)row.get("TEMPLATE_NAME");
            String templateDesc = (String)row.get("TEMPLATE_DESCRIPTION");
            template.put("TEMPLATE_ID", row.get("NOTIFICATION_TEMPLATE_ID").toString());
            if (templateName != null) {
               template.put("TEMPLATE_NAME", rb.getString(templateName));
            }

            if (templateDesc != null) {
               template.put("TEMPLATE_DESC", rb.getString(templateDesc));
            }

            template.put("IS_DEFAULT", row.get("IS_DEFAULT"));
            template.put("MODE", mode);
            template.put("MODULE", module.toString());
            Object createdBy = row.get("CREATED_BY_USER_ID");
            template.put("CREATED_BY_USER_ID", createdBy == null ? null : createdBy.toString());
            template.put("SHOW_PRIORITY", true);
            if (mode == NotificationTemplatesConstants.Mode.MAIL.getValue() || mode == NotificationTemplatesConstants.Mode.MAIL_SMS.getValue()) {
               this.getMailContent(obj, templateId, template);
               getMailRecipients(obj, templateId, template);
            }

            if (mode == NotificationTemplatesConstants.Mode.SMS.getValue() || mode == NotificationTemplatesConstants.Mode.MAIL_SMS.getValue()) {
               getSMSContent(obj, templateId, template);
               getSMSRecipients(obj, templateId, template);
            }

            getNotificationTemplateConfig(obj, null, template);
            Row moduleRow = obj.getFirstRow("ADSNotificationTemplatesModules");
            template.put("MODULE_NAME", moduleRow.get("MODULE_NAME"));
            List<String> fileList = new ArrayList<>();
            Criteria inlineImageCriteria = new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "NOTIFICATION_TEMPLATE_ID"), templateId, 0)
               .and(
                  new Criteria(
                     Column.getColumn("ADSNotificationTemplatesFileAttachments", "ATTACHMENT_TYPE"),
                     NotificationTemplatesConstants.FileAttachmentType.INLINE_IMAGE.getValue(),
                     0
                  )
               );
            Iterator iterator = obj.getRows("ADSNotificationTemplatesFileAttachments", inlineImageCriteria);
            if (iterator != null) {
               while (iterator.hasNext()) {
                  Row fileRow = (Row)iterator.next();
                  String fileKey = (String)fileRow.get("FILE_KEY");
                  fileList.add(fileKey);
               }
            }

            template.put("INLINE_IMAGES", fileList);
            if (getAssignedCriteria) {
               template.put("IS_TEMPLATE_ASSIGNED", getInstance().getAssignedTemplates(new Long[]{templateId}).length() > 0);
            }
         } else {
            template.put("eSTATUS", rb.getString("ads.notification_template.template_deleted"));
         }
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception while fetching mail templates ", (Throwable)var22);
      }

      return template;
   }

   public JSONArray getTemplates(Object templateIds, JSONObject filter, Long userId) throws Exception {
      JSONArray templates = new JSONArray();
      ADSResourceBundle rb;
      if (userId != null) {
         rb = I18N.getInstance().getBundle(userId);
      } else {
         rb = I18N.getInstance().getBundle();
      }

      Criteria templateCrit = null;
      if (templateIds != null) {
         templateCrit = new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateIds, 8);
      }

      Criteria filterCriteria = getInstance().getSelectionCriteria(filter, userId);
      templateCrit = DBUtil.andCriteria(templateCrit, filterCriteria);
      SelectQuery query = getInstance().getNotificationTemplateSelectQuery();
      query.setCriteria(templateCrit);
      DataObject obj = DBHandler.getPersistenceLiteObject().get(query);
      if (!obj.isEmpty()) {
         Iterator rows = obj.getRows("ADSNotificationTemplates");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            Integer mode = (Integer)row.get("NOTIFICATION_MODE");
            Long module = (Long)row.get("MODULE_ID");
            Long currTemplateId = (Long)row.get("NOTIFICATION_TEMPLATE_ID");
            String templateName = (String)row.get("TEMPLATE_NAME");
            String templateDesc = (String)row.get("TEMPLATE_DESCRIPTION");
            Boolean isDefaultTemplate = (Boolean)row.get("IS_DEFAULT");
            JSONObject template = new JSONObject();
            template.put("TEMPLATE_ID", currTemplateId.toString());
            if (templateName != null) {
               template.put("TEMPLATE_NAME", isDefaultTemplate ? rb.getString(templateName) : templateName);
            }

            if (templateDesc != null) {
               template.put("TEMPLATE_DESC", isDefaultTemplate ? rb.getString(templateDesc) : templateDesc);
            }

            template.put("IS_DEFAULT", isDefaultTemplate);
            template.put("MODE", mode);
            template.put("MODULE", module.toString());
            Object createdBy = row.get("CREATED_BY_USER_ID");
            template.put("CREATED_BY_USER_ID", createdBy == null ? null : createdBy.toString());
            template.put("SHARE_TYPE", row.get("SHARE_TYPE"));
            template.put("VIEW_ONLY", isDefaultTemplate);
            if (mode == NotificationTemplatesConstants.Mode.MAIL.getValue() || mode == NotificationTemplatesConstants.Mode.MAIL_SMS.getValue()) {
               this.getMailContent(obj, currTemplateId, template);
               getMailRecipients(obj, currTemplateId, template);
            }

            if (mode == NotificationTemplatesConstants.Mode.SMS.getValue() || mode == NotificationTemplatesConstants.Mode.MAIL_SMS.getValue()) {
               getSMSContent(obj, currTemplateId, template);
               getSMSRecipients(obj, currTemplateId, template);
            }

            Row moduleRow = obj.getFirstRow("ADSNotificationTemplatesModules");
            template.put("MODULE_NAME", moduleRow.get("MODULE_NAME"));
            getNotificationTemplateConfig(obj, currTemplateId, template);
            templates.put(template);
         }
      }

      return templates;
   }

   public SelectQuery getNotificationTemplateSelectQuery() {
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSNotificationTemplates"));
      query.addJoin(
         new Join(
            "ADSNotificationTemplates",
            "ADSNotificationTemplatesMailContent",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      query.addJoin(
         new Join(
            "ADSNotificationTemplates",
            "ADSNotificationTemplatesSmsContent",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      query.addJoin(
         new Join(
            "ADSNotificationTemplates",
            "ADSNotificationTemplatesVsEmailRcpts",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      query.addJoin(
         new Join(
            "ADSNotificationTemplates",
            "ADSNotificationTemplatesRcptMacros",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      query.addJoin(
         new Join(
            "ADSNotificationTemplates",
            "ADSNotificationTemplatesVsSmsRcpts",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      query.addJoin(
         new Join(
            "ADSNotificationTemplates",
            "ADSNotificationTemplatesSmsRcptMacros",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      query.addJoin(
         new Join(
            "ADSNotificationTemplates",
            "ADSNotificationTemplatesVsConfig",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      query.addJoin(new Join("ADSNotificationTemplates", "ADSNotificationTemplatesModules", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1));
      query.addJoin(
         new Join(
            "ADSNotificationTemplates", "ADSNotificationTemplatesShare", new String[]{"NOTIFICATION_TEMPLATE_ID"}, new String[]{"NOTIFICATION_TEMPLATE_ID"}, 1
         )
      );
      query.addJoin(
         new Join(
            "ADSNotificationTemplates",
            "ADSNotificationTemplatesFileAttachments",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesMailContent", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesSmsContent", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesVsEmailRcpts", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesRcptMacros", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesVsSmsRcpts", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesSmsRcptMacros", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesVsConfig", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesShare", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesFileAttachments", "*"));
      return query;
   }

   public void getMailContent(DataObject dataObject, Long templateId, JSONObject data) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      getMailContent(dataObject, templateId, data, rb);
   }

   public static void getMailContent(DataObject dataObject, Long templateId, JSONObject data, ADSResourceBundle rb) throws Exception {
      try {
         Criteria c = null;
         if (templateId != null) {
            c = new Criteria(Column.getColumn("ADSNotificationTemplatesMailContent", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         }

         Row row = dataObject.getRow("ADSNotificationTemplatesMailContent", c);
         if (row != null) {
            if (data.optBoolean("IS_DEFAULT")) {
               data.put("MAIL_CONTENT", rb.getString((String)row.get("CONTENT")));
               data.put("MAIL_SUBJECT", rb.getString((String)row.get("SUBJECT")));
            } else {
               data.put("MAIL_CONTENT", row.get("CONTENT"));
               data.put("MAIL_SUBJECT", row.get("SUBJECT"));
            }

            data.put("MAIL_EDITOR_MODE", row.get("EDITOR_MODE"));
            JSONArray attachmentDetails = new JSONArray();
            Criteria criteria = new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "NOTIFICATION_TEMPLATE_ID"), templateId, 0)
               .and(
                  new Criteria(
                     Column.getColumn("ADSNotificationTemplatesFileAttachments", "ATTACHMENT_TYPE"),
                     NotificationTemplatesConstants.FileAttachmentType.FILE_ATTACHMENT.getValue(),
                     0
                  )
               );
            Iterator rows = dataObject.getRows("ADSNotificationTemplatesFileAttachments", criteria);

            while (rows.hasNext()) {
               Row filerow = (Row)rows.next();
               String fileKey = (String)filerow.get("FILE_KEY");
               String fileName = (String)filerow.get("FILE_NAME");
               JSONObject fileObject = new JSONObject().put("SERVER_FILE_NAME", fileKey).put("CLIENT_FILE_NAME", fileName);
               attachmentDetails.put(fileObject);
            }

            data.put("MAIL_ATTACHMENT", attachmentDetails);
            data.put("MAIL_SEVERITY", row.get("PRIORITY"));
         }
      } catch (DataAccessException var13) {
         LOGGER.log(Level.SEVERE, "Exception: getMailContent:: ", (Throwable)var13);
      }
   }

   public static void getSMSContent(DataObject dataObject, Long templateId, JSONObject data) throws Exception {
      try {
         Criteria c = null;
         if (templateId != null) {
            c = new Criteria(Column.getColumn("ADSNotificationTemplatesSmsContent", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         }

         Row row = dataObject.getRow("ADSNotificationTemplatesSmsContent", c);
         if (row != null) {
            data.put("SMS_MESSAGE", row.get("CONTENT"));
         }
      } catch (DataAccessException var5) {
         LOGGER.log(Level.SEVERE, "Exception: getSMSContent:: ", (Throwable)var5);
      }
   }

   public static void getMailRecipients(DataObject dataObject, Long templateId, JSONObject data) throws Exception {
      JSONArray toMailRecipients = new JSONArray();
      JSONArray ccMailRecipients = new JSONArray();
      JSONArray toMacroRecipients = new JSONArray();
      JSONArray ccMacroRecipients = new JSONArray();
      Criteria c = null;

      try {
         if (templateId != null) {
            c = new Criteria(Column.getColumn("ADSNotificationTemplatesVsEmailRcpts", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         }

         Iterator iterator = dataObject.getRows("ADSNotificationTemplatesVsEmailRcpts", c);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Integer recipientType = (Integer)row.get("RECIPIENT_TYPE");
            String emailId = (String)row.get("EMAIL_ID");
            if (recipientType == NotificationTemplatesConstants.RecipientType.TO.getValue()) {
               toMailRecipients.put(emailId);
            } else if (recipientType == NotificationTemplatesConstants.RecipientType.CC.getValue()) {
               ccMailRecipients.put(emailId);
            }
         }
      } catch (DataAccessException var15) {
         LOGGER.log(Level.SEVERE, "Exception: getMailRecipients mailIds", (Throwable)var15);
      }

      try {
         if (templateId != null) {
            c = new Criteria(Column.getColumn("ADSNotificationTemplatesRcptMacros", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         }

         Iterator iterator = dataObject.getRows("ADSNotificationTemplatesRcptMacros", c);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Integer recipientType = (Integer)row.get("RECIPIENT_TYPE");
            JSONObject macro = new JSONObject();
            String macroValue = (String)row.get("MACRO_VALUE");
            Long macroType = (Long)row.get("RCPT_MACRO_TYPE");
            macro.put("SERVER_VALUE", macroValue);
            macro.put("MACRO_TYPE", macroType);
            if (recipientType == NotificationTemplatesConstants.RecipientType.TO.getValue()) {
               toMacroRecipients.put(macro);
            } else if (recipientType == NotificationTemplatesConstants.RecipientType.CC.getValue()) {
               ccMacroRecipients.put(macro);
            }
         }
      } catch (DataAccessException var14) {
         LOGGER.log(Level.SEVERE, "Exception: getMailRecipients rcptMacros", (Throwable)var14);
      }

      data.put("TO_MAIL", toMailRecipients);
      data.put("CC_MAIL", ccMailRecipients);
      data.put("TO_MACROS", toMacroRecipients);
      data.put("CC_MACROS", ccMacroRecipients);
   }

   public static void getSMSRecipients(DataObject dataObject, Long templateId, JSONObject data) throws Exception {
      JSONArray smsTo = new JSONArray();
      JSONArray smsMacro = new JSONArray();
      Criteria c = null;

      try {
         if (templateId != null) {
            c = new Criteria(Column.getColumn("ADSNotificationTemplatesVsSmsRcpts", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         }

         Iterator iterator = dataObject.getRows("ADSNotificationTemplatesVsSmsRcpts", c);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String mobileNo = (String)row.get("MOBILE_NO");
            smsTo.put(mobileNo);
         }
      } catch (DataAccessException var12) {
         LOGGER.log(Level.SEVERE, "Exception: getSMSRecipients mobileNos", (Throwable)var12);
      }

      try {
         if (templateId != null) {
            c = new Criteria(Column.getColumn("ADSNotificationTemplatesSmsRcptMacros", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         }

         Iterator iterator = dataObject.getRows("ADSNotificationTemplatesSmsRcptMacros", c);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String macroValue = (String)row.get("MACRO_VALUE");
            JSONObject macro = new JSONObject();
            Long macroType = (Long)row.get("RCPT_MACRO_TYPE");
            macro.put("SERVER_VALUE", macroValue);
            macro.put("MACRO_TYPE", macroType);
            smsMacro.put(macro);
         }
      } catch (DataAccessException var11) {
         LOGGER.log(Level.SEVERE, "Exception: getSMSRecipients macros", (Throwable)var11);
      }

      data.put("TO_SMS_MOBILE", smsTo);
      data.put("TO_SMS_MACRO", smsMacro);
   }

   public static void getNotificationTemplateConfig(DataObject dataObject, Long templateId, JSONObject data) throws Exception {
      JSONObject configData = new JSONObject();
      Criteria c = null;
      DualTreeBidiMap<Long, String> dualTreeBidiMap = NotificationTemplatesUtil.getNotificationTemplatesConfig();

      try {
         if (templateId != null) {
            c = new Criteria(Column.getColumn("ADSNotificationTemplatesVsConfig", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         }

         Iterator iterator = dataObject.getRows("ADSNotificationTemplatesVsConfig", c);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long configId = (Long)row.get("CONFIG_ID");
            if (dualTreeBidiMap != null) {
               String configName = (String)dualTreeBidiMap.get(configId);
               String configValue = (String)row.get("PARAM_VALUE");
               if (configName != null) {
                  configData.put(configName, configValue == null ? true : ("false".equalsIgnoreCase(configValue) ? false : configValue));
               }
            }
         }
      } catch (DataAccessException var11) {
         LOGGER.log(Level.SEVERE, "Exception: getNotificationTemplateConfig:: ", (Throwable)var11);
      }

      data.put("NOTIFICATION_TEMPLATE_CONFIG", configData);
   }

   public synchronized JSONObject saveTemplate(JSONObject template, Long userId) throws Exception {
      JSONObject resultStatus = new JSONObject();
      Long timeNow = System.currentTimeMillis();

      try {
         boolean isUpdate = template.has("TEMPLATE_ID");
         Criteria duplicateCriteria = new Criteria(Column.getColumn("ADSNotificationTemplates", "TEMPLATE_NAME"), template.get("TEMPLATE_NAME"), 0, false);
         duplicateCriteria = isUpdate
            ? duplicateCriteria.and(
               new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), template.get("NOTIFICATION_TEMPLATE_ID"), 1)
            )
            : duplicateCriteria;
         DataObject duplicateObj = DBHandler.getPersistenceLiteObject().get("ADSNotificationTemplates", duplicateCriteria);
         if (!duplicateObj.isEmpty()) {
            resultStatus.put("eSTATUS", "ads.notification_template.template_name_already_exists");
            return resultStatus;
         }

         boolean isSMSUpdate = false;
         boolean isMailUpdate = false;
         Integer mode = template.getInt("MODE");
         String notificationTemplateType = template.optString("NOTIFICATION_TEMPLATE_TYPE_NAME", null);
         DataObject templateObject;
         Row templateRow;
         Long templateId;
         if (isUpdate) {
            isSMSUpdate = true;
            isMailUpdate = true;
            SelectQuery query = getInstance().getNotificationTemplateSelectQuery();
            Criteria c = new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), template.get("NOTIFICATION_TEMPLATE_ID"), 0);
            c = c.and(new Criteria(Column.getColumn("ADSNotificationTemplates", "IS_DEFAULT"), true, 1));
            query.setCriteria(c);
            templateObject = DBHandler.getPersistenceLiteObject().get(query);
            if (templateObject.isEmpty()) {
               resultStatus.put("eSTATUS", "ads.notification_template.template_update_not_exists");
               return resultStatus;
            }

            templateRow = templateObject.getFirstRow("ADSNotificationTemplates");
            templateRow.set("MODIFIED_TIME_IN_MILLIS", timeNow);
            templateRow.set("MODIFIED_BY_USER_ID", userId);
            templateId = (Long)templateRow.get("NOTIFICATION_TEMPLATE_ID");
            Integer presentMode = (Integer)templateRow.get("NOTIFICATION_MODE");
            if (mode == NotificationTemplatesConstants.Mode.MAIL_SMS.getValue() && !presentMode.equals(mode)) {
               if (presentMode == NotificationTemplatesConstants.Mode.MAIL.getValue()) {
                  isSMSUpdate = false;
               } else if (presentMode == NotificationTemplatesConstants.Mode.SMS.getValue()) {
                  isMailUpdate = false;
               }
            }

            if ((Long)templateRow.get("MODULE_ID") != template.optLong("MODULE") && getInstance().getAssignedTemplates(new Long[]{templateId}).length() > 0) {
               resultStatus.put("eSTATUS", "ads.notification_template.module_cannot_be_changed");
               return resultStatus;
            }
         } else {
            templateRow = new Row("ADSNotificationTemplates");
            templateRow.set("CREATION_TIME_IN_MILLIS", timeNow);
            templateRow.set("CREATED_BY_USER_ID", userId);
            if (notificationTemplateType == null) {
               templateRow.set("NOTIFICATION_TEMPLATE_TYPE_ID", null);
            } else {
               templateRow.set("NOTIFICATION_TEMPLATE_TYPE_ID", NotificationTemplatesUtil.getNotificationTemplateTypesMap().get(notificationTemplateType));
            }

            templateRow.set("SHARE_TYPE", getInstance().getNotificationTemplateDefaultShareType());
            templateObject = new WritableDataObject();
            DataAccess.generateValues(templateRow);
            templateId = (Long)templateRow.get("NOTIFICATION_TEMPLATE_ID");
         }

         templateRow.set("TEMPLATE_NAME", template.optString("TEMPLATE_NAME", null));
         templateRow.set("TEMPLATE_DESCRIPTION", template.optString("TEMPLATE_DESC", null));
         templateRow.set("NOTIFICATION_MODE", mode);
         templateRow.set("MODULE_ID", template.getLong("MODULE"));
         if (mode == NotificationTemplatesConstants.Mode.MAIL.getValue() || mode == NotificationTemplatesConstants.Mode.MAIL_SMS.getValue()) {
            if (!validateContent(template.optLong("MODULE"), template.optString("MAIL_CONTENT"))) {
               resultStatus.put("eSTATUS", "ads.notification_template.template_mandatory_mail_content_macro_missing");
               return resultStatus;
            }

            if (!validateMacros(template.optJSONArray("TO_MACROS"), "ADSNotificationTemplatesModulesVsRcptMacros", template.optLong("MODULE"))) {
               resultStatus.put("eSTATUS", "ads.notification_template.invalid_mail_macro");
               return resultStatus;
            }

            if (JSONUtil.isDuplicatePresent(template.optJSONArray("TO_MAIL")) || JSONUtil.isDuplicatePresent(template.optJSONArray("CC_MAIL"))) {
               resultStatus.put("eSTATUS", "ads.notification_template.duplicate_mail");
               return resultStatus;
            }

            saveMailContent(templateId, templateObject, template, isMailUpdate);
            saveMailRecipients(templateId, templateObject, template, isMailUpdate);
         }

         if (mode == NotificationTemplatesConstants.Mode.SMS.getValue() || mode == NotificationTemplatesConstants.Mode.MAIL_SMS.getValue()) {
            if (!validateContent(template.optLong("MODULE"), template.optString("SMS_MESSAGE"))) {
               resultStatus.put("eSTATUS", "ads.notification_template.template_mandatory_sms_content_macro_missing");
               return resultStatus;
            }

            if (!validateMacros(template.optJSONArray("TO_SMS_MACRO"), "ADSNotificationTemplatesModulesVsSmsRcptMacros", template.optLong("MODULE"))) {
               resultStatus.put("eSTATUS", "ads.notification_template.invalid_sms_macro");
               return resultStatus;
            }

            if (JSONUtil.isDuplicatePresent(template.optJSONArray("TO_SMS_MOBILE"))) {
               resultStatus.put("eSTATUS", "ads.notification_template.duplicate_mobile");
               return resultStatus;
            }

            saveSMSContent(templateId, templateObject, template, isSMSUpdate);
            saveSMSRecipients(templateId, templateObject, template, isSMSUpdate);
         }

         saveNotificationTemplateConfig(templateId, templateObject, template, isUpdate);
         List<String> newFileList = new ArrayList<>();
         JSONArray files = new JSONArray(template.optString("INLINE_IMAGES", "[]"));

         for (Object newObject : new JSONArray(template.optString("MAIL_ATTACHMENT", "[]"))) {
            JSONObject object = (JSONObject)newObject;
            String newFileKey = object.optString("SERVER_FILE_NAME");
            files.put(newFileKey);
            newFileList.add(newFileKey);
         }

         if (isUpdate) {
            templateObject.updateRow(templateRow);
            DBHandler.getPersistenceLiteObject().update(templateObject);
            List<String> oldFileList = this.getFileList(templateId, NotificationTemplatesConstants.FileAttachmentType.FILE_ATTACHMENT.getValue());
            oldFileList.removeAll(newFileList);
            if (!oldFileList.isEmpty()) {
               this.removeFileAttachments(new JSONArray(oldFileList), templateId);
            }
         } else {
            templateObject.addRow(templateRow);
            DBHandler.getPersistenceLiteObject().add(templateObject);
         }

         this.updateFileAttachmentStatus(files, templateId, userId);
         resultStatus.put("sSTATUS", isUpdate ? "ads.notification_template.template_update_success" : "ads.notification_template.template_add_success");
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception while saving template:: ", (Throwable)var22);
         resultStatus.put("eSTATUS", "Exception while saving this template");
      }

      return resultStatus;
   }

   public static void saveMailContent(Long templateId, DataObject mailContentObject, JSONObject template, boolean isUpdate) throws Exception {
      Row row;
      if (isUpdate) {
         if (mailContentObject.isEmpty()) {
            throw new Exception("No Mail Content found for the template: " + templateId);
         }

         if (mailContentObject.containsTable("ADSNotificationTemplatesMailContent")) {
            row = mailContentObject.getFirstRow("ADSNotificationTemplatesMailContent");
         } else {
            row = new Row("ADSNotificationTemplatesMailContent");
            row.set("NOTIFICATION_TEMPLATE_ID", templateId);
            isUpdate = false;
         }
      } else {
         row = new Row("ADSNotificationTemplatesMailContent");
         row.set("NOTIFICATION_TEMPLATE_ID", templateId);
      }

      row.set("CONTENT", template.optString("MAIL_CONTENT", null));
      row.set("SUBJECT", template.optString("MAIL_SUBJECT", null));
      row.set(
         "EDITOR_MODE",
         template.has("MAIL_EDITOR_MODE")
            ? (
               template.optString("MAIL_EDITOR_MODE").equalsIgnoreCase("richtext")
                  ? NotificationTemplatesConstants.MAIL_RT_EDITOR
                  : NotificationTemplatesConstants.MAIL_PLAIN_EDITOR
            )
            : NotificationTemplatesConstants.MAIL_RT_EDITOR
      );
      row.set("PRIORITY", template.getInt("MAIL_SEVERITY"));
      if (isUpdate) {
         mailContentObject.updateRow(row);
      } else {
         mailContentObject.addRow(row);
      }
   }

   public static void saveSMSContent(Long templateId, DataObject smsContentObject, JSONObject template, boolean isUpdate) throws Exception {
      Row row;
      if (isUpdate) {
         if (smsContentObject.isEmpty()) {
            throw new Exception("No SMS Content found for the template: " + templateId);
         }

         if (smsContentObject.containsTable("ADSNotificationTemplatesSmsContent")) {
            row = smsContentObject.getFirstRow("ADSNotificationTemplatesSmsContent");
         } else {
            row = new Row("ADSNotificationTemplatesSmsContent");
            row.set("NOTIFICATION_TEMPLATE_ID", templateId);
            isUpdate = false;
         }
      } else {
         row = new Row("ADSNotificationTemplatesSmsContent");
         row.set("NOTIFICATION_TEMPLATE_ID", templateId);
      }

      row.set("CONTENT", template.optString("SMS_MESSAGE", null));
      if (isUpdate) {
         smsContentObject.updateRow(row);
      } else {
         smsContentObject.addRow(row);
      }
   }

   public static void saveMailRecipients(Long templateId, DataObject mailRcptsObject, JSONObject template, boolean isUpdate) throws Exception {
      JSONArray toMailRcpts = template.optJSONArray("TO_MAIL");
      JSONArray ccMailRcpts = template.optJSONArray("CC_MAIL");
      JSONArray toMacros = template.optJSONArray("TO_MACROS");
      JSONArray ccMacros = template.optJSONArray("CC_MACROS");
      if (isUpdate) {
         Criteria rcptCrit = new Criteria(Column.getColumn("ADSNotificationTemplatesVsEmailRcpts", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         mailRcptsObject.deleteRows("ADSNotificationTemplatesVsEmailRcpts", rcptCrit);
         Criteria macroCrit = new Criteria(Column.getColumn("ADSNotificationTemplatesRcptMacros", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         mailRcptsObject.deleteRows("ADSNotificationTemplatesRcptMacros", macroCrit);
      }

      for (int i = 0; toMailRcpts != null && i < toMailRcpts.length(); i++) {
         String recipient = toMailRcpts.optString(i, null);
         Row row = new Row("ADSNotificationTemplatesVsEmailRcpts");
         row.set("NOTIFICATION_TEMPLATE_ID", templateId);
         row.set("EMAIL_ID", recipient);
         row.set("RECIPIENT_TYPE", NotificationTemplatesConstants.RecipientType.TO.getValue());
         mailRcptsObject.addRow(row);
      }

      for (int i = 0; ccMailRcpts != null && i < ccMailRcpts.length(); i++) {
         String recipient = ccMailRcpts.optString(i, null);
         Row row = new Row("ADSNotificationTemplatesVsEmailRcpts");
         row.set("NOTIFICATION_TEMPLATE_ID", templateId);
         row.set("EMAIL_ID", recipient);
         row.set("RECIPIENT_TYPE", NotificationTemplatesConstants.RecipientType.CC.getValue());
         mailRcptsObject.addRow(row);
      }

      for (int i = 0; toMacros != null && i < toMacros.length(); i++) {
         JSONObject recipient = toMacros.getJSONObject(i);
         Row row = new Row("ADSNotificationTemplatesRcptMacros");
         row.set("NOTIFICATION_TEMPLATE_ID", templateId);
         row.set("MACRO_VALUE", recipient.get("SERVER_VALUE"));
         row.set("RCPT_MACRO_TYPE", recipient.get("MACRO_TYPE"));
         row.set("RECIPIENT_TYPE", NotificationTemplatesConstants.RecipientType.TO.getValue());
         mailRcptsObject.addRow(row);
      }

      for (int i = 0; ccMacros != null && i < ccMacros.length(); i++) {
         JSONObject recipient = ccMacros.getJSONObject(i);
         Row row = new Row("ADSNotificationTemplatesRcptMacros");
         row.set("NOTIFICATION_TEMPLATE_ID", templateId);
         row.set("MACRO_VALUE", recipient.get("SERVER_VALUE"));
         row.set("RCPT_MACRO_TYPE", recipient.get("MACRO_TYPE"));
         row.set("RECIPIENT_TYPE", NotificationTemplatesConstants.RecipientType.CC.getValue());
         mailRcptsObject.addRow(row);
      }
   }

   public static void saveSMSRecipients(Long templateId, DataObject smsRcptsObject, JSONObject template, boolean isUpdate) throws Exception {
      JSONArray mobileNos = template.optJSONArray("TO_SMS_MOBILE");
      JSONArray macros = template.optJSONArray("TO_SMS_MACRO");
      if (isUpdate) {
         Criteria rcptCrit = new Criteria(Column.getColumn("ADSNotificationTemplatesVsSmsRcpts", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         smsRcptsObject.deleteRows("ADSNotificationTemplatesVsSmsRcpts", rcptCrit);
         Criteria macroCrit = new Criteria(Column.getColumn("ADSNotificationTemplatesSmsRcptMacros", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         smsRcptsObject.deleteRows("ADSNotificationTemplatesSmsRcptMacros", macroCrit);
      }

      for (int i = 0; mobileNos != null && i < mobileNos.length(); i++) {
         String mobileNumber = mobileNos.optString(i, null);
         Row row = new Row("ADSNotificationTemplatesVsSmsRcpts");
         row.set("NOTIFICATION_TEMPLATE_ID", templateId);
         row.set("MOBILE_NO", mobileNumber);
         smsRcptsObject.addRow(row);
      }

      for (int i = 0; macros != null && i < macros.length(); i++) {
         JSONObject macro = macros.getJSONObject(i);
         Row row = new Row("ADSNotificationTemplatesSmsRcptMacros");
         row.set("NOTIFICATION_TEMPLATE_ID", templateId);
         row.set("MACRO_VALUE", macro.get("SERVER_VALUE"));
         row.set("RCPT_MACRO_TYPE", macro.get("MACRO_TYPE"));
         smsRcptsObject.addRow(row);
      }
   }

   private static boolean validateMacros(JSONArray macroArray, String tableName, Long moduleId) {
      try {
         List<String> mandatoryMacros = new ArrayList<>();
         Set<String> allMacros = new HashSet<>();
         Set<String> macroSet = new HashSet<>();
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMacros"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMacros", "*"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "*"));
         selectQuery.addJoin(new Join("ADSMacros", tableName, new String[]{"MACRO_ID"}, new String[]{"RCPT_MACRO_ID"}, 1));
         selectQuery.setCriteria(new Criteria(Column.getColumn(tableName, "MODULE_ID"), moduleId, 0));
         DataObject macroDataObject = DBHandler.getPersistence().get(selectQuery);
         Iterator<Row> iterator = macroDataObject.getRows("ADSMacros");

         while (iterator.hasNext()) {
            Row macroRow = iterator.next();
            String macroValue = (String)macroRow.get("MACRO_VALUE");
            Boolean isMandatory = (Boolean)macroDataObject.getRow(tableName, macroRow).get("IS_MANDATORY");
            if (isMandatory) {
               mandatoryMacros.add(macroValue);
            }

            allMacros.add(macroValue);
         }

         for (Object obj : macroArray) {
            JSONObject recipient = (JSONObject)obj;
            String recpientValue = recipient.optString("SERVER_VALUE");
            if (macroSet.contains(recpientValue)) {
               return false;
            }

            macroSet.add(recpientValue);
         }

         return Sets.difference(macroSet, allMacros).isEmpty() && macroSet.containsAll(mandatoryMacros);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception: validateMailRecipients:: ", (Throwable)var13);
         return false;
      }
   }

   private static boolean validateContent(Long moduleID, String mailContent) {
      Boolean status = true;

      try {
         List<String> mandatoryContentMacros = new ArrayList<>();
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMacros"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMacros", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModulesVsContentMacros", "*"));
         selectQuery.addJoin(new Join("ADSMacros", "ADSNotificationTemplatesModulesVsContentMacros", new String[]{"MACRO_ID"}, new String[]{"MACRO_ID"}, 1));
         selectQuery.setCriteria(
            new Criteria(Column.getColumn("ADSNotificationTemplatesModulesVsContentMacros", "MODULE_ID"), moduleID, 0)
               .and(new Criteria(Column.getColumn("ADSNotificationTemplatesModulesVsContentMacros", "IS_MANDATORY"), true, 0))
         );
         DataObject macroDataObject = DBHandler.getPersistence().get(selectQuery);
         Iterator<Row> iterator = macroDataObject.getRows("ADSMacros");

         while (iterator.hasNext()) {
            Row macroRow = iterator.next();
            String macroValue = (String)macroRow.get("MACRO_VALUE");
            mandatoryContentMacros.add(macroValue);
         }

         for (String macro : mandatoryContentMacros) {
            if (!mailContent.contains(macro)) {
               status = false;
               break;
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception: validateContent:: ", (Throwable)var9);
         status = false;
      }

      return status;
   }

   public static void deleteSMSContentAndRecipients(DataObject dataObject) throws Exception {
      if (!dataObject.isEmpty()) {
         if (dataObject.containsTable("ADSNotificationTemplatesSmsContent")) {
            Row row = dataObject.getFirstRow("ADSNotificationTemplatesSmsContent");
            dataObject.deleteRow(row);
         }

         if (dataObject.containsTable("ADSNotificationTemplatesVsSmsRcpts")) {
            Row row = dataObject.getFirstRow("ADSNotificationTemplatesVsSmsRcpts");
            dataObject.deleteRow(row);
         }

         if (dataObject.containsTable("ADSNotificationTemplatesSmsRcptMacros")) {
            Row row = dataObject.getFirstRow("ADSNotificationTemplatesSmsRcptMacros");
            dataObject.deleteRow(row);
         }
      }
   }

   public static void deleteMailContentAndRecipients(DataObject dataObject) throws Exception {
      if (!dataObject.isEmpty()) {
         if (dataObject.containsTable("ADSNotificationTemplatesMailContent")) {
            Row row = dataObject.getFirstRow("ADSNotificationTemplatesMailContent");
            dataObject.deleteRow(row);
         }

         if (dataObject.containsTable("ADSNotificationTemplatesVsEmailRcpts")) {
            Row row = dataObject.getFirstRow("ADSNotificationTemplatesVsEmailRcpts");
            dataObject.deleteRow(row);
         }

         if (dataObject.containsTable("ADSNotificationTemplatesRcptMacros")) {
            Row row = dataObject.getFirstRow("ADSNotificationTemplatesRcptMacros");
            dataObject.deleteRow(row);
         }
      }
   }

   public static void saveNotificationTemplateConfig(Long templateId, DataObject configObject, JSONObject template, boolean isUpdate) throws Exception {
      DualTreeBidiMap dualTreeBidiMap = NotificationTemplatesUtil.getNotificationTemplatesConfig();
      JSONObject templateConfig = template.optJSONObject("NOTIFICATION_TEMPLATE_CONFIG");
      if (templateConfig != null && dualTreeBidiMap != null) {
         Iterator iterator = templateConfig.keys();

         while (iterator.hasNext()) {
            String configName = (String)iterator.next();
            String configValue = templateConfig.optString(configName, null);
            Long configId = (Long)dualTreeBidiMap.getKey(configName);
            if (configId != null) {
               if (isUpdate) {
                  Criteria c = new Criteria(Column.getColumn("ADSNotificationTemplatesVsConfig", "NOTIFICATION_TEMPLATE_ID"), templateId, 0)
                     .and(Column.getColumn("ADSNotificationTemplatesVsConfig", "CONFIG_ID"), configId, 0);
                  Row row = configObject.getRow("ADSNotificationTemplatesVsConfig", c);
                  if (row == null) {
                     row = new Row("ADSNotificationTemplatesVsConfig");
                     row.set("NOTIFICATION_TEMPLATE_ID", templateId);
                     row.set("CONFIG_ID", configId);
                     row.set("PARAM_VALUE", configValue);
                     configObject.addRow(row);
                  } else {
                     row.set("PARAM_VALUE", configValue);
                     configObject.updateRow(row);
                  }
               } else {
                  Row row = new Row("ADSNotificationTemplatesVsConfig");
                  row.set("NOTIFICATION_TEMPLATE_ID", templateId);
                  row.set("CONFIG_ID", configId);
                  row.set("PARAM_VALUE", configValue);
                  configObject.addRow(row);
               }
            }
         }
      }
   }

   public JSONObject deleteTemplates(JSONArray templateIds, Long userId) throws Exception {
      JSONObject resultStatus = new JSONObject();
      if (templateIds == null) {
         LOGGER.log(Level.INFO, "Cannot delete templates, templateIds is NULL");
         return null;
      } else {
         try {
            Long[] templateIdArray = JSONUtil.toLongArray(templateIds);
            ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
            DataObject object = DBHandler.getPersistenceLiteObject()
               .get(
                  "ADSNotificationTemplates",
                  new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateIdArray, 8)
                     .and(Column.getColumn("ADSNotificationTemplates", "IS_DEFAULT"), true, 0)
               );
            if (!object.isEmpty()) {
               resultStatus.put("eSTATUS", rb.getString("ads.notification_template.default_template_restricted"));
               return resultStatus;
            }

            JSONArray assignedTemplates = getInstance().getAssignedTemplates(templateIdArray);
            List<Long> usedTemplateIds = new ArrayList<>();
            String usedTemplates = null;

            for (int index = 0; index < assignedTemplates.length(); index++) {
               JSONObject assignedTemplate = assignedTemplates.getJSONObject(index);
               usedTemplateIds.add(assignedTemplate.getLong("NOTIFICATION_TEMPLATE_ID"));
               if (usedTemplates == null) {
                  usedTemplates = assignedTemplate.optString("TEMPLATE_NAME", null);
               } else {
                  usedTemplates = usedTemplates + "," + assignedTemplate.optString("TEMPLATE_NAME", null);
               }
            }

            List<Long> deleteTemplateIds = JSONUtil.toLongList(templateIds);
            deleteTemplateIds.removeAll(usedTemplateIds);
            JSONArray deletedTemplates = new JSONArray();
            Criteria deleteCriteria = new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), deleteTemplateIds.toArray(), 8);
            DataObject dObj = DBHandler.getPersistenceLiteObject().get("ADSNotificationTemplates", deleteCriteria);
            Iterator itr = dObj.getRows("ADSNotificationTemplates");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               deletedTemplates.put(row.get("TEMPLATE_NAME"));
               Long templateId = (Long)row.get("NOTIFICATION_TEMPLATE_ID");
               List<String> fileList = this.getFileList(templateId, NotificationTemplatesConstants.FileAttachmentType.FILE_ATTACHMENT.getValue());
               List<String> inlineImageList = this.getFileList(templateId, NotificationTemplatesConstants.FileAttachmentType.INLINE_IMAGE.getValue());
               this.removeFileAttachments(new JSONArray(fileList), templateId);
               this.removeFileAttachments(new JSONArray(inlineImageList), templateId);
            }

            DBHandler.getPersistenceLiteObject().delete(deleteCriteria);
            if (!resultStatus.has("eSTATUS")) {
               if (usedTemplates == null) {
                  resultStatus.put("sSTATUS", "ads.notification_template.delete_success");
                  resultStatus.put("DELETED_TEMPLATES", deletedTemplates);
               } else {
                  resultStatus.put("USED_TEMPLATES", usedTemplates);
                  resultStatus.put("eSTATUS", "ads.notification_template.unable_to_delete_assigned_templates");
               }
            }
         } catch (Exception var19) {
            LOGGER.log(Level.SEVERE, "Exception while deleting templates: ", (Throwable)var19);
         }

         return resultStatus;
      }
   }

   public JSONObject copyTemplate(Long templateId, String templateName, Long userId) {
      JSONObject status = new JSONObject();
      Long timeNow = System.currentTimeMillis();
      List<String> tables = new ArrayList<>();
      tables.add("ADSNotificationTemplates");
      tables.add("ADSNotificationTemplatesMailContent");
      tables.add("ADSNotificationTemplatesSmsContent");
      tables.add("ADSNotificationTemplatesVsEmailRcpts");
      tables.add("ADSNotificationTemplatesVsSmsRcpts");
      tables.add("ADSNotificationTemplatesRcptMacros");
      tables.add("ADSNotificationTemplatesSmsRcptMacros");
      tables.add("ADSNotificationTemplatesFileAttachments");
      List<String> optionalTables = new ArrayList<>();
      optionalTables.add("ADSNotificationTemplatesMailContent");
      optionalTables.add("ADSNotificationTemplatesSmsContent");
      optionalTables.add("ADSNotificationTemplatesVsEmailRcpts");
      optionalTables.add("ADSNotificationTemplatesVsSmsRcpts");
      optionalTables.add("ADSNotificationTemplatesRcptMacros");
      optionalTables.add("ADSNotificationTemplatesSmsRcptMacros");
      optionalTables.add("ADSNotificationTemplatesFileAttachments");

      try {
         DataObject defaultObj = DBHandler.getPersistenceLiteObject()
            .get(
               "ADSNotificationTemplates",
               new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0)
                  .and(Column.getColumn("ADSNotificationTemplates", "IS_DEFAULT"), true, 0)
            );
         if (!defaultObj.isEmpty()) {
            status.put("eSTATUS", "ads.notification_template.default_template_restricted");
            return status;
         }

         DataObject duplicateObj = DBHandler.getPersistenceLiteObject()
            .get("ADSNotificationTemplates", new Criteria(Column.getColumn("ADSNotificationTemplates", "TEMPLATE_NAME"), templateName, 0, false));
         if (!duplicateObj.isEmpty()) {
            status.put("eSTATUS", "ads.notification_template.template_name_already_exists");
         } else {
            DataObject newDO = new WritableDataObject();
            DataObject copyDO = DBHandler.getPersistenceLiteObject()
               .get(tables, optionalTables, new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0));
            if (copyDO.isEmpty()) {
               status.put("eSTATUS", "ads.notification_template.copy_template_not_avail");
               return status;
            }

            Row copyRow = copyDO.getFirstRow("ADSNotificationTemplates");
            Iterator columns = copyRow.getColumns().iterator();
            Row row = new Row("ADSNotificationTemplates");

            while (columns.hasNext()) {
               String column = (String)columns.next();
               if (!column.equals("NOTIFICATION_TEMPLATE_ID")) {
                  if (column.equals("SHARE_TYPE")) {
                     row.set(column, getInstance().getNotificationTemplateDefaultShareType());
                  } else if (column.equals("CREATED_BY_USER_ID")) {
                     row.set(column, userId);
                  } else if (column.equals("TEMPLATE_NAME")) {
                     row.set(column, templateName);
                  } else if (column.equals("CREATION_TIME_IN_MILLIS")) {
                     row.set(column, timeNow);
                  } else if (column.equals("MODIFIED_BY_USER_ID")) {
                     row.set(column, null);
                  } else if (column.equals("MODIFIED_TIME_IN_MILLIS")) {
                     row.set(column, null);
                  } else {
                     row.set(column, copyRow.get(column));
                  }
               }
            }

            newDO.addRow(row);
            Object newTemplateId = row.get("NOTIFICATION_TEMPLATE_ID");

            for (String table : optionalTables) {
               Iterator rows = copyDO.getRows(table);

               while (rows.hasNext()) {
                  Row currRow = (Row)rows.next();
                  Iterator columnIterator = currRow.getColumns().iterator();
                  Row newRow = new Row(table);

                  while (columnIterator.hasNext()) {
                     String column = (String)columnIterator.next();
                     if (column.equals("NOTIFICATION_TEMPLATE_ID")) {
                        newRow.set("NOTIFICATION_TEMPLATE_ID", newTemplateId);
                     } else if (column.equals("UPLOADED_USER_ID")) {
                        newRow.set("UPLOADED_USER_ID", userId);
                     } else if (column.equals("UPLOADED_TIME")) {
                        newRow.set("UPLOADED_TIME", timeNow);
                     } else if (!column.equals("UNIQUE_ID") && !column.equals("FILE_ATTACHMENT_ID")) {
                        newRow.set(column, currRow.get(column));
                     }
                  }

                  newDO.addRow(newRow);
               }
            }

            DBHandler.getPersistenceLiteObject().add(newDO);
            status.put("sSTATUS", "ads.notification_template.copy_success");
         }
      } catch (Exception var24) {
         try {
            status.put("eSTATUS", "ads.notification_template.copy_failure");
         } catch (Exception var23) {
         }

         LOGGER.log(Level.SEVERE, "Exception while copying mail templates ", (Throwable)var24);
      }

      return status;
   }

   public static void copyDataToNotificationTemplateTables(Long oldTemplateId, Long newTemplateId) throws Exception {
      List<String> tables = new ArrayList<>();
      tables.add("ADSNotificationTemplatesMailContent");
      tables.add("ADSNotificationTemplatesSmsContent");
      tables.add("ADSNotificationTemplatesVsEmailRcpts");
      tables.add("ADSNotificationTemplatesVsSmsRcpts");
      tables.add("ADSNotificationTemplatesRcptMacros");
      tables.add("ADSNotificationTemplatesSmsRcptMacros");

      for (String table : tables) {
         DataObject object = DBHandler.getPersistenceLiteObject()
            .get(table, new Criteria(Column.getColumn(table, "NOTIFICATION_TEMPLATE_ID"), oldTemplateId, 0));
         if (!object.isEmpty()) {
            Iterator rows = object.getRows(table);

            while (rows.hasNext()) {
               Row currRow = (Row)rows.next();
               Iterator columns = currRow.getColumns().iterator();
               Row newRow = new Row(table);

               while (columns.hasNext()) {
                  String column = (String)columns.next();
                  if (column.equals("NOTIFICATION_TEMPLATE_ID")) {
                     newRow.set("NOTIFICATION_TEMPLATE_ID", newTemplateId);
                  } else if (!column.equals("UNIQUE_ID")) {
                     newRow.set(column, currRow.get(column));
                  }
               }

               object.addRow(newRow);
            }

            DBHandler.getPersistenceLiteObject().update(object);
         }
      }
   }

   public JSONObject getModuleDetails(String moduleUniqueName, String notificationTemplateType, Long userId) {
      JSONObject result = new JSONObject();
      JSONArray contentMacros = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMacros"));
         query.addJoin(new Join("ADSMacros", "ADSNotificationTemplatesModulesVsContentMacros", new String[]{"MACRO_ID"}, new String[]{"MACRO_ID"}, 1));
         query.addJoin(
            new Join(
               "ADSNotificationTemplatesModulesVsContentMacros", "ADSNotificationTemplatesModules", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1
            )
         );
         query.addSelectColumn(Column.getColumn("ADSMacros", "*"));
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModulesVsContentMacros", "*"));
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "*"));
         Criteria c = new Criteria(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_NAME"), moduleUniqueName, 0);
         query.setCriteria(c);
         DataObject dataObject = DBHandler.getPersistenceLiteObject().get(query);
         if (!dataObject.isEmpty()) {
            Iterator rows = dataObject.getRows("ADSMacros");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               JSONObject macro = new JSONObject();
               Long macroId = (Long)row.get("MACRO_ID");
               String macroValue = rb.getString((String)row.get("MACRO_VALUE"));
               String displayValue = (String)row.get("MACRO_DISPLAY_VALUE");
               Boolean isMandatory = (Boolean)dataObject.getRow(
                     "ADSNotificationTemplatesModulesVsContentMacros",
                     new Criteria(Column.getColumn("ADSNotificationTemplatesModulesVsContentMacros", "MACRO_ID"), macroId, 0)
                  )
                  .get("IS_MANDATORY");
               macro.put("SERVER_VALUE", macroValue);
               macro.put("CLIENT_VALUE", rb.getString(displayValue));
               macro.put("IS_MANDATORY", isMandatory);
               contentMacros.put(macro);
            }
         }

         result.put("CONTENT_MACROS", contentMacros);
         result.put("SHOW_MODULE_SMS_CONTENT_MACROS", true);
         result.put("IS_SMS_CONTENT_DISABLED", false);
         result.put("SHOW_EDITOR_MODES", true);
         result.put("SHOW_PRIORITY", true);
         result.put("SHOW_MAIL_RCPT_MACROS_LIST", true);
         result.put("SHOW_SMS_RCPT_MACROS_LIST", true);
         String fileUploadExtension = CommonUtil.getProductParamValue("NOTIFICATION_FILE_UPLOAD_EXTENSION");
         if (fileUploadExtension != null) {
            result.put("FILE_UPLOAD_EXTENSION", fileUploadExtension);
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception while fetching moduleDetails:: ", (Throwable)var17);
      }

      return result;
   }

   public JSONArray getAssignedTemplates(Object ids) throws Exception {
      return null;
   }

   public JSONObject getAdditionalModuleMailRecipientMacros() {
      return null;
   }

   public JSONObject getAdditionalModuleSMSRecipientMacros() {
      return null;
   }

   public JSONObject getModuleMailRecipientMacros(Long userId) throws Exception {
      DataSet dataSet = null;
      Connection connection = null;
      Map<String, JSONArray> resultMap = new HashMap<>();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMacros"));
         query.addJoin(new Join("ADSMacros", "ADSNotificationTemplatesModulesVsRcptMacros", new String[]{"MACRO_ID"}, new String[]{"RCPT_MACRO_ID"}, 2));
         query.addJoin(
            new Join("ADSNotificationTemplatesModulesVsRcptMacros", "ADSNotificationTemplatesModules", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1)
         );
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_NAME"));
         query.addSelectColumn(Column.getColumn("ADSMacros", "MACRO_VALUE"));
         query.addSelectColumn(Column.getColumn("ADSMacros", "MACRO_DISPLAY_VALUE"));
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModulesVsRcptMacros", "IS_MANDATORY"));
         connection = DBUtilHandler.getRelationalAPI().getConnection();
         dataSet = DBUtilHandler.executeQuery(query, connection);

         while (dataSet.next()) {
            String moduleUniqueName = (String)dataSet.getValue("MODULE_NAME");
            String serverValue = (String)dataSet.getValue("MACRO_VALUE");
            String clientValue = rb.getString((String)dataSet.getValue("MACRO_DISPLAY_VALUE"));
            Boolean isMandatory = (Boolean)dataSet.getValue("IS_MANDATORY");
            JSONArray arr = resultMap.get(moduleUniqueName);
            if (arr == null) {
               arr = new JSONArray();
            }

            arr.put(
               new JSONObject()
                  .put("SERVER_VALUE", serverValue)
                  .put("CLIENT_VALUE", clientValue)
                  .put("MACRO_TYPE", NotificationTemplatesConstants.DEFAULT_MACRO_TYPE)
                  .put("IS_MANDATORY", isMandatory)
            );
            resultMap.put(moduleUniqueName, arr);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while fetching default mail recipient macros", (Throwable)var15);
      } finally {
         dataSet.close();
         connection.close();
      }

      JSONObject result = new JSONObject(resultMap);
      JSONObject additionalMacros = getInstance().getAdditionalModuleMailRecipientMacros();
      return processAdditionalMacros(result, additionalMacros);
   }

   public JSONObject getModuleSMSRecipientMacros(Long userId) throws Exception {
      DataSet dataSet = null;
      Connection connection = null;
      Map<String, JSONArray> resultMap = new HashMap<>();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMacros"));
         query.addJoin(new Join("ADSMacros", "ADSNotificationTemplatesModulesVsSmsRcptMacros", new String[]{"MACRO_ID"}, new String[]{"RCPT_MACRO_ID"}, 2));
         query.addJoin(
            new Join(
               "ADSNotificationTemplatesModulesVsSmsRcptMacros", "ADSNotificationTemplatesModules", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1
            )
         );
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_NAME"));
         query.addSelectColumn(Column.getColumn("ADSMacros", "MACRO_VALUE"));
         query.addSelectColumn(Column.getColumn("ADSMacros", "MACRO_DISPLAY_VALUE"));
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModulesVsSmsRcptMacros", "IS_MANDATORY"));
         connection = DBUtilHandler.getRelationalAPI().getConnection();
         dataSet = DBUtilHandler.executeQuery(query, connection);

         while (dataSet.next()) {
            String moduleUniqueName = (String)dataSet.getValue("MODULE_NAME");
            String serverValue = (String)dataSet.getValue("MACRO_VALUE");
            String clientValue = rb.getString((String)dataSet.getValue("MACRO_DISPLAY_VALUE"));
            Boolean isMandatory = (Boolean)dataSet.getValue("IS_MANDATORY");
            JSONArray arr = resultMap.get(moduleUniqueName);
            if (arr == null) {
               arr = new JSONArray();
            }

            arr.put(
               new JSONObject()
                  .put("SERVER_VALUE", serverValue)
                  .put("CLIENT_VALUE", clientValue)
                  .put("MACRO_TYPE", NotificationTemplatesConstants.DEFAULT_MACRO_TYPE)
                  .put("IS_MANDATORY", isMandatory)
            );
            resultMap.put(moduleUniqueName, arr);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while fetching default SMS recipient macros", (Throwable)var15);
      } finally {
         dataSet.close();
         connection.close();
      }

      JSONObject result = new JSONObject(resultMap);
      JSONObject additionalMacros = getInstance().getAdditionalModuleSMSRecipientMacros();
      return processAdditionalMacros(result, additionalMacros);
   }

   public static JSONObject processAdditionalMacros(JSONObject result, JSONObject additionalMacros) {
      if (additionalMacros != null) {
         Iterator it = additionalMacros.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONArray value = additionalMacros.getJSONArray(key);
            if (result.has(key)) {
               result.put(key, JSONUtil.concatJSONArray(value, result.getJSONArray(key)));
            } else {
               result.put(key, value);
            }
         }
      }

      return result;
   }

   public JSONArray getAllModuleDetails(Long userId) {
      JSONArray allModules = new JSONArray();
      DualTreeBidiMap<Long, String> dualTreeBidiMap = NotificationTemplatesUtil.getNotificationTemplatesConfig();
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSNotificationTemplatesModules"));
      query.addJoin(
         new Join("ADSNotificationTemplatesModules", "ADSNotificationTemplatesModuleVsConfig", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1)
      );
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "*"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModuleVsConfig", "*"));
      SortColumn sortColumn = new SortColumn("ADSNotificationTemplatesModules", "PRIORITY", true);
      query.addSortColumn(sortColumn);
      query.setCriteria(this.getModuleCriteria());

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
         DataObject moduleObj = DBHandler.getPersistenceLiteObject().get(query);
         if (moduleObj.isEmpty()) {
            return allModules;
         }

         Iterator rows = moduleObj.getRows("ADSNotificationTemplatesModules");

         while (rows.hasNext()) {
            Row moduleRow = (Row)rows.next();
            Long moduleId = (Long)moduleRow.get("MODULE_ID");
            String moduleName = (String)moduleRow.get("MODULE_NAME");
            String displayValue = (String)moduleRow.get("MODULE_DISPLAY_NAME");
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("SERVER_VALUE", moduleId.toString());
            jsonObject.put("CLIENT_VALUE", rb.getString(displayValue));
            jsonObject.put("UNIQUE_NAME", moduleName);
            JSONObject configObject = new JSONObject();
            Iterator configRows = moduleObj.getRows(
               "ADSNotificationTemplatesModuleVsConfig", new Criteria(Column.getColumn("ADSNotificationTemplatesModuleVsConfig", "MODULE_ID"), moduleId, 0)
            );

            while (configRows.hasNext()) {
               Row configRow = (Row)configRows.next();
               Long configId = (Long)configRow.get("CONFIG_ID");
               if (dualTreeBidiMap != null) {
                  String configName = (String)dualTreeBidiMap.get(configId);
                  configObject.put(configName, true);
               }
            }

            if (configObject.length() > 0) {
               jsonObject.put("MODULE_CONFIG", configObject);
            }

            allModules.put(jsonObject);
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception in fetching all Module Details::", (Throwable)var19);
      }

      return allModules;
   }

   public JSONObject getShareSettings(Long templateId, Long userId) {
      JSONObject sharedSettings = new JSONObject();

      try {
         ADSResourceBundle rb;
         if (userId != null) {
            rb = I18N.getInstance().getBundle(userId);
         } else {
            rb = I18N.getInstance().getBundle();
         }

         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSNotificationTemplates"));
         query.addJoin(
            new Join(
               "ADSNotificationTemplates",
               "ADSNotificationTemplatesShare",
               new String[]{"NOTIFICATION_TEMPLATE_ID"},
               new String[]{"NOTIFICATION_TEMPLATE_ID"},
               1
            )
         );
         query.addJoin(new Join("ADSNotificationTemplatesShare", "AaaLogin", new String[]{"SHARED_USER_ID"}, new String[]{"USER_ID"}, 1));
         Criteria criteria = new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         query.setCriteria(criteria);
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"));
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "SHARE_TYPE"));
         query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesShare", "NOTIFICATION_TEMPLATE_ID", "TEMPLATE_ID_1"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "USER_ID"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "DOMAINNAME"));
         DataObject dObj = DBHandler.getPersistenceLiteObject().get(query);
         if (!dObj.isEmpty()) {
            Row templateRow = dObj.getFirstRow("ADSNotificationTemplates");
            int shareType = (Integer)templateRow.get("SHARE_TYPE");
            if (shareType == NotificationTemplatesConstants.ShareType.RESTRICTED.getValue()) {
               Iterator itr = dObj.getRows("AaaLogin");
               JSONArray sharedUsers = new JSONArray();

               while (itr.hasNext()) {
                  Row shareRow = (Row)itr.next();
                  Object shareduserName = shareRow.get("NAME");
                  sharedUsers.put(new JSONObject().put("SERVER_VALUE", shareRow.get("USER_ID")).put("CLIENT_VALUE", shareduserName));
               }

               sharedSettings.put("SHARED_USERS", sharedUsers);
            }

            sharedSettings.put("SHARE_TYPE", shareType);
         } else {
            sharedSettings.put("eSTATUS", rb.getString("ads.notification_template.template_deleted"));
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception while fetching shared users ", (Throwable)var14);
      }

      return sharedSettings;
   }

   public JSONObject saveShareSettings(JSONObject settings, Long userId) {
      JSONObject status = new JSONObject();
      ADSResourceBundle rb = null;

      try {
         if (userId != null) {
            rb = I18N.getInstance().getBundle(userId);
         } else {
            rb = I18N.getInstance().getBundle();
         }

         Long templateId = settings.getLong("ID");
         String templateName = settings.optString("DISPLAY_NAME", null);
         DataObject object = DBHandler.getPersistenceLiteObject()
            .get(
               "ADSNotificationTemplates",
               new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0)
                  .and(Column.getColumn("ADSNotificationTemplates", "IS_DEFAULT"), true, 0)
            );
         if (!object.isEmpty()) {
            status.put("eSTATUS", rb.getString("ads.notification_template.default_template_restricted"));
            return status;
         }

         int shareType = settings.getInt("SHARE_TYPE");
         if (NotificationTemplatesConstants.ShareType.RESTRICTED.getValue() != shareType) {
            DBHandler.getPersistenceLiteObject()
               .delete(new Criteria(Column.getColumn("ADSNotificationTemplatesShare", "NOTIFICATION_TEMPLATE_ID"), templateId, 0));
         } else {
            JSONArray sharedUserIds = settings.getJSONArray("SHARED_USER_IDS");
            Long[] ids = new Long[sharedUserIds.length()];

            for (int i = 0; i < sharedUserIds.length(); i++) {
               ids[i] = sharedUserIds.getLong(i);
            }

            DBHandler.getPersistenceLiteObject()
               .delete(new Criteria(Column.getColumn("ADSNotificationTemplatesShare", "NOTIFICATION_TEMPLATE_ID"), templateId, 0));
            DataObject obj = new WritableDataObject();

            for (Long id : ids) {
               Row row = new Row("ADSNotificationTemplatesShare");
               row.set("NOTIFICATION_TEMPLATE_ID", templateId);
               row.set("SHARED_USER_ID", id);
               obj.addRow(row);
            }

            DBHandler.getPersistenceLiteObject().add(obj);
         }

         UpdateQuery updateQuery = new UpdateQueryImpl("ADSNotificationTemplates");
         updateQuery.setUpdateColumn("SHARE_TYPE", shareType);
         updateQuery.setCriteria(new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0));
         DBHandler.getPersistenceLiteObject().update(updateQuery);
         status.put("TEMPLATE_NAME", templateName);
         status.put(
            "sSTATUS", rb.handleGetObject("ads.notification_template.share_settings_update_success", new String[]{StringEscapeUtils.escapeHtml4(templateName)})
         );
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception while saving share settings ", (Throwable)var18);

         try {
            status.put("eSTATUS", rb.getString("ads.notification_template.share_settings_update_failure"));
         } catch (Exception var17) {
         }
      }

      return status;
   }

   public JSONObject getShareableUsers(String navigationDetails, Long id, Long userId) {
      return null;
   }

   public JSONObject getDefaults(Long userId) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
      JSONObject defaults = new JSONObject();
      defaults.put("MODES", NotificationTemplatesConstants.Mode.getMap(userId));
      defaults.put("MODULES", this.getAllModuleDetails(userId));
      defaults.put("MAIL_SEVERITY", NotificationTemplatesConstants.MailSeverity.getMap(userId));
      defaults.put("MAIL_RCPT_MACROS_LIST", getInstance().getModuleMailRecipientMacros(userId));
      defaults.put("SMS_RCPT_MACROS_LIST", getInstance().getModuleSMSRecipientMacros(userId));
      Hashtable table = NotificationTemplatesUtil.getNotificationTemplatesParams();
      if (table != null) {
         try {
            JSONArray formats = NotificationTemplatesUtil.getNotificationTemplateAttachmentFormats();
            defaults.put("ATTACHMENT_FORMATS", formats);
            String rtEditorOptions = (String)table.get("RT_EDITOR_OPTIONS");
            if (rtEditorOptions != null) {
               defaults.put("EDITOR_OPTIONS", new JSONArray(rtEditorOptions));
            }

            Long maxMailContent = Long.valueOf((String)table.get("MAX_MAIL_CONTENT_SIZE"));
            defaults.put("MAX_MAIL_CONTENT_SIZE", maxMailContent);
            Long maxSMSContentSize = Long.valueOf((String)table.get("MAX_SMS_CONTENT_SIZE"));
            defaults.put("MAX_SMS_CONTENT_SIZE", maxSMSContentSize);
            String maxTemplateNameSize = (String)table.get("MAX_TEMPLATE_NAME_SIZE");
            defaults.put("MAX_TEMPLATE_NAME_SIZE", maxTemplateNameSize != null ? Long.parseLong(maxTemplateNameSize) : 250L);
            String templateNameRegex = (String)table.get("TEMPLATE_NAME_REGEX");
            defaults.put("TEMPLATE_NAME_REGEX", templateNameRegex);
            String maxTemplateDescSize = (String)table.get("MAX_TEMPLATE_DESC_SIZE");
            defaults.put("MAX_TEMPLATE_DESC_SIZE", maxTemplateDescSize != null ? Long.parseLong(maxTemplateDescSize) : 1000L);
            String hideAddRemoveColumns = (String)table.get("HIDE_ADD_REMOVE_COLUMN");
            defaults.put("HIDE_ADD_REMOVE_COLUMN", hideAddRemoveColumns != null ? Boolean.parseBoolean(hideAddRemoveColumns) : false);
            String sortedColIconOnly = (String)table.get("SORTED_COL_ICON_ONLY");
            defaults.put("SORTED_COL_ICON_ONLY", sortedColIconOnly != null ? Boolean.parseBoolean(sortedColIconOnly) : true);
            String maxToCcAddrSize = (String)table.get("MAX_TO_CC_SIZE");
            defaults.put("MAX_TO_CC_SIZE", Long.parseLong(maxToCcAddrSize));
            String maxSMSNumberCount = (String)table.get("MAX_SMS_NUMBER_COUNT");
            defaults.put("MAX_SMS_NUMBER_COUNT", Long.parseLong(maxSMSNumberCount));
         } catch (Exception var16) {
            LOGGER.log(Level.SEVERE, "Exception while fetching configurations");
         }
      }

      return defaults;
   }

   public List<NotificationTemplate> getTemplatesProperties(List<Long> templateIds, Long userId) throws Exception {
      List<NotificationTemplate> notificationTemplates = new ArrayList<>();
      JSONArray templates = this.getTemplates(templateIds.toArray(), null, userId);

      for (int i = 0; i < templates.length(); i++) {
         JSONObject template = templates.getJSONObject(i);
         NotificationTemplate notificationTemplate = new NotificationTemplate(template.getLong("TEMPLATE_ID"), template);
         notificationTemplates.add(notificationTemplate);
      }

      return notificationTemplates;
   }

   public Criteria getSelectionCriteria(JSONObject filterCriteria, Long userId) {
      Criteria templateCrit = null;

      try {
         if (filterCriteria != null) {
            if (filterCriteria.has("MODULE_NAME")) {
               String name = filterCriteria.optString("MODULE_NAME", null);
               Criteria c = new Criteria(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_NAME"), name, 0);
               templateCrit = DBUtil.andCriteria(templateCrit, c);
            }

            if (filterCriteria.has("SEARCH_VALUE")) {
               String value = filterCriteria.optString("SEARCH_VALUE", null);
               if (StringUtils.isNotBlank(value)) {
                  Criteria c = new Criteria(Column.getColumn("ADSNotificationTemplates", "TEMPLATE_NAME"), StringUtil.formatCriteriaValue(value), 12, false);
                  templateCrit = DBUtil.andCriteria(templateCrit, c);
               }
            }

            if (filterCriteria.has("MODE")) {
               Integer mode = filterCriteria.getInt("MODE");
               Criteria c = new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_MODE"), mode, 0);
               templateCrit = DBUtil.andCriteria(templateCrit, c);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "exception while setting selection Criteria", (Throwable)var6);
      }

      LOGGER.log(Level.FINE, "Criteria for Notification templates selection: {0}", templateCrit);
      return templateCrit;
   }

   public void uploadFileAttachment(String fileKey, String fileName, Long userId, boolean isInlineImage) {
      try {
         Row row = new Row("ADSNotificationTemplatesFileAttachments");
         row.set("FILE_KEY", fileKey);
         row.set("FILE_NAME", fileName);
         row.set("UPLOADED_USER_ID", userId);
         row.set(
            "ATTACHMENT_TYPE",
            isInlineImage
               ? NotificationTemplatesConstants.FileAttachmentType.INLINE_IMAGE.getValue()
               : NotificationTemplatesConstants.FileAttachmentType.FILE_ATTACHMENT.getValue()
         );
         row.set("IS_TEMPORARY", true);
         row.set("UPLOADED_TIME", System.currentTimeMillis());
         DataObject dataObject = DBHandler.getPersistenceObject().constructDataObject();
         dataObject.addRow(row);
         DBHandler.getPersistenceObject().add(dataObject);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while adding the File Attachments", (Throwable)var7);
      }
   }

   public List<String> getFileList(Long notificationTemplateId, Integer attachmentType) {
      List<String> fileKeys = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "NOTIFICATION_TEMPLATE_ID"), notificationTemplateId, 0)
            .and(new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "ATTACHMENT_TYPE"), attachmentType, 0));
         Iterator rows = DBUtil.getRows("ADSNotificationTemplatesFileAttachments", criteria);
         if (rows != null) {
            while (rows.hasNext()) {
               Row rowq = (Row)rows.next();
               String fileKey = (String)rowq.get("FILE_KEY");
               fileKeys.add(fileKey);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error while getting FileAttachments ", (Throwable)var8);
      }

      return fileKeys;
   }

   public void updateFileAttachmentStatus(JSONArray fileKeys, Long notificationTemplateId, Long userId) {
      try {
         String[] updateFilekeys = JSONUtil.toStringArray(fileKeys);
         Criteria updateCriteria = new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "FILE_KEY"), updateFilekeys, 8)
            .and(new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "UPLOADED_USER_ID"), userId, 0))
            .and(new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "NOTIFICATION_TEMPLATE_ID"), null, 0));
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSNotificationTemplatesFileAttachments");
         updateQuery.setUpdateColumn("NOTIFICATION_TEMPLATE_ID", notificationTemplateId);
         updateQuery.setUpdateColumn("IS_TEMPORARY", false);
         updateQuery.setCriteria(updateCriteria);
         DBHandler.getPersistenceObject().update(updateQuery);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while moving temproary files to permanent files", (Throwable)var7);
      }
   }

   public void removeFileAttachments(JSONArray fileKeys, Long templateId) throws SQLException {
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String[] removeFileKeys = JSONUtil.toStringArray(fileKeys);
         List<String> removeList = new ArrayList<>(Arrays.asList(removeFileKeys));
         Criteria criteria = new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "FILE_KEY"), removeFileKeys, 8);
         Criteria deleteCriteria = new Criteria(Column.getColumn("ADSNotificationTemplatesFileAttachments", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSNotificationTemplatesFileAttachments");
         deleteQuery.setCriteria(deleteCriteria.and(criteria));
         DBHandler.getPersistenceObject().delete(deleteQuery);
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSNotificationTemplatesFileAttachments"));
         selectQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplatesFileAttachments", "FILE_KEY"));
         selectQuery.setCriteria(criteria);
         selectQuery.setDistinct(true);
         connection = DBUtilHandler.getRelationalAPI().getConnection();
         dataSet = DBUtilHandler.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            String copiedFilekey = (String)dataSet.getValue("FILE_KEY");
            removeList.remove(copiedFilekey);
         }

         for (String fileKey : removeList) {
            ObjectFactory.getInstance().getFileAdapter().deleteCommonFile(fileKey);
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception while removing files", (Throwable)var16);
      } finally {
         DBUtil.closeDataSetAndConnection(dataSet, connection);
      }
   }

   public Integer getNotificationTemplateDefaultShareType() {
      return NotificationTemplatesConstants.ShareType.NONE.getValue();
   }

   public boolean canDeleteFileAttachment(Long templateId, String fileName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSNotificationTemplatesMailContent", "NOTIFICATION_TEMPLATE_ID"), templateId, 1);
         criteria = DBUtil.andCriteria(
            criteria, new Criteria(Column.getColumn("ADSNotificationTemplatesMailContent", "ATTACHMENT_DETAILS"), fileName, 12, true)
         );
         DataObject dataObject = DBHandler.getPersistenceLiteObject().get("ADSNotificationTemplatesMailContent", criteria);
         return dataObject.isEmpty();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "canDeleteFileAttachment:: Exception:: ", (Throwable)var5);
         return false;
      }
   }

   public Criteria getModuleCriteria() {
      return null;
   }
}
