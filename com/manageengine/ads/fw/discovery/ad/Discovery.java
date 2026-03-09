package com.manageengine.ads.fw.discovery.ad;

import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

class Discovery implements Runnable {
   public static Logger logger = Logger.getLogger("ADSLogger");
   public Properties domainDetails;

   public Discovery(Properties details) {
      this.domainDetails = details;
   }

   @Override
   public void run() {
      try {
         ADDiscoveryModuleHandler.updateDomainModules(this.domainDetails);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occured in DomainDiscovery : " + var2);
      }
   }
}
