package com.manageengine.ads.fw.dashboard.modules;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.ComponentGenerator;
import com.manageengine.ads.fw.common.layout.LayoutAPI;
import com.manageengine.ads.fw.common.layout.LayoutAdapter;
import com.manageengine.ads.fw.dashboard.DashboardWidgetTypes;
import com.manageengine.ads.fw.dashboard.FwDashboardHandler;
import com.manageengine.ads.fw.i18n.I18N;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SummaryComponentGenerator implements ComponentGenerator {
   private static final Logger LOGGER = Logger.getLogger(SummaryComponentGenerator.class.getName());

   @Override
   public JSONObject generate(JSONObject jsonObject, ADSResourceBundle... adsResourceBundles) {
      JSONObject componentModel = new JSONObject();

      try {
         LayoutAdapter layoutAdapter = LayoutAPI.getInstance().getLayoutAdapter();
         layoutAdapter.processComponentData(jsonObject);
         if (jsonObject.has("MULTI_CHART")) {
            JSONObject widgetData = jsonObject.optJSONObject("WIDGET_DATA");
            Iterator widgetDatakeys = widgetData.keys();

            while (widgetDatakeys.hasNext()) {
               String widgetDataKey = (String)widgetDatakeys.next();
               if (widgetData.getJSONObject(widgetDataKey).has("ROWS") && widgetData.getJSONObject(widgetDataKey).getJSONArray("ROWS").length() == 0) {
                  JSONObject data = new JSONObject();
                  ADSResourceBundle rb = I18N.getInstance().getBundle();
                  data.put("MESSAGE", rb.getString("ads.home.layout.container.component_no_data_avail"));
                  widgetData.put(widgetDataKey, FwDashboardHandler.getHTMLComponentForFwDashboard(data));
               }
            }
         }

         componentModel.put("DATA", jsonObject);
         componentModel.put("responseType", "JSON");
         componentModel.put("NAME", DashboardWidgetTypes.SUMMARY.getDefaultClientComponentName());
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in generating summary component", (Throwable)var10);
      }

      return componentModel;
   }
}
