package com.manageengine.ads.fw.db.changedb;

import com.adventnet.mfw.StopDB;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;

public class DBMigrationLoadingGUI {
   protected static Logger logger = Logger.getLogger("ADSLogger");
   private static ADSResourceBundle rb = null;

   public static void main(String[] args) {
      ChangeDBMigrationAlert.setMigrationProperties("DBMigrationLoadingGUIPID", ManagementFactory.getRuntimeMXBean().getName().split("@")[0]);
      loadingGUI(args[0]);
   }

   private static void loadingGUI(String port) {
      JFrame frame = null;

      try {
         rb = I18N.getSystemInstance().getSystemBundle();
         frame = new JFrame();
         frame.setUndecorated(true);
         frame.setVisible(true);
         String[] option = new String[]{rb.getString("ads.system.changedb.cancel")};
         int cancel = JOptionPane.showOptionDialog(
            null,
            new JLabel(
               rb.getString("ads.system.changedb.migration_running"),
               new ImageIcon(System.getProperty("server.home") + File.separator + "images" + File.separator + "loading.gif"),
               0
            ),
            rb.getString("ads.system.changedb.migration_status"),
            -1,
            -1,
            null,
            option,
            option[0]
         );
         if (cancel == 0 && ChangeDBMigrationAlert.getMigrationProperties("Migration").equalsIgnoreCase("Started")) {
            ChangeDBHandler.stopDBMigration("MigrationPID");
            logger.log(Level.WARNING, "Migration has been stopped by the User");
            if (DBUtil.isBuiltInDB() && "mysql".equals(CommonUtil.getDBServerName())) {
               StopDB.stopDBServer();
            }

            ProcessUtil.executeAdsfScriptFile("StopBundledDB" + (CommonUtil.isWindows() ? ".bat" : ".sh"), port, false);
            ChangeDBMigrationAlert.deleteMigrationFile();
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception occured while showing loading GUI: ", (Throwable)var7);
      } finally {
         if (frame != null) {
            frame.dispose();
         }
      }
   }
}
