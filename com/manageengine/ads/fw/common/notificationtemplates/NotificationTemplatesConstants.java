package com.manageengine.ads.fw.common.notificationtemplates;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotificationTemplatesConstants {
   private static final Logger LOGGER = Logger.getLogger(NotificationTemplatesConstants.class.getName());
   public static final String ADS_NOTIFICATION_TEMPLATES = "ADSNotificationTemplates";
   public static final String ADS_NOTIFICATION_TEMPLATES_MODULES = "ADSNotificationTemplatesModules";
   public static final String ADS_NOTIFICATION_TEMPLATES_SHARE = "ADSNotificationTemplatesShare";
   public static final String ADS_NOTIFICATION_TEMPLATES_MAIL_CONTENT = "ADSNotificationTemplatesMailContent";
   public static final String ADS_NOTIFICATION_TEMPLATES_SMS_CONTENT = "ADSNotificationTemplatesSmsContent";
   public static final String ADS_NOTIFICATION_TEMPLATES_VS_EMAIL_RCPTS = "ADSNotificationTemplatesVsEmailRcpts";
   public static final String ADS_NOTIFICATION_TEMPLATES_VS_SMS_RCPTS = "ADSNotificationTemplatesVsSmsRcpts";
   public static final String ADS_NOTIFICATION_TEMPLATES_VS_RCPT_MACROS = "ADSNotificationTemplatesRcptMacros";
   public static final String ADS_NOTIFICATION_TEMPLATES_VS_SMS_RCPT_MACROS = "ADSNotificationTemplatesSmsRcptMacros";
   public static final String ADS_NOTIFICATION_TEMPLATES_MODULES_VS_CONTENT_MACROS = "ADSNotificationTemplatesModulesVsContentMacros";
   public static final String ADS_NOTIFICATION_TEMPLATES_MODULES_VS_RCPT_MACROS = "ADSNotificationTemplatesModulesVsRcptMacros";
   public static final String ADS_NOTIFICATION_TEMPLATES_MODULES_VS_SMS_RCPT_MACROS = "ADSNotificationTemplatesModulesVsSmsRcptMacros";
   public static final String ADS_NOTIFICATION_TEMPLATES_PARAMS = "ADSNotificationTemplatesParams";
   public static final String ADS_NOTIFICATION_TEMPLATES_FILE_FORMATS = "ADSNotificationTemplateFileFormats";
   public static final String ADS_NOTIFICATION_TEMPLATE_TYPES = "ADSNotificationTemplateTypes";
   public static final String ADS_NOTIFICATION_TEMPLATES_CONFIG = "ADSNotificationTemplatesConfig";
   public static final String ADS_NOTIFICATION_TEMPLATES_MODULE_VS_CONFIG = "ADSNotificationTemplatesModuleVsConfig";
   public static final String ADS_NOTIFICATION_TEMPLATES_VS_CONFIG = "ADSNotificationTemplatesVsConfig";
   public static final String ADS_NOTIFICATION_TEMPLATES_FILE_ATTACHMENT = "ADSNotificationTemplatesFileAttachments";
   public static final String ADS_MACROS = "ADSMacros";
   public static final String NOTIFICATION_TEMPLATE_ID = "NOTIFICATION_TEMPLATE_ID";
   public static final String TEMPLATE_NAME = "TEMPLATE_NAME";
   public static final String TEMPLATE_DESCRIPTION = "TEMPLATE_DESCRIPTION";
   public static final String NOTIFICATION_MODE = "NOTIFICATION_MODE";
   public static final String MODULE_ID = "MODULE_ID";
   public static final String CREATED_BY_USER_ID = "CREATED_BY_USER_ID";
   public static final String MODIFIED_BY_USER_ID = "MODIFIED_BY_USER_ID";
   public static final String CREATION_TIME_IN_MILLIS = "CREATION_TIME_IN_MILLIS";
   public static final String MODIFIED_TIME_IN_MILLIS = "MODIFIED_TIME_IN_MILLIS";
   public static final String IS_DEFAULT = "IS_DEFAULT";
   public static final String MAIL_TO = "MAIL_TO";
   public static final String MAIL_CC = "MAIL_CC";
   public static final String MAIL_SUBJECT = "MAIL_SUBJECT";
   public static final String MAIL_CONTENT = "MAIL_CONTENT";
   public static final String MAIL_EDITOR_MODE = "MAIL_EDITOR_MODE";
   public static final String ATTACHMENT_DETAILS = "ATTACHMENT_DETAILS";
   public static final String IS_ATTACHMENT_SELECTED = "IS_ATTACHMENT_SELECTED";
   public static final String MAIL_ATTACHMENT_FORMAT = "MAIL_ATTACHMENT_FORMAT";
   public static final String COMPRESS_ATTACHMENTS = "COMPRESS_ATTACHMENTS";
   public static final String DONT_ATTACH_EMPTY_FILE = "DONT_ATTACH_EMPTY_FILE";
   public static final String MAIL_SEVERITY = "MAIL_SEVERITY";
   public static final String SMS_TO = "SMS_TO";
   public static final String SMS_MESSAGE = "SMS_MESSAGE";
   public static final String SHARE_TYPE = "SHARE_TYPE";
   public static final String MODULE_NAME = "MODULE_NAME";
   public static final String MODULE_DISPLAY_NAME = "MODULE_DISPLAY_NAME";
   public static final String UNIQUE_ID = "UNIQUE_ID";
   public static final String SHARED_USER_ID = "SHARED_USER_ID";
   public static final String MACRO_ID = "MACRO_ID";
   public static final String MACRO_VALUE = "MACRO_VALUE";
   public static final String MACRO_DISPLAY_VALUE = "MACRO_DISPLAY_VALUE";
   public static final String RCPT_MACRO_ID = "RCPT_MACRO_ID";
   public static final String RCPT_MACRO_TYPE = "RCPT_MACRO_TYPE";
   public static final String IS_MANDATORY = "IS_MANDATORY";
   public static final String RECIPIENT_TYPE = "RECIPIENT_TYPE";
   public static final String EMAIL_ID = "EMAIL_ID";
   public static final String MOBILE_NO = "MOBILE_NO";
   public static final String PRIORITY = "PRIORITY";
   public static final String PARAM_NAME = "PARAM_NAME";
   public static final String PARAM_VALUE = "PARAM_VALUE";
   public static final String FILE_FORMAT_NAME = "FILE_FORMAT_NAME";
   public static final String FILE_FORMAT_DISPLAY_VALUE = "FILE_FORMAT_DISPLAY_VALUE";
   public static final String NOTIFICATION_TEMPLATE_TYPE_ID = "NOTIFICATION_TEMPLATE_TYPE_ID";
   public static final String NOTIFICATION_TEMPLATE_TYPE_NAME = "NOTIFICATION_TEMPLATE_TYPE_NAME";
   public static final String CONFIG_ID = "CONFIG_ID";
   public static final String CONFIG_NAME = "CONFIG_NAME";
   public static final String FILE_KEY = "FILE_KEY";
   public static final String FILE_NAME = "FILE_NAME";
   public static final String IS_TEMPORARY = "IS_TEMPORARY";
   public static final String ATTACHMENT_TYPES = "ATTACHMENT_TYPE";
   public static final String UPLOADED_USER_ID = "UPLOADED_USER_ID";
   public static final String UPLOADED_TIME = "UPLOADED_TIME";
   public static final String FILE_ATTACHMENT_ID = "FILE_ATTACHMENT_ID";
   public static final Integer MAIL_RT_EDITOR = 1;
   public static final Integer MAIL_PLAIN_EDITOR = 0;
   public static final Integer DEFAULT_MACRO_TYPE = 1;

   public static enum FileAttachmentType {
      FILE_ATTACHMENT(1),
      INLINE_IMAGE(2);

      int value;
      private static final Map<Integer, NotificationTemplatesConstants.FileAttachmentType> LOOKUP = new HashMap<>();

      private FileAttachmentType(int value) {
         this.value = value;
      }

      public int getValue() {
         return this.value;
      }

      static {
         for (NotificationTemplatesConstants.FileAttachmentType attachmentType : values()) {
            LOOKUP.put(attachmentType.getValue(), attachmentType);
         }
      }
   }

   public static enum MailSeverity {
      LOW(0, "ads.notification_template.mail_severity.low", "Low"),
      MEDIUM(1, "ads.notification_template.mail_severity.medium", "Medium"),
      HIGH(2, "ads.notification_template.mail_severity.high", "High");

      int value;
      String key;
      String text;
      private static final Map<Integer, NotificationTemplatesConstants.MailSeverity> LOOKUP = new HashMap<>();

      private MailSeverity(int value, String key, String text) {
         this.value = value;
         this.key = key;
         this.text = text;
      }

      public static NotificationTemplatesConstants.MailSeverity getMailSeverity(int value) {
         return LOOKUP.get(value);
      }

      public int getValue() {
         return this.value;
      }

      public String getKey() {
         return this.key;
      }

      public String getText() {
         return this.text;
      }

      public static JSONArray getMap(Long userId) {
         return getMap(userId, null);
      }

      public static JSONArray getMap(Long userId, Set<NotificationTemplatesConstants.MailSeverity> excludedValues) {
         JSONArray map = new JSONArray();

         try {
            ADSResourceBundle rb = I18N.getInstance().getBundle(userId);

            for (NotificationTemplatesConstants.MailSeverity mailSeverity : values()) {
               if (excludedValues == null || !excludedValues.contains(mailSeverity)) {
                  map.put(new JSONObject().put("CLIENT_VALUE", rb.getString(mailSeverity.key)).put("SERVER_VALUE", mailSeverity.value));
               }
            }
         } catch (Exception var8) {
            NotificationTemplatesConstants.LOGGER.log(Level.SEVERE, "Exception while fetching mail severity", (Throwable)var8);
         }

         return map;
      }

      static {
         for (NotificationTemplatesConstants.MailSeverity mailSeverity : values()) {
            LOOKUP.put(mailSeverity.getValue(), mailSeverity);
         }
      }
   }

   public static enum Mode {
      MAIL(0, "ads.notification_template.mode.mail"),
      SMS(1, "ads.notification_template.mode.sms"),
      MAIL_SMS(2, "ads.notification_template.mode.mail_sms");

      int value;
      String key;
      private static final Map<Integer, NotificationTemplatesConstants.Mode> LOOKUP = new HashMap<>();

      private Mode(int value, String key) {
         this.value = value;
         this.key = key;
      }

      public static NotificationTemplatesConstants.Mode getMode(int value) {
         return LOOKUP.get(value);
      }

      public int getValue() {
         return this.value;
      }

      public String getKey() {
         return this.key;
      }

      public static JSONArray getMap(Long userId) {
         return getMap(userId, null);
      }

      public static JSONArray getMap(Long userId, Set<NotificationTemplatesConstants.Mode> excludedModes) {
         JSONArray map = new JSONArray();

         try {
            ADSResourceBundle rb = I18N.getInstance().getBundle(userId);

            for (NotificationTemplatesConstants.Mode mode : values()) {
               if (excludedModes == null || !excludedModes.contains(mode)) {
                  map.put(new JSONObject().put("CLIENT_VALUE", rb.getString(mode.key)).put("SERVER_VALUE", mode.value));
               }
            }
         } catch (Exception var8) {
            NotificationTemplatesConstants.LOGGER.log(Level.SEVERE, "Exception while fetching modes ", (Throwable)var8);
         }

         return map;
      }

      static {
         for (NotificationTemplatesConstants.Mode mode : values()) {
            LOOKUP.put(mode.getValue(), mode);
         }
      }
   }

   public static enum RecipientType {
      TO(1),
      CC(2);

      int value;
      private static final Map<Integer, NotificationTemplatesConstants.RecipientType> LOOKUP = new HashMap<>();

      private RecipientType(int value) {
         this.value = value;
      }

      public static NotificationTemplatesConstants.RecipientType getRecipientType(int value) {
         return LOOKUP.get(value);
      }

      public int getValue() {
         return this.value;
      }

      static {
         for (NotificationTemplatesConstants.RecipientType recipientType : values()) {
            LOOKUP.put(recipientType.getValue(), recipientType);
         }
      }
   }

   public static enum ShareType {
      NONE(1),
      ALL(2),
      RESTRICTED(3);

      int value;
      private static final Map<Integer, NotificationTemplatesConstants.ShareType> LOOKUP = new HashMap<>();

      private ShareType(int value) {
         this.value = value;
      }

      public static NotificationTemplatesConstants.ShareType getShareType(int value) {
         return LOOKUP.get(value);
      }

      public int getValue() {
         return this.value;
      }

      static {
         for (NotificationTemplatesConstants.ShareType shareType : values()) {
            LOOKUP.put(shareType.getValue(), shareType);
         }
      }
   }
}
