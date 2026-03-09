package com.manageengine.ads.fw.license.promotion;

import com.manageengine.ads.fw.layout.ComponentDataProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class LicensePromotionDataProvider implements ComponentDataProvider {
   private boolean isDataAvailable = false;

   @Override
   public boolean isDataAvailable() {
      return this.isDataAvailable;
   }

   @Override
   public JSONObject getDataModel(HttpServletRequest request, JSONObject params) {
      JSONObject dataModel = new JSONObject();

      try {
         JSONObject promotionDetails = LicensePromotionHandler.getRhsPromotionDetails(params.getLong("containerId"));
         if (promotionDetails != null) {
            dataModel.put("PRODUCT_ID", promotionDetails.optString("PRODUCT_ID", null));
            dataModel.put("PROMOTION_CONTENT", promotionDetails.optString("DASHBOARD_CONTENT", null));
            dataModel.put("PRODUCT_TAG", CommonUtil.getProductTagName(promotionDetails.getLong("PRODUCT_ID")).toLowerCase());
            dataModel.put("IS_EMBER", params.has("IS_EMBER") ? params.getBoolean("IS_EMBER") : false);
         }

         if (JSONUtil.getJSONLength(dataModel) != 0) {
            this.isDataAvailable = true;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return dataModel;
   }
}
