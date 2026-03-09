package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.util.UUID;
import java.util.logging.Logger;

public class RestAPIKey {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static RestAPIKey instance = null;
   private static String key = null;
   private static Long generatedTime = null;

   public static synchronized RestAPIKey getInstance() {
      if (instance == null) {
         instance = new RestAPIKey();
      }

      return instance;
   }

   public static void generateKey() {
      Long cT = System.currentTimeMillis();
      key = UUID.randomUUID().toString();
      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
         key = key + "_" + ClusterUtil.getCurrNodeName();
      }

      generatedTime = cT;
   }

   public static String getKey() {
      Long cT = System.currentTimeMillis();
      if (key == null || generatedTime + 120000L < cT) {
         generateKey();
      }

      return key;
   }
}
