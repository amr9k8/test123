package com.adventnet.persistence.fos;

import java.util.logging.Level;
import java.util.logging.Logger;

/** @deprecated */
public class IPHandler {
   private static final Logger OUT = Logger.getLogger(IPHandler.class.getName());

   protected static boolean addIP(FOSConfig config) throws Exception {
      int consecutiveFailureCount = 0;
      ipPrecheck(config);

      while (consecutiveFailureCount < config.ipCheckRetryCount()) {
         if (_addIP(config.publicIP(), config.publicIPIfName(), config.publicIPNetMask())) {
            int var2 = false;
            return true;
         }

         consecutiveFailureCount++;
         Thread.sleep(config.ipCheckIntervalInSecs() * 1000);
      }

      if (consecutiveFailureCount >= config.ipCheckRetryCount()) {
         if (!isInterfaceUp(config.publicIPIfName())) {
            config.errorHandler().handleError(new FOSException(FOSErrorCode.ERROR_IF_DOWN, "Network Interface Card is NOT working"));
         } else {
            config.errorHandler().handleError(new FOSException(FOSErrorCode.ERROR_IP_BINDING, "Not able to bind the 'public_ip' to this node"));
         }
      }

      return false;
   }

   private static boolean _addIP(String ipAddr, String ifName, String netmask) {
      try {
         int status = com.zoho.clustering.failover.FOSUtil.getInst().addIP(ipAddr, ifName, netmask);
         return status == 0;
      } catch (RuntimeException var4) {
         OUT.log(Level.SEVERE, "", (Throwable)var4);
         return false;
      }
   }

   protected static void deleteIP(FOSConfig config) throws Exception {
      int status = com.zoho.clustering.failover.FOSUtil.getInst().deleteIP(config.publicIP());
      if (status != 0) {
         config.errorHandler()
            .handleError(
               new FOSException(FOSErrorCode.ERROR_IP_UNBINDING, "Problem while starting FOS. Unbinding of public_ip failed with status [" + status + "]")
            );
      }
   }

   private static boolean isOtherNodePresentWithIP(FOSConfig config) throws Exception {
      deleteIP(config);

      for (int i = 0; i < 4; i++) {
         boolean isPresent = com.zoho.clustering.failover.FOSUtil.getInst().ping(config.publicIP());
         if (!isPresent) {
            return false;
         }

         Thread.sleep(1000L);
         i++;
      }

      return true;
   }

   private static boolean isInterfaceUp(String ifName) throws InterruptedException {
      for (int i = 0; i < 4; i++) {
         boolean isUp = com.zoho.clustering.failover.FOSUtil.getInst().isInterfaceUp(ifName);
         if (isUp) {
            return true;
         }

         Thread.sleep(1000L);
         i++;
      }

      return false;
   }

   private static void ipPrecheck(FOSConfig config) throws Exception {
      if (isOtherNodePresentWithIP(config)) {
         config.errorHandler().handleError(new FOSException(FOSErrorCode.ERROR_IP_CLASH, "Another node present in network with 'public_ip' binded to it"));
      }
   }

   public static boolean ping(String host) {
      return com.zoho.clustering.failover.FOSUtil.getInst().ping(host);
   }
}
