package com.manageengine.ads.startup.trayicon.process;

import com.manageengine.ads.startup.process.ExecutionDecider;
import com.manageengine.ads.startup.util.ServerHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.util.Properties;

public class StartupDecider implements ExecutionDecider {
   String urlStr = null;

   @Override
   public boolean canExecute(Properties additionalParams) {
      boolean canStart = true;

      try {
         if (additionalParams.getProperty("ProductName") != null) {
            this.urlStr = StartupUtil.getProductURL(additionalParams.getProperty("ProductName"));
         } else {
            this.urlStr = "http://localhost:";
            int webPort = ServerHandler.getWebServerPort(additionalParams.getProperty("WebServerPortFileName"));
            this.urlStr = this.urlStr + webPort;
         }

         return !ServerHandler.isServerAlreadyRunning(this.urlStr);
      } catch (Exception var4) {
         throw new RuntimeException("Exception occured while trying to check if server is running", var4);
      }
   }
}
