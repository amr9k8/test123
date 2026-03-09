package com.manageengine.ads.fw.dashboard.util;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.dashboard.DashboardComponentQueryInterface;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.datasource.db.DBQueryDataHandler;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class DashboardUtil {
   private static final Logger LOGGER = Logger.getLogger(DashboardUtil.class.getName());
   private static final Map<Long, String> DASHBOARD_CUSTOM_EMBER_COMPONENT_CACHE = new HashMap<>();
   private static final String QUERY_HANDLER_VS_INSTANCE_CACHE = "QUERY_HANDLER_VS_INSTANCE_CACHE";

   public static DataObject getWidgetDetails(Long widgetId) {
      try {
         return DBUtil.getDataObject("ADSDashboardWidgets", "WIDGET_ID", widgetId);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Widget Details for Dashboard : ", (Throwable)var2);
         throw new IllegalArgumentException("Exception while getting DataObject from DB");
      }
   }

   public static JSONObject getWidgetData(JSONObject json) throws Exception {
      String queryHandlerClass = json.getString("WIDGET_CLASS");
      DashboardComponentQueryInterface queryHandlerInstance = getQueryHandlerInstance(queryHandlerClass);
      SelectQuery selectQuery = queryHandlerInstance.formQuery(json);
      DataObject dataObject = DBQueryDataHandler.getInstance().getData(selectQuery);
      json.put("DATAOBJECT", dataObject);
      JSONObject widgetData = queryHandlerInstance.getData(json);
      queryHandlerInstance.formatData(json, widgetData);
      return widgetData;
   }

   public static DashboardComponentQueryInterface getQueryHandlerInstance(String queryHandlerClassName) throws BaseStatusCode {
      Map<String, DashboardComponentQueryInterface> map = (Map<String, DashboardComponentQueryInterface>)CacheHandler.get("QUERY_HANDLER_VS_INSTANCE_CACHE");
      if (map == null) {
         map = new ConcurrentHashMap<>();
      }

      DashboardComponentQueryInterface instance = map.get(queryHandlerClassName);
      if (instance == null) {
         try {
            instance = (DashboardComponentQueryInterface)new WhitelistedReflectionHandler()
               .forName(queryHandlerClassName, "", DashboardComponentQueryInterface.class.getName())
               .newInstance();
            map.put(queryHandlerClassName, instance);
            CacheHandler.put("QUERY_HANDLER_VS_INSTANCE_CACHE", map);
         } catch (InstantiationException | ClassNotFoundException var4) {
            LOGGER.log(Level.SEVERE, "Exception occurred while getting client component - ", (Throwable)var4);
         } catch (IllegalAccessException var5) {
            throw new IllegalArgumentException("Exception while getting DataObject from DB");
         }
      }

      return instance;
   }

   public static String getClientComponentName(Long componentId) {
      String componentName;
      if (DASHBOARD_CUSTOM_EMBER_COMPONENT_CACHE.containsKey(componentId)) {
         componentName = DASHBOARD_CUSTOM_EMBER_COMPONENT_CACHE.get(componentId);
      } else {
         componentName = getComponentNameFromDB(componentId);
         DASHBOARD_CUSTOM_EMBER_COMPONENT_CACHE.put(componentId, componentName);
      }

      return componentName;
   }

   private static String getComponentNameFromDB(Long componentId) {
      try {
         DataObject dataObject = DBUtil.getDataObject("ADSDashboardCustomEmberComponents", "COMPONENT_ID", componentId);
         return (String)dataObject.getFirstValue("ADSDashboardCustomEmberComponents", "CLIENT_COMPONENT_NAME");
      } catch (DataAccessException var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting client component - ", (Throwable)var2);
         return null;
      }
   }
}
