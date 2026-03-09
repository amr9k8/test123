package com.manageengine.idmf.fw.mail;

import com.manageengine.idmf.fw.api.IDMAPIFactory;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMMailHandler {
   private static final Logger LOGGER = Logger.getLogger(IDMMailHandler.class.getName());
   private static final IDMMailerInterface MAILER_ADAPTER;

   public static String getFromAddress() {
      return MAILER_ADAPTER.getFromAddress();
   }

   public static String getCurrentUserEmail() {
      return MAILER_ADAPTER.getCurrentUserEmail();
   }

   public static String getEmailBody() {
      return MAILER_ADAPTER.getEmailBody();
   }

   public static String getEmailBodyText() {
      return MAILER_ADAPTER.getEmailBodyText();
   }

   public static String getEmailBodyHTML() {
      return MAILER_ADAPTER.getEmailBodyHTML();
   }

   public static List<String> getToAddresses() {
      return MAILER_ADAPTER.getToAddresses();
   }

   public static List<String> getCcAddresses() {
      return MAILER_ADAPTER.getCcAddresses();
   }

   public static HashMap<String, String> getHTTPHeaders() {
      return MAILER_ADAPTER.getHTTPHeaders();
   }

   public static List<HashMap<String, Object>> getMacroMap(IDMMailerInfo mailInfo) {
      return MAILER_ADAPTER.getMacroMap(mailInfo);
   }

   public static boolean sendMail(IDMMailerInfo mailInfo) {
      return MAILER_ADAPTER.sendMail(mailInfo);
   }

   public static boolean sendMail(IDMMailerInfo mailInfo, JSONObject additionalParams) {
      return MAILER_ADAPTER.sendMail(mailInfo, additionalParams);
   }

   public static boolean sendSyncMail(IDMMailerInfo mailInfo, JSONObject additionalParams) {
      return MAILER_ADAPTER.sendSyncMail(mailInfo, additionalParams);
   }

   static {
      IDMMailerInterface mailerAdapter = null;

      try {
         mailerAdapter = IDMAPIFactory.getMailConfigurationImpl();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while initialising MAILER_ADAPTER :: ", (Throwable)var5);
      } finally {
         MAILER_ADAPTER = mailerAdapter;
      }
   }
}
