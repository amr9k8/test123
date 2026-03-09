package com.manageengine.ads.fw.roboupdate.process;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.RestoreDB;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.db.backup.BackUpRestoreHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FileUtil;
import com.manageengine.ads.fw.util.MickeyLiteUtil;
import java.io.File;
import java.io.FileNotFoundException;
import java.lang.reflect.Method;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DisasterHandler {
   public static String fileName = null;
   public static final int RESTORE_SUCCESS = 1;
   public static final int BACKUP_SUCCESS = 1;
   private static Object sap = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static String backupDB(String folder, String backupDBName) {
      int backUpStatus = 0;

      try {
         System.setProperty("concurrent.tablecreation", "false");
         Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("startServer");
         method.invoke(sap);
         backUpStatus = BackUpRestoreHandler.fullBackupDB(folder, backupDBName);
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         try {
            logger.log(Level.INFO, "Going to StopDB with backUpStatus : " + backUpStatus);
            Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("stopDB");
            method.invoke(sap);
            logger.log(Level.INFO, "Sucessfully stoped DB");
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }

      if (backUpStatus == 1) {
         ConsoleOut.println("BACKUP SUCCESS");
         return "BACKUP SUCCESS";
      } else {
         ConsoleOut.println("BACKUP FAILED");
         return "BACKUP FAILED";
      }
   }

   public static void changeFNIfExists(String folder, String fileName) {
      String[] oldFiles = new String[]{fileName, fileName + BackUpRestoreHandler.archiveExtension};

      for (String oldFileName : oldFiles) {
         File oldfile = new File(folder, oldFileName);
         if (oldfile.exists()) {
            long time = System.currentTimeMillis();
            String strNewFileName = oldFileName.replace(fileName, fileName + "_" + time);
            File newfile = new File(folder, strNewFileName);
            oldfile.renameTo(newfile);
         }
      }
   }

   public static String getCurrentTime() {
      DateFormat dateFormat = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss");
      Date date = new Date();
      return dateFormat.format(date);
   }

   public static String restoreDB(String src) {
      int restoreStatus = 0;

      try {
         RestoreDB.RESTORING_DB_USING_SCRIPTS = true;
         if (!new File(src).exists()) {
            throw new FileNotFoundException("Please enter a valid File Name [" + src + "].");
         }

         if (!Starter.checkShutdownListenerPort()) {
            throw new RuntimeException("Server seems to be running. Please shutdown server.");
         }

         String userDir = System.getProperty("user.dir");
         int m = userDir.lastIndexOf("\\");
         String homeDir = userDir.substring(0, m);
         String filePath = homeDir + "\\pgsql\\data\\postmaster.pid";
         String pId = FileUtil.getPgSQLPid(filePath);
         logger.log(Level.INFO, "Kill postgress process : " + pId);
         if (pId != null) {
            CommonUtil.killProcess(pId);
         }

         restoreStatus = restore(src);
      } catch (Exception var7) {
         logger.log(Level.INFO, "error : " + var7.getMessage());
         var7.printStackTrace();
      }

      if (restoreStatus == 1) {
         ConsoleOut.println("RESTORE SUCCESS");
         return "RESTORE SUCCESS";
      } else {
         ConsoleOut.println("RESTORE FAILED");
         return "RESTORE FAILED";
      }
   }

   private static int restore(String src) throws Exception {
      int restoreStatus = 0;
      RestoreDB.RESTORING_DB_USING_SCRIPTS = true;
      Class aClass = MickeyLiteUtil.getServerClass();
      Object obj = aClass.newInstance();
      if (BackUpRestoreHandler.isPasswordProtected()) {
         Method method = aClass.getMethod("restoreDB", String.class, String.class);
         method.invoke(obj, src, null);
      } else {
         Method method = aClass.getMethod("restoreDB", String.class);
         method.invoke(obj, src);
      }

      return 1;
   }

   static {
      try {
         sap = Class.forName("com.adventnet.persistence.StandAlonePersistence").newInstance();
         PersistenceInitializer.loadPersistenceConfigurations();
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
