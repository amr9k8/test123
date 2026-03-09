package com.manageengine.ads.fw.onpremise.healthmonitor.adapter;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

public abstract class HealthDataProvider {
   public JSONObject fetchHealthData(Long productId) {
      List<Long> productList = new ArrayList<>();
      productList.add(productId);
      return this.fetchHealthData(productList).getJSONObject(String.valueOf(productId));
   }

   public abstract JSONObject fetchHealthData(List<Long> var1);
}
