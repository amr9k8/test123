package com.manageengine.idmf.fw.dashboard;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.layout.CustomizationHandler;
import com.manageengine.ads.fw.common.layout.LayoutBean;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMDashboardHandler {
   private static Logger logger = Logger.getLogger(IDMDashboardHandler.class.getName());

   public static JSONObject getLayoutDetails(JSONObject request, String... serverRoot) {
      JSONObject resp = null;

      try {
         JSONArray included = new JSONArray();
         JSONObject data = new JSONObject();
         long userId = IDMCommonUtil.getCurrentUserId();
         if (DBUtil.getDataObject("ADSLayout", "USER_ID", userId).isEmpty()) {
            System.setProperty("server.dir", serverRoot.length > 0 ? serverRoot[0] : "/conf");
            CustomizationHandler.copyLayout(-1L, userId);
         }

         Row layoutRow = (Row)DBUtil.getRowFromTable("ADSLayout", "USER_ID", userId);
         String layoutName = (String)layoutRow.get("LAYOUT_NAME");
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         LayoutBean layout = new LayoutBean();
         JSONObject layoutDetails = layout.getLayout(userId, layoutName);
         JSONObject tabDetails = layout.getTabs((Long)layoutRow.get("LAYOUT_ID"), rb);
         JSONArray tabRelationship = new JSONArray();
         JSONArray tabPriority = tabDetails.names();

         for (int i = 0; i < tabPriority.length(); i++) {
            String priority = tabPriority.getString(i);
            JSONObject tab = tabDetails.getJSONObject(priority);
            tab.put("PRIORITY", tabPriority.get(i));
            tabRelationship.put(JSONAPIUtil.getResourceObject(IDMResources.ResourceType.TAB.getResType(), String.valueOf(tab.getLong("TAB_ID")), null));
            included.put(JSONAPIUtil.getResourceObject(IDMResources.ResourceType.TAB.getResType(), String.valueOf(tab.getLong("TAB_ID")), tab));
         }

         data.put("attributes", layoutDetails);
         data.put("relationships", new JSONObject().put("tabs", JSONAPIUtil.getResourceObject(tabRelationship)));
         data.put("type", IDMResources.ResourceType.LAYOUT.getResType());
         data.put("id", layoutDetails.get("LAYOUT_ID"));
         resp = new JSONObject();
         resp.put("data", data);
         resp.put("included", included);
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Error while fetching layoutDetails " + var18.getMessage(), (Throwable)var18);
      }

      return resp;
   }

   public static JSONObject getContainerDetails(JSONObject request) {
      JSONObject resp = null;

      try {
         long tabId = request.getLong("TAB_ID");
         LayoutBean layout = new LayoutBean();
         JSONArray containerObjects = new JSONArray();
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject lhsData = layout.getTabContainerDetails(tabId, rb, false, null);
         JSONObject lhsWidgets = layout.getHeaderContainerDetails(tabId, rb);
         setContainerDataParams(lhsData, containerObjects);
         setContainerDataParams(lhsWidgets, containerObjects);
         resp = new JSONObject();
         resp.put("data", containerObjects);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Error while fetching container details: " + var9.getMessage(), (Throwable)var9);
      }

      return resp;
   }

   public static JSONObject getComponentDetails(JSONObject request) {
      JSONObject resp = null;

      try {
         long containerID = request.getLong("ID");
         JSONObject containerComponent = new LayoutBean().getContainerComponent(containerID);
         String generator = containerComponent.getString("GENERATOR_CLASS");
         Class classToInvoke = Class.forName(generator);
         Object object = classToInvoke.newInstance();
         String tableName = containerComponent.getString("MODULE_TABLE_NAME");
         String criteriaColumn = containerComponent.getString("CRITERIA_COLUMN");
         long componentID = containerComponent.getLong("COMP_ID");
         Row r = (Row)DBUtil.getRowFromTable(tableName, criteriaColumn, componentID);
         Method m = classToInvoke.getMethod((String)r.get("DATA_PROVIDER_METHOD"), JSONObject.class, Row.class);
         JSONObject data = (JSONObject)m.invoke(object, containerComponent, r);
         JSONObject componentData = new JSONObject();
         componentData.put("attributes", new JSONObject().put("CONTAINER_DATA", data));
         componentData.put("id", containerComponent.getLong("COMP_ID"));
         componentData.put("type", IDMResources.ResourceType.COMPONENT.getResType());
         resp = new JSONObject();
         resp.put("data", componentData);
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Error while fetching container details: " + var16.getMessage(), (Throwable)var16);
      }

      return resp;
   }

   public static void setContainerDataParams(JSONObject containerData, JSONArray containerObjects) {
      try {
         JSONArray containerDetails = containerData.getJSONArray("DATA");

         for (int i = 0; i < containerDetails.length(); i++) {
            JSONArray containerArr = containerDetails.getJSONArray(i);

            for (int j = 0; j < containerArr.length(); j++) {
               JSONObject containerRespData = new JSONObject();
               JSONObject containerParams = containerArr.getJSONObject(j);
               containerRespData.put("attributes", containerParams);
               containerRespData.put("id", containerParams.get("CONTAINER_ID"));
               containerRespData.put("type", IDMResources.ResourceType.CONTAINER.getResType());
               containerObjects.put(containerRespData);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }
   }
}
