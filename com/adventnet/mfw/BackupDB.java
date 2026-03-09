package com.adventnet.mfw;

import com.adventnet.mfw.logging.LoggerUtil;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.framework.utils.FileCleanUpTracker;
import com.zoho.net.handshake.HandShakeUtil;
import java.io.Console;
import java.io.File;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BackupDB {
   private static String server_home = AppResources.SERVER_HOME;
   private static final String BACKUP_DIR = server_home + File.separator + "Backup";
   private static final Logger out = Logger.getLogger(BackupDB.class.getName());
   public static boolean SHOW_STATUS = false;
   public static boolean BACKUP_DB_USING_SCRIPTS = false;

   public static void backupDB(String backupDir, String backupFile, int backupContentType, String archivePassword) throws Exception {
      checkAndCreateBackupDir(backupDir);
      out.log(Level.INFO, "BackingUp DB Started");
      getServerClass().backupDB(backupDir, backupFile, backupContentType, archivePassword);
      out.log(Level.INFO, "BackingUp DB Completed");
   }

   private static void checkAndCreateBackupDir(String backupDir) {
      if (backupDir != null) {
         File file = new File(backupDir);
         if (!file.exists()) {
            file.mkdirs();
         }
      }
   }

   private static ServerInterface getServerClass() throws Exception {
      return Starter.getNewServerClassInstance();
   }

   public static void fileBackUp(String backupDir, String backupFileName) throws Exception {
      checkAndCreateBackupDir(backupDir);
      out.log(Level.INFO, "BackingUp DB Started");
      getServerClass().fileBackup(backupDir, backupFileName);
   }

   public static void backup(Properties backupProps) {
      String backupDir = null;
      String backupFile = null;
      int backupContentType = 1;
      boolean isFileBackUp = false;
      Starter.loadSystemProperties();
      if (HandShakeUtil.isServerListening()) {
         ConsoleOut.println("Server seems to be running. Please shutdown server and try invoking the script.");
         throw new RuntimeException("Server seems to be running. Please shutdown server and try invoking the script.");
      } else {
         backupFile = backupProps.getProperty("-f");
         if (backupFile != null && backupFile.isEmpty()) {
            throw new IllegalArgumentException("Backup file cannot be empty");
         } else if (backupFile != null && backupFile.contains(".")) {
            ConsoleOut.println("FileName should not contain extension.");
            throw new IllegalArgumentException("FileName should not contain extension.");
         } else {
            backupDir = backupProps.getProperty("-d");
            if (backupDir != null && backupDir.isEmpty()) {
               throw new IllegalArgumentException("Backup directory file cannot be empty");
            } else {
               if (backupDir == null) {
                  backupDir = BACKUP_DIR;
               }

               String type = backupProps.getProperty("-t");
               if (type == null) {
                  backupContentType = 1;
               } else {
                  if (type.isEmpty()) {
                     throw new IllegalArgumentException("Backup type cannot be empty");
                  }

                  if (type.equals("fb")) {
                     isFileBackUp = true;
                  } else if (type.equals("b")) {
                     backupContentType = 1;
                  } else if (type.equals("d")) {
                     backupContentType = 2;
                  } else {
                     backupContentType = 1;
                  }
               }

               String password = backupProps.getProperty("-p");
               if (password != null && password.isEmpty()) {
                  throw new IllegalArgumentException("Password cannot be empty");
               } else {
                  FileCleanUpTracker.getInstance().deleteMarkedFiles();

                  try {
                     Starter.LoadJars();
                     if (isFileBackUp) {
                        fileBackUp(backupDir, backupFile);
                        System.exit(0);
                     } else {
                        ConsoleOut.println("Backup Started");
                        backupDB(backupDir, backupFile, backupContentType, password);
                        ConsoleOut.println("Backup Completed Successfully");
                        System.exit(0);
                     }
                  } catch (Exception var8) {
                     out.log(Level.SEVERE, "Problem while BackingUp DB.");
                     var8.printStackTrace();
                     System.exit(1);
                  }
               }
            }
         }
      }
   }

   public static void main(String[] args) {
      try {
         LoggerUtil.initLog("backup");
      } catch (Exception var5) {
         out.log(Level.SEVERE, "Logger not initialized");
         var5.printStackTrace();
         System.exit(1);
      }

      if (args.length != 1 || !args[0].equals("--help") && !args[0].equals("-h")) {
         Properties p = new Properties();

         for (int i = 0; i < args.length; i++) {
            String currentArg = args[i];
            if (!currentArg.equalsIgnoreCase("-p")
               && !currentArg.equalsIgnoreCase("-d")
               && !currentArg.equalsIgnoreCase("-t")
               && !currentArg.equalsIgnoreCase("-f")) {
               ConsoleOut.println("Unknown argument :: [" + currentArg + "]");
               showHelpMessage();
            }

            String nextArg;
            if (currentArg.equalsIgnoreCase("-p")) {
               if (i + 1 <= args.length - 1) {
                  nextArg = args[i + 1];
                  if (!nextArg.equalsIgnoreCase("-d") && !nextArg.equalsIgnoreCase("-f") && !nextArg.equalsIgnoreCase("-t")) {
                     i++;
                  } else {
                     nextArg = readPasswordFromConsole();
                  }
               } else {
                  nextArg = readPasswordFromConsole();
               }
            } else {
               nextArg = args[++i];
            }

            p.setProperty(currentArg.toLowerCase(Locale.ENGLISH), nextArg);
         }

         backup(p);
      } else {
         showHelpMessage();
      }
   }

   private static String readPasswordFromConsole() {
      Console console = System.console();
      if (console == null) {
         ConsoleOut.println("Password for the file to be backed-up is not specified");
         System.exit(1);
         return null;
      } else {
         while (true) {
            char[] passwordArray = console.readPassword("Enter Password : ");
            if (passwordArray.length > 0) {
               return new String(passwordArray);
            }

            console.printf("Password cannot be empty\n");
         }
      }
   }

   public static void showHelpMessage() {
      ConsoleOut.println("Usage :");
      ConsoleOut.println("backupDB [OPTION]...");
      ConsoleOut.println("Options : ");
      ConsoleOut.println("-t (d|b|fb)     Backup content type (Dump, Binary (default), file backup)");
      ConsoleOut.println("-f              Name of the backup-file without extension");
      ConsoleOut.println("-d              Directory in which backup-file will be created. By Default, " + BACKUP_DIR + " will be used");
      ConsoleOut.println("-p              If flag -p is given it can be followed by the password or can be entered through console prompt");
      System.exit(1);
   }
}
