package com.manageengine.ads.fw.dashboard.modules;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.ComponentGenerator;
import com.manageengine.ads.fw.dashboard.DashboardWidgetTypes;
import com.manageengine.ads.fw.dashboard.util.DashboardUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class RecentAlertsComponentGenerator implements ComponentGenerator {
   private static final Logger LOGGER = Logger.getLogger(RecentAlertsComponentGenerator.class.getName());

   @Override
   public JSONObject generate(JSONObject jsonObject, ADSResourceBundle... adsResourceBundles) {
      JSONObject response = new JSONObject();

      try {
         JSONObject data = new JSONObject();
         JSONArray responseArray = new JSONArray();
         JSONArray rows = jsonObject.getJSONArray("ROWS");
         JSONArray columns = jsonObject.getJSONArray("COLUMNS");

         for (int x = 0; x < rows.length(); x++) {
            JSONArray row = rows.getJSONArray(x);
            JSONObject rowObject = new JSONObject();

            for (int y = 0; y < columns.length(); y++) {
               rowObject.put(columns.getString(y), row.get(y));
            }

            responseArray.put(rowObject);
         }

         data.put("response", responseArray);
         data.put("totalCount", rows.length());
         data.put("isHTML", jsonObject.optBoolean("isHTML"));
         response.put("DATA", data);
         response.put("responseType", "JSON");
         Long componentId = jsonObject.optLong("COMP_ID");
         String clientComponentName = componentId != 0L ? DashboardUtil.getClientComponentName(componentId) : null;
         response.put("NAME", clientComponentName != null ? clientComponentName : DashboardWidgetTypes.RECENT_ALERTS.getDefaultClientComponentName());
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in generating alert component", (Throwable)var12);
      }

      return response;
   }
}
