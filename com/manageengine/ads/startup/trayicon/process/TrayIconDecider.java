package com.manageengine.ads.startup.trayicon.process;

import com.manageengine.ads.startup.process.ExecutionDecider;
import com.manageengine.ads.startup.util.StartupUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TrayIconDecider implements ExecutionDecider {
   @Override
   public boolean canExecute(Properties additionalParams) {
      Logger logger = Logger.getLogger("StartLog");
      boolean launchTray = true;
      String confFileName = (String)additionalParams.get("client_startup_settings_filename");
      if (confFileName != null) {
         try {
            Properties props = StartupUtil.getProperties(confFileName);
            launchTray = Boolean.parseBoolean(props.getProperty("LAUNCH_TRAY_ICON"));
         } catch (Exception var6) {
            logger.log(Level.INFO, "Exception while reading " + confFileName + " :: " + var6.getMessage());
         }
      }

      logger.log(Level.INFO, " Launch TrayIcon :: " + launchTray);
      return launchTray;
   }
}
