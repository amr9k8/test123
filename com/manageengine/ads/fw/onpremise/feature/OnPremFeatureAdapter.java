package com.manageengine.ads.fw.onpremise.feature;

import com.manageengine.ads.fw.common.feature.FeatureAdapter;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class OnPremFeatureAdapter implements FeatureAdapter {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public boolean isEnabled(String featureName) throws Exception {
      JSONObject feature = FeatureUtil.getFeatures().optJSONObject(featureName);
      return feature != null && feature.optBoolean("IS_ENABLED");
   }

   @Override
   public boolean isConfigured(String featureName) throws Exception {
      boolean isConfigured = false;

      try {
         if ("LOAD_BALANCING".equals(featureName)) {
            isConfigured = this.isEnabled(featureName) && ClusterUtil.isClusteringEnabled();
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return isConfigured;
   }

   @Override
   public void validateFeatureLimit(String featureName, Object... value) throws Exception {
   }

   @Override
   public void validateFeatureLimit(String featureName, JSONObject additionalInfo, Object... value) throws Exception {
   }

   @Override
   public void validateFeatureLimitAndPersist(String featureName, boolean action, long incOrDecBy, Method persistMethod, Object classInstance, Object... params) throws Exception {
      persistMethod.invoke(classInstance, params);
   }
}
