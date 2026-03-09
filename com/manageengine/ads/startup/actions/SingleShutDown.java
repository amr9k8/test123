package com.manageengine.ads.startup.actions;

import com.manageengine.ads.startup.util.RegistryUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SingleShutDown {
   private static Logger logger = Logger.getLogger("StopLog");

   public static void stopIntegratedProducts(String integratedProducts) {
      integratedProducts = integratedProducts.replaceAll("\"", "&quot;");
      String serverHome = new File(System.getProperty("server.home")).getAbsolutePath();
      String homeDir = serverHome.replaceFirst("\\\\bin\\\\..", "");

      try {
         String executionLocation = "bin";
         String shutDownBatFileName = "SingleShutDown.bat";
         String executionCommandFormat = "\"%s\" \"%s\" \"%s\"";
         executionLocation = homeDir + File.separator + executionLocation;
         String[] command = new String[]{
            executionLocation + File.separator + "adsf" + File.separator + shutDownBatFileName,
            "\"" + executionLocation + "\"",
            "\"" + integratedProducts + "\""
         };
         logger.log(Level.INFO, "Command : " + Arrays.toString((Object[])command));
         StartupUtil.executeCommand(command);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in stopIntegratedProducts " + var7.getMessage());
      }
   }

   public static void main(String[] args) throws Exception {
      SingleShutDown shutDownObject = new SingleShutDown();
      shutDownObject.executeShutDown(args[0]);
   }

   public void executeShutDown(String integratedProducts) {
      try {
         integratedProducts = integratedProducts.replaceAll("&quot;", "\"");
         JSONArray productList = new JSONArray(integratedProducts);
         String executionCommand = "ADSShutdown.bat";
         String executionCommandFormat = "\"%s\" \"%s\"";

         for (int i = 0; i < productList.length(); i++) {
            String executionLocation = "bin";
            Object currentObj = productList.get(i);
            String productTagName = null;
            String productGUID = null;
            if (currentObj instanceof JSONObject) {
               JSONObject productDetails = (JSONObject)currentObj;
               productTagName = (String)productDetails.get("TAG_NAME");
               productGUID = (String)productDetails.get("GUID");
            }

            String installationPath = RegistryUtil.getInstalledLocation(productGUID);
            if (installationPath != null) {
               String targetLocation = installationPath.trim() + File.separator + executionLocation;
               if (!new File(targetLocation + File.separator + executionCommand).exists()) {
                  executionLocation = targetLocation + File.separator + "adsf";
               } else {
                  executionLocation = targetLocation;
               }

               String[] command = new String[]{executionLocation + File.separator + executionCommand, targetLocation};
               logger.log(Level.INFO, "ProductName :: " + productTagName + " - Command : " + Arrays.toString((Object[])command));
               StartupUtil.executeCommand(command);
            }
         }

         try {
            Thread.sleep(5000L);
            System.exit(0);
         } catch (Exception var13) {
            var13.printStackTrace();
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception in executeShutDown : " + var14.getMessage());
      }
   }
}
