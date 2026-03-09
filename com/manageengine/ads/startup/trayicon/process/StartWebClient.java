package com.manageengine.ads.startup.trayicon.process;

import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.startup.process.InvokeClass;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StartWebClient implements InvokeClass {
   protected static Logger logger = Logger.getLogger("StartLog");

   @Override
   public void executeProgram(Properties additionalParams, String[] args) {
      try {
         String confFileName = (String)additionalParams.get("client_startup_settings_filename");
         if (confFileName != null) {
            try {
               Properties props = StartupUtil.getProperties(confFileName);
               String launchClient = props.getProperty("LAUNCH_BROWSER_CLIENT");
               String prodTagName = additionalParams.getProperty("ProductName");
               if (launchClient != null && launchClient.equalsIgnoreCase("false") && prodTagName.equals(StartupUtil.getProductTagName())) {
                  props.setProperty("LAUNCH_BROWSER_CLIENT", "true");
                  StartupUtil.storeProperties(props, confFileName);
                  return;
               }
            } catch (Exception var9) {
               logger.log(Level.INFO, "Caught exception while retrieving client parameter LAUNCH_BROWSER_CLIENT." + var9);
            }
         }

         Boolean useLocalHost = additionalParams.containsKey("UseLocalHost") ? Boolean.parseBoolean(additionalParams.getProperty("UseLocalHost")) : false;
         String urlStr = StartupUtil.getProductURL(additionalParams.getProperty("ProductName"), useLocalHost);
         urlStr = StartupUtil.getDefaultProductURL(urlStr);
         if (!useLocalHost && !urlStr.equalsIgnoreCase(urlStr)) {
            StartupUtil.deleteDefaultProductConf();
         }

         String command = (String)additionalParams.get("command");
         command = command + urlStr.trim();
         Runtime.getRuntime().exec(command);
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         if (dataProvider.isColdStart() && !CommonUtil.getProductDetails().getProperty("product.build_type").equalsIgnoreCase(CommonUtil.getProductTagName())) {
            this.updateWebclientParams();
         }
      } catch (Exception var10) {
         var10.printStackTrace();
         throw new RuntimeException("Error occured while trying to start ServiceDesk Client", var10);
      }
   }

   private void updateWebclientParams() {
      String confFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "client_params.conf";

      try {
         Properties props = StartupUtil.getProperties(confFileName);
         props.setProperty("LAUNCH_BROWSER_CLIENT", "true");
         props.setProperty("LAUNCH_SPLASH_SCREEN", "true");
         StartupUtil.storeProperties(props, confFileName);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }
}
