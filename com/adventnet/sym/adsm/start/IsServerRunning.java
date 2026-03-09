package com.adventnet.sym.adsm.start;

import com.adventnet.start.OutputProcesser;
import com.adventnet.sym.adsm.start.util.SDClientUtil;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import java.util.Properties;

public class IsServerRunning implements OutputProcesser {
   String urlStr = "http://";

   @Override
   public boolean hasProcessStarted(Properties additionalParams) {
      try {
         SDClientUtil sdClientUtil = new SDClientUtil();
         int webPort = SDInstallUtil.getWebServerPort(additionalParams.getProperty("WebServerPortFileName"));
         String serverAddr = SDInstallUtil.getWebServerAddr(additionalParams.getProperty("WebServerPortFileName"));
         String contextPath = SDInstallUtil.getContextPathName(additionalParams.getProperty("WebServerPortFileName"));
         String url = this.urlStr;
         this.urlStr = this.urlStr + serverAddr + ":" + webPort;
         if (contextPath != null && !contextPath.equals("")) {
            this.urlStr = this.urlStr + (contextPath.startsWith("/") ? contextPath : "/" + contextPath);
         }

         boolean canIStart = sdClientUtil.isServerAlreadyRunning(this.urlStr);
         System.out.println("Is Server Running ::::" + canIStart);
         System.out.println("THE URL STRING FOR START IS ::::" + url + new Integer(webPort));
         return canIStart;
      } catch (Exception var8) {
         throw new RuntimeException("Exception occured while trying to check if server is running", var8);
      }
   }

   @Override
   public boolean processOutput(String op) {
      return false;
   }

   @Override
   public boolean processError(String op) {
      return false;
   }

   @Override
   public void endStringReached() {
   }

   @Override
   public void terminated() {
   }
}
