package com.adventnet.mfw;

import com.adventnet.mfw.logging.LoggerUtil;
import com.zoho.framework.utils.FileCleanUpTracker;
import java.io.Console;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RestoreDB {
   private static final Logger LOGGER = Logger.getLogger(RestoreDB.class.getName());
   public static boolean RESTORING_DB_USING_SCRIPTS = false;

   public static void main(String[] args) throws Exception {
      LoggerUtil.initLog("restore");
      if (args.length == 0) {
         ConsoleOut.println("File to be restored is not specified");
         System.exit(1);
      }

      String src = args[0];
      String password = null;
      if (args.length == 3) {
         if (args[1].equals("-p")) {
            password = args[2];
         }
      } else if (args.length == 2 && args[1].equals("-p")) {
         Console console = System.console();
         if (console == null) {
            ConsoleOut.println("Password for the file to be restored is not specified");
            System.exit(1);
         } else {
            while (true) {
               char[] passwordArray = console.readPassword("Enter Password : ");
               if (passwordArray.length > 0) {
                  password = new String(passwordArray);
                  break;
               }

               console.printf("Password cannot be empty\n");
            }
         }
      }

      restoreDB(src, password);
   }

   public static void restoreDB(String srcFile, String password) {
      if (srcFile == null || srcFile.equals("")) {
         ConsoleOut.println("File to be restored is not specified");
         System.exit(1);
      }

      String src = srcFile;
      boolean exitStatus = true;

      try {
         if (!new File(src).exists()) {
            ConsoleOut.println("Please enter a valid File Name [" + src + "].");
            throw new FileNotFoundException("Please enter a valid File Name [" + src + "].");
         }

         Starter.loadSystemProperties();
         if (!Starter.checkShutdownListenerPort()) {
            ConsoleOut.println("\nServer seems to be running. Please shutdown server.\n");
            throw new RuntimeException("Server seems to be running. Please shutdown server.");
         }

         FileCleanUpTracker.getInstance().deleteMarkedFiles();
         LOGGER.log(Level.INFO, "Restore DB Started");
         ServerInterface server = Starter.getNewServerClassInstance();
         Starter.initializeDiskSpaceMonitor();
         server.restoreDB(src, password);
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Problem while Restoring DB. ", (Throwable)var8);
         var8.printStackTrace();
         exitStatus = false;
      } finally {
         Starter.shutDownDiskSpaceMonitor();
         if (exitStatus) {
            System.exit(0);
         } else {
            System.exit(1);
         }
      }
   }
}
