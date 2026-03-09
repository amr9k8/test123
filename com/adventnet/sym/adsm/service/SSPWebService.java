package com.adventnet.sym.adsm.service;

import com.adventnet.mfw.service.WebService;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SSPWebService extends WebService {
   private static final Logger LOGGER = Logger.getLogger(SSPWebService.class.getName());

   public void start() throws Exception {
      boolean isEncryptionEnabled = Boolean.valueOf(ADSSPPersUtil.getSyMParameter("IS_ENCRYPTION_ENABLED"));
      if (ClusterUtil.isClusteringEnabled() && !"Node1".equalsIgnoreCase(ClusterUtil.getCurrNodeName())) {
         isEncryptionEnabled = Boolean.valueOf(ClusterUtil.getClusterParam("IS_KEYSTORE_ENCRYPTION_ENABLED_" + ClusterUtil.getCurrNodeName()));
      }

      if (isEncryptionEnabled) {
         String keystorePass;
         if (ClusterUtil.isClusteringEnabled() && !ClusterUtil.isPrimaryNode()) {
            keystorePass = ClusterUtil.getClusterParam("KEYSTORE_PASSWORD_" + ClusterUtil.getCurrNodeName());
         } else {
            keystorePass = ADSSPPersUtil.getEncryptedKeyStorePassword();
         }

         System.setProperty("adssp.keystorePass", keystorePass);
      } else {
         String keystorePassInXML = ADSSPPersUtil.getKeyStorePassword("..\\conf\\Server.xml");
         if (keystorePassInXML != null && keystorePassInXML.equals("${adssp.keystorePass}")) {
            LOGGER.log(Level.INFO, "Reverting property in keystorePass with plaintext in server.xml");
            String keystorePass;
            if (ClusterUtil.isClusteringEnabled() && !ClusterUtil.isPrimaryNode()) {
               keystorePass = ClusterUtil.getClusterParam("KEYSTORE_PASSWORD_" + ClusterUtil.getCurrNodeName(), "adventnet");
            } else {
               keystorePass = ADSSPPersUtil.getEncryptedKeyStorePassword();
            }

            ADSSPPersUtil.setKeyStorePassword("..\\conf\\Server.xml", keystorePass);
         }
      }

      LOGGER.log(Level.INFO, "Starting tomcat service");
      super.start();
   }
}
