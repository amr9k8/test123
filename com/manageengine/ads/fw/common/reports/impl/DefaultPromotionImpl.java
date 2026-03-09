package com.manageengine.ads.fw.common.reports.impl;

import com.manageengine.ads.fw.common.reports.adapter.DefaultPromotionAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class DefaultPromotionImpl implements DefaultPromotionAdapter {
   private static final Logger LOGGER = Logger.getLogger(DefaultPromotionImpl.class.getName());

   public static synchronized DefaultPromotionAdapter getInstance(Long promotionID) throws Exception {
      DefaultPromotionAdapter childInstance = new DefaultPromotionImpl();
      JSONObject promotionDetails = ReportsUtil.getPromotionDetails(promotionID);
      String className = promotionDetails.optString("PROMOTION_ADAPTER", null);
      if (className != null) {
         try {
            childInstance = (DefaultPromotionAdapter)Class.forName(className, false, DefaultPromotionImpl.class.getClassLoader()).newInstance();
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var5) {
            LOGGER.log(Level.SEVERE, "Exception while getting instance for promotion", (Throwable)var5);
         }
      }

      return childInstance;
   }

   @Override
   public JSONObject getPromotionDetails(JSONObject promotion) throws Exception {
      JSONObject promotionDetails = ReportsUtil.getPromotionDetails(promotion.optLong("PROMOTION_ID"));
      promotionDetails.put("IS_VISIBLE", true);
      return promotionDetails;
   }
}
