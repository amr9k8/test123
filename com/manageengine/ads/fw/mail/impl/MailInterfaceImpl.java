package com.manageengine.ads.fw.mail.impl;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.mail.MailException;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.mail.MailInterface;
import com.manageengine.ads.fw.oauth.OAuthGrant;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.token.TokenRequest;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import com.manageengine.ads.fw.onpremise.alarm.DownTimeAlarm;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.module.ModuleChangeListener;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.Address;
import javax.mail.AuthenticationFailedException;
import javax.mail.Authenticator;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.SendFailedException;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.MimeMessage;
import org.json.JSONArray;
import org.json.JSONObject;

public class MailInterfaceImpl implements MailInterface {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static Transport bulkMailTransport;
   private static Session bulkMailsession;
   private static JSONObject bulkMailserverProps = null;
   private static int bulkMailretryCount = 0;
   private static int retryCounter = 0;

   @Override
   public void sendMail(JSONObject mailProps, JSONObject serverProps, ADSResourceBundle rb, boolean... throwRawException) throws Exception {
      try {
         String mailAuthenUser = serverProps.optString("USER_NAME", "");
         String mailAuthenPwd = serverProps.optString("PASSWORD", "");
         boolean isModerAuth = serverProps.optBoolean("IS_MODERN_SMTP_AUTH");
         String fromAddress = mailProps.optString("FROM_MAIL_ID", serverProps.optString("FROM_MAIL_ID", null));
         String toAddress = mailProps.optString("TO_ADDRESSES", serverProps.optString("ADMIN_MAIL_ID", null));
         if (MailHandler.checkZohoDomain(toAddress, fromAddress)) {
            out.log(Level.INFO, "zohocorp exists among domain names");
            throw new SendFailedException("ads.admin.mail_properties.mail_props_excep.contains_zohocorp");
         } else {
            Session session = null;
            boolean authRequired = false;
            Properties properties = this.getMailProperties(serverProps, false);
            if (isModerAuth) {
               try {
                  String authToken = this.getSMTPAuthToken(serverProps);
                  if (authToken != null) {
                     mailAuthenPwd = authToken;
                  }
               } catch (Exception var14) {
                  out.log(Level.SEVERE, "Unable to get SMTPOAuthToken....  ", (Throwable)var14);
               }
            }

            if (Boolean.valueOf(properties.getProperty("mail.smtp.auth"))) {
               authRequired = true;
            }

            if (authRequired) {
               Authenticator auth = new MailInterfaceImpl.SMTPAuthenticator(mailAuthenUser, mailAuthenPwd);
               session = Session.getInstance(properties, auth);
            } else {
               session = Session.getInstance(properties);
            }

            session.setDebug(Boolean.parseBoolean(ObjectFactory.getServiceProperty("ads.mail.session.debug.value", "false")));
            MimeMessage mess = MailHandler.getMimeMessage(mailProps, serverProps, session);
            Thread.currentThread().setContextClassLoader(mess.getClass().getClassLoader());
            Transport.send(mess);
         }
      } catch (Exception var15) {
         if (var15 instanceof AuthenticationFailedException && serverProps.optBoolean("IS_MODERN_SMTP_AUTH") && !serverProps.has("TOKENS")) {
            CommonUtil.setProductParamValue("IS_MAIL_NOTIFICATION_FAILED", "true");
         }

         if (throwRawException.length != 0 && throwRawException[0]) {
            throw var15;
         } else {
            out.log(Level.INFO, " ", (Throwable)var15);
            String exception = MailException.handleMailExceptions(var15, rb);
            throw new Exception(exception);
         }
      }
   }

   private String getSMTPAuthToken(JSONObject serverProps) throws Exception {
      Token token;
      if (serverProps.has("TOKENS")) {
         token = new Token(serverProps.getJSONObject("TOKENS"));
      } else {
         token = OAuthUtil.getTokenUsingCredentialId(serverProps.getLong("AUTH_CREDENTIAL_ID"));
      }

      if (!token.isValid()) {
         out.log(Level.INFO, "Access Token has expired. Initiating Refresh Access Token");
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

   @Override
   public void setMailServerSettings(JSONObject mailsetting, boolean... flags) throws Exception {
      try {
         DataObject dO = CommonUtil.getPersistence(flags).get("ADSMailSettings", (Criteria)null);
         Row row = !dO.isEmpty() ? dO.getFirstRow("ADSMailSettings") : new Row("ADSMailSettings");
         Long credIdToBeDeleted = row.get("AUTH_CREDENTIAL_ID") != null ? (Long)row.get("AUTH_CREDENTIAL_ID") : null;
         if (!mailsetting.has("MAIL_SETTING_TYPE")) {
            mailsetting.put("MAIL_SETTING_TYPE", "SMTP");
            mailsetting.put("IS_MODERN_SMTP_AUTH", false);
         }

         if (mailsetting.optString("MAIL_SETTING_TYPE").equals("API") || mailsetting.optBoolean("IS_MODERN_SMTP_AUTH")) {
            JSONObject credObject = mailsetting.get("CREDENTIAL") instanceof JSONObject
               ? mailsetting.getJSONObject("CREDENTIAL")
               : new JSONObject(mailsetting.getString("CREDENTIAL"));
            if (mailsetting.optString("MAIL_SETTING_TYPE").equals("API") && mailsetting.getString("MAIL_PROVIDER").equals("Exchange Online")) {
               credObject.getJSONObject("CREDENTIAL_JSON").put("OAUTH_FLOW", 1);
            }

            BaseCredential baseCredential = CredentialHandler.getCustomCredential(credObject);
            CredentialHandler.createNewCredentialEntry(baseCredential);
            mailsetting.put("AUTH_CREDENTIAL_ID", baseCredential.getAuthCredentialId());
            if (mailsetting.optBoolean("IS_MODERN_SMTP_AUTH")) {
               JSONObject tokens = mailsetting.get("TOKENS") instanceof JSONObject
                  ? mailsetting.getJSONObject("TOKENS")
                  : new JSONObject(mailsetting.getString("TOKENS"));
               Token token = new Token(tokens);
               OAuthUtil.storeToken(token, baseCredential.getAuthCredentialId());
            }
         }

         for (String col : row.getColumns()) {
            if (mailsetting.has(col)) {
               if (!mailsetting.optString(col).equalsIgnoreCase("") && !mailsetting.optString(col).equals("null")) {
                  row.set(col, MetaDataUtil.convert(mailsetting.optString(col, null), row.getColumnType(col)));
               } else {
                  row.set(col, null);
               }
            } else if (!col.equals("UNIQUE_ID") && !col.equals("ENABLE_HTML_FORMAT")) {
               row.set(col, null);
            }
         }

         if (!dO.isEmpty()) {
            dO.updateRow(row);
            CommonUtil.getPersistence(flags).update(dO);
         } else {
            dO.addRow(row);
            CommonUtil.getPersistence(flags).add(dO);
         }

         if (mailsetting.optBoolean("IS_TLS_VERSION_ENABLED", false)) {
            JSONArray tlsVersions = mailsetting.optJSONArray("CONNECTION_SECURITY_VERSIONS");
            if (tlsVersions != null) {
               Long mailID = (Long)row.get("UNIQUE_ID");
               DataObject data = CommonUtil.getPersistence()
                  .get(
                     "ADSMailSettingsVsConnectionSecurityVersions",
                     new Criteria(Column.getColumn("ADSMailSettingsVsConnectionSecurityVersions", "MAIL_SETTINGS_ID"), mailID, 0)
                  );

               for (int i = 0; i < tlsVersions.length(); i++) {
                  JSONObject tls = tlsVersions.getJSONObject(i);
                  Long tlsId = tls.getLong("ID");
                  Row versionRow = data.getRow(
                     "ADSMailSettingsVsConnectionSecurityVersions",
                     new Criteria(Column.getColumn("ADSMailSettingsVsConnectionSecurityVersions", "VERSION_ID"), tlsId, 0)
                  );
                  boolean isEnabled = tls.getBoolean("IS_ENABLED");
                  if (isEnabled) {
                     if (versionRow == null) {
                        versionRow = new Row("ADSMailSettingsVsConnectionSecurityVersions");
                        versionRow.set("MAIL_SETTINGS_ID", mailID);
                        versionRow.set("VERSION_ID", tlsId);
                        data.addRow(versionRow);
                     }
                  } else if (versionRow != null) {
                     data.deleteRow(versionRow);
                  }
               }

               CommonUtil.getPersistence(flags).update(data);
               System.setProperty("mail.smtp.ssl.protocols", mailsetting.getString("TLS_PROTOCOLS"));
            }
         }

         if (credIdToBeDeleted != null) {
            CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSOAuthToken", "AUTH_CREDENTIAL_ID"), credIdToBeDeleted, 0));
            CredentialHandler.deleteCredential(credIdToBeDeleted);
         }

         ModuleChangeListener listener = ADSObjectBuilder.getInstance().getModuleChangeListenerImpl();
         listener.postUpdate("MAIL_SETTINGS_CONFIG", mailsetting);
      } catch (Exception var15) {
         out.log(Level.INFO, " ", (Throwable)var15);
         throw new Exception(var15);
      }
   }

   @Override
   public JSONObject getMailServerSettings() {
      JSONObject mailSettings = new JSONObject();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSMailSettings");
         tableList.add("ADSConnectionSecurity");
         List<String> optTableList = new ArrayList<>();
         optTableList.add("ADSConnectionSecurity");
         boolean isTlsFeatureEnabled = CommonUtil.getProductParamValue("ENABLE_MAIL_SETTINGS_TLS_VERSION_SELECTION", "false").equals("true");
         if (isTlsFeatureEnabled) {
            tableList.add("ADSMailSettingsVsConnectionSecurityVersions");
            optTableList.add("ADSMailSettingsVsConnectionSecurityVersions");
         }

         DataObject dO = CommonUtil.getPersistence().get(tableList, optTableList, (Criteria)null);
         if (!dO.isEmpty()) {
            if (dO.containsTable("ADSMailSettings")) {
               Row row = dO.getFirstRow("ADSMailSettings");

               for (String col : row.getColumns()) {
                  if (col.equals("ADDITIONAL_PARAMS") && row.get(col) != null) {
                     mailSettings.put("ADDITIONAL_PARAMS", new JSONObject((String)row.get(col)));
                  } else if (row.get(col) != null) {
                     mailSettings.put(col, row.get(col));
                  }
               }

               if (mailSettings.has("USER_NAME") && mailSettings.has("PASSWORD")) {
                  mailSettings.put("IS_AUTHENTICATION_REQUIRED", true);
               }
            }

            if (dO.containsTable("ADSConnectionSecurity")) {
               Row r = dO.getFirstRow("ADSConnectionSecurity");
               mailSettings.put("CONNECTION_SECURITY", r.get("NAME"));
            }

            if (mailSettings.getString("MAIL_SETTING_TYPE").equals("API") || mailSettings.optBoolean("IS_MODERN_SMTP_AUTH")) {
               mailSettings.put("CREDENTIAL", MailHandler.getCredentialJSON(mailSettings));
            }
         }

         mailSettings.put("CONNECTION_SECURITIES", MailHandler.getConnectionSecurity());
         if (isTlsFeatureEnabled) {
            MailHandler.getTLSVersions(dO, mailSettings);
         }

         mailSettings.put("IS_TLS_VERSION_ENABLED", isTlsFeatureEnabled);
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }

      return mailSettings;
   }

   @Override
   public void sendBulkMailMsg(JSONObject mailProps, JSONObject serverProps, boolean retrySendFailedException) throws Exception {
      try {
         String fromAddress = mailProps.optString("FROM_MAIL_ID", serverProps.optString("FROM_MAIL_ID", null));
         String toAddress = mailProps.optString("TO_ADDRESSES", "");
         if (MailHandler.checkZohoDomain(toAddress, fromAddress)) {
            out.log(Level.INFO, "zohocorp exists among domain names");
            throw new SendFailedException("ads.admin.mail_properties.mail_props_excep.contains_zohocorp");
         }

         boolean isChangeConnection = this.isConnectionChanged(serverProps);
         if (bulkMailTransport != null && bulkMailTransport.isConnected() && !isChangeConnection) {
            bulkMailretryCount = 0;
            MimeMessage mess = MailHandler.getMimeMessage(mailProps, serverProps, bulkMailsession);
            Thread.currentThread().setContextClassLoader(mess.getClass().getClassLoader());
            Transport.send(mess);
         } else if (bulkMailretryCount < 3) {
            if (!isChangeConnection) {
               bulkMailretryCount++;
            }

            if (bulkMailTransport != null) {
               bulkMailTransport.close();
               out.log(Level.INFO, "Close Bulk mail connection...");
            }

            this.createBulkMailMsgConnection(serverProps);
            this.sendBulkMailMsg(mailProps, serverProps, false);
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
         bulkMailretryCount = 0;
         if (retrySendFailedException
            && var8 instanceof SendFailedException
            && (((SendFailedException)var8).getValidSentAddresses() == null || ((SendFailedException)var8).getValidSentAddresses().length == 0)) {
            out.log(Level.INFO, "Close and create new Bulk mail connection...");
            if (bulkMailTransport != null) {
               bulkMailTransport.close();
            }

            this.createBulkMailMsgConnection(serverProps);
            this.sendBulkMailMsg(mailProps, serverProps, false);
            return;
         }

         String exception = MailException.handleMailExceptions(var8);
         throw new Exception(exception);
      }

      bulkMailretryCount = 0;
   }

   private boolean isConnectionChanged(JSONObject serverProps) throws Exception {
      String mailAuthenUser = serverProps.optString("USER_NAME", "");
      String mailAuthenPwd = serverProps.optString("PASSWORD", "");
      String securityType = serverProps.optString("CONNECTION_SECURITY", "");
      boolean isModerAuth = serverProps.optBoolean("IS_MODERN_SMTP_AUTH");
      if (isModerAuth) {
         String authToken = this.getSMTPAuthToken(serverProps);
         if (authToken != null) {
            mailAuthenPwd = authToken;
         }
      }

      boolean isChangeConnection = true;
      if (bulkMailserverProps != null) {
         String bulkMailAuthenUser = bulkMailserverProps.optString("USER_NAME", "");
         String bulkMailAuthenPwd = bulkMailserverProps.optString("PASSWORD", "");
         String bulkSecurityType = bulkMailserverProps.optString("CONNECTION_SECURITY", "");
         if (serverProps.optString("SERVER_NAME").equalsIgnoreCase(bulkMailserverProps.optString("SERVER_NAME", null))
            && serverProps.optString("PORT").equalsIgnoreCase(bulkMailserverProps.optString("PORT", null))
            && mailAuthenUser.equalsIgnoreCase(bulkMailAuthenUser)
            && securityType.equalsIgnoreCase(bulkSecurityType)
            && mailAuthenPwd.equalsIgnoreCase(bulkMailAuthenPwd)) {
            isChangeConnection = false;
         }
      }

      return isChangeConnection;
   }

   private synchronized void createBulkMailMsgConnection(JSONObject serverProps) throws Exception {
      try {
         String mailAuthenUser = serverProps.optString("USER_NAME", "");
         String mailAuthenPwd = serverProps.optString("PASSWORD", "");
         boolean isModerAuth = serverProps.optBoolean("IS_MODERN_SMTP_AUTH");
         boolean isChangeConnection = this.isConnectionChanged(serverProps);
         if (bulkMailTransport == null || !bulkMailTransport.isConnected() || isChangeConnection) {
            Properties properties = this.getMailProperties(serverProps, true);
            if (isModerAuth) {
               String authToken = this.getSMTPAuthToken(serverProps);
               if (authToken != null) {
                  mailAuthenPwd = authToken;
                  serverProps.put("PASSWORD", authToken);
               }
            }

            bulkMailsession = null;
            bulkMailserverProps = serverProps;
            boolean authRequired = false;
            if (Boolean.valueOf(properties.getProperty("mail.smtp.auth"))) {
               authRequired = true;
            }

            if (authRequired) {
               Authenticator auth = new MailInterfaceImpl.SMTPAuthenticator(mailAuthenUser, mailAuthenPwd);
               bulkMailsession = Session.getInstance(properties, auth);
            } else {
               bulkMailsession = Session.getInstance(properties);
            }

            bulkMailsession.setDebug(false);
            bulkMailTransport = bulkMailsession.getTransport("smtp");
            bulkMailTransport.connect();
            out.log(Level.INFO, "Create new Bulk mail connection...");
         }
      } catch (Exception var9) {
         out.log(Level.INFO, " ", (Throwable)var9);
         String exception = MailException.handleMailExceptions(var9);
         throw new Exception(exception);
      }
   }

   private Properties getMailProperties(JSONObject serverProps, boolean skipTimeout) {
      String mailServer = serverProps.optString("SERVER_NAME", null);
      String mailPort = serverProps.optString("PORT", null);
      String mailAuthenUser = serverProps.optString("USER_NAME", "");
      String mailAuthenPwd = serverProps.optString("PASSWORD", "");
      String securityType = serverProps.optString("CONNECTION_SECURITY", "");
      boolean isModerAuth = serverProps.optBoolean("IS_MODERN_SMTP_AUTH");
      String tlsVersions = serverProps.optString("TLS_PROTOCOLS", null);
      Properties systemProps = System.getProperties();
      Properties properties = (Properties)systemProps.clone();
      if (isModerAuth) {
         try {
            String authToken = this.getSMTPAuthToken(serverProps);
            if (authToken != null) {
               mailAuthenPwd = authToken;
               properties.put("mail.smtp.auth.mechanisms", "XOAUTH2");
            }
         } catch (Exception var13) {
            out.log(Level.SEVERE, "Unable to get SMTPOAuthToken....  ", (Throwable)var13);
         }
      }

      properties.put("mail.smtp.host", mailServer);
      properties.put("mail.smtp.port", mailPort);
      properties.put("mail.smtp.sendpartial", "true");
      properties.put("mail.smtp.auth", "false");
      if (mailAuthenUser != null && mailAuthenPwd != null && (!mailAuthenUser.equals("") || !mailAuthenPwd.equals(""))) {
         properties.put("mail.smtp.auth", "true");
      }

      if (!skipTimeout) {
         if (properties.get("mail.smtp.timeout") == null) {
            properties.put("mail.smtp.timeout", 60000);
         }

         if (properties.get("mail.smtp.connectiontimeout") == null) {
            properties.put("mail.smtp.connectiontimeout", 60000);
         }
      }

      if ("SSL".equalsIgnoreCase(securityType)) {
         properties.put("mail.smtp.socketFactory.port", mailPort);
         properties.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
         properties.put("mail.smtp.socketFactory.fallback", "false");
         properties.remove("mail.smtp.starttls.enable");
         properties.remove("mail.smtp.starttls.required");
         properties.remove("mail.smtp.ssl.protocols");
      } else if ("TLS".equalsIgnoreCase(securityType)) {
         properties.put("mail.smtp.starttls.enable", "true");
         properties.put("mail.smtp.starttls.required", "true");
         if (tlsVersions == null) {
            tlsVersions = properties.getProperty("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.1 TLSv1");
         }

         properties.put("mail.smtp.ssl.protocols", tlsVersions);
         properties.remove("mail.smtp.socketFactory.port");
         properties.remove("mail.smtp.socketFactory.class");
         properties.remove("mail.smtp.socketFactory.fallback");
      } else {
         properties.remove("mail.smtp.starttls.enable");
         properties.remove("mail.smtp.starttls.required");
         properties.remove("mail.smtp.socketFactory.port");
         properties.remove("mail.smtp.socketFactory.class");
         properties.remove("mail.smtp.socketFactory.fallback");
         properties.remove("mail.smtp.ssl.protocols");
      }

      return properties;
   }

   @Override
   public Boolean sendMailWithRetry(JSONObject mailProps, JSONObject serverProps, ADSResourceBundle rb) {
      Boolean msgSend;
      try {
         retryCounter = 0;
         msgSend = this.sendMail(mailProps, serverProps, rb);
      } catch (Exception var6) {
         var6.printStackTrace();
         msgSend = false;
      }

      return msgSend;
   }

   private Boolean sendMail(JSONObject mailProps, JSONObject serverProps, ADSResourceBundle rb) {
      try {
         this.sendMail(mailProps, serverProps, rb, true);
      } catch (Exception var6) {
         ArrayList validMailIds = getValidMailIds(var6);
         if (validMailIds != null && !validMailIds.isEmpty() && retryCounter < 3) {
            retryCounter++;
            mailProps.put("TO_ADDRESSES", validMailIds);
            this.sendMail(mailProps, serverProps, rb);
         }

         return Boolean.FALSE;
      }

      return Boolean.TRUE;
   }

   private static ArrayList getValidMailIds(Exception mex) {
      Exception ex = mex;
      boolean resend = false;
      ArrayList validMailIds = new ArrayList();

      do {
         if (ex instanceof SendFailedException) {
            StringBuffer error = new StringBuffer();
            SendFailedException sfex = (SendFailedException)ex;
            Address[] invalid = sfex.getInvalidAddresses();
            if (invalid != null) {
               error.append("    ** Invalid Addresses");

               for (int i = 0; i < invalid.length; i++) {
                  error.append("         " + invalid[i]);
               }
            }

            Address[] validUnsent = sfex.getValidUnsentAddresses();
            if (validUnsent != null) {
               error.append("\n    ** Valid Unsent Addresses");

               for (int i = 0; i < validUnsent.length; i++) {
                  error.append("         " + validUnsent[i]);
                  validMailIds.add(validUnsent[i].toString());
               }

               if (!resend && validUnsent.length > 0) {
                  resend = true;
               }
            }

            Address[] validSent = sfex.getValidSentAddresses();
            if (validSent != null) {
               error.append("\n    ** Valid Sent Addresses");

               for (int i = 0; i < validSent.length; i++) {
                  error.append("         " + validSent[i]);
               }
            }

            if (validUnsent == null && validSent == null && invalid == null && sfex.getMessage().indexOf("Could not connect to SMTP host") != -1 && !resend) {
               resend = true;
            }
         }

         if (ex instanceof MessagingException) {
            ex = ((MessagingException)ex).getNextException();
            ex = null;
         } else if (ex instanceof IOException) {
            ex.printStackTrace();
            if (!resend) {
               resend = true;
            }

            ex = null;
         } else {
            ex.printStackTrace();
            ex = null;
         }
      } while (ex != null);

      return validMailIds;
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
