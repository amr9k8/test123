package com.manageengine.ads.fw.mail;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import com.manageengine.ads.fw.onpremise.alarm.DownTimeAlarm;
import com.manageengine.ads.fw.onpremise.audit.AuditInterface;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.File;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.activation.DataHandler;
import javax.activation.FileDataSource;
import javax.mail.BodyPart;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.Session;
import javax.mail.Message.RecipientType;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import javax.mail.internet.MimeUtility;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MailHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String PRIORITY_HIGH = "High";
   public static final String PRIORITY_LOW = "Low";
   private static final String ZOHOCORP_DOMAIN = "zohocorp";
   private static JSONObject defaultValuesCache = new JSONObject();

   public static boolean hasMailDeliveryFailed() {
      String hasMailDeliveryFailed = CommonUtil.getProductParamValue("IS_MAIL_NOTIFICATION_FAILED");
      return hasMailDeliveryFailed != null && hasMailDeliveryFailed.equals("true");
   }

   public static JSONObject getMailSettings() {
      JSONObject mailSettings = new JSONObject();

      try {
         MailInterface mailHandler = getMailInterface();
         mailSettings = mailHandler.getMailServerSettings();
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
      }

      return mailSettings;
   }

   public static void setMailSettings(JSONObject mailsetting, boolean... flags) throws Exception {
      MailInterface mailInterface = getMailInterfaceFromSettings(mailsetting);
      if (flags.length > 0) {
         mailInterface.setMailServerSettings(mailsetting, flags);
      } else {
         mailInterface.setMailServerSettings(mailsetting);
      }

      DownTimeAlarm.storeConfig();
   }

   public static boolean isMailConfigured() throws Exception {
      JSONObject mailSetting = getMailSettings();
      return mailSetting.optString("MAIL_SETTING_TYPE").equalsIgnoreCase("API") ? mailSetting.has("AUTH_CREDENTIAL_ID") : mailSetting.has("SERVER_NAME");
   }

   public static JSONObject getConnectionSecurity() {
      JSONObject connectionSecurity = new JSONObject();

      try {
         if (defaultValuesCache.has("ADSConnectionSecurity")) {
            connectionSecurity = defaultValuesCache.getJSONObject("ADSConnectionSecurity");
         } else {
            Criteria c = null;
            if (CommonUtil.isFIPSModeEnabled()) {
               c = new Criteria(new Column("ADSConnectionSecurity", "IS_FIPS_COMPLIANT"), true, 0);
            }

            DataObject dO = CommonUtil.getPersistence().get("ADSConnectionSecurity", c);
            if (!dO.isEmpty()) {
               Iterator iterator = dO.getRows("ADSConnectionSecurity");

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  connectionSecurity.put(row.get("CONNECTION_SECURITY_ID").toString(), row.get("NAME"));
               }
            }
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      if (!defaultValuesCache.has("ADSConnectionSecurity")) {
         defaultValuesCache.put("ADSConnectionSecurity", connectionSecurity);
      }

      return connectionSecurity;
   }

   public static JSONObject getSettings() throws Exception {
      JSONObject settings = getMailSettings();
      if (settings.has("CREDENTIAL")) {
         JSONObject credential = settings.getJSONObject("CREDENTIAL");
         String type = credential.getString("TYPE");
         if (type.equals("OAUTH2")) {
            JSONObject credJson = credential.getJSONObject("CREDENTIAL_JSON");
            credJson.remove("ACCESS_KEY");
            credJson.remove("SECRET_KEY");
         } else if (type.equals("GOOGLE_CERT_AUTH")) {
            credential.put("CREDENTIAL_JSON", new JSONObject());
         }

         credential.remove("CREDENTIAL_TYPE_OBJECT");
      } else {
         JSONObject credential = new JSONObject();
         credential.put("CREDENTIAL_JSON", new JSONObject());
         settings.put("CREDENTIAL", credential);
      }

      if (!settings.has("ADDITIONAL_PARAMS")) {
         settings.put("ADDITIONAL_PARAMS", new JSONObject());
      }

      if (settings.has("PASSWORD") && settings.optString("PASSWORD", null) != null) {
         settings.remove("PASSWORD");
      }

      return settings;
   }

   public static JSONObject parseRequest(JSONObject queryParams, HttpServletRequest request) throws Exception {
      JSONObject mailSetting = new JSONObject();

      try {
         mailSetting.put("FROM_MAIL_ID", queryParams.getString("FROM_MAIL_ID"));
         mailSetting.put("ADMIN_MAIL_ID", queryParams.getString("ADMIN_MAIL_ID"));
         mailSetting.put("ENABLE_HTML_FORMAT", queryParams.getBoolean("ENABLE_HTML_FORMAT"));
         mailSetting.put("MAIL_SETTING_TYPE", queryParams.optString("MAIL_SETTING_TYPE", "SMTP"));
         mailSetting.put("IS_MODERN_SMTP_AUTH", queryParams.optBoolean("IS_MODERN_SMTP_AUTH"));
         if (mailSetting.getString("MAIL_SETTING_TYPE").equals("SMTP")) {
            String userName = queryParams.getString("USER_NAME");
            mailSetting.put("SERVER_NAME", queryParams.getString("SERVER_NAME"));
            mailSetting.put("PORT", queryParams.getLong("PORT"));
            mailSetting.put("CONNECTION_SECURITY_ID", queryParams.optString("CONNECTION_SECURITY_ID"));
            mailSetting.put("USER_NAME", userName);
            if (queryParams.has("CONNECTION_SECURITY")) {
               mailSetting.put("CONNECTION_SECURITY", queryParams.getString("CONNECTION_SECURITY"));
            }

            if (queryParams.optBoolean("IS_TLS_VERSION_ENABLED", false)) {
               mailSetting.put("IS_TLS_VERSION_ENABLED", true);
               mailSetting.put("CONNECTION_SECURITY_VERSIONS", queryParams.optJSONArray("CONNECTION_SECURITY_VERSIONS"));
               mailSetting.put("TLS_PROTOCOLS", getTLSVersionString(queryParams.optJSONArray("CONNECTION_SECURITY_VERSIONS")));
            }

            if (!mailSetting.getBoolean("IS_MODERN_SMTP_AUTH")) {
               JSONObject currentMailSettings = getMailSettings();
               String password = queryParams.getString("PASSWORD");
               if (password == null && userName != null && userName.equals(currentMailSettings.optString("USER_NAME", null))) {
                  password = currentMailSettings.optString("PASSWORD", null);
               }

               mailSetting.put("PASSWORD", password);
            }
         }

         if (mailSetting.getString("MAIL_SETTING_TYPE").equals("API") || mailSetting.getBoolean("IS_MODERN_SMTP_AUTH")) {
            JSONObject credential = queryParams.getJSONObject("CREDENTIAL");
            if (credential.getString("TYPE").equals("GOOGLE_CERT_AUTH")) {
               JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
               JSONObject crdentialJson = new JSONObject();

               try {
                  JSONObject fileJson = requestParams.has("REQUEST_ITEMS")
                     ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "MAIL_CONFIGURATION_JSON")
                     : FileUtil.getFileFromRequest(request, "MAIL_CONFIGURATION_JSON");
                  File mailConfigurationFile = (File)fileJson.opt("FILE");
                  JSONObject jsonFile = JSONUtil.loadJSONObjectFromFile(mailConfigurationFile);
                  crdentialJson.put("PRIVATE_KEY", jsonFile.get("private_key"));
                  crdentialJson.put("PRIVATE_KEY_ID", jsonFile.get("private_key_id"));
                  crdentialJson.put("CLIENT_EMAIL", jsonFile.get("client_email"));
                  crdentialJson.put("CLIENT_ID", jsonFile.get("client_id"));
                  credential.put("CREDENTIAL_JSON", crdentialJson);
               } catch (Exception var9) {
                  throw new Exception("ads.admin.mail_setting.error_while_parsing_json_file");
               }
            }

            if (queryParams.has("ADDITIONAL_PARAMS")) {
               mailSetting.put("ADDITIONAL_PARAMS", queryParams.getJSONObject("ADDITIONAL_PARAMS"));
            }

            mailSetting.put("CREDENTIAL", credential);
            mailSetting.put("ENVIRONMENT", queryParams.getString("ENVIRONMENT"));
            mailSetting.put("MAIL_PROVIDER", queryParams.getString("MAIL_PROVIDER"));
         }

         return mailSetting;
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception Occurred while parsing mail request", (Throwable)var10);
         throw new Exception(var10.getMessage());
      }
   }

   public static MailInterface getMailInterface() throws Exception {
      return getMailInterfaceFromSettings(null);
   }

   public static MailInterface getMailInterfaceFromSettings(JSONObject mailSetting) throws Exception {
      return mailSetting != null && mailSetting.has("MAIL_SETTING_TYPE")
         ? getMailInterfaceFromType(mailSetting.getString("MAIL_SETTING_TYPE"))
         : getMailInterfaceFromType("SMTP");
   }

   public static MailInterface getMailInterfaceFromType(String mailSettingType) throws Exception {
      return mailSettingType.equals("SMTP")
         ? ADSObjectBuilder.getInstance().getMailImpl()
         : (mailSettingType.equals("API") ? ADSObjectBuilder.getInstance().getAPIMailImpl() : null);
   }

   public static void getTLSVersions(DataObject mailDo, JSONObject mailSettings) throws JSONException, DataAccessException {
      JSONArray defaultVersions;
      if (defaultValuesCache.has("ADSConnectionSecurityVersions")) {
         defaultVersions = defaultValuesCache.getJSONArray("ADSConnectionSecurityVersions");
      } else {
         Long tlsSecurityId = (Long)CommonUtil.getPersistence()
            .get("ADSConnectionSecurity", new Criteria(Column.getColumn("ADSConnectionSecurity", "NAME"), "TLS", 0))
            .getFirstValue("ADSConnectionSecurity", "CONNECTION_SECURITY_ID");
         defaultVersions = new JSONArray();
         SelectQuery sel = new SelectQueryImpl(Table.getTable("ADSConnectionSecurityVersions"));
         sel.addSortColumn(new SortColumn("ADSConnectionSecurityVersions", "PRIORITY", true));
         sel.addSelectColumn(Column.getColumn("ADSConnectionSecurityVersions", "PRIORITY"));
         sel.addSelectColumn(Column.getColumn("ADSConnectionSecurityVersions", "VERSION_NAME"));
         sel.addSelectColumn(Column.getColumn("ADSConnectionSecurityVersions", "VERSION_ID"));
         sel.setCriteria(new Criteria(Column.getColumn("ADSConnectionSecurityVersions", "CONNECTION_SECURITY_ID"), tlsSecurityId, 0));
         DataObject data = CommonUtil.getPersistence().get(sel);
         Iterator it = data.getRows("ADSConnectionSecurityVersions");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            defaultVersions.put(new JSONObject().put("ID", row.get("VERSION_ID").toString()).put("DISPLAY_NAME", row.get("VERSION_NAME")));
         }

         defaultValuesCache.put("ADSConnectionSecurityVersions", defaultVersions);
      }

      JSONArray tlsVersions = new JSONArray();
      StringBuilder versions = new StringBuilder();

      for (int i = 0; i < defaultVersions.length(); i++) {
         JSONObject tlsObj = defaultVersions.getJSONObject(i);
         Row tlsVsMailRow = mailDo.getRow(
            "ADSMailSettingsVsConnectionSecurityVersions",
            new Criteria(Column.getColumn("ADSMailSettingsVsConnectionSecurityVersions", "VERSION_ID"), tlsObj.get("ID"), 0)
         );
         if (tlsVsMailRow == null) {
            tlsObj.put("IS_ENABLED", false);
         } else {
            tlsObj.put("IS_ENABLED", true);
            versions.append(tlsObj.getString("DISPLAY_NAME")).append(" ");
         }

         tlsVersions.put(tlsObj);
      }

      mailSettings.put("CONNECTION_SECURITY_VERSIONS", tlsVersions);
      mailSettings.put("TLS_PROTOCOLS", versions.toString().trim());
   }

   public static JSONObject sendTestMail(JSONObject serverProps, JSONObject queryParams, ADSResourceBundle rb) throws Exception {
      JSONObject mailSettings = new JSONObject();
      JSONObject mailStatus = new JSONObject();

      try {
         mailSettings.put("TO_ADDRESSES", queryParams.optString("ADMIN_MAIL_ID", null));
         boolean isTestMail = queryParams.has("IS_TEST_MAIL") ? queryParams.getBoolean("IS_TEST_MAIL") : false;
         mailSettings.put(
            "SUBJECT",
            isTestMail ? rb.getString("ads.admin.server_settings.mail_settings.test_subject") : rb.getString("ads.admin.server_settings.mail_settings.subject")
         );
         boolean enableHTMLFormat = queryParams.has("ENABLE_HTML_FORMAT") ? queryParams.getBoolean("ENABLE_HTML_FORMAT") : true;
         String message = !enableHTMLFormat
            ? (
               isTestMail
                  ? rb.getString("ads.admin.server_settings.mail_settings.test_message.plain_text")
                  : rb.getString("ads.admin.server_settings.mail_settings.message.plain_text")
            )
            : (
               isTestMail
                  ? rb.getString("ads.admin.server_settings.mail_settings.test_message")
                  : rb.getString("ads.admin.server_settings.mail_settings.message")
            );
         mailSettings.put("MESSAGE", message);
         MailAction.sendMail(mailSettings, serverProps);
         mailStatus.put("sSTATUS", rb.getString("ads.admin.server_settings.mail_settings.sent_success"));
      } catch (Exception var8) {
         String errorMessage = var8.getMessage();
         if (errorMessage == null) {
            errorMessage = "ads.ssl_tool.message.unexpected_error";
         }

         mailStatus.put("eSTATUS", rb.getString("ads.admin.server_settings.mail_settings.send_fail") + " " + rb.getString(errorMessage));
      }

      return mailStatus;
   }

   public static JSONObject sendTestMailAndSaveSettings(JSONObject mailSetting, JSONObject queryParams, ADSResourceBundle rb) throws Exception {
      JSONObject testMailStatus = sendTestMail(mailSetting, queryParams, rb);
      return testMailStatus.has("sSTATUS") ? saveMailSettings(mailSetting, rb) : testMailStatus;
   }

   public static JSONObject saveMailSettings(JSONObject mailSetting, ADSResourceBundle rb) {
      JSONObject mailStatus = new JSONObject();

      try {
         setMailSettings(mailSetting);
         mailStatus.put("sSTATUS", rb.getString("ads.admin.server_settings.mail_settings.success"));
         CommonUtil.setProductParamValue("IS_MAIL_NOTIFICATION_FAILED", "false");
         if (DBSyncModulesContainer.isDBSyncModuleConfigured("ADSMailSettings")) {
            new DBSynchronizer().synchronize(true);
         }
      } catch (Exception var5) {
         String errorMessage;
         if (var5.getMessage() == null) {
            errorMessage = rb.getString("ads.ssl_tool.message.unexpected_error");
         } else if (var5.getCause() instanceof DataAccessException) {
            errorMessage = rb.getString("ads.admin.server_settings.mail_settings.fail");
         } else {
            errorMessage = rb.getString("ads.admin.server_settings.mail_settings.fail") + " " + rb.getString(var5.getMessage());
         }

         mailStatus.put("eSTATUS", errorMessage);
         out.log(Level.INFO, "Exception Occurred while saveMail Settings: ", (Throwable)var5);
      }

      return mailStatus;
   }

   public static JSONObject getCredentialJSON(JSONObject mailSettings) {
      JSONObject credential = new JSONObject();

      try {
         BaseCredential baseCredential = CredentialHandler.getCredential(mailSettings.getLong("AUTH_CREDENTIAL_ID"));
         CredentialType credentialType = new CredentialType(baseCredential.getCredentialType().getType());
         JSONObject credTypeObject = new JSONObject(credentialType);
         credential.put("CREDENTIAL_TYPE_OBJECT", credTypeObject);
         credential.put("TYPE", baseCredential.getCredentialType().getType());
         credential.put("CREDENTIAL_JSON", baseCredential.credentialObject(false));
      } catch (Exception var5) {
         out.log(Level.INFO, "Error in MailHandler getCredentialJSON ", (Throwable)var5);
      }

      return credential;
   }

   public static JSONObject getOAuthTokens(JSONObject jsonRow) {
      try {
         Token token = OAuthUtil.getTokenUsingCredentialId(jsonRow.getLong("AUTH_CREDENTIAL_ID"));
         return new JSONObject(token);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in MailHandler.getOAuthTokens() ", (Throwable)var2);
         return null;
      }
   }

   public static JSONObject constructMailCredentialDetails() {
      JSONObject jsonObj = new JSONObject();

      try {
         JSONObject mailSetting = getMailSettings();
         if (mailSetting.optString("MAIL_SETTING_TYPE").equalsIgnoreCase("API") || mailSetting.optBoolean("IS_MODERN_SMTP_AUTH")) {
            jsonObj.put("CREDENTIAL", mailSetting.getJSONObject("CREDENTIAL"));
            if (mailSetting.optBoolean("IS_MODERN_SMTP_AUTH")) {
               jsonObj.put("TOKENS", getOAuthTokens(mailSetting));
            }
         }
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception occurred at MailHandler constructMailCredentialDetails() ", (Throwable)var2);
      }

      return jsonObj;
   }

   public static MimeMessage getMimeMessage(JSONObject mailProps, JSONObject serverProps, Session session) throws MessagingException, UnsupportedEncodingException {
      MimeMessage mess = new MimeMessage(session);
      String toAddress = mailProps.optString("TO_ADDRESSES", serverProps.optString("ADMIN_MAIL_ID", null));
      String fromAddress = mailProps.optString("FROM_MAIL_ID", serverProps.optString("FROM_MAIL_ID", null));
      String inlineDirectoryPath = mailProps.optString("INLINE_DIRECTORY_PATH", "");
      boolean isHtmlFormat = false;
      if (mailProps.optBoolean("IGNORE_SERVER_FORMAT") && mailProps.has("ENABLE_HTML_FORMAT")) {
         isHtmlFormat = mailProps.getBoolean("ENABLE_HTML_FORMAT");
      } else if (mailProps.has("ENABLE_HTML_FORMAT") && mailProps.getBoolean("ENABLE_HTML_FORMAT")
         || serverProps.has("ENABLE_HTML_FORMAT") && serverProps.getBoolean("ENABLE_HTML_FORMAT")) {
         isHtmlFormat = true;
      }

      String subject = mailProps.optString("SUBJECT", null);
      String message = mailProps.optString("MESSAGE", null);
      if (toAddress != null) {
         String[] to = toAddress.split(",");
         InternetAddress[] toInternetAddress = new InternetAddress[to.length];

         for (int i = 0; i < to.length; i++) {
            toInternetAddress[i] = new InternetAddress(to[i].trim());
         }

         mess.setRecipients(RecipientType.TO, toInternetAddress);
      }

      if (fromAddress != null && !fromAddress.equals("")) {
         InternetAddress address = new InternetAddress(fromAddress);
         String personal = address.getPersonal();
         if (personal != null) {
            address.setPersonal(personal, "utf-8");
         }

         mess.setFrom(address);
      }

      if (mailProps.has("PRIORITY")) {
         String priority = mailProps.get("PRIORITY").toString();
         if (priority.equalsIgnoreCase("High") || priority.equalsIgnoreCase("Low")) {
            mess.setHeader("Importance", priority);
            mess.setHeader("X-Priority", priority);
         }
      }

      String type = isHtmlFormat ? "text/html;charset=UTF-8" : "text/plain;charset=UTF-8";
      JSONArray fileArray = mailProps.has("FILE_NAME") && mailProps.get("FILE_NAME") instanceof JSONArray
         ? (JSONArray)mailProps.get("FILE_NAME")
         : new JSONArray();
      if (mailProps.has("IMG_CONTENT")) {
         String imgContent = mailProps.optString("IMG_CONTENT", null);
         String startPattern = "<img[^>]*?";
         String pattern1 = "src=\"" + imgContent + "\\";
         String pattern2 = "\"";
         Pattern p = Pattern.compile(startPattern + Pattern.quote(pattern1) + "(.*?)" + Pattern.quote(pattern2));
         Matcher m = p.matcher(message);

         while (m.find()) {
            String replaceContent = "\"" + imgContent + "\\" + m.group(1) + pattern2;
            String replaceWith = "\"cid:" + m.group(1) + "\"";
            if (message.contains(replaceContent)) {
               JSONObject imgFiles = new JSONObject();
               message = message.replace(replaceContent, replaceWith);
               imgFiles.put(
                  "SERVER_FILE_NAME", mailProps.optBoolean("DECODE_IMAGE_NAME") ? URLDecoder.decode(m.group(1), StandardCharsets.UTF_8.name()) : m.group(1)
               );
               imgFiles.put("ATTACHMENT_TYPE", "IMAGE");
               fileArray.put(imgFiles);
            }
         }
      }

      mess.setContent(message, type);
      if (mailProps.has("CC_ADDRESS")) {
         String[] cc = (String[])mailProps.get("CC_ADDRESS");
         InternetAddress[] ccInternetAddress = new InternetAddress[cc.length];

         for (int i = 0; i < cc.length; i++) {
            ccInternetAddress[i] = new InternetAddress(cc[i].trim());
         }

         mess.setRecipients(RecipientType.CC, ccInternetAddress);
      }

      if (mailProps.has("FILE_NAME") && mailProps.get("FILE_NAME") instanceof String) {
         JSONObject file = new JSONObject();
         file.put("SERVER_FILE_NAME", mailProps.optString("FILE_NAME", null));
         file.put("ATTACHMENT_TYPE", mailProps.optString("ATTACHMENT_TYPE", null));
         if (mailProps.has("ATTACHMENT_NAME")) {
            file.put("ATTACHMENT_NAME", mailProps.optString("ATTACHMENT_NAME", null));
         }

         file.put("DIRECTORY_PATH", mailProps.optString("DIRECTORY_PATH", null));
         fileArray.put(file);
      }

      BodyPart messageBodyPart = new MimeBodyPart();
      messageBodyPart.setContent(message, type);
      Multipart multipart = new MimeMultipart();
      multipart.addBodyPart(messageBodyPart);
      String defaultDirPath = mailProps.optString("DIRECTORY_PATH", null);
      String defaultAttachType = mailProps.optString("ATTACHMENT_TYPE", null);
      if (fileArray.length() > 0) {
         for (int j = 0; j < fileArray.length(); j++) {
            JSONObject fileObj = (JSONObject)fileArray.get(j);
            String attachType = fileObj.optString("ATTACHMENT_TYPE", defaultAttachType);
            String dir = fileObj.optString("DIRECTORY_PATH", defaultDirPath);
            String serverFileName = fileObj.optString("SERVER_FILE_NAME", null);
            if (attachType.equalsIgnoreCase("FILE") || attachType.equalsIgnoreCase("IMAGE")) {
               File cpFile = null;
               if (!inlineDirectoryPath.equals("") && attachType.equalsIgnoreCase("IMAGE")) {
                  cpFile = new File(inlineDirectoryPath);
               } else {
                  cpFile = new File(dir);
               }

               File[] fList = cpFile.listFiles();
               boolean isFileAttachmentAvailable = false;

               for (File file : fList) {
                  String attachName = file.getName();
                  if (attachName.equalsIgnoreCase(serverFileName)) {
                     isFileAttachmentAvailable = true;
                     if (fileObj.has("CLIENT_FILE_NAME") && fileObj.get("CLIENT_FILE_NAME") != null && fileObj.get("CLIENT_FILE_NAME") != "") {
                        attachName = (String)fileObj.get("CLIENT_FILE_NAME");
                     }

                     messageBodyPart = new MimeBodyPart();
                     FileDataSource source = new FileDataSource(file);
                     messageBodyPart.setDataHandler(new DataHandler(source));
                     if (!attachType.equalsIgnoreCase("IMAGE")) {
                        messageBodyPart.setFileName(attachName);
                        String contentDisposition = ((MimeBodyPart)messageBodyPart).getHeader("Content-Disposition", null);
                        if (contentDisposition != null && contentDisposition.contains(attachName)) {
                           messageBodyPart.setFileName(MimeUtility.encodeText(attachName, "UTF-8", "B"));
                        }
                     } else {
                        String subtype = FilenameUtils.getExtension(attachName);
                        messageBodyPart.addHeader("Content-Disposition", "inline;filename=" + attachName);
                        messageBodyPart.addHeader("Content-Type", "image/" + subtype);
                        messageBodyPart.addHeader("Content-ID", "<" + serverFileName + ">");
                     }
                  }
               }

               if (isFileAttachmentAvailable) {
                  multipart.addBodyPart(messageBodyPart);
               }
            } else if (attachType.equalsIgnoreCase("ZIP")) {
               String attachmentName = fileObj.has("ATTACHMENT_NAME") ? fileObj.optString("ATTACHMENT_NAME", null) + ".ZIP" : "REPORTS.ZIP";
               messageBodyPart = new MimeBodyPart();
               FileDataSource source = new FileDataSource(dir);
               messageBodyPart.setDataHandler(new DataHandler(source));
               messageBodyPart.setFileName(attachmentName);
               String contentDisposition = ((MimeBodyPart)messageBodyPart).getHeader("Content-Disposition", null);
               if (contentDisposition != null && contentDisposition.contains(attachmentName)) {
                  messageBodyPart.setFileName(MimeUtility.encodeText(attachmentName, "UTF-8", "B"));
               }

               multipart.addBodyPart(messageBodyPart);
            }
         }

         mess.setContent(multipart);
      }

      mess.setSentDate(new Date());
      mess.setSubject(subject, "UTF-8");
      return mess;
   }

   public static boolean isModernMailSettingEnabled(Long productId) {
      boolean isEnabled = false;
      JSONObject featuredProducts = FeatureUtil.getFeatures("MODERN_MAIL_SETTING");
      if (featuredProducts.has(String.valueOf(productId))) {
         isEnabled = featuredProducts.getJSONObject(String.valueOf(productId)).optBoolean("IS_ENABLED");
      }

      return isEnabled;
   }

   public static boolean isModernMailSettingConfigured() {
      JSONObject mailSetting = getMailSettings();
      return mailSetting.optBoolean("IS_MODERN_SMTP_AUTH") || mailSetting.optString("MAIL_SETTING_TYPE").equals("API");
   }

   public static boolean checkZohoDomain(Object mailIds, String fromId) {
      try {
         String mailCheckParam = ObjectFactory.getServiceProperty("adsf.mail.checkparam");
         if (mailIds == null || mailCheckParam != null && mailCheckParam.equalsIgnoreCase("NONE")) {
            return false;
         }

         if ((mailCheckParam == null || !mailCheckParam.equalsIgnoreCase("TO")) && fromId.contains("zohocorp")) {
            return true;
         }

         if (mailCheckParam == null || !mailCheckParam.equalsIgnoreCase("FROM")) {
            if (mailIds instanceof String) {
               String[] id = ((String)mailIds).split(",");

               for (int i = 0; i < id.length; i++) {
                  if (id[i].contains("zohocorp")) {
                     return true;
                  }
               }
            } else if (mailIds instanceof ArrayList) {
               ArrayList ids = (ArrayList)mailIds;

               for (int ix = 0; ix < ids.size(); ix++) {
                  if (((String)ids.get(ix)).contains("zohocorp")) {
                     return true;
                  }
               }
            }
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception while checking for zoho domain: ", (Throwable)var5);
      }

      return false;
   }

   private static String getTLSVersionString(JSONArray securityVersionsList) throws JSONException {
      StringBuilder protocols = new StringBuilder();

      for (int i = 0; i < securityVersionsList.length(); i++) {
         JSONObject json = securityVersionsList.getJSONObject(i);
         if (json.getBoolean("IS_ENABLED")) {
            protocols.append(json.getString("DISPLAY_NAME")).append(" ");
         }
      }

      return protocols.toString().trim();
   }

   public static void updateAuditDetails(HttpServletRequest request, JSONObject auditDetails) {
      try {
         AuditInterface configAuditClass = ADSObjectBuilder.getInstance().getAuditImpl();
         configAuditClass.updateAuditDetails("MAIL", request, auditDetails);
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   static boolean isValidFIPSProtocol(String protocol) {
      Criteria c = new Criteria(new Column("ADSConnectionSecurity", "NAME"), protocol, 0);
      Row row = DBUtil.getFirstRow("ADSConnectionSecurity", c);
      return row != null && (Boolean)row.get("IS_FIPS_COMPLIANT");
   }
}
