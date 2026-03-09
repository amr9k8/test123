package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateManagerUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.PrintWriter;
import javax.swing.JFrame;

public class LoggingUtil {
   private PrintWriter logWriter = null;
   static File logFile = null;
   private ErrorDialog ed = null;

   public void init(String filePath) {
      if (filePath == null || filePath.trim().equals("")) {
         filePath = "logs" + File.separator + "Log.txt";
      }

      logFile = new File(filePath);
      if (logFile.exists()) {
         logFile.delete();
      }

      createParentDirsIfNeeded(logFile);

      try {
         this.logWriter = new PrintWriter(new FileOutputStream(logFile.getPath(), true), true);
      } catch (Exception var3) {
         System.err.println("Log File Not Found" + logFile.getPath());
      }

      UpdateManagerUtil.disableLogButton();
   }

   public ErrorDialog getInstanceForErrorDialog(JFrame frame) {
      if (this.ed != null) {
         return this.ed;
      } else {
         this.ed = new ErrorDialog(frame, true);
         return this.ed;
      }
   }

   public void log(String message) {
      this.logWriter.println(message);
      this.enableLogButton();
   }

   public void fail(String message, Throwable thro) {
      this.logWriter.println(message);
      thro.printStackTrace(this.logWriter);
      this.enableLogButton();
   }

   private void enableLogButton() {
      if (logFile != null && logFile.length() != 0L) {
         UpdateManagerUtil.enableLogButton();
      }
   }

   public void showError(JFrame frame) {
      this.ed = this.getInstanceForErrorDialog(frame);

      try {
         BufferedReader in = new BufferedReader(new FileReader(logFile.getPath()));

         for (String t = in.readLine(); t != null; t = in.readLine()) {
            this.ed.add(t);
         }

         this.ed.show();
      } catch (Exception var4) {
      }
   }

   public static boolean createParentDirsIfNeeded(File fileArg) {
      File parentFile = fileArg.getParentFile();
      return parentFile.exists() ? true : parentFile.mkdirs();
   }
}
