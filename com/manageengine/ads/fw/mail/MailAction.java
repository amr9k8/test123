package com.manageengine.ads.fw.mail;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.Authenticator;
import javax.mail.PasswordAuthentication;
import org.json.JSONObject;

public class MailAction {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static void sendMail(JSONObject mailProps, JSONObject serverProps) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      sendMail(mailProps, serverProps, rb);
   }

   public static void sendMail(JSONObject mailProps, JSONObject serverProps, ADSResourceBundle rb, boolean... throwRawException) throws Exception {
      MailInterface mailInterface = MailHandler.getMailInterfaceFromSettings(serverProps);
      if (throwRawException.length > 0) {
         mailInterface.sendMail(mailProps, serverProps, rb, throwRawException);
      } else {
         mailInterface.sendMail(mailProps, serverProps, rb);
      }
   }

   public static void sendMail(JSONObject mailProps) throws Exception {
      sendMail(mailProps, MailHandler.getMailSettings());
   }

   public static void sendMail(JSONObject mailProps, ADSResourceBundle rb) throws Exception {
      sendMail(mailProps, MailHandler.getMailSettings(), rb);
   }

   public static void sendBulkMail(JSONObject mailProps) throws Exception {
      try {
         MailThread mail = new MailThread(mailProps, MailHandler.getMailSettings());
         mail.start();
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         throw new Exception(var2);
      }
   }

   @Deprecated
   public static Boolean sendMailWithRetry(JSONObject json) throws Exception {
      JSONObject mailProps = new JSONObject();
      mailProps.put("FROM_MAIL_ID", json.has("FROM_MAIL_ID") ? json.get("FROM_MAIL_ID") : "");
      mailProps.put("TO_ADDRESSES", json.has("MAIL_IDS") ? (ArrayList)json.get("MAIL_IDS") : "");
      mailProps.put("SUBJECT", json.get("MAIL_SUBJECT"));
      mailProps.put("MESSAGE", json.get("MAIL_CONTENT"));
      return sendMailWithRetry(mailProps, json);
   }

   public static Boolean sendMailWithRetry(JSONObject mailProps, JSONObject serverProps) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      MailInterface mailInterface = MailHandler.getMailInterfaceFromSettings(serverProps);
      return mailInterface.sendMailWithRetry(mailProps, serverProps, rb);
   }

   public static void sendBulkMailMsg(JSONObject mailProps, JSONObject serverProps) throws Exception {
      sendBulkMailMsg(mailProps, serverProps, true);
   }

   public static void sendBulkMailMsg(JSONObject mailProps, JSONObject serverProps, boolean retrySendFailedException) throws Exception {
      MailInterface mailInterface = MailHandler.getMailInterfaceFromSettings(serverProps);
      mailInterface.sendBulkMailMsg(mailProps, serverProps, retrySendFailedException);
   }

   public static boolean checkZohoDomain(Object mailIds, String fromId) {
      return MailHandler.checkZohoDomain(mailIds, fromId);
   }

   public static class SMTPAuthenticator extends Authenticator {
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
