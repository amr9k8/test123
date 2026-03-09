package com.adventnet.sym.adsm.common.webclient.api;

import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.ssl.SSLImpl;
import com.manageengine.adssp.server.util.ADSSPPersUtil;

public class ADSCentralizedSSLAPI extends SSLImpl {
   public boolean isKeystoreEncryptionEnabled() {
      boolean isEncryptionEnabled = Boolean.valueOf(ADSSPPersUtil.getSyMParameter("IS_ENCRYPTION_ENABLED"));
      if (ClusterUtil.isClusteringEnabled() && !"Node1".equalsIgnoreCase(ClusterUtil.getCurrNodeName())) {
         isEncryptionEnabled = Boolean.valueOf(ClusterUtil.getClusterParam("IS_KEYSTORE_ENCRYPTION_ENABLED_" + ClusterUtil.getCurrNodeName()));
      }

      return isEncryptionEnabled;
   }

   public String getEncryptedKeystorePass() {
      return ADSMPersUtil.getEncryptedKeyStorePassword();
   }

   public String getMaskedKeystorePass() {
      return "${adssp.keystorePass}";
   }

   public void setEncryptedKeystorePass() {
      if (ClusterUtil.isClusteringEnabled() && !ClusterUtil.isPrimaryNode()) {
         ClusterUtil.setClusterParam("KEYSTORE_PASSWORD_" + ClusterUtil.getCurrNodeName(), this.keystorePass);
      } else {
         ADSMPersUtil.setEncryptedKeyStorePassword(this.keystorePass);
      }
   }

   public void setKeystoreEncryptionStatus(boolean status) {
      if (ClusterUtil.isClusteringEnabled() && !"Node1".equalsIgnoreCase(ClusterUtil.getCurrNodeName())) {
         ClusterUtil.setClusterParam("IS_KEYSTORE_ENCRYPTION_ENABLED_" + ClusterUtil.getCurrNodeName(), String.valueOf(status));
      } else {
         ADSMPersUtil.updateSyMParameter("IS_ENCRYPTION_ENABLED", String.valueOf(status));
      }
   }
}
