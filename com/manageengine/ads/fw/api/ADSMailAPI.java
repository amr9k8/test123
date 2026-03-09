package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSMailAPI {
   private static ADSMailAPIErrorHandler errorHandler = new ADSMailAPIErrorHandler();
   private static Logger logger = Logger.getLogger(ADSMailAPI.class.getName());
   private static final Pattern VALID_MAIL_PATTERN = Pattern.compile("^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,7}$");
   private static volatile ADSMailAPI instance = null;

   public static ADSMailAPI getInstance() {
      if (instance == null) {
         synchronized (ADSMailAPI.class) {
            if (instance == null) {
               instance = new ADSMailAPI();
            }
         }
      }

      return instance;
   }

   public void getSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject mailSettings = MailHandler.getSettings();
      mailSettings.remove("UNIQUE_ID");
      mailSettings.remove("ENABLE_HTML_FORMAT");
      mailSettings.remove("IS_AUTHENTICATION_REQUIRED");
      mailSettings.remove("CONNECTION_SECURITY_ID");
      CommonUtil.setResponseJSON(response, mailSettings.toString());
   }

   public void updateSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject serverProps = parseDetails(request);

      try {
         validateUpdateParams(serverProps);
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
         CommonUtil.setResponseJSON(response, errorHandler.getErrorResponse(var9.getMessage()).toString());
         return;
      }

      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         JSONObject mailSettings = new JSONObject();
         mailSettings.put("TO_ADDRESSES", request.getParameter("ADMIN_MAIL_ID"));
         mailSettings.put("SUBJECT", rb.getString("ads.admin.server_settings.mail_settings.subject"));
         mailSettings.put("MESSAGE", rb.getString("ads.admin.server_settings.mail_settings.message"));
         MailAction.sendMail(mailSettings, serverProps);
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
         CommonUtil.setResponseJSON(
            response,
            errorHandler.getFormattedStatus(ADSMailAPIErrorHandler.getErrorCode(var8.getMessage(), rb), "ads.restapi.mailapi.error.unable_to_send_mail")
               .toString()
         );
         return;
      }

      try {
         MailHandler.setMailSettings(serverProps);
         Thread dbSyncThread = new Thread() {
            @Override
            public void run() {
               try {
                  String moduleName = "ADSMailSettings";
                  DBSyncModulesContainer.publishExistingData(moduleName);
                  DBSynchronizer.syncWithSubscribers();
               } catch (Exception var2) {
                  ADSMailAPI.logger.log(Level.INFO, "Unable to perform DBSync ", (Throwable)var2);
               }
            }
         };
         dbSyncThread.start();
         JSONObject result = new JSONObject();
         result.put("STATUS", "SUCCESS");
         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
         CommonUtil.setResponseJSON(
            response,
            errorHandler.getFormattedStatus(ADSMailAPIErrorHandler.getErrorCode(var7.getMessage(), rb), "ads.restapi.mailapi.error.unable_to_save_settings")
               .toString()
         );
      }
   }

   private static void validateUpdateParams(JSONObject mailSettings) throws Exception {
      String serverName = mailSettings.optString("SERVER_NAME", "");
      String port = mailSettings.optString("PORT", "");
      String fromMailId = mailSettings.optString("FROM_MAIL_ID", "");
      String adminMailId = mailSettings.optString("ADMIN_MAIL_ID", "");
      String username = mailSettings.optString("USER_NAME", "");
      String password = mailSettings.optString("PASSWORD", "");
      String connectionType = mailSettings.optString("CONNECTION_SECURITY", "");
      if (!serverName.isEmpty() && !port.isEmpty() && !fromMailId.isEmpty() && !adminMailId.isEmpty()) {
         if ((!username.isEmpty() || password.isEmpty()) && (username.isEmpty() || !password.isEmpty())) {
            if (!connectionType.isEmpty()) {
               JSONObject jSecurityIDs = MailHandler.getConnectionSecurity();
               Iterator keys = jSecurityIDs.keys();
               String connectionSecurityID = null;

               while (keys.hasNext()) {
                  String key = (String)keys.next();
                  if (jSecurityIDs.optString(key).equalsIgnoreCase(connectionType)) {
                     connectionSecurityID = key;
                     break;
                  }
               }

               if (connectionSecurityID == null) {
                  throw new Exception("MS013");
               }

               mailSettings.put("CONNECTION_SECURITY_ID", connectionSecurityID);
            }

            if (!isValidPort(port)) {
               throw new Exception("MS014");
            } else if (!isValidEmail(fromMailId)) {
               throw new Exception("MS001");
            } else {
               Set<String> adminMailIdSet = new HashSet<>();

               for (String mailId : adminMailId.split(",")) {
                  if (!isValidEmail(mailId)) {
                     throw new Exception("MS002");
                  }

                  adminMailIdSet.add(mailId);
               }

               String[] adminMailIdList = new String[adminMailIdSet.size()];
               adminMailIdSet.toArray(adminMailIdList);
               StringBuilder commaSeparatedIds = new StringBuilder();
               commaSeparatedIds.append(adminMailIdList[0]);

               for (int i = 1; i < adminMailIdList.length; i++) {
                  commaSeparatedIds.append(",").append(adminMailIdList[i]);
               }

               mailSettings.put("ADMIN_MAIL_ID", commaSeparatedIds.toString());
               if (!mailSettings.has("ENABLE_HTML_FORMAT")) {
                  mailSettings.put("ENABLE_HTML_FORMAT", "true");
               }
            }
         } else {
            throw new Exception("MS011");
         }
      } else {
         throw new Exception("CE001");
      }
   }

   public static boolean isValidPort(String portStr) {
      try {
         int port = Integer.valueOf(portStr);
         return port > 0 && port <= 65535;
      } catch (NumberFormatException var2) {
         logger.log(Level.INFO, "Invalid port number: " + portStr, (Throwable)var2);
         return false;
      }
   }

   public static boolean isValidEmail(String emailId) {
      return emailId != null && !emailId.isEmpty() ? VALID_MAIL_PATTERN.matcher(emailId).matches() : false;
   }

   private static JSONObject parseDetails(HttpServletRequest request) throws JSONException {
      JSONObject params = null;
      if (request.getParameter("MAIL_SETTINGS") != null) {
         params = new JSONObject(request.getParameter("MAIL_SETTINGS"));
      }

      return params;
   }
}
