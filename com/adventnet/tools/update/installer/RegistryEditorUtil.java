package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.zoho.tools.util.OSCheckUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RegistryEditorUtil {
   private static final Logger LOGGER = Logger.getLogger(RegistryEditorUtil.class.getName());

   public static boolean is32BitProcess() {
      if (OSCheckUtil.isWindowsPlatform()) {
         String archKey = "SYSTEM"
            + File.separator
            + "CurrentControlSet"
            + File.separator
            + "Control"
            + File.separator
            + "Session Manager"
            + File.separator
            + "Environment";

         try {
            String value = RegistryEditor.readString(-2147483646, archKey, "PROCESSOR_ARCHITECTURE");
            return value.equals("x86");
         } catch (InvocationTargetException | IllegalAccessException var2) {
            LOGGER.log(Level.INFO, "Unable to determine the OS Architecture, hence it is assumed to be 32-bit.");
            LOGGER.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
         }
      }

      return true;
   }

   public static String getRegistrySubKeyLocation(String productID) {
      String registryHive;
      if (is32BitProcess()) {
         registryHive = "SOFTWARE"
            + File.separator
            + "Microsoft"
            + File.separator
            + "Windows"
            + File.separator
            + "CurrentVersion"
            + File.separator
            + "Uninstall"
            + File.separator
            + productID;
      } else {
         registryHive = "SOFTWARE"
            + File.separator
            + "WOW6432Node"
            + File.separator
            + "Microsoft"
            + File.separator
            + "Windows"
            + File.separator
            + "CurrentVersion"
            + File.separator
            + "Uninstall"
            + File.separator
            + productID;
      }

      return registryHive;
   }

   public static String getInstallLocation(String registrySubKey) {
      try {
         if (OSCheckUtil.isWindowsPlatform()) {
            return RegistryEditor.readString(-2147483646, registrySubKey, "InstallLocation");
         }
      } catch (IllegalAccessException | InvocationTargetException var2) {
         LOGGER.log(Level.INFO, "Unable to read InstallLocation value from registry hive.");
         LOGGER.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }

      return null;
   }

   public static boolean updateVersion(String productID, String newVersionNumber) {
      if (!OSCheckUtil.isWindowsPlatform()) {
         LOGGER.log(Level.SEVERE, "Registry editor update is applicable only for windows.");
         return false;
      } else if (newVersionNumber != null && !newVersionNumber.trim().isEmpty()) {
         String hiveSubKeyLocation = getRegistrySubKeyLocation(productID);

         String installLocation;
         try {
            installLocation = RegistryEditor.readString(-2147483646, hiveSubKeyLocation, "InstallLocation");
            if (installLocation == null) {
               try {
                  installLocation = readValueWithRegCommand(hiveSubKeyLocation, "InstallLocation");
               } catch (IOException var8) {
                  LOGGER.log(Level.SEVERE, "Exception occurred while reading InstallLocation sub-key using reg query.");
                  LOGGER.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
               }
            }
         } catch (Exception var9) {
            LOGGER.log(Level.SEVERE, "Exception occurred while reading InstallLocation.");
            LOGGER.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
            return false;
         }

         if (installLocation != null && !installLocation.trim().isEmpty()) {
            String homeDir = UpdateManagerUtil.getHomeDirectory();
            if (!homeDir.startsWith(installLocation)) {
               LOGGER.log(
                  Level.SEVERE, "Install Location : {0} from registry is not matching with product server home : {1}.", new Object[]{installLocation, homeDir}
               );
               return false;
            } else {
               try {
                  RegistryEditor.writeStringValue(-2147483646, hiveSubKeyLocation, "DisplayVersion", newVersionNumber);
               } catch (Exception var7) {
                  LOGGER.log(Level.SEVERE, "Exception occurred while updating DisplayVersion value in the registry.");
                  LOGGER.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
                  return false;
               }

               try {
                  String displayVersion = RegistryEditor.readString(-2147483646, hiveSubKeyLocation, "DisplayVersion");
                  LOGGER.log(Level.INFO, "Registry hive : {0} \"DisplayVersion\" field after update : {1}.", new Object[]{hiveSubKeyLocation, displayVersion});
                  return displayVersion != null ? displayVersion.equals(newVersionNumber) : false;
               } catch (Exception var6) {
                  LOGGER.log(Level.SEVERE, "Exception occurred while reading DisplayVersion from the registry.");
                  LOGGER.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
                  return false;
               }
            }
         } else {
            LOGGER.log(Level.SEVERE, "Unable to retrieve InstallLocation value from registry hive.");
            return false;
         }
      } else {
         LOGGER.log(Level.SEVERE, "Version is not specified. Hence skipping version update.");
         return false;
      }
   }

   public static boolean exportRegistrySubKeys(String productID, String backUpFile) {
      if (OSCheckUtil.isWindowsPlatform()) {
         Process process = null;

         boolean var30;
         try {
            process = Runtime.getRuntime()
               .exec("reg export \"HKEY_LOCAL_MACHINE" + File.separator + getRegistrySubKeyLocation(productID) + "\" " + "\"" + backUpFile + "\"");
            process.waitFor();
            int status = process.exitValue();
            if (status == 1) {
               LOGGER.log(Level.SEVERE, "An I/O Error occurred when executing reg export command.");

               String line;
               try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                  while ((line = reader.readLine()) != null) {
                     LOGGER.log(Level.SEVERE, line);
                  }
               }
            }

            var30 = status == 0;
         } catch (IOException var27) {
            LOGGER.log(Level.SEVERE, "Error occurred while executing reg export command.");
            LOGGER.log(Level.SEVERE, var27.getMessage(), (Throwable)var27);
            return false;
         } catch (InterruptedException var28) {
            LOGGER.log(Level.SEVERE, var28.getMessage(), (Throwable)var28);
            return false;
         } finally {
            if (isAlive(process)) {
               process.destroy();
            }
         }

         return var30;
      } else {
         return false;
      }
   }

   public static boolean importRegistryEntries(String regFilepath) {
      if (!OSCheckUtil.isWindowsPlatform()) {
         return false;
      } else if (!isJavaStartedAsAdmin()) {
         LOGGER.log(Level.SEVERE, "Admin privileges required to perform registry import operation.");
         return false;
      } else {
         File regFile = new File(regFilepath).getAbsoluteFile();
         if (!regFile.exists()) {
            LOGGER.log(Level.SEVERE, "Registry file path : {0} doesn't exists.", regFilepath);
            return false;
         } else if (!regFilepath.endsWith(".reg")) {
            LOGGER.log(Level.SEVERE, "Registry file path must end with .reg extension.");
            return false;
         } else {
            Process process = null;

            boolean var30;
            try {
               process = Runtime.getRuntime().exec("reg import \"" + regFilepath + "\"");
               process.waitFor();
               int status = process.exitValue();
               if (status == 1) {
                  LOGGER.log(Level.SEVERE, "An I/O error occurred when executing reg import command.");

                  String line;
                  try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                     while ((line = reader.readLine()) != null) {
                        LOGGER.log(Level.SEVERE, line);
                     }
                  }
               }

               var30 = status == 0;
            } catch (IOException var27) {
               LOGGER.log(Level.SEVERE, "Error occurred while executing reg import command.");
               LOGGER.log(Level.SEVERE, var27.getMessage(), (Throwable)var27);
               return false;
            } catch (InterruptedException var28) {
               LOGGER.log(Level.SEVERE, var28.getMessage(), (Throwable)var28);
               return false;
            } finally {
               if (isAlive(process)) {
                  process.destroy();
               }
            }

            return var30;
         }
      }
   }

   private static String readValueWithRegCommand(String path, String key) throws IOException {
      String installLocation = null;
      if (OSCheckUtil.isWindowsPlatform()) {
         StringBuilder builder = new StringBuilder();
         Process process = Runtime.getRuntime().exec("reg query \"HKEY_LOCAL_MACHINE" + File.separator + path + "\" /v " + key);

         try {
            String line;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
               while ((line = reader.readLine()) != null) {
                  if (line.contains("REG_")) {
                     StringTokenizer tokenizer = new StringTokenizer(line, " \t");

                     while (tokenizer.hasMoreTokens()) {
                        String token = tokenizer.nextToken();
                        if (token.startsWith("REG_")) {
                           builder.append("\t ");
                        } else {
                           builder.append(token).append(" ");
                        }
                     }

                     String[] arr = builder.toString().split("\t");
                     if (arr[0].trim().equals(key)) {
                        installLocation = arr[1].trim();
                        break;
                     }

                     builder.setLength(0);
                  }
               }
            }
         } finally {
            if (isAlive(process)) {
               process.destroy();
            }
         }
      }

      return installLocation;
   }

   public static Map<String, String> readValuesWithRegCommand(String path) throws IOException {
      Map<String, String> map = new HashMap<>();
      if (OSCheckUtil.isWindowsPlatform()) {
         Process process = Runtime.getRuntime().exec("reg query \"HKEY_LOCAL_MACHINE" + File.separator + path + "\"");

         try {
            String line;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
               while ((line = reader.readLine()) != null) {
                  if (line.contains("REG_")) {
                     StringTokenizer tokenizer = new StringTokenizer(line, " \t");
                     StringBuilder builder = new StringBuilder();

                     while (tokenizer.hasMoreTokens()) {
                        String token = tokenizer.nextToken();
                        if (token.startsWith("REG_")) {
                           builder.append("\t ");
                        } else {
                           builder.append(token).append(" ");
                        }
                     }

                     String[] arr = builder.toString().split("\t");
                     map.put(arr[0].trim(), arr[1].trim());
                     builder.setLength(0);
                  }
               }
            }
         } finally {
            if (isAlive(process)) {
               process.destroy();
            }
         }
      }

      return map;
   }

   public static boolean isJavaStartedAsAdmin() {
      if (OSCheckUtil.isWindowsPlatform()) {
         try {
            Process p = Runtime.getRuntime().exec("reg query \"HKU\\S-1-5-19\"");
            p.waitFor();
            int exitValue = p.exitValue();
            return exitValue == 0;
         } catch (Exception var2) {
            LOGGER.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
         }
      }

      return false;
   }

   private static boolean isRegEditServiceRunning() {
      boolean isRunning = false;
      if (OSCheckUtil.isWindowsPlatform()) {
         try {
            Process p = Runtime.getRuntime()
               .exec(
                  System.getenv("windir") + File.separator + "system32" + File.separator + "tasklist.exe" + " " + "/fi" + " " + "\"IMAGENAME eq regedit.exe\""
               );

            String line;
            try (BufferedReader input = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
               while ((line = input.readLine()) != null) {
                  if (!line.isEmpty() && line.contains("regedit.exe")) {
                     isRunning = true;
                     break;
                  }
               }
            }

            p.destroy();
         } catch (IOException var15) {
            LOGGER.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
         }
      }

      return isRunning;
   }

   public static boolean isAlive(Process process) {
      try {
         if (process != null) {
            process.exitValue();
         }

         return false;
      } catch (IllegalThreadStateException var2) {
         return true;
      }
   }
}
