package com.manageengine.adssp.server.taskengine;

import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SSOCertExpNotificationTask implements Task {
   private static Logger logger = Logger.getLogger(SSOCertExpNotificationTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         logger.log(Level.INFO, "SSOCertExpNotificationTask scheduler Starting............");
         this.notifySAMLSSOCertificateExpiration();
         logger.log(Level.INFO, "SSOCertExpNotificationTask scheduler ending............");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in SSOCertExpNotificationTask.executeTask method :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   private void notifySAMLSSOCertificateExpiration() {
      try {
         JSONArray expiringApplicationList = SSOSAMLHandler.getSAMLSSOCertExpiringApps();
         if (!expiringApplicationList.isEmpty()) {
            Properties mailServerProp = ADSMPersUtil.getMailServerSettings();
            Hashtable statusProps = new Hashtable();
            HashMap map = new HashMap();
            String sub = "adssp.admin.sso.certificate.notification_subject";
            String msg = "adssp.admin.sso.certificate.notification_message";
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            msg = rb.getString(msg);
            StringBuilder emailContentBuilder = new StringBuilder();
            emailContentBuilder.append(
               "</br><table style='border: 1px solid black; border-collapse:collapse; font-size:13px;color:#000;line-height:24px;font-family:arial,verdana,helvetica,sans;'><tr><th style='border: 1px solid black;  padding:3px'>"
            );
            emailContentBuilder.append(rb.getString("idm.iamapps.app_config.application_name"));
            emailContentBuilder.append("</th><th style='border: 1px solid black;  padding:3px'>");
            emailContentBuilder.append(rb.getString("adssp.admin.sso.certificate.notification_message.expiry_date"));
            emailContentBuilder.append("</th></tr>");

            for (int i = 0; i < expiringApplicationList.length(); i++) {
               JSONObject application = expiringApplicationList.getJSONObject(i);
               String appName = application.getString("APPLICATION_NAME");
               String appExpiryDate = String.valueOf(application.get("EXPIRY_DATE"));
               emailContentBuilder.append("<tr>")
                  .append(
                     "<td style='border: 1px solid black; padding:3px; max-width: 250px; text-overflow: ellipsis; overflow: hidden; white-space: nowrap;'>"
                  )
                  .append(appName)
                  .append("</td>")
                  .append("<td style='border: 1px solid black; padding:3px'>")
                  .append(appExpiryDate)
                  .append("</td>")
                  .append("</tr>");
            }

            emailContentBuilder.append("</table><br/>");
            String finalEmailContent = emailContentBuilder.toString();
            msg = msg.replace("{{emailContent}}", finalEmailContent);
            String adMailId = (String)mailServerProp.get("ADMIN_MAIL_ID");
            String[] mailIds = adMailId.split(",");
            map.put("MAIL_SUBJECT", sub);
            map.put("MAIL_CONTENT", msg);
            map.put("ATTACHMENT_TYPE", "attType");
            map.put("DIRECTORY_PATH", "");
            map.put("MAIL_PRIORITY", "");
            map.put("DOMAIN_NAME", "");
            map.put("MAIL_SENT_TIME", System.currentTimeMillis());
            map.put("NOTIFICATION_TYPE", "adssp.admin.sso.certificate.notification_type.mail");
            map.put("ACTION_NAME", "adssp.admin.sso.certificate.notification_action.mail_to_admin");

            for (int i = 0; i < mailIds.length; i++) {
               String mail = mailIds[i];
               map.put("MAIL_IDS", new String[]{mail});
               map.put("NAME", mail);
               map.put("OBJECT_GUID", mail);
               SendMailAPI.getInstance().sendMail(map, statusProps, mailServerProp);
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in sso certificate expiry admin notification method :: " + var14.getMessage(), (Throwable)var14);
      }
   }
}
