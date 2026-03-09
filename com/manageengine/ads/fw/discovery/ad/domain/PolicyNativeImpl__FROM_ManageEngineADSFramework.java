package com.manageengine.ads.fw.discovery.ad.domain;

import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Logger;

public class PolicyNativeImpl implements ADDiscoveryNativeInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void getDetails(Properties domainDetails, ADDiscoveryDBInterface domainDB, boolean deleteAndUpdate) throws Exception {
      if (deleteAndUpdate) {
         domainDB.deleteDetails(domainDetails);
      }

      String domainName = domainDetails.getProperty("DOMAIN_NAME");
      Properties p1 = ADSNativeHandler.getPasswordPolicy(domainDetails);
      Properties p2 = ADSNativeHandler.getAccountLockOutPolicy(domainDetails);
      Properties p = new Properties();
      p.put("DOMAIN_NAME", domainName);
      p.put("PSWD_POLICY", p1);
      p.put("ACCOUNT_POLICY", p2);
      String domainFuncLevel = domainDetails.getProperty("DOMAIN_FUNCTIONAL_LEVEL");
      if (domainFuncLevel != null && (domainFuncLevel.equalsIgnoreCase("Windows Server 2008") || domainFuncLevel.equalsIgnoreCase("Windows Server 2008 R2"))) {
         ArrayList psoList = ADSNativeHandler.getPasswordSettingObjects(domainDetails);
         p.put("PSO_LIST", psoList);
      }

      domainDB.addDetails(p);
   }
}
