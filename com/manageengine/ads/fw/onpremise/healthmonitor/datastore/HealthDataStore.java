package com.manageengine.ads.fw.onpremise.healthmonitor.datastore;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.healthmonitor.adapter.HealthDataProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class HealthDataStore {
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private static volatile HealthDataStore instance = null;
   private Map<Long, JSONObject> productHealthDataMap;

   private HealthDataStore() {
   }

   public static HealthDataStore getInstance() {
      if (instance == null) {
         synchronized (HealthDataStore.class) {
            if (instance == null) {
               instance = new HealthDataStore();
               instance.productHealthDataMap = Collections.synchronizedMap(new HashMap<>());
            }
         }
      }

      return instance;
   }

   private void updateProductHealthData(Long productId, JSONObject healthData) {
      this.productHealthDataMap.put(productId, healthData);
   }

   public JSONArray getProductHealthData(Long productId, boolean... useCache) {
      JSONArray result = new JSONArray();

      try {
         if (productId != null && !this.productHealthDataMap.containsKey(productId) || useCache.length > 0 && !useCache[0]) {
            this.repopulateProductHealthData(productId);
         }

         if (productId == null) {
            for (Long pid : this.productHealthDataMap.keySet()) {
               result.put(this.productHealthDataMap.get(pid));
            }
         } else {
            result.put(this.productHealthDataMap.get(productId));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "HealthDataStore.getProductHealthData() failed. " + var6);
      }

      return result;
   }

   private void clearProductHealthCache() {
      this.productHealthDataMap.clear();
   }

   public void repopulateProductHealthData(Long integratedProductId) {
      try {
         List<Long> productList;
         if (integratedProductId != null && CommonUtil.isProductIntegrated(integratedProductId)) {
            this.productHealthDataMap.remove(integratedProductId);
            productList = new ArrayList<>();
            productList.add(integratedProductId);
         } else {
            this.clearProductHealthCache();
            productList = CommonUtil.getIntegratedProductDetailsID(CommonUtil.getProductName());
         }

         HealthDataProvider healthDataProvider = (HealthDataProvider)ObjectFactory.getInstance().getImpl("HEALTH_MONITOR_DATA_PROVIDER");
         JSONObject integratedProductsHealth = healthDataProvider.fetchHealthData(productList);

         for (int i = 0; i < productList.size(); i++) {
            this.updateProductHealthData(productList.get(i), integratedProductsHealth.getJSONObject(String.valueOf(productList.get(i))));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "HealthDataStore.repopulateProductHealthData() failed for productID-" + integratedProductId + " " + var6);
      }
   }
}
