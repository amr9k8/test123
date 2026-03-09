package com.manageengine.ads.startup.trayicon.process;

import com.manageengine.ads.startup.process.ExecutionDecider;
import com.manageengine.ads.startup.util.StartupUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SplashScreenDecider implements ExecutionDecider {
   @Override
   public boolean canExecute(Properties additionalParams) {
      Logger logger = Logger.getLogger("StartLog");
      boolean launchSplash = true;
      String confFileName = (String)additionalParams.get("client_startup_settings_filename");
      if (confFileName != null) {
         try {
            Properties props = StartupUtil.getProperties(confFileName);
            launchSplash = props.getProperty("LAUNCH_SPLASH_SCREEN") != null ? Boolean.parseBoolean(props.getProperty("LAUNCH_SPLASH_SCREEN")) : launchSplash;
            if (!launchSplash) {
               props.setProperty("LAUNCH_SPLASH_SCREEN", "true");
               StartupUtil.storeProperties(props, confFileName);
            }
         } catch (Exception var6) {
            logger.log(Level.INFO, "Exception while reading " + confFileName + var6.getMessage());
         }
      }

      return launchSplash;
   }
}
