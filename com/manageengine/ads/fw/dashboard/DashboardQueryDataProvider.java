package com.manageengine.ads.fw.dashboard;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.layout.ComponentDataProvider;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.dashboard.util.DashboardUtil;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class DashboardQueryDataProvider implements ComponentDataProvider {
   private static final Logger LOGGER = Logger.getLogger(DashboardQueryDataProvider.class.getName());
   private boolean isDataAvailable = true;

   @Override
   public boolean isDataAvailable() {
      return this.isDataAvailable;
   }

   @Override
   public JSONObject getDataModel(HttpServletRequest httpServletRequest, JSONObject jsonObject) {
      try {
         Long widgetId = jsonObject.getLong("componentId");
         DataObject widgetDetails = DashboardUtil.getWidgetDetails(widgetId);
         jsonObject.put("WIDGET_ID", widgetId);
         if (widgetDetails == null) {
            this.isDataAvailable = false;
            return null;
         }

         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(httpServletRequest);
         jsonObject.put("LOCALE", UserHandler.getLocale(httpServletRequest));
         jsonObject.put("USER_ID", UserHandler.getUserId());
         JSONUtil.getTableFirstRowInJSON(widgetDetails, "ADSDashboardWidgets", jsonObject);
         JSONObject widgetData = DashboardUtil.getWidgetData(jsonObject);
         if (widgetData == null) {
            this.isDataAvailable = false;
            JSONObject response = new JSONObject();
            response.put("DATA", new JSONObject().put("MESSAGE", resourceBundle.getString("ads.home.layout.container.component_no_data_avail")));
            response.put("responseType", "JSON");
            response.put("NAME", "dashboard/error-handler");
            return response;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting dashboard data - ", (Throwable)var8);
      }

      return jsonObject;
   }
}
