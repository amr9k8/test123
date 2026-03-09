package com.manageengine.ads.fw.discovery.ad.domain;

import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Logger;

public class GCsNativeImpl implements ADDiscoveryNativeInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void getDetails(Properties domainDetails, ADDiscoveryDBInterface domainDB, boolean deleteAndUpdate) throws Exception {
      if (deleteAndUpdate) {
         domainDB.deleteDetails(domainDetails);
      }

      ArrayList gcList = ADSNativeHandler.getGCs(domainDetails);
      domainDetails.put("GC_LIST", gcList);
      domainDB.addDetails(domainDetails);
   }
}
