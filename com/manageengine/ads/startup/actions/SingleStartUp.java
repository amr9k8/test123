package com.manageengine.ads.startup.actions;

import com.manageengine.ads.startup.util.RegistryUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SingleStartUp {
   private static Logger logger = Logger.getLogger("StartLog");

   public static void startIntegratedProducts(String integratedProducts) {
      integratedProducts = integratedProducts.replaceAll("\"", "&quot;");
      String serverHome = new File(System.getProperty("server.home")).getAbsolutePath();
      String homeDir = serverHome.replaceFirst("\\\\bin\\\\..", "");

      try {
         String executionLocation = "bin";
         String startUpBatFileName = "SingleStartup.bat";
         String executionCommandFormat = "\"%s\" \"%s\" \"%s\"";
         executionLocation = homeDir + File.separator + executionLocation;
         String[] commands = new String[]{
            executionLocation + File.separator + "adsf" + File.separator + startUpBatFileName,
            "\"" + executionLocation + "\"",
            "\"" + integratedProducts + "\""
         };
         logger.log(Level.INFO, "Command : " + Arrays.toString((Object[])commands));
         StartupUtil.executeCommand(commands);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in integrated products startup " + var7.getMessage());
      }
   }

   public static void main(String[] args) throws Exception {
      SingleStartUp startUpObject = new SingleStartUp();
      startUpObject.executeStartUp(args[0]);
   }

   public void executeStartUp(String integratedProducts) {
      try {
         integratedProducts = integratedProducts.replaceAll("&quot;", "\"");
         JSONArray productList = new JSONArray(integratedProducts);
         String executionLocation = "bin";
         String executionCommand = "ADSStartup.bat";
         String executionCommandFormat = "\"%s\" \"%s\" %s %s";
         String startupMode = isRunningAsService(null) ? "service" : "console";

         for (int i = 0; i < productList.length(); i++) {
            Object currentObj = productList.get(i);
            String productTagName = null;
            String productGUID = null;
            String showGUI = "false";
            if (currentObj instanceof JSONObject) {
               JSONObject productDetails = (JSONObject)currentObj;
               productTagName = (String)productDetails.get("TAG_NAME");
               showGUI = productDetails.has("SHOW_SPLASHSCREEN") ? (String)productDetails.get("SHOW_SPLASHSCREEN") : "false";
               productGUID = (String)productDetails.get("GUID");
            } else {
               productTagName = (String)currentObj;
            }

            String installationPath = RegistryUtil.getInstalledLocation(productGUID);
            if (installationPath != null) {
               String targetLocation = installationPath.trim() + File.separator + executionLocation;
               if (!new File(targetLocation + File.separator + executionCommand).exists()) {
                  targetLocation = targetLocation + File.separator + "adsf";
               }

               String command = String.format(executionCommandFormat, targetLocation + File.separator + executionCommand, targetLocation, startupMode, showGUI);
               logger.log(Level.INFO, "ProductTagName :: " + productTagName + " - Command : " + command);
               String[] commands = new String[]{targetLocation + File.separator + executionCommand, targetLocation, startupMode, showGUI};
               StartupUtil.executeCommand(commands);
            }
         }

         try {
            Thread.sleep(5000L);
            System.exit(0);
         } catch (Exception var16) {
            var16.printStackTrace();
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, var17.getMessage());
      }
   }

   public static boolean isRunningAsService(String homeDir) {
      try {
         String line = null;
         Process startUpModequery = null;
         String wrapperConf = ".." + File.separator + "conf" + File.separator + "wrapper.conf";
         if (homeDir == null) {
            startUpModequery = Runtime.getRuntime().exec("wrapper.exe -q \"" + wrapperConf + "\"");
         } else {
            startUpModequery = Runtime.getRuntime().exec("wrapper.exe -q \"" + wrapperConf + "\"", null, new File(homeDir));
         }

         BufferedReader in = new BufferedReader(new InputStreamReader(startUpModequery.getInputStream()));

         while ((line = in.readLine()) != null) {
            if (line.contains("Running: Yes")) {
               return true;
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }
}
