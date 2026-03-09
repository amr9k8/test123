package com.adventnet.sym.adsm.common.server.mail;

import com.adventnet.sym.adsm.common.server.admin.AdminHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.FormatUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.oauth.OAuthGrant;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.token.TokenRequest;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import com.manageengine.ads.fw.onpremise.alarm.DownTimeAlarm;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.File;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.activation.DataHandler;
import javax.activation.FileDataSource;
import javax.mail.Address;
import javax.mail.AuthenticationFailedException;
import javax.mail.Authenticator;
import javax.mail.BodyPart;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.SendFailedException;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.Message.RecipientType;
import javax.mail.internet.AddressException;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import javax.mail.internet.MimeUtility;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class SendMailAPI {
   private static volatile SendMailAPI mailSMTPHandle;
   private static volatile SendMailAPI smsSMTPHandle;
   private static Logger sendMailAPILogger = Logger.getLogger("sendMailAPILogger");
   public static final String PRIORITY_HIGH = "High";
   public static final String PRIORITY_LOW = "Low";
   private Transport transport;
   private Session session;
   public static final String DEFAULT_MAIL_IMAGE_STORAGE_LOCATION = System.getProperty("server.home") + "\\webapps\\adssp\\image_links";
   public static final String DEFAULT_MAIL_IMAGE_PATH_CLIENT = "../image_links";

   private SendMailAPI() {
   }

   public static SendMailAPI getInstance() {
      if (mailSMTPHandle == null) {
         synchronized (SendMailAPI.class) {
            if (mailSMTPHandle == null) {
               mailSMTPHandle = new SendMailAPI();
            }
         }
      }

      return mailSMTPHandle;
   }

   public static SendMailAPI getSMSSMTPInstance() {
      if (smsSMTPHandle == null) {
         synchronized (SendMailAPI.class) {
            if (smsSMTPHandle == null) {
               smsSMTPHandle = new SendMailAPI();
            }
         }
      }

      return smsSMTPHandle;
   }

   public static JSONObject getServerResponse(Exception e, String message) {
      JSONObject serverResponse = new JSONObject();

      try {
         serverResponse.put("isResponseFailure", true);
         serverResponse.put("isTroubleShooingExists", false);
         Throwable cause = e.getCause();
         String errorMessage = e.getMessage();
         if (message != null && !message.equals("")) {
            errorMessage = message;
         }

         String errorCauseMsg = cause != null && cause.getMessage() != null ? cause.getMessage() : "";
         Pattern errCodePtn = Pattern.compile("[0-9]{3}\\s\\d\\.\\d\\.\\d\\d?");
         Matcher matcher = errCodePtn.matcher(errorMessage);
         String errorCode = "";
         String responseMsg = "";
         if (matcher.find()) {
            errorCode = matcher.group();
            errorMessage = errorMessage.substring(10, errorMessage.length() - 1);
            ServerUtil.setTrobleShootingSteps(errorCode, errorMessage, serverResponse);
         } else if (!errorCauseMsg.equals("")) {
            matcher = errCodePtn.matcher(errorCauseMsg);
            if (matcher.find()) {
               errorCauseMsg = errorCauseMsg.substring(10, errorCauseMsg.length() - 1);
               errorCode = matcher.group();
               ServerUtil.setTrobleShootingSteps(errorCode, errorCauseMsg, serverResponse);
            }
         }

         if (errorCode.equals("")) {
            ServerUtil.setTrobleShootingSteps(errorMessage, errorCauseMsg, serverResponse);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return serverResponse;
   }

   private static String getSMTPAuthToken(JSONObject serverProps) throws Exception {
      Token token;
      if (serverProps.has("TOKENS")) {
         token = new Token(serverProps.getJSONObject("TOKENS"));
      } else {
         token = OAuthUtil.getTokenUsingCredentialId(serverProps.getLong("AUTH_CREDENTIAL_ID"));
      }

      if (!token.isValid()) {
         sendMailAPILogger.log(Level.INFO, "Access Token has expired. Initiating Refresh Access Token");
         String[] params = null;
         if (serverProps.has("ADDITIONAL_PARAMS")) {
            params = OAuthUtil.getAdditionalParams(serverProps);
         }

         OAuthGrant oAuthGrant = new OAuthGrant("refresh_token");
         BaseCredential oauth2Cred = CredentialHandler.getCustomCredentialFromObject(serverProps.getJSONObject("CREDENTIAL"));
         TokenRequest tokenRequest = new TokenRequest(serverProps.getString("ENVIRONMENT"), oauth2Cred, oAuthGrant, params);
         tokenRequest.setAdditionalURLParams(new JSONObject().put("refresh_token", token.getRefreshToken()));
         tokenRequest.setProxySetting(serverProps.optJSONObject("PROXY_SETTING"));
         token = tokenRequest.getToken();
         if (serverProps.optBoolean("PERSIST_TOKEN", true)) {
            OAuthUtil.storeToken(token, serverProps.getLong("AUTH_CREDENTIAL_ID"));
            DownTimeAlarm.storeConfig();
         }
      }

      return token.getAccessToken();
   }

   public Properties constructMailProperties(Properties mailServerProp, boolean skipTimeout) {
      String mailServer = (String)mailServerProp.get("MAIL_SERVER");
      String mailPort = (String)mailServerProp.get("SMTP_PORT");
      String mailAuthenUser = (String)mailServerProp.get("MAIL_SERVER_USER");
      String mailAuthenPwd = (String)mailServerProp.get("MAIL_SERVER_PWD");
      String securityType = (String)mailServerProp.get("USE_SECURE_CONNECTION");
      boolean isModernAuth = mailServerProp.containsKey("IS_MODERN_SMTP_AUTH") && (Boolean)mailServerProp.get("IS_MODERN_SMTP_AUTH");
      Properties systemProps = System.getProperties();
      Properties properties = (Properties)systemProps.clone();
      if (isModernAuth && mailAuthenPwd != null) {
         properties.put("mail.smtp.auth.mechanisms", "XOAUTH2");
      }

      properties.put("mail.smtp.host", mailServer);
      properties.put("mail.smtp.port", mailPort);
      properties.put("mail.smtp.sendpartial", "true");
      properties.put("mail.smtp.auth", "false");
      if (mailAuthenUser != null && mailAuthenPwd != null && (!mailAuthenUser.equals("") || !mailAuthenPwd.equals(""))) {
         properties.put("mail.smtp.auth", "true");
      }

      if (!skipTimeout) {
         properties.putIfAbsent("mail.smtp.timeout", 30000);
         properties.putIfAbsent("mail.smtp.connectiontimeout", 30000);
      }

      if ("SSL".equalsIgnoreCase(securityType)) {
         properties.put("mail.smtp.socketFactory.port", mailPort);
         properties.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
         properties.put("mail.smtp.socketFactory.fallback", "false");
      } else if ("TLS".equalsIgnoreCase(securityType)) {
         properties.put("mail.smtp.starttls.enable", "true");
         properties.put("mail.smtp.starttls.required", "true");
         if (properties.getProperty("https.protocols") != null) {
            String sslProtocols = properties.getProperty("https.protocols");
            properties.put("mail.smtp.ssl.protocols", sslProtocols.replaceAll(",", " "));
         }
      }

      return properties;
   }

   private static void setAuthPasswordToAccessTokenForModernAuth(Properties mailServerProp) {
      if (mailServerProp.containsKey("IS_MODERN_SMTP_AUTH")) {
         boolean isModernAuth = (Boolean)mailServerProp.get("IS_MODERN_SMTP_AUTH");
         if (isModernAuth) {
            try {
               String[] modernAuthProperties = new String[]{
                  "TOKENS", "AUTH_CREDENTIAL_ID", "ADDITIONAL_PARAMS", "CREDENTIAL", "ENVIRONMENT", "PROXY_SETTING", "PERSIST_TOKEN"
               };
               JSONObject modernAuthProps = JSONUtil.filterKeysFromProperties(mailServerProp, modernAuthProperties);
               String authToken = getSMTPAuthToken(modernAuthProps);
               if (authToken != null) {
                  mailServerProp.put("MAIL_SERVER_PWD", authToken);
               }
            } catch (Exception var5) {
               sendMailAPILogger.log(Level.SEVERE, "Unable to get SMTPOAuthToken....  ", (Throwable)var5);
            }
         }
      }
   }

   private Transport startSMTPConnection(Properties mailServerProp) throws Exception {
      setAuthPasswordToAccessTokenForModernAuth(mailServerProp);
      Properties properties = this.constructMailProperties(mailServerProp, false);
      boolean authRequired = false;
      if (Boolean.parseBoolean(properties.getProperty("mail.smtp.auth"))) {
         authRequired = true;
      }

      if (authRequired) {
         String mailAuthUsername = (String)mailServerProp.get("MAIL_SERVER_USER");
         String mailAuthPassword = (String)mailServerProp.get("MAIL_SERVER_PWD");
         Authenticator auth = new SendMailAPI.SMTPAuthenticator(mailAuthUsername, mailAuthPassword);
         this.session = Session.getInstance(properties, auth);
      } else {
         this.session = Session.getInstance(properties);
      }

      this.session.setDebug(false);
      Transport transport = this.session.getTransport("smtp");
      transport.connect();
      return transport;
   }

   public synchronized void stopSMTPConnection() {
      try {
         if (this.transport != null && this.transport.isConnected()) {
            this.transport.close();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   private synchronized Transport getExistingOrNewTransport(Properties mailServerProp) throws Exception {
      if (this.transport == null || !this.transport.isConnected()) {
         this.transport = this.startSMTPConnection(mailServerProp);
      }

      return this.transport;
   }

   public String sendMail(HashMap map, Hashtable updateStatus, Properties mailServerProp) throws Exception {
      return (String)this.sendMail(false, map, updateStatus, mailServerProp);
   }

   public JSONObject sendMailAndReturnJson(HashMap map, Hashtable updateStatus, Properties mailServerProp) throws Exception {
      return (JSONObject)this.sendMail(true, map, updateStatus, mailServerProp);
   }

   private Object sendMail(boolean returnJson, HashMap map, Hashtable updateStatus, Properties mailServerProp) throws Exception {
      Hashtable<String, Object> auditProps = new Hashtable<>();
      String objectGuid = "";
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      String status = "adssp.common.text.mail_sent_success";
      JSONObject serverResponse = new JSONObject();
      serverResponse.put("isResponseFailure", false);
      serverResponse.put("responseMsg", "adssp.common.text.mail_sent_success");

      try {
         String fromAddress = (String)mailServerProp.get("FROM_ADDRESS");
         String isHtmlFormat = mailServerProp.get("HTML_FORMAT") != null ? (String)mailServerProp.get("HTML_FORMAT") : "false";
         String attType = (String)map.get("ATTACHMENT_TYPE");
         objectGuid = map.getOrDefault("OBJECT_GUID", "");
         String domainName = (String)map.get("DOMAIN_NAME");
         String schedulerName = map.getOrDefault("SCHEDULE_NAME", "");
         this.setSendMailAuditProps(auditProps, map);
         auditProps.put("SCHEDULE_NAME", schedulerName);
         Transport currentTransport = this.getExistingOrNewTransport(mailServerProp);
         if (domainName != null && isZohoCorpDomain(domainName)) {
            if (!returnJson) {
               return "adssp.common.text.failure";
            }

            serverResponse.put("isResponseFailure", true);
            serverResponse.put("isTroubleShooingExists", false);
            serverResponse.put("responseMsg", "adssp.common.text.failure");
            return serverResponse;
         }

         String subject = rb.getString((String)map.get("MAIL_SUBJECT"));
         String message = rb.getString((String)map.get("MAIL_CONTENT"));
         if (!message.equals((String)map.get("MAIL_CONTENT")) && isHtmlFormat.equals("true")) {
            String messageInHtml = rb.getString((String)map.get("MAIL_CONTENT") + "_html");
            if (!messageInHtml.equals((String)map.get("MAIL_CONTENT") + "_html")) {
               message = messageInHtml;
            }
         }

         Message mess = new MimeMessage(this.session);
         if (map.get("MAIL_IDS") != null) {
            String[] to = (String[])map.get("MAIL_IDS");
            InternetAddress[] toInternetAddress = this.toInternetAddressArray(to);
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

         mess.setSentDate(new Date());
         if (map.get("CC_ADDRESS") != null) {
            String[] cc = (String[])map.get("CC_ADDRESS");
            InternetAddress[] ccInternetAddress = this.toInternetAddressArray(cc);
            mess.setRecipients(RecipientType.CC, ccInternetAddress);
         }

         mess.setSubject(subject);
         boolean isSMS = map.get("IS_SMS") != null && (Boolean)map.get("IS_SMS");
         String type = "text/html;charset=UTF-8";
         if (!"true".equalsIgnoreCase(isHtmlFormat) || isSMS) {
            type = "text/plain;charset=UTF-8";
         }

         mess.setContent(message, type);
         if (!isSMS) {
            Multipart multipart = this.constructMimeMultipartWithAttachments(map, mess, type, message);
            mess.setContent(multipart);
         }

         if (map.get("MAIL_PRIORITY") != null) {
            String priority = (String)map.get("MAIL_PRIORITY");
            if (priority.equalsIgnoreCase("High") || priority.equalsIgnoreCase("Low")) {
               mess.addHeader("Importance", priority);
               mess.addHeader("X-Priority", priority);
            }
         }

         if (message.contains("<br><table border='1'>") && "false".equalsIgnoreCase(isHtmlFormat)) {
            this.handleMailContentWithBothPlainAndHtmlContentTypes(mess, message);
         }

         mess.saveChanges();
         currentTransport.sendMessage(mess, mess.getAllRecipients());
         if (domainName != null) {
            auditProps.put("STATUS", "adssp.common.text.success");
            auditProps.put("DELIVERED_TIME", System.currentTimeMillis());
         }
      } catch (Exception var24) {
         Exception e = var24;
         var24.printStackTrace();
         String response = "";

         try {
            response = this.handleSendFailedException(e, auditProps);
         } catch (Exception var23) {
            var23.printStackTrace();
         }

         serverResponse = getServerResponse(var24, response);
         if (!returnJson) {
            status = serverResponse.optString("responseMsg", null);
            auditProps.put("STATUS", status);
         }
      }

      Hashtable userProps = updateStatus.getOrDefault(objectGuid, new Hashtable());
      if (userProps.containsKey("NOTIFICATION_SENT_TO")) {
         auditProps.put("NOTIFICATION_SENT_TO", userProps.get("NOTIFICATION_SENT_TO"));
      }

      if (objectGuid != null) {
         updateStatus.put(objectGuid, auditProps);
      }

      return !returnJson ? status : serverResponse;
   }

   private void handleMailContentWithBothPlainAndHtmlContentTypes(Message mimeMessage, String mailContent) throws MessagingException {
      Multipart newMessage = new MimeMultipart("mixed");
      Multipart messageBody = new MimeMultipart();
      Integer updatedAttrStart = mailContent.indexOf("<br><table border='1'>");
      Integer updatedAttrEnd = mailContent.indexOf("</table>") + 8;
      String textMessage = mailContent.substring(0, updatedAttrStart);
      String htmlMessage = mailContent.substring(updatedAttrStart, updatedAttrEnd);
      String textMessage2 = mailContent.substring(updatedAttrEnd);
      MimeBodyPart plainTextPart = new MimeBodyPart();
      plainTextPart.setText(textMessage, "utf-8");
      MimeBodyPart htmlTextPart = new MimeBodyPart();
      htmlTextPart.setContent(htmlMessage, "text/html;charset=UTF-8");
      MimeBodyPart plainTextPart2 = new MimeBodyPart();
      plainTextPart2.setText(textMessage2, "utf-8");
      messageBody.addBodyPart(plainTextPart);
      messageBody.addBodyPart(htmlTextPart);
      messageBody.addBodyPart(plainTextPart2);
      MimeBodyPart alternativeBodyPart = new MimeBodyPart();
      alternativeBodyPart.setContent(messageBody);
      newMessage.addBodyPart(alternativeBodyPart);
      mimeMessage.setContent(newMessage);
   }

   private Multipart constructMimeMultipartWithAttachments(HashMap map, Message mimeMessage, String contentType, String mailContent) throws MessagingException, IOException {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      String attachmentType = (String)map.get("ATTACHMENT_TYPE");
      JSONArray imageFileArray = new JSONArray();
      if (map.get("IMG_CONTENT") != null) {
         String imageContentLocation = (String)map.get("IMG_CONTENT");
         imageFileArray = this.setImageContentToMimeMessage(mimeMessage, mailContent, contentType, imageContentLocation);
         mailContent = (String)mimeMessage.getContent();
      }

      Multipart multipart = new MimeMultipart("related");
      boolean isMaxSizeExceeded = false;
      String maxSizeParamVal = ADSMPersUtil.getSyMParameter("MAIL_ATTACHMENT_MAX_SIZE");
      long maxFileSize = maxSizeParamVal != null ? Long.parseLong(maxSizeParamVal) : 50000L;
      BodyPart messageBodyPart = new MimeBodyPart();
      messageBodyPart.setContent(mailContent, contentType);
      multipart.addBodyPart(messageBodyPart);
      if (!StringUtil.isEmpty(attachmentType) && (attachmentType.equalsIgnoreCase("IMAGE") || !imageFileArray.isEmpty())) {
         String imageStorageLocation = (String)map.get("IMG_DIRECTORY_PATH");
         this.attachImageFilesToMimeMultipart(multipart, imageStorageLocation, imageFileArray);
      }

      MimeMultipart mpAlternative = new MimeMultipart("alternative");
      BodyPart relatedInAlternative = new MimeBodyPart();
      relatedInAlternative.setContent(multipart);
      mpAlternative.addBodyPart(relatedInAlternative);
      Multipart mpMixed = new MimeMultipart("mixed");
      BodyPart relatedInMixed = new MimeBodyPart();
      relatedInMixed.setContent(mpAlternative);
      mpMixed.addBodyPart(relatedInMixed);
      if (!StringUtil.isEmpty(attachmentType)) {
         String fileStorageDirectory = (String)map.get("DIRECTORY_PATH");
         if (attachmentType.equalsIgnoreCase("FILE")) {
            Optional<List<String>> fileNamesToBeSelected = Optional.empty();
            if (map.containsKey("EXPORT_REPORT_NAMES") && map.get("EXPORT_REPORT_NAMES") != null) {
               ArrayList<String> exportReportNames = (ArrayList<String>)map.get("EXPORT_REPORT_NAMES");
               fileNamesToBeSelected = Optional.of(exportReportNames);
            }

            Optional<List<String>> filesNamesToBeExcluded = Optional.of(Collections.singletonList("adssp-reports.zip"));
            isMaxSizeExceeded = this.attachSelectedFilesInDirectoryToMimeMultipart(
               mpMixed, fileStorageDirectory, fileNamesToBeSelected, filesNamesToBeExcluded, maxFileSize
            );
         } else if (attachmentType.equalsIgnoreCase("ZIP")) {
            String reportsZipFileName = "adssp-reports.zip";
            String attachmentFileName = "REPORTS.zip";
            isMaxSizeExceeded = this.attachZipFileToMimeMultipart(mpMixed, fileStorageDirectory, reportsZipFileName, attachmentFileName, maxFileSize);
         }
      }

      if (isMaxSizeExceeded) {
         messageBodyPart = new MimeBodyPart();
         messageBodyPart.setContent(rb.getString("adssp.reports.admin_mail.size_error_content"), contentType);
         mpMixed.addBodyPart(messageBodyPart);
      }

      if (map.get("MAIL_ATT_PATH") != null) {
         String attDir = (String)map.get("MAIL_ATT_PATH");
         if (!attDir.equals("-")) {
            this.attachAllFilesInDirectoryToMimeMultipart(mpMixed, attDir);
         }
      }

      return mpMixed;
   }

   private void attachAllFilesInDirectoryToMimeMultipart(Multipart multipart, String fileStorageLocation) throws UnsupportedEncodingException, MessagingException {
      File fileStorageDirectory = new File(fileStorageLocation);
      File[] filesList = fileStorageDirectory.listFiles();
      if (filesList != null) {
         for (File file : filesList) {
            String attachName = file.getName();
            attachName = MimeUtility.encodeText(attachName, "UTF-8", "B");
            BodyPart messageBodyPart = new MimeBodyPart();
            FileDataSource source = new FileDataSource(file);
            messageBodyPart.setDataHandler(new DataHandler(source));
            messageBodyPart.setFileName(attachName);
            multipart.addBodyPart(messageBodyPart);
         }
      }
   }

   private boolean attachZipFileToMimeMultipart(
      Multipart multipart, String fileStorageLocation, String zipFileName, String attachmentFileName, long maxFileSize
   ) throws IOException, MessagingException {
      String localFile = fileStorageLocation + File.separator + zipFileName;
      long fileSize = Files.size(Paths.get(localFile)) / 1000L;
      boolean isMaxSizeExceed = fileSize > maxFileSize;
      if (!isMaxSizeExceed) {
         BodyPart messageBodyPart = new MimeBodyPart();
         FileDataSource source = new FileDataSource(localFile);
         messageBodyPart.setDataHandler(new DataHandler(source));
         messageBodyPart.setFileName(attachmentFileName);
         multipart.addBodyPart(messageBodyPart);
      }

      return isMaxSizeExceed;
   }

   private boolean attachSelectedFilesInDirectoryToMimeMultipart(
      Multipart multipart,
      String fileStorageLocation,
      Optional<List<String>> fileNamesToBeSelected,
      Optional<List<String>> fileNamesToBeExcluded,
      long maxFileSize
   ) throws MessagingException {
      File fileStorageDirectory = new File(fileStorageLocation);
      long fileStorageDirectorySize = FileUtils.sizeOfDirectory(fileStorageDirectory) / 1000L;
      boolean isMaxSizeExceed = fileStorageDirectorySize > maxFileSize;
      if (!isMaxSizeExceed) {
         File[] storageDirectoryFilesList = fileStorageDirectory.listFiles();
         AdventNetResourceBundle rbEng = ResourceBundleMgr.getInstance().getBundle(Locale.ENGLISH);
         if (storageDirectoryFilesList != null) {
            for (File storageDirectoryFile : storageDirectoryFilesList) {
               boolean shouldAttachFile = false;
               String storageDirectoryFileName = storageDirectoryFile.getName();
               if (fileNamesToBeSelected.isPresent()) {
                  for (String fileNameToBeSelected : fileNamesToBeSelected.get()) {
                     fileNameToBeSelected = rbEng.getString(fileNameToBeSelected);
                     sendMailAPILogger.log(Level.INFO, "File selected for mail attachment::" + fileNameToBeSelected);
                     if (storageDirectoryFileName.contains(fileNameToBeSelected)) {
                        shouldAttachFile = true;
                     }
                  }
               } else {
                  shouldAttachFile = true;
               }

               if (fileNamesToBeExcluded.isPresent()) {
                  for (String fileNameToBeExcluded : fileNamesToBeExcluded.get()) {
                     if (storageDirectoryFileName.equalsIgnoreCase(fileNameToBeExcluded)) {
                        shouldAttachFile = false;
                     }
                  }
               }

               if (shouldAttachFile) {
                  BodyPart messageBodyPart = new MimeBodyPart();
                  FileDataSource source = new FileDataSource(storageDirectoryFile);
                  messageBodyPart.setDataHandler(new DataHandler(source));
                  messageBodyPart.setFileName(storageDirectoryFileName);
                  multipart.addBodyPart(messageBodyPart);
               }
            }
         }
      }

      return isMaxSizeExceed;
   }

   private void attachImageFilesToMimeMultipart(Multipart multipart, String imageStorageLocation, JSONArray imageFileArray) throws MessagingException {
      File imageStorageDirectory = new File(imageStorageLocation);
      File[] imageStorageDirectoryFilesList = imageStorageDirectory.listFiles();
      if (imageStorageDirectoryFilesList != null) {
         for (int j = 0; j < imageFileArray.length(); j++) {
            JSONObject fileObj = (JSONObject)imageFileArray.get(j);
            String attachType = fileObj.has("ATTACHMENT_TYPE") ? fileObj.optString("ATTACHMENT_TYPE", null) : null;
            String serverFileName = fileObj.optString("SERVER_FILE_NAME", null);
            if ("IMAGE".equalsIgnoreCase(attachType)) {
               for (File file : imageStorageDirectoryFilesList) {
                  String attachName = file.getName();
                  if (attachName.equalsIgnoreCase(serverFileName)) {
                     BodyPart messageBodyPart = new MimeBodyPart();
                     FileDataSource source = new FileDataSource(file);
                     messageBodyPart.setDataHandler(new DataHandler(source));
                     String subtype = FilenameUtils.getExtension(attachName);
                     messageBodyPart.addHeader("Content-Disposition", "inline;filename=" + attachName);
                     messageBodyPart.addHeader("Content-Type", "image/" + subtype);
                     messageBodyPart.addHeader("Content-ID", "<" + serverFileName + ">");
                     multipart.addBodyPart(messageBodyPart);
                  }
               }
            }
         }
      }
   }

   private JSONArray setImageContentToMimeMessage(Message mimeMessage, String messageContent, String messageContentType, String imgContent) throws MessagingException {
      JSONArray imageFileArray = new JSONArray();
      String pattern1 = "src=\"" + imgContent + "/";
      String pattern2 = "\"";
      Pattern p = Pattern.compile(Pattern.quote(pattern1) + "(.*?)" + Pattern.quote(pattern2));
      Matcher m = p.matcher(messageContent);

      while (m.find()) {
         String replaceContent = "\"" + imgContent + "/" + m.group(1) + pattern2;
         String replaceWith = "\"cid:" + m.group(1) + "\"";
         if (messageContent.contains(replaceContent)) {
            messageContent = messageContent.replace(replaceContent, replaceWith);
            JSONObject imgFiles = new JSONObject();
            imgFiles.put("SERVER_FILE_NAME", m.group(1));
            imgFiles.put("ATTACHMENT_TYPE", "IMAGE");
            imageFileArray.put(imgFiles);
         }
      }

      mimeMessage.setContent(messageContent, messageContentType);
      return imageFileArray;
   }

   private void setSendMailAuditProps(Hashtable<String, Object> auditProps, HashMap map) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      if (map.get("DOMAIN_NAME") != null) {
         auditProps.put("DOMAIN_NAME", (String)map.get("DOMAIN_NAME"));
         auditProps.put("MAIL_SENT_TIME", (Long)map.get("MAIL_SENT_TIME"));
      }

      if (map.containsKey("DOMAIN_LIST")) {
         auditProps.put("DOMAIN_LIST", (String)map.get("DOMAIN_LIST"));
      } else {
         auditProps.put("DOMAIN_LIST", "");
      }

      if (map.get("NOTIFICATION_TYPE") != null && map.get("ACTION_NAME") != null && map.get("NAME") != null) {
         auditProps.put("NOTIFICATION_TYPE", (String)map.get("NOTIFICATION_TYPE"));
         auditProps.put("NAME", (String)map.get("NAME"));
         String actionName = (String)map.get("ACTION_NAME");
         auditProps.put("ACTION_NAME", actionName);
         String mailToAdminOrManagerActionName = "adssp.reports.audit_report.notification_delivery_report.mail_to_admin";
         if (actionName.equalsIgnoreCase(mailToAdminOrManagerActionName)) {
            auditProps.put("MAIL_SUBJECT", rb.getString((String)map.get("MAIL_SUBJECT")));
            auditProps.put("MAIL_CONTENT", rb.getString((String)map.get("MAIL_CONTENT")));
         }
      }
   }

   private InternetAddress[] toInternetAddressArray(String[] addresses) throws AddressException {
      InternetAddress[] internetAddresses = new InternetAddress[addresses.length];

      for (int i = 0; i < addresses.length; i++) {
         internetAddresses[i] = new InternetAddress(addresses[i].trim());
      }

      return internetAddresses;
   }

   private String handleSendFailedException(Exception mex, Hashtable auditProps) {
      sendMailAPILogger.log(Level.INFO, "The Error occurs in the SendFailedException.");
      Exception ex = mex;
      boolean resend = false;
      String errorCode = null;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      do {
         if (!(ex instanceof SendFailedException)) {
            if (ex instanceof IOException) {
               auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_network_failure") + " : [" + ex.getMessage() + "]");
               sendMailAPILogger.log(Level.INFO, "Network Failure or Mail Server Down " + ex.getMessage());
               if (!resend) {
                  sendMailAPILogger.log(Level.INFO, "Resending in Network Failure ");
                  resend = true;
               }
            } else if (ex instanceof AuthenticationFailedException) {
               String errorMessage = "adssp.admin.server_settings.mail.username_pwd";
               if (ex.getMessage().contains("basic authentication is disabled")) {
                  errorMessage = "adssp.admin.server_settings.mail.basic_auth_disable";
               }

               if (ex.getMessage().contains("SmtpClientAuthentication is disabled for the Mailbox")) {
                  errorMessage = "adssp.admin.server_settings.mail.smtp_authentication_disabled";
               }

               auditProps.put("STATUS", rb.getString(errorMessage));
               sendMailAPILogger.log(Level.INFO, "Authentication Failed : " + ex.getMessage());
            } else if (ex instanceof MessagingException) {
               Throwable cause = ex.getCause();
               if (cause != null
                  && cause.getMessage() != null
                  && cause.getMessage()
                     .contains("sun.security.provider.certpath.SunCertPathBuilderException: unable to find valid certification path to requested target")) {
                  auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.not_trusted_smtp_cert"));
               } else if (cause != null && cause.getMessage() != null && cause.getMessage().contains("Connection timed out: connect")) {
                  auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.server_or_port_not_smtp"));
               } else if (cause == null || !(cause instanceof SSLHandshakeException) && !(cause instanceof SSLException)) {
                  if (cause != null && cause instanceof SocketTimeoutException) {
                     auditProps.put("STATUS", rb.getString("adssp.admin.mailserver.sockettimeout"));
                  } else if (cause != null && cause instanceof UnknownHostException) {
                     auditProps.put("STATUS", cause.getMessage());
                     errorCode = "Unknown SMTP host";
                  } else if (cause != null && cause instanceof ConnectException && cause.getMessage().contains("Connection refused: connect")) {
                     auditProps.put("STATUS", cause.getMessage());
                     errorCode = "Connection refused: connect";
                  } else if (ex.getMessage() != null && ex.getMessage().contains("Could not connect to SMTP host")) {
                     String expMsg = rb.getString("adssp.reports.ste_delivery_rep_could_not_connect_smtp_host");
                     auditProps.put("STATUS", expMsg);
                     sendMailAPILogger.log(Level.INFO, "The exception is :" + ex.getMessage());
                  } else if (ex.getMessage() != null && ex.getMessage().toLowerCase().contains("response: -1")) {
                     auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.server_or_port_not_smtp"));
                  } else if (cause != null) {
                     auditProps.put("STATUS", cause.getMessage());
                     sendMailAPILogger.log(Level.INFO, "The exception is :" + ex.getMessage());
                  } else {
                     auditProps.put("STATUS", ex.getMessage() != null ? ex.getMessage() : rb.getString("adssp.admin.server_settings.unknown_exception"));
                     sendMailAPILogger.log(Level.INFO, "The exception is :" + auditProps.get("STATUS"));
                  }
               } else {
                  auditProps.put("STATUS", rb.getString("adssp.admin.mailserver.sslhandshakeerror"));
               }
            } else if (ex instanceof IllegalArgumentException && ex.getMessage().indexOf("port out of range") != -1) {
               sendMailAPILogger.log(Level.INFO, "The exception is IllegalArgumentException:" + ex.getMessage());
               errorCode = "Port out of range";
            } else {
               auditProps.put("STATUS", ex.getMessage() != null ? ex.getMessage() : rb.getString("adssp.admin.server_settings.unknown_exception"));
               sendMailAPILogger.log(Level.INFO, "The exception is :" + auditProps.get("STATUS"));
            }
            break;
         }

         new StringBuffer();
         SendFailedException sfex = (SendFailedException)ex;
         Address[] invalid = sfex.getInvalidAddresses();
         if (invalid != null) {
            auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_invalid_email_id"));
            sendMailAPILogger.log(Level.INFO, "InvalidAddresses :: " + invalid);
            break;
         }

         Address[] validUnsent = sfex.getValidUnsentAddresses();
         if (validUnsent != null) {
            sendMailAPILogger.log(Level.INFO, "ValidUnsentAddresses :: " + validUnsent);
            if (!resend && validUnsent.length > 0) {
               sendMailAPILogger.log(Level.INFO, "Resending in Valid Unsent Address");
               resend = true;
            }
         }

         Address[] validSent = sfex.getValidSentAddresses();
         if (validSent != null) {
            sendMailAPILogger.log(Level.INFO, "ValidSentAddresses :: " + validSent);
         }

         if (validUnsent == null && validSent == null && invalid == null && sfex.getMessage().indexOf("Could not connect to SMTP host") != -1) {
            auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_could_not_connect_smtp_host"));
            if (!resend) {
               sendMailAPILogger.log(Level.INFO, "Resending in Could not connect to SMTP host ");
               resend = true;
            }

            sendMailAPILogger.log(Level.INFO, "Could not connect to SMTP host error occurs");
            break;
         }

         if (ex.getMessage().contains("Unknown SMTP host")) {
            auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_network_failure"));
            sendMailAPILogger.log(Level.INFO, "Network Failure or Mail Server Down " + ex.getMessage());
            if (!resend) {
               sendMailAPILogger.log(Level.INFO, "Resending in Network Failure ");
               resend = true;
            }
            break;
         }

         if (ex.getMessage().contains("AuthenticationFailedException")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.productsettings.serversettings.wrong_authentication"));
            sendMailAPILogger.log(Level.INFO, "Authentication given is mismatch with mail server " + ex.getMessage());
            break;
         }

         if (ex.getMessage().contains("Unrecognized SSL message")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.productsettings.serversettings.secure_connection"));
            sendMailAPILogger.log(Level.INFO, "Secure Connection enabled" + ex.getMessage());
            break;
         }

         if (ex.getMessage().contains("Invalid domain name")) {
            auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_invalid_domain_name"));
            sendMailAPILogger.log(Level.INFO, "Sending mail failed : " + ex.getMessage());
            break;
         }

         if (ex.getMessage().contains("Must issue a STARTTLS command first")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.mail.start_tls"));
            sendMailAPILogger.log(Level.INFO, "Must issue a STARTTLS command first : " + ex.getMessage());
            break;
         }

         if (ex.getMessage().contains("recv failed")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.mail.connection_reset"));
            sendMailAPILogger.log(Level.INFO, "::Connection Reset By Peer::" + ex.getMessage());
            break;
         }

         if (ex.getMessage().contains("SendAsDenied")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.mail.send_as_denied"));
            sendMailAPILogger.log(Level.INFO, "Sending mail from address failed: : " + ex.getMessage());
            break;
         }

         if (ex.getMessage() != null) {
            auditProps.put("STATUS", ex.getMessage());
            sendMailAPILogger.log(Level.INFO, "Unknown exception occured : " + ex.getMessage());
            break;
         }
      } while (ex != null);

      return errorCode != null ? errorCode : (String)auditProps.get("STATUS");
   }

   public String sendNotification(String domainName, Properties mailConfig, String subject, String mailText, ArrayList mailID) {
      String message = "Successfully mail sent !";

      try {
         SendMailAPI.MailAction mail = new SendMailAPI.MailAction(mailID, mailConfig, subject, mailText, domainName, message);
         mail.start();
      } catch (Exception var8) {
         var8.printStackTrace();
         message = var8.getMessage();
      }

      return message;
   }

   public static String getFormatValue(String message, String name) {
      int prevIndex = 0;
      int index = message.indexOf("%");
      int length = message.length();
      StringBuffer value = new StringBuffer();

      while (index != -1) {
         int nextIndex = message.indexOf("%", index + 1);
         String prevStr = message.substring(prevIndex, index);
         prevStr = prevStr.replaceAll("\"", "");
         value.append(prevStr);
         if (nextIndex != -1) {
            String noOfLetters = "";
            if (length > nextIndex + 1 && Character.isDigit(message.charAt(nextIndex + 1))) {
               noOfLetters = new Character(message.charAt(nextIndex + 1)).toString();
               if (length > nextIndex + 2 && Character.isDigit(message.charAt(nextIndex + 2))) {
                  noOfLetters = noOfLetters + new Character(message.charAt(nextIndex + 2)).toString();
               }
            }

            String toBeReplaced = message.substring(index + 1, nextIndex);
            String str = null;
            if (str != null) {
               if (!noOfLetters.equals("")) {
                  int letters = Integer.parseInt(noOfLetters);
                  if (str.length() >= letters) {
                     value.append(str.substring(0, letters));
                  } else {
                     value.append(str);
                  }
               } else {
                  value.append(str);
               }

               nextIndex += noOfLetters.length();
            } else if (toBeReplaced.equals("user")) {
               value.append(name);
            } else {
               value.append(message.substring(index, nextIndex + 1));
            }

            prevIndex = nextIndex + 1;
            index = message.indexOf("%", nextIndex + 1);
         } else {
            prevIndex = index;
            index = nextIndex;
         }
      }

      String lastStr = message.substring(prevIndex).replaceAll("\"", "");
      value.append(lastStr);
      String s = value.toString();
      int index1 = s.indexOf("%");
      if (index1 > 0) {
         int lastIndex1 = s.lastIndexOf("%", index1 + 1);
         if (lastIndex1 > 0) {
            s = getFormatValue(s, name);
         }
      }

      return s;
   }

   public static boolean isZohoCorpDomain(String domainName) {
      boolean isZohoCorp = domainName.equalsIgnoreCase("zohocorp") || domainName.equalsIgnoreCase("csez.zohocorpin.com");
      if (isZohoCorp) {
         boolean isDevMode = Boolean.valueOf(ADSMPersUtil.getSyMParameter("DEVELOPMENT_MODE"));
         if (isDevMode) {
            sendMailAPILogger.log(Level.INFO, "Scheduler is restricted for Zohocorp domain");
            return true;
         }
      }

      return false;
   }

   public class MailAction extends Thread {
      private ArrayList mailList = null;
      private Properties mailConfig = null;
      private String subject = null;
      private String messageText = null;
      private String domainName = null;
      private String message = "";
      private String subj = "";

      public MailAction(ArrayList list, Properties mailConfig, String subj, String body, String domainName, String message) {
         this.mailList = list;
         this.mailConfig = mailConfig;
         this.subject = subj;
         this.subj = subj;
         this.messageText = body;
         this.message = body;
         this.domainName = domainName;
      }

      public void addAuditList(
         Hashtable updateStatus,
         String notificationType,
         String status,
         String domainName,
         Long smsSentTime,
         String actionName,
         String samAccountName,
         String objectGUID,
         String scheduleName,
         Object sentTo
      ) {
         if (status.equals("adssp.common.text.mail_sent_success")) {
            status = "adssp.common.text.success";
         }

         Hashtable mailAuditProps = updateStatus.getOrDefault(objectGUID, new Hashtable());
         mailAuditProps.put("NOTIFICATION_TYPE", notificationType);
         mailAuditProps.put("STATUS", status);
         mailAuditProps.put("DOMAIN_NAME", domainName);
         mailAuditProps.put("DELIVERED_TIME", System.currentTimeMillis());
         mailAuditProps.put("MAIL_SENT_TIME", smsSentTime);
         mailAuditProps.put("ACTION_NAME", actionName);
         mailAuditProps.put("NAME", samAccountName);
         mailAuditProps.put("SCHEDULE_NAME", scheduleName);
         mailAuditProps.put("NOTIFICATION_SENT_TO", sentTo);
         updateStatus.put(objectGUID, mailAuditProps);
      }

      @Override
      public void run() {
         Hashtable updateStatus = new Hashtable();
         int idsLen = this.mailList.size();
         Properties mailServerProp = ADSMPersUtil.getMailServerSettings();
         String accessURL = AdminHandler.getAccessURL();
         Long mailSentTime = System.currentTimeMillis();

         for (int i = 0; i < idsLen; i++) {
            try {
               this.messageText = this.message;
               this.subject = this.subj;
               Properties p = (Properties)this.mailList.get(i);
               ArrayList mailIds = (ArrayList)p.get("contact") != null ? (ArrayList)p.get("contact") : new ArrayList();
               ArrayList secMailIds = (ArrayList)p.get("secContact") != null ? (ArrayList)p.get("secContact") : new ArrayList();
               String name = (String)p.get("name");
               String samAccountName = (String)p.get("samAccountName");
               if (samAccountName == null) {
                  samAccountName = name;
               }

               String objectGUID = (String)p.get("objectGUID");
               String notifyType = (String)p.get("notifyType");
               String actionName = (String)p.get("actionName");
               String scheduleName = (String)p.getOrDefault("scheduleName", "");
               HashMap map = new HashMap();
               Boolean notifyAll = "true".equals(ADSMPersUtil.getSyMParameter("NOTIFY_SECONDARY"));
               Boolean isEnrollmentNoti = "adssp.reports.audit_report.notification_delivery_report.mail".equalsIgnoreCase(notifyType);
               String tempStatus = "";
               Hashtable keyPairValue = new Hashtable();
               keyPairValue.put("userName", (String)p.get("name"));
               keyPairValue.put("accessURL", accessURL);
               if (!objectGUID.equals("")) {
                  this.messageText = FormatUtil.getNameFormats(this.domainName, this.messageText, objectGUID, "objectGUID", keyPairValue);
                  this.subject = FormatUtil.getNameFormats(this.domainName, this.subject, objectGUID, "objectGUID", keyPairValue);
               } else {
                  objectGUID = name;
                  this.messageText = FormatUtil.getNameFormats(this.domainName, this.messageText, keyPairValue);
                  this.subject = FormatUtil.getNameFormats(this.domainName, this.subject, keyPairValue);
               }

               map.put("MAIL_SERVER", (String)this.mailConfig.get("MAIL_SERVER"));
               map.put("FROM_ADDRESS", (String)this.mailConfig.get("FROM_ADDRESS"));
               map.put("MAIL_SUBJECT", this.subject);
               map.put("MAIL_CONTENT", this.messageText);
               map.put("SMTP_PORT", (String)this.mailConfig.get("SMTP_PORT"));
               map.put("MAIL_SERVER_USER", (String)this.mailConfig.get("MAIL_SERVER_USER"));
               map.put("MAIL_SERVER_PWD", (String)this.mailConfig.get("MAIL_SERVER_PWD"));
               map.put("DOMAIN_NAME", this.domainName);
               map.put("OBJECT_GUID", objectGUID);
               map.put("NAME", samAccountName);
               map.put("MAIL_SENT_TIME", System.currentTimeMillis());
               map.put("NOTIFICATION_TYPE", notifyType);
               map.put("ACTION_NAME", actionName);
               JSONObject sentToObject = new JSONObject();
               if (this.mailConfig.getProperty("IMG_ATTACHMENT") != null) {
                  map.put("IMG_CONTENT", this.mailConfig.get("IMG_CONTENT") != null ? this.mailConfig.getProperty("IMG_CONTENT") : "../image_links");
                  map.put(
                     "IMG_DIRECTORY_PATH",
                     this.mailConfig.get("IMG_DIRECTORY_PATH") != null
                        ? this.mailConfig.getProperty("IMG_DIRECTORY_PATH")
                        : SendMailAPI.DEFAULT_MAIL_IMAGE_STORAGE_LOCATION
                  );
                  map.put("ATTACHMENT_TYPE", "IMAGE");
               }

               new ArrayList();
               boolean invalidEmail = true;

               for (int j = 0; j < mailIds.size(); j++) {
                  String email = (String)mailIds.get(j);
                  if (StringUtil.isValidEmailID(email)) {
                     invalidEmail = false;
                     String[] toAddr = new String[]{email};
                     map.put("MAIL_IDS", toAddr);
                     String responseMsg = SendMailAPI.this.sendMail(map, updateStatus, mailServerProp);
                     AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, responseMsg, email);
                     this.addAuditList(
                        updateStatus,
                        notifyType,
                        responseMsg,
                        this.domainName,
                        mailSentTime,
                        actionName,
                        samAccountName,
                        objectGUID,
                        scheduleName,
                        sentToObject
                     );
                     if (responseMsg.equals("adssp.common.text.mail_sent_success")) {
                        tempStatus = "adssp.common.text.success";
                        if (!notifyAll || !isEnrollmentNoti) {
                           break;
                        }
                     }
                  }
               }

               for (int jx = 0; jx < secMailIds.size() && notifyAll && isEnrollmentNoti; jx++) {
                  String email = (String)secMailIds.get(jx);
                  if (StringUtil.isValidEmailID(email)) {
                     invalidEmail = false;
                     String[] toAddr = new String[]{email};
                     map.put("MAIL_IDS", toAddr);
                     String responseMsg = SendMailAPI.this.sendMail(map, updateStatus, mailServerProp);
                     AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, responseMsg, email);
                     this.addAuditList(
                        updateStatus,
                        notifyType,
                        responseMsg,
                        this.domainName,
                        mailSentTime,
                        actionName,
                        samAccountName,
                        objectGUID,
                        scheduleName,
                        sentToObject
                     );
                     if (responseMsg.equals("adssp.common.text.mail_sent_success")) {
                        tempStatus = "adssp.common.text.success";
                     }
                  }
               }

               if (!"".equalsIgnoreCase(tempStatus)) {
                  Hashtable mailAuditProps = (Hashtable)updateStatus.get(objectGUID);
                  mailAuditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
                  mailAuditProps.put("NOTIFICATION_SENT_TO", sentToObject);
                  mailAuditProps.put("SCHEDULE_NAME", scheduleName);
                  mailAuditProps.put("STATUS", tempStatus);
               } else if (invalidEmail) {
                  Hashtable mailAuditProps = updateStatus.getOrDefault(objectGUID, new Hashtable());
                  mailAuditProps.put("DOMAIN_NAME", (String)map.get("DOMAIN_NAME"));
                  mailAuditProps.put("MAIL_SENT_TIME", (Long)map.get("MAIL_SENT_TIME"));
                  mailAuditProps.put("NAME", (String)map.get("NAME"));
                  mailAuditProps.put("ACTION_NAME", (String)map.get("ACTION_NAME"));
                  mailAuditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
                  mailAuditProps.put("NOTIFICATION_SENT_TO", sentToObject);
                  mailAuditProps.put("SCHEDULE_NAME", scheduleName);
                  mailAuditProps.put("STATUS", "adssp.reports.delivery_rep_invalid_email_id");
                  updateStatus.put(objectGUID, mailAuditProps);
               }
            } catch (Exception var28) {
               var28.printStackTrace();
            }
         }

         AuditAPI.getInstance();
         AuditAPI.addNotificationAuditLogs(updateStatus);
      }
   }

   private static class SMTPAuthenticator extends Authenticator {
      private String userName = null;
      private String password = null;

      public SMTPAuthenticator(String userName, String password) {
         this.userName = userName;
         this.password = password;
      }

      public PasswordAuthentication getPasswordAuthentication() {
         return this.userName != null && this.password != null ? new PasswordAuthentication(this.userName, this.password) : null;
      }
   }
}
