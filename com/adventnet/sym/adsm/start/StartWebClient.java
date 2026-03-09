package com.adventnet.sym.adsm.start;

import com.adventnet.start.InvokeClass;
import com.adventnet.start.StartupUtil;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StartWebClient implements InvokeClass {
   protected static Logger logger = Logger.getLogger("StartLog");

   @Override
   public void executeProgram(Properties additionalParams, String[] args) {
      String confFileName = (String)additionalParams.get("client_startup_settings_filename");
      if (confFileName != null) {
         try {
            Properties props = StartupUtil.getProperties(confFileName);
            String launchClient = props.getProperty("LAUNCH_BROWSER_CLIENT");
            if (launchClient == null || launchClient.equalsIgnoreCase("true")) {
               String command = (String)additionalParams.get("command");
               String bindAddr = SDInstallUtil.getWebServerAddr(null);

               try {
                  command = command
                     + com.manageengine.ads.startup.util.StartupUtil.getProductURL(additionalParams.getProperty("ProductName"), new Boolean[]{false}).trim();
                  command = command + "/adminLogin.cc";
                  logger.log(Level.INFO, "command to start web client :" + command);
                  Runtime.getRuntime().exec(command);
               } catch (Exception var9) {
                  throw new RuntimeException("Error occured while trying to start ADSelfService Client", var9);
               }
            }
         } catch (Exception var10) {
            logger.log(Level.INFO, "Caught exception while retrieving client parameter LAUNCH_BROWSER_CLIENT." + var10);
         }
      }
   }
}
