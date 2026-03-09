package com.manageengine.ads.fw.roboupdate.process;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.installer.UpdateManager;
import com.zoho.tools.util.FileUtil;
import java.io.File;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;

public class PPMInstaller implements ProcessorInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public Properties preInstall(String version, String buildNo, String ppmLocation) {
      logger.log(Level.INFO, "InstallPPMProcessor preInstall : " + version + " : " + buildNo + " : " + ppmLocation);
      Properties prop = new Properties();

      try {
         prop.put("STATUS_MESSAGE", "Pre Install sucess");
         prop.put("STATUS", "true");
         this.copyJCEJars(buildNo);
      } catch (Exception var6) {
      }

      return prop;
   }

   @Override
   public Properties install(JSONObject patchDetails, RoboUpdateInfoParser parser) {
      Properties prop = new Properties();

      try {
         String homeDir = System.getProperty("user.dir");
         int m = homeDir.lastIndexOf("\\");
         homeDir = homeDir.substring(0, m);
         int errorCode = 0;
         boolean updateStatus = false;
         String productError = null;

         try {
            String ppmPatch = patchDetails.optString("patchFile", null);
            String ppmFileName = ppmPatch.substring(ppmPatch.lastIndexOf("/") + 1);
            System.setProperty("IsWebUpdate", "true");
            System.setProperty("server.home", homeDir);
            String ppmNameFullPath = homeDir + "\\patch\\roboupdate\\" + ppmFileName;
            String[] arg = new String[]{"-u", "conf", "-h", homeDir, "-c", "-option", "i", "-ppmPath", ppmNameFullPath};
            this.replaceScriptFile(homeDir, parser);
            UpdateManagerUtil.setHomeDirectory(homeDir);
            UpdateManager um = new UpdateManager(arg);
            UpdateManager.initLog(homeDir, "conf");
            um.init();
            updateStatus = UpdateManagerUtil.getTaskStatus();

            try {
               errorCode = UpdateManager.getUpdateState().getErrorCode();
               Hashtable<String, String> hash = UpdateManager.getProductStats();
               logger.log(Level.INFO, "ProductStats returned by PPM : " + hash);

               for (String key : hash.keySet()) {
                  prop.put(key, hash.get(key));
               }

               productError = UpdateManager.getProductStat("PRODUCT_ERROR");
            } catch (NoSuchMethodError var20) {
               prop.put("ERROR_MESSAGE", var20.getMessage());
            }
         } catch (Exception var21) {
            var21.printStackTrace();
         }

         if (updateStatus) {
            prop.put("STATUS_MESSAGE", "PATCH APPLIED");
         } else {
            if (System.getProperty("UPDATE_FAILURE_MESSAGE") != null) {
               prop.put("STATUS_MESSAGE", "UPDATE_FAILURE_MESSAGE");
            }

            String updateStep = System.getProperty("UPDATE_STEP");
            if (updateStep != null && Long.parseLong(updateStep) < 8L) {
               String updateMessage = System.getProperty("UPDATE_MESSAGE");
               if (updateMessage != null && Long.parseLong(updateMessage) == 0L) {
                  prop.put("STATUS_MESSAGE", "RESTART FOR NEW INSTALLER");
               } else {
                  prop.put("STATUS_MESSAGE", "PATCH PREUPDATE FAILED");
               }
            } else {
               prop.put("STATUS_MESSAGE", "PATCH FAILED");
               if (errorCode != 0) {
                  prop.put("ERROR_CODE", Integer.toString(errorCode));
               }

               if (productError != null) {
                  try {
                     errorCode = Integer.parseInt(productError);
                     prop.put("ERROR_CODE", Integer.toString(errorCode));
                  } catch (Exception var19) {
                     prop.put("PRODUCT_ERROR", productError);
                  }
               }
            }
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      }

      return prop;
   }

   private void replaceScriptFile(String path, RoboUpdateInfoParser parser) {
      try {
         Properties props = parser.getProcessProperties("InstallPatch");
         String scriptFileName = props.getProperty("um.bat");
         if (scriptFileName != null) {
            File ppmScripFile = new File(
               path + File.separator + "Patch" + File.separator + "Roboupdate" + File.separator + "temp" + File.separator + scriptFileName
            );
            File existingScriptFile = new File(path + File.separator + scriptFileName);
            if (ppmScripFile.exists() && existingScriptFile.exists()) {
               if (FileUtil.isFilesDiffer(ppmScripFile, existingScriptFile)) {
                  File backupScriptFile = new File(
                     path + File.separator + "Patch" + File.separator + "Roboupdate" + File.separator + "backup" + File.separator + scriptFileName
                  );
                  FileUtils.copyFile(existingScriptFile, backupScriptFile);
                  FileUtils.copyFile(ppmScripFile, existingScriptFile);
                  logger.log(Level.INFO, "Successfully replaced the script File : " + scriptFileName);
               } else {
                  logger.log(Level.INFO, "No change in script file, so skipped file replacement");
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception occurred while replacing ScriptFile : " + var8);
      }
   }

   @Override
   public Properties revert(JSONObject patchDetails, RoboUpdateInfoParser parser, Long status) {
      try {
         String homeDir = System.getProperty("server.home");
         Properties props = parser.getProcessProperties("InstallPatch");
         String scriptFileName = props.getProperty("um.bat");
         if (scriptFileName != null) {
            File backupScriptFile = new File(
               homeDir + File.separator + "Patch" + File.separator + "Roboupdate" + File.separator + "backup" + File.separator + scriptFileName
            );
            if (backupScriptFile.exists()) {
               File existingScriptFile = new File(homeDir + File.separator + scriptFileName);
               FileUtils.copyFile(backupScriptFile, existingScriptFile);
               logger.log(Level.INFO, "Successfully reverted the script File : " + scriptFileName);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception occurred while revert backed ScriptFile : " + var9);
      }

      Properties prop = new Properties();
      prop.put("STATUS_MESSAGE", "Revert Pre Install Success");
      prop.put("STATUS", "true");
      return prop;
   }

   @Override
   public Properties postInstall(String version, String buildNo, String ppmLocation, boolean processStatus) {
      logger.log(Level.INFO, "InstallPPMProcessor postInstall : " + version + " : " + buildNo + " : " + ppmLocation + " : " + processStatus);
      return new Properties();
   }

   protected void copyJCEJars(String buildNo) {
      try {
         int keyLength = Cipher.getMaxAllowedKeyLength("AES");
         if (keyLength < 256) {
            String[] jceJars = new String[]{"local_policy.jar", "US_export_policy.jar"};
            String patchTmpPath = System.getProperty("server.home") + "/Patch/Roboupdate" + File.separator + "temp";
            String jrePath = File.separator + "jre" + File.separator + "lib" + File.separator + "security" + File.separator;

            for (int i = 0; i < jceJars.length; i++) {
               File srcFile = new File(patchTmpPath + jrePath + jceJars[i]);
               File destFile = new File(System.getProperty("server.home") + jrePath + jceJars[i]);
               if (srcFile.exists()) {
                  Logger.getLogger("ADSLogger").info("Going to copy Src:" + srcFile.getPath() + " Dest:" + destFile.getPath());
                  FileUtils.copyFile(srcFile, destFile);
               }
            }
         } else {
            logger.info("JCE Unlimited already exists" + keyLength);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }
}
