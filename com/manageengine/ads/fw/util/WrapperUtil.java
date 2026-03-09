package com.manageengine.ads.fw.util;

import com.manageengine.ads.fw.ha.HAClusterUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperGroup;
import org.tanukisoftware.wrapper.WrapperManager;

public class WrapperUtil {
   public static boolean isServiceInstalled = false;
   private static int setInstallStatus = 0;
   public static final int SERVICE_NOT_INSTALLED = 0;
   public static final int SERVICE_INSTALLED = 1;
   public static final int SERVICE_RUNNING = 2;
   public static final int SERVICE_IS_INTERACTIVE = 4;
   public static final int SERVICE_IS_AUTOMATIC = 8;
   public static final int SERVICE_IS_MANUAL = 16;
   public static final int SERVICE_STARTUP_DISABLED = 32;
   public static final int QUERY_FAILURE = 32768;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String serviceName;

   public static boolean isInstalledAsService() {
      return ADSNativeHandler.isServiceInstalled(serviceName);
   }

   public static void installAsService() {
      try {
         Process p = Runtime.getRuntime().exec("cmd /c start /b wrapper.exe -i ..\\conf\\wrapper.conf");
         isServiceInstalled = true;
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }

   public static boolean installServiceWithCredentials(JSONObject cred) {
      ArrayList<String> params = new ArrayList<>();

      try {
         if (!ADSNativeHandler.authenticateADCredentials(cred.optString("DOMAIN", null), cred.optString("ACCOUNT_NAME", null), cred.optString("PASSWORD", null))
            )
          {
            return false;
         }

         isServiceInstalled = false;
         params.add("wrapper.exe");
         params.add("-i");
         params.add("..\\conf\\wrapper.conf");
         params.add("wrapper.ntservice.account=" + cred.optString("DOMAIN", null) + "\\" + cred.optString("ACCOUNT_NAME", null));
         params.add("wrapper.ntservice.password=" + cred.optString("PASSWORD", null));

         for (String line : ProcessUtil.executeAndGetOutput(params, null)) {
            if (line.contains(HAClusterUtil.getWrapperProperty("wrapper.ntservice.displayname")) && !line.contains("not installed")) {
               isServiceInstalled = true;
               break;
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return isServiceInstalled;
   }

   public static JSONObject getServiceCredential() {
      String id = CommonUtil.getProductParamValue(CommonUtil.getProductId(), "SERVICE_CREDENTIAL_ID");
      return CommonUtil.getServiceCredential(id);
   }

   public static boolean isRunningWithPrivilege(String securityGroupName) {
      boolean hasPrivilege = false;

      try {
         for (WrapperGroup wg : WrapperManager.getUser(true).getGroups()) {
            if (wg.getGroup().equalsIgnoreCase(securityGroupName)) {
               hasPrivilege = true;
               break;
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return hasPrivilege;
   }

   public static boolean updateServiceCredentials(JSONObject cred) {
      try {
         String result = null;
         Process updateProcess = null;
         if (!ADSNativeHandler.authenticateADCredentials(cred.optString("DOMAIN", null), cred.optString("ACCOUNT_NAME", null), cred.optString("PASSWORD", null))
            )
          {
            return false;
         }

         String productName = HAClusterUtil.getWrapperProperty("wrapper.ntservice.name");
         updateProcess = Runtime.getRuntime()
            .exec(
               "sc config \""
                  + productName
                  + "\" obj=\""
                  + cred.optString("DOMAIN", null)
                  + "\\"
                  + cred.optString("ACCOUNT_NAME", null)
                  + "\" password=\""
                  + cred.optString("PASSWORD", null)
                  + "\""
            );
         BufferedReader in = new BufferedReader(new InputStreamReader(updateProcess.getInputStream()));

         while ((result = in.readLine()) != null) {
            if (result.contains("SUCCESS")) {
               return true;
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }

   public static void stopWrapper(boolean isRestart) {
      try {
         File serviceFile = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "wrapper.service");
         if (WrapperManager.isLaunchedAsService()) {
            if (!serviceFile.exists()) {
               logger.log(Level.INFO, "wrapper.service file creation status : {0}", serviceFile.createNewFile());
            }
         } else if (serviceFile.exists()) {
            com.manageengine.ads.fw.onpremise.util.FileUtil.deleteFile(serviceFile);
         }

         if (isRestart) {
            WrapperManager.restartAndReturn();
         } else {
            WrapperManager.stopAndReturn(0);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception while wrapper stop ", (Throwable)var2);
      }
   }

   static {
      try {
         serviceName = HAClusterUtil.getWrapperProperty("wrapper.ntservice.name");
      } catch (Exception var1) {
         var1.printStackTrace();
         serviceName = CommonUtil.getProductDisplayName();
      }
   }
}
