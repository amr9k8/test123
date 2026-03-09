package com.manageengine.adssp.server.api;

import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterException;
import com.manageengine.ads.fw.onpremise.loadbalancing.LoadBalancerPreCheck;
import com.manageengine.adssp.server.configuration.mfa.SmartCardConfigHandler;

public class ADSLBPrecheckImpl implements LoadBalancerPreCheck {
   public boolean createClusterPreCheck() throws Exception {
      if (SmartCardConfigHandler.isAnySmartCardConfigEnabled()) {
         throw new ClusterException("ads.cluster.smartcard.precheck.mfa.configured");
      } else if (SmartCardHandler.isAnySmartCardConfigEnabled()) {
         throw new ClusterException("ads.cluster.smartcard.precheck.configured");
      } else {
         return true;
      }
   }
}
