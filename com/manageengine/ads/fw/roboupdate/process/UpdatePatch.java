package com.manageengine.ads.fw.roboupdate.process;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.installer.UpdateManager;
import java.net.URLEncoder;
import java.util.Properties;

public class UpdatePatch {
   public static void doAction(String version, String buildNo, String ppmPatch) {
      try {
         Properties prop = new Properties();
         String homeDir = System.getProperty("user.dir");
         int m = homeDir.lastIndexOf("\\");
         homeDir = homeDir.substring(0, m);
         int errorCode = 0;
         boolean updateStatus = false;
         String productError = null;

         try {
            System.setProperty("IsWebUpdate", "true");
            System.setProperty("server.home", homeDir);
            String ppmNameFullPath = homeDir + "\\patch\\roboupdate\\" + ppmPatch;
            String[] arg = new String[]{"-u", "conf", "-h", homeDir, "-c", "-option", "i", "-ppmPath", ppmNameFullPath};
            UpdateManagerUtil.setHomeDirectory(homeDir);
            UpdateManager um = new UpdateManager(arg);
            UpdateManager.initLog(homeDir, "conf");
            um.init();
            updateStatus = UpdateManagerUtil.getTaskStatus();

            try {
               errorCode = UpdateManager.getUpdateState().getErrorCode();
               productError = UpdateManager.getProductStat("PRODUCT_ERROR");
            } catch (NoSuchMethodError var15) {
               prop.put("ERROR_MESSAGE", var15.getMessage());
            }
         } catch (Exception var16) {
            var16.printStackTrace();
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
                  } catch (Exception var14) {
                     prop.put("PRODUCT_ERROR", productError);
                  }
               }
            }
         }

         RoboUpdateProcessUtil.printMessage(prop.toString());
         String result = RoboUpdateProcessUtil.convertPropertiesToString(prop);
         RoboUpdateProcessUtil.printMessage(URLEncoder.encode(result, "UTF-8"));
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      System.exit(0);
   }
}
