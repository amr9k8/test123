package com.manageengine.ads.fw.dashboard;

import com.manageengine.ads.fw.common.layout.LayoutAdapter;
import java.util.Properties;
import java.util.Set;
import org.json.JSONObject;

public interface FwDashboardAdapter extends LayoutAdapter {
   void addCustomHeaders(JSONObject var1, Set<Long> var2);

   void customizeWidgetLoadRequest(JSONObject var1, Properties var2);

   void handleDurationsForWidgetContainer(JSONObject var1);

   void customizeWidgetAdditionRequest(JSONObject var1, Properties var2);

   void getProductWidgets(JSONObject var1, JSONObject var2, Properties var3);

   void getContainerName(JSONObject var1, JSONObject var2, StringBuilder var3);
}
