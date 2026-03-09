package com.manageengine.ads.startup.trayicon.process;

import com.manageengine.ads.startup.process.ExecutionDecider;
import com.manageengine.ads.startup.util.StartupUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WebClientDecider implements ExecutionDecider {
   @Override
   public boolean canExecute(Properties additionalParams) {
      Logger logger = Logger.getLogger("StartLog");
      boolean launchBrowser = true;
      String confFileName = (String)additionalParams.get("client_startup_settings_filename");
      if (confFileName != null) {
         try {
            Properties props = StartupUtil.getProperties(confFileName);
            String launchClient = props.getProperty("LAUNCH_BROWSER_CLIENT");
            launchBrowser = launchClient == null || !launchClient.equalsIgnoreCase("false");
         } catch (Exception var7) {
            logger.log(Level.INFO, "Exception while reading " + confFileName + " :: " + var7.getMessage());
         }
      }

      logger.log(Level.INFO, "Launch Browser : " + launchBrowser);
      return launchBrowser;
   }
}
