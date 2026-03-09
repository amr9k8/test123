package com.manageengine.ads.fw.common.notificationtemplates;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotificationTemplate {
   private static final Logger LOGGER = Logger.getLogger(NotificationTemplate.class.getName());
   private Long templateId;
   private String templateName;
   private String templateDescription;
   private Integer notificationMode;
   private Long moduleId;
   private String moduleName;
   private Long createdBy;
   private Long modifiedBy;
   private Long creationTimeInMillis;
   private Long modifiedTimeInMillis;
   private JSONArray toMailIds;
   private JSONArray ccMailIds;
   private JSONArray toMacros;
   private JSONArray ccMacros;
   private String mailSubject;
   private String mailContent;
   private Integer mailEditorMode;
   private JSONArray mailAttachmentDetails;
   private JSONObject templateConfig;
   private Integer mailSeverity;
   private JSONArray toSmsMobiles;
   private JSONArray toSmsMacros;
   private String smsContent;
   private Integer shareType;
   private String extendedProperties;
   private Boolean isDefault = false;

   public NotificationTemplate(Long templateId, Long userId) {
      try {
         JSONObject template = NotificationTemplateHandler.getInstance().getTemplate(templateId, false, userId, false);
         this.templateId = templateId;
         this.parseNotificationTemplate(template);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in NotificationTemplate constructor:: TemplateId:  " + templateId, (Throwable)var4);
      }
   }

   public NotificationTemplate(Long templateId, JSONObject template) {
      try {
         if (template != null) {
            this.templateId = templateId;
            this.parseNotificationTemplate(template);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in NotificationTemplate constructor: ", (Throwable)var4);
      }
   }

   private void parseNotificationTemplate(JSONObject template) throws Exception {
      this.templateName = template.optString("TEMPLATE_NAME", "");
      this.templateDescription = template.optString("TEMPLATE_DESC", "");
      this.isDefault = template.optBoolean("IS_DEFAULT", false);
      this.notificationMode = template.has("MODE") ? template.getInt("MODE") : 0;
      this.moduleId = template.has("MODULE") ? template.getLong("MODULE") : null;
      this.moduleName = template.optString("MODULE_NAME", "");
      if (this.notificationMode.equals(NotificationTemplatesConstants.Mode.MAIL.getValue())
         || this.notificationMode.equals(NotificationTemplatesConstants.Mode.MAIL_SMS.getValue())) {
         this.mailContent = template.optString("MAIL_CONTENT", "");
         this.mailSubject = template.optString("MAIL_SUBJECT", "");
         this.mailEditorMode = template.has("MAIL_EDITOR_MODE") ? template.getInt("MAIL_EDITOR_MODE") : 0;
         this.mailAttachmentDetails = template.has("MAIL_ATTACHMENT") ? template.getJSONArray("MAIL_ATTACHMENT") : new JSONArray();
         this.mailSeverity = template.has("MAIL_SEVERITY") ? template.getInt("MAIL_SEVERITY") : 2;
         this.toMailIds = template.has("TO_MAIL") ? template.getJSONArray("TO_MAIL") : new JSONArray();
         this.ccMailIds = template.has("CC_MAIL") ? template.getJSONArray("CC_MAIL") : new JSONArray();
         this.toMacros = template.has("TO_MACROS") ? template.getJSONArray("TO_MACROS") : new JSONArray();
         this.ccMacros = template.has("CC_MACROS") ? template.getJSONArray("CC_MACROS") : new JSONArray();
         this.templateConfig = template.optJSONObject("NOTIFICATION_TEMPLATE_CONFIG");
      }

      if (this.notificationMode.equals(NotificationTemplatesConstants.Mode.SMS.getValue())
         || this.notificationMode.equals(NotificationTemplatesConstants.Mode.MAIL_SMS.getValue())) {
         this.smsContent = template.optString("SMS_MESSAGE", "");
         this.toSmsMobiles = template.has("TO_SMS_MOBILE") ? template.getJSONArray("TO_SMS_MOBILE") : new JSONArray();
         this.toSmsMacros = template.has("TO_SMS_MACRO") ? template.getJSONArray("TO_SMS_MACRO") : new JSONArray();
      }
   }

   public String getTemplateName() {
      return this.templateName;
   }

   public String getTemplateDescription() {
      return this.templateDescription;
   }

   public String getModuleName() {
      return this.moduleName;
   }

   public JSONArray getToMailIds() {
      return this.toMailIds;
   }

   public void setToMailIds(JSONArray mailIds) {
      this.toMailIds = mailIds;
   }

   public JSONArray getCcMailIds() {
      return this.ccMailIds;
   }

   public void setCcMailIds(JSONArray mailIds) {
      this.ccMailIds = mailIds;
   }

   public JSONArray getToMacros() {
      return this.toMacros;
   }

   public JSONArray getToMacros(Map<String, String> macroReplacementMap) throws Exception {
      JSONArray macros = new JSONArray();

      for (int i = 0; i < this.toMacros.length(); i++) {
         JSONObject macro = this.toMacros.getJSONObject(i);
         String macroValue = macro.optString("SERVER_VALUE", null);
         String replacedValue = macroReplacementMap.get(macroValue);
         String[] list = replacedValue.split(",");

         for (String value : list) {
            macros.put(value);
         }
      }

      return macros;
   }

   public JSONArray getCcMacros() {
      return this.ccMacros;
   }

   public JSONArray getCcMacros(Map<String, String> macroReplacementMap) throws Exception {
      JSONArray macros = new JSONArray();

      for (int i = 0; i < this.ccMacros.length(); i++) {
         JSONObject macro = this.ccMacros.getJSONObject(i);
         String macroValue = macro.optString("SERVER_VALUE", null);
         String replacedValue = macroReplacementMap.get(macroValue);
         String[] list = replacedValue.split(",");

         for (String value : list) {
            macros.put(value);
         }
      }

      return macros;
   }

   public String getMailSubject() {
      return this.mailSubject;
   }

   public void setMailSubject(String subject) {
      this.mailSubject = subject;
   }

   public String getMailContent() {
      return this.mailContent;
   }

   public void setMailContent(String content) {
      this.mailContent = content;
   }

   public JSONArray getMailAttachmentDetails() {
      return this.mailAttachmentDetails;
   }

   public Integer getMailSeverity() {
      return this.mailSeverity;
   }

   public JSONArray getToSmsMobiles() {
      return this.toSmsMobiles;
   }

   public void setToSmsMobiles(JSONArray mobileNumber) {
      this.toSmsMobiles = mobileNumber;
   }

   public JSONArray getToSmsMacros() {
      return this.toSmsMacros;
   }

   public JSONArray getToSmsMacros(Map<String, String> macroReplacementMap) throws Exception {
      JSONArray macros = new JSONArray();

      for (int i = 0; i < this.toSmsMacros.length(); i++) {
         JSONObject macro = this.toSmsMacros.getJSONObject(i);
         String macroValue = macro.optString("SERVER_VALUE", null);
         String replacedValue = macroReplacementMap.get(macroValue);
         String[] list = replacedValue.split(",");

         for (String value : list) {
            macros.put(value);
         }
      }

      return macros;
   }

   public String getSmsContent() {
      return this.smsContent;
   }

   public void setSmsContent(String content) {
      this.smsContent = content;
   }

   public Boolean getDefault() {
      return this.isDefault;
   }

   public Long getTemplateId() {
      return this.templateId;
   }

   public JSONObject getTemplateConfig() {
      return this.templateConfig;
   }

   public void setTemplateConfig(JSONObject object) {
      this.templateConfig = object;
   }
}
