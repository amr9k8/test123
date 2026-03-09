package com.manageengine.ads.fw.dashboard;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.ComponentGenerator;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class QuickLinksGenerator implements ComponentGenerator {
   @Override
   public JSONObject generate(JSONObject dataModel, ADSResourceBundle... rb) throws Exception {
      if (dataModel.has("IS_EMBER") && dataModel.getBoolean("IS_EMBER")) {
         JSONObject componentDetails = new JSONObject();
         componentDetails.put("NAME", "dashboard/layout-quicklinks");
         componentDetails.put("responseType", "JSON");
         dataModel.remove("IS_EMBER");
         JSONArray data = new JSONArray();
         Iterator keys = dataModel.keys();

         while (keys.hasNext()) {
            JSONArray links = (JSONArray)dataModel.get((String)keys.next());

            for (int i = 0; i < links.length(); i++) {
               JSONObject linkData = new JSONObject();
               JSONObject link = (JSONObject)links.get(i);
               linkData.put("TARGET", link.optString("TARGET", ""));
               linkData.put("PRODUCT_NAME", link.optString("PRODUCT_NAME", ""));
               linkData.put("IS_INTEGRATED", link.optString("IS_INTEGRATED", ""));
               linkData.put("PRODUCT_URL", link.optString("URL", null));
               linkData.put(
                  "PROMOTION_URL",
                  link.has("PROMOTION_URL")
                     ? (
                        rb.length != 0 && rb[0].containsKey(link.optString("PROMOTION_URL", null))
                           ? rb[0].getString(link.optString("PROMOTION_URL", null))
                           : link.optString("PROMOTION_URL", null)
                     )
                     : null
               );
               linkData.put("DISPLAY_NAME", rb.length != 0 ? rb[0].getString(link.optString("DISPLAY_NAME", null)) : link.optString("DISPLAY_NAME", null));
               data.put(linkData);
            }
         }

         componentDetails.put("DATA", data);
         return componentDetails;
      } else {
         dataModel.remove("IS_EMBER");
         return dataModel;
      }
   }
}
