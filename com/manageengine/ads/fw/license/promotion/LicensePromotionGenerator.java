package com.manageengine.ads.fw.license.promotion;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.ComponentGenerator;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicensePromotionGenerator implements ComponentGenerator {
   @Override
   public JSONObject generate(JSONObject dataModel, ADSResourceBundle... rb) throws Exception {
      try {
         if (dataModel.has("IS_EMBER") && dataModel.getBoolean("IS_EMBER")) {
            JSONObject componentDetails = new JSONObject();
            JSONArray data = new JSONArray();
            componentDetails.put("NAME", "dashboard/license-promotion");
            componentDetails.put("responseType", "JSON");
            dataModel.remove("IS_EMBER");
            if (rb.length != 0) {
               rb[0].getString(dataModel.optString("PROMOTION_CONTENT", null));
            } else {
               dataModel.optString("PROMOTION_CONTENT", null);
            }

            JSONObject contentJSON = new JSONObject();
            contentJSON.put("PRODUCT_ID", dataModel.getLong("PRODUCT_ID"));
            contentJSON.put("PRODUCT_TAG", dataModel.optString("PRODUCT_TAG", null));
            data.put(contentJSON);
            componentDetails.put("DATA", data);
            return componentDetails;
         } else {
            dataModel.remove("IS_EMBER");
            return dataModel;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }
}
