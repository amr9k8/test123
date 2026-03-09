package com.manageengine.ads.fw.db.changedb;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.OutputStream;
import java.text.MessageFormat;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import org.json.JSONObject;

public class ChangeDBMigrationAlert {
   protected static Logger logger = Logger.getLogger("ADSLogger");
   public static String confFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "Migration.lock";
   private static ADSResourceBundle rb = null;

   protected static String getGUITitle() {
      try {
         rb = I18N.getSystemInstance().getSystemBundle();
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception with fetching I18N keys", (Throwable)var1);
      }

      return CommonUtil.getProductDisplayName() + " - " + rb.getString("ads.system.changedb.changedb_error");
   }

   public static boolean isActiveMigrationRunning() {
      try {
         String status = getMigrationProperties("Migration");
         if (status != null && status.equalsIgnoreCase("Started")) {
            return true;
         }
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception with Checking Currently is there any active Migration ", (Throwable)var1);
      }

      return false;
   }

   public static void deleteMigrationFile() {
      try {
         File migrationFile = new File(confFile);
         if (migrationFile.exists()) {
            migrationFile.delete();
         }
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception with Deleting Migration lock file", (Throwable)var1);
      }
   }

   protected static Boolean isSuperPassRequired() {
      try {
         Criteria c = new Criteria(Column.getColumn("DBCredentialsAudit", "USERNAME"), "postgres", 0);
         Row r = DBUtil.getRowFromTable("DBCredentialsAudit", c);
         if (r != null && r.get("PASSWORD") != null) {
            return false;
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in isSuperPassRequired()", (Throwable)var2);
      }

      return true;
   }

   protected static void GUIMessagePrompt(String message, String title, boolean isErrorPrompt) {
      JFrame frame = null;

      try {
         frame = new JFrame();
         frame.setUndecorated(true);
         frame.setVisible(true);
         frame.setLocationRelativeTo(null);
         frame.setAlwaysOnTop(true);
         frame.setAlwaysOnTop(false);
         if (isErrorPrompt) {
            JOptionPane.showMessageDialog(null, new JLabel(message, 0), title, 0);
            logger.log(Level.SEVERE, message);
         } else {
            JOptionPane.showMessageDialog(null, new JLabel(message, 0), title, -1);
            logger.log(Level.INFO, message);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      } finally {
         if (frame != null) {
            frame.dispose();
         }
      }
   }

   public static void triggerMigrationMail() {
      String status = getMigrationProperties("Migration");
      if (status != null) {
         if (status.equalsIgnoreCase("Success")) {
            sendDBMigrationAlertMail(true);
            logger.log(Level.INFO, "Migration completed Successfully");
         } else if (status.equalsIgnoreCase("Failed")) {
            sendDBMigrationAlertMail(false);
            logger.log(Level.INFO, "Migration Failed");
         }
      }
   }

   private static void sendDBMigrationAlertMail(boolean status) {
      try {
         rb = I18N.getInstance().getBundle();
         String selfProductName = CommonUtil.getProductName();
         JSONObject mailSettings = MailHandler.getMailSettings();
         String subject = null;
         String body = null;
         if (status) {
            subject = "ads.changedb.alert_migration_success_mail_subject";
            body = "ads.changedb.alert_migration_success_mail_body";
         } else {
            subject = "ads.changedb.alert_migration_failure_mail_subject";
            body = "ads.changedb.alert_migration_failure_mail_body";
         }

         if (mailSettings.has("ENABLE_HTML_FORMAT") && !mailSettings.getBoolean("ENABLE_HTML_FORMAT")) {
            body = body + "_plain_text";
         }

         if (!mailSettings.optString("ADMIN_MAIL_ID").equals("")) {
            mailSettings.put("SUBJECT", MessageFormat.format(rb.getString(subject), selfProductName));
            mailSettings.put("MESSAGE", MessageFormat.format(rb.getString(body), selfProductName));
            MailAction.sendMail(mailSettings);
         } else {
            logger.log(Level.INFO, " Mail settings not configured ");
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }
   }

   protected static void setMigrationProperties(String key, String value) {
      OutputStream file = null;
      FileReader in = null;

      try {
         Properties prop = new Properties();
         File migrationFile = new File(confFile);
         if (migrationFile.exists()) {
            in = new FileReader(confFile);
            prop.load(in);
         }

         prop.setProperty(key, value);
         file = new FileOutputStream(confFile);
         prop.store(file, null);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      } finally {
         CommonUtil.closeSilently(in, file);
      }
   }

   protected static String getMigrationProperties(String key) {
      String value = null;

      try {
         File migrationFile = new File(confFile);
         if (migrationFile.exists()) {
            FileReader in = new FileReader(confFile);
            Properties props = new Properties();
            props.load(in);
            value = props.getProperty(key);
            CommonUtil.closeSilently(in);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return value;
   }
}
