package com.manageengine.ads.fw.common.layout.customization;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.layout.Container;
import com.manageengine.ads.fw.common.layout.ContainerOptions;
import com.manageengine.ads.fw.common.layout.CustomizationHandler;
import com.manageengine.ads.fw.common.layout.EmbedDashboardUtils;
import com.manageengine.ads.fw.common.layout.LayoutAdapter;
import com.manageengine.ads.fw.common.layout.LayoutConstants;
import com.manageengine.ads.fw.common.layout.TabContainers;
import com.manageengine.ads.fw.common.layout.WidgetEditHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class WidgetsHandler implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(WidgetsHandler.class.getName());

   public static JSONObject getContainerDetails(Long tabId) {
      JSONObject containerDetails = new JSONObject();

      try {
         TabContainers tabContainersObj = new TabContainers();
         Container conObj = new Container();
         ContainerOptions conOptObj = new ContainerOptions();
         JSONObject tabContainers = tabContainersObj.getDataModel(tabId);
         Iterator<?> keys = tabContainers.keys();

         while (keys.hasNext()) {
            String pId = (String)keys.next();
            JSONObject tabConDetails = tabContainers.getJSONObject(pId);
            Long conId = tabConDetails.getLong("CONTAINER_ID");
            JSONObject conGeneralDetails = conObj.getDataModel(conId);
            Iterator<?> conKeys = conGeneralDetails.keys();

            while (conKeys.hasNext()) {
               String key = (String)conKeys.next();
               tabConDetails.put(key, conGeneralDetails.get(key));
            }

            JSONObject conOptDetails = conOptObj.getDataModelWithHiddenOptions(conId);
            tabConDetails.put("CONTAINER_OPTIONS", conOptDetails);
            containerDetails.put(pId, tabConDetails);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var13);
      }

      return containerDetails;
   }

   public static String getContainerName(Long containerId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), containerId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSLayoutContainers", criteria);
         return dataObject.isEmpty() ? null : (String)dataObject.getRow("ADSLayoutContainers").get("CONTAINER_NAME");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getContainerName", (Throwable)var3);
         return null;
      }
   }

   public static void setContainersPriority(long layoutId, long tabId, JSONArray containerDetails, boolean isLHS) {
      setContainersSizeAndOrder(layoutId, tabId, containerDetails, isLHS);
   }

   public static void setContainersSizeAndOrder(long layoutId, long tabId, JSONArray containerDetails, boolean isLHS) {
      try {
         String tableName = "ADSTabVsContainer";
         if (!isLHS) {
            tableName = "ADSLayoutRHS";
         }

         for (int i = 0; i < containerDetails.length(); i++) {
            JSONObject container = containerDetails.getJSONObject(i);
            Criteria c = new Criteria(Column.getColumn(tableName, "CONTAINER_ID"), container.getLong("CONTAINER_ID"), 0);
            if (isLHS) {
               c = c.and(new Criteria(Column.getColumn(tableName, "TAB_ID"), tabId, 0));
            } else {
               c = c.and(new Criteria(Column.getColumn(tableName, "LAYOUT_ID"), layoutId, 0));
            }

            DataObject dataobject = CommonUtil.getPersistence().get(Arrays.asList(tableName, "ADSLayoutContainers"), c);
            Row r = dataobject.getFirstRow(tableName);
            r.set("PRIORITY_ID", container.optLong("PRIORITY_ID", (Long)r.get("PRIORITY_ID")));
            r.set("X_COORDINATE", container.optLong("X_COORDINATE"));
            r.set("Y_COORDINATE", container.optLong("Y_COORDINATE"));
            dataobject.updateRow(r);
            if (isLHS && dataobject.containsTable("ADSLayoutContainers")) {
               Row containerRow = dataobject.getRow("ADSLayoutContainers", r);
               containerRow.set("WIDTH", container.optLong("WIDTH", (Long)containerRow.get("WIDTH")));
               containerRow.set("HEIGHT", container.optLong("HEIGHT", (Long)containerRow.get("HEIGHT")));
               dataobject.updateRow(containerRow);
            }

            CommonUtil.getPersistence().update(dataobject);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var13);
      }
   }

   public static void editContainerName(long layoutId, long conId, String conName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), conId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"), layoutId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutContainers", c);
         Row r = dataobject.getFirstRow("ADSLayoutContainers");
         String oldContainerName = (String)r.get("CONTAINER_NAME");
         if (!oldContainerName.equals(conName)) {
            r.set("CONTAINER_NAME", conName);
            r.set("IS_TRANSLATION_NEEDED", false);
            dataobject.updateRow(r);
            CommonUtil.getPersistence().update(dataobject);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var9);
      }
   }

   public static void updateComponent(JSONObject updateWidgetParams, JSONObject durations) {
      WidgetEditHandler.getInstance(updateWidgetParams.optLong("MODULE_ID")).updateComponent(updateWidgetParams, durations);
   }

   public static long addComponent(long layoutId, long tabId, long comId, long conSize, JSONObject durations) throws Exception {
      synchronized (WidgetsHandler.class) {
         if (!((LayoutCustomizationAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_CUSTOMIZATION_ADAPTER")).canAddWidget(tabId)) {
            throw BaseStatusCode.getBaseStatusCode(10000, "ads.statuscode.displaytext.widgets.limit.exceed");
         }
      }

      long conId = -1L;

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("ADSLayoutContainers");
         tablesList.add("ADSContainerVsComponent");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"), layoutId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSContainerVsComponent", "COMPONENT_ID"), comId, 0));
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSContainerVsComponent");
            conId = (Long)r.get("CONTAINER_ID");
         }

         long priority = CustomizationHandler.getMaxPriorityId("ADSTabVsContainer", "TAB_ID", String.valueOf(tabId)) + 1L;
         dataobject = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("ADSTabVsContainer");
         r.set("TAB_ID", tabId);
         r.set("CONTAINER_ID", conId);
         r.set("PRIORITY_ID", priority);
         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
         String[] compDurations = (String[])durations.get("VALID");
         String[] invalidDurations = (String[])durations.get("INVALID");
         WidgetOptions.setDurations(compDurations, invalidDurations);
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Error in adding component method - addComponent");
      }

      return conId;
   }

   public static Long addContainer(JSONObject addWidgetParams) throws Exception {
      synchronized (WidgetsHandler.class) {
         if (!((LayoutCustomizationAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_CUSTOMIZATION_ADAPTER"))
            .canAddWidget(Long.parseLong(addWidgetParams.optString("TAB_ID", null)))) {
            throw BaseStatusCode.getBaseStatusCode(10000, "ads.statuscode.displaytext.widgets.limit.exceed");
         }
      }

      Long conId = null;

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("ADSLayoutContainers");
         tablesList.add("ADSContainerVsComponent");
         tablesList.add("ADSContainerVsType");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"), Long.parseLong(addWidgetParams.optString("LAYOUT_ID", null)), 0);
         c = c.and(
            new Criteria(Column.getColumn("ADSContainerVsComponent", "COMPONENT_ID"), Long.parseLong(addWidgetParams.optString("COMPONENT_ID", null)), 0)
         );
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         boolean isCustomizable = false;
         if (!dataobject.isEmpty()) {
            Row row = dataobject.getRow("ADSLayoutContainers");
            conId = (Long)row.get("CONTAINER_ID");
            isCustomizable = (Boolean)row.get("IS_CUSTOMIZABLE");
            if (!isCustomizable) {
               Long tabId = Long.parseLong(addWidgetParams.optString("TAB_ID", null));
               long priority = CustomizationHandler.getMaxPriorityId("ADSTabVsContainer", "TAB_ID", String.valueOf(tabId)) + 1L;
               dataobject = CommonUtil.getPersistence().constructDataObject();
               Row r = new Row("ADSTabVsContainer");
               r.set("TAB_ID", tabId);
               r.set("CONTAINER_ID", conId);
               r.set("PRIORITY_ID", priority);
               r.set("X_COORDINATE", Long.parseLong(addWidgetParams.optString("X_COORDINATE", null)));
               r.set("Y_COORDINATE", Long.parseLong(addWidgetParams.optString("Y_COORDINATE", null)));
               dataobject.addRow(r);
               CommonUtil.getPersistence().add(dataobject);
            }
         }

         if (dataobject.isEmpty() || isCustomizable) {
            dataobject = CommonUtil.getPersistence().constructDataObject();
            Row containerRow = new Row("ADSLayoutContainers");
            Row containerVsComponent = new Row("ADSContainerVsComponent");
            Row containerVsType = new Row("ADSContainerVsType");
            containerRow.set("LAYOUT_ID", addWidgetParams.getLong("LAYOUT_ID"));
            containerRow.set("CONTAINER_NAME", addWidgetParams.get("CONTAINER_NAME"));
            containerRow.set("WIDTH", addWidgetParams.getLong("WIDTH"));
            containerRow.set("HEIGHT", addWidgetParams.getLong("HEIGHT"));
            containerRow.set("IS_CUSTOMIZABLE", true);
            containerRow.set("IS_TRANSLATION_NEEDED", false);
            containerRow.set("IS_DEFAULT", false);
            containerRow.set("SHOW_HEADER", true);
            dataobject.addRow(containerRow);
            containerVsComponent.set("COMPONENT_ID", addWidgetParams.getLong("COMPONENT_ID"));
            containerVsComponent.set("CONTAINER_ID", containerRow.get("CONTAINER_ID"));
            containerVsComponent.set("MODULE_ID", addWidgetParams.getLong("MODULE_ID"));
            dataobject.addRow(containerVsComponent);
            containerVsType.set("CONTAINER_ID", containerRow.get("CONTAINER_ID"));
            containerVsType.set("TYPE", addWidgetParams.get("GRAPH_TYPE"));
            containerVsType.set("CHART_COLOR", addWidgetParams.optString("COLOR"));
            dataobject.addRow(containerVsType);
            Iterator<?> defaultMenuRows = CommonUtil.getPersistence()
               .get("ADSMenu", new Criteria(Column.getColumn("ADSMenu", "IS_DEFAULT"), true, 0))
               .getRows("ADSMenu");

            while (defaultMenuRows.hasNext()) {
               Row containerVsMenu = new Row("ADSContainerVsMenu");
               Row defaultMenuRow = (Row)defaultMenuRows.next();
               if (((LayoutAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_ADAPTER_IMPL_CLASS")).isDefaultMenu((String)defaultMenuRow.get("NAME"))) {
                  containerVsMenu.set("CONTAINER_ID", containerRow.get("CONTAINER_ID"));
                  containerVsMenu.set("MENU_ID", defaultMenuRow.get("MENU_ID"));
                  containerVsMenu.set("PRIORITY_ID", defaultMenuRow.get("PRIORITY_ID"));
                  dataobject.addRow(containerVsMenu);
               }
            }

            Long tabId = Long.parseLong(addWidgetParams.optString("TAB_ID", null));
            long priority = CustomizationHandler.getMaxPriorityId("ADSTabVsContainer", "TAB_ID", String.valueOf(tabId)) + 1L;
            Row tabVsContainer = new Row("ADSTabVsContainer");
            tabVsContainer.set("TAB_ID", tabId);
            tabVsContainer.set("CONTAINER_ID", containerRow.get("CONTAINER_ID"));
            tabVsContainer.set("PRIORITY_ID", priority);
            tabVsContainer.set("X_COORDINATE", Long.parseLong(addWidgetParams.optString("X_COORDINATE", null)));
            tabVsContainer.set("Y_COORDINATE", Long.parseLong(addWidgetParams.optString("Y_COORDINATE", null)));
            dataobject.addRow(tabVsContainer);
            CommonUtil.getPersistence().add(dataobject);
            conId = (Long)dataobject.getFirstValue("ADSLayoutContainers", "CONTAINER_ID");
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occured in addcontainer ", (Throwable)var17);
      }

      return conId;
   }

   public static long addComponentToRHS(long layoutId, long comId, long conSize) {
      long conId = -1L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSContainerVsComponent", "COMPONENT_ID"), comId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSContainerVsComponent", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSContainerVsComponent");
            conId = (Long)r.get("CONTAINER_ID");
         }

         long priority = CustomizationHandler.getMaxPriorityId("ADSLayoutRHS", "LAYOUT_ID", String.valueOf(layoutId)) + 1L;
         dataobject = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("ADSLayoutRHS");
         r.set("LAYOUT_ID", layoutId);
         r.set("CONTAINER_ID", conId);
         r.set("PRIORITY_ID", priority);
         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Error in adding component to RHS method - addComponentToRHS");
      }

      return conId;
   }

   public static void removeComponent(Long layoutId, Long tabId, Long containerId, Boolean isRHS) {
      String tableName = "ADSLayoutContainers";
      if (isRHS) {
         tableName = "ADSLayoutRHS";
      } else {
         tableName = "ADSTabVsContainer";
      }

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "CONTAINER_ID"), containerId, 0);
         if (!isRHS) {
            c = c.and(new Criteria(Column.getColumn(tableName, "TAB_ID"), tabId, 0));
         } else {
            c = c.and(new Criteria(Column.getColumn(tableName, "LAYOUT_ID"), layoutId, 0));
         }

         CommonUtil.getPersistence().delete(c);
         if (!isRHS) {
            EmbedDashboardUtils.removeEmbedWidget(tabId, containerId);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var6);
      }
   }

   public static JSONObject getComponentDetails(long containerId) {
      JSONObject reqVal = new JSONObject();

      try {
         ADSResourceBundle i18n = I18N.getInstance().getBundle();
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("ADSContainerVsComponent");
         tablesList.add("ADSModuleVsComponent");
         tablesList.add("ADSLayoutModules");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), containerId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSModuleVsComponent");
            String cName = (String)r.get("COMPONENT_NAME");
            String cDName = (String)r.get("COMPONENT_DISPLAY_NAME");
            reqVal.put("COMPONENT_NAME", i18n.getString(cName));
            reqVal.put("COMPONENT_DISPLAY_NAME", i18n.getString(cDName));
            r = dataobject.getFirstRow("ADSContainerVsComponent");
            reqVal.put("COMPONENT_ID", (Long)r.get("COMPONENT_ID"));
            r = dataobject.getFirstRow("ADSLayoutModules");
            reqVal.put("MODULE_DISPLAY_NAME", i18n.getString((String)r.get("DISPLAY_NAME")));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Error in getting component details method - getComponentDetails");
      }

      return reqVal;
   }

   public static String getComponentId(String moduleTable, String critCol, String reqCol, String criteria) {
      String compID = criteria;

      try {
         Criteria c = new Criteria(Column.getColumn(moduleTable, critCol), criteria, 0);
         DataObject dataobject = CommonUtil.getPersistence().get(moduleTable, c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow(moduleTable);
            compID = String.valueOf(r.get(reqCol));
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error in getting component id method - getComponentId - generic");
      }

      return compID;
   }

   public static String getComponentId(Long containerId) {
      String compID = null;

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("ADSContainerVsComponent");
         tablesList.add("ADSModuleVsComponent");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), containerId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSModuleVsComponent");
            String moduleTable = (String)r.get("MODULE_TABLE_NAME");
            String critCol = (String)r.get("CRITERIA_COLUMN");
            String reqCol = (String)r.get("REQUIRED_COLUMN");
            String criteria = (String)r.get("COMPONENT_NAME");
            compID = getComponentId(moduleTable, critCol, reqCol, criteria);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Error in getting component id method - getComponentId");
      }

      return compID;
   }

   public static String getComponentIdForConId(Long containerId) {
      String compID = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), containerId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSContainerVsComponent", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSContainerVsComponent");
            compID = String.valueOf((Long)r.get("COMPONENT_ID"));
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error in getting component id  for a container method - getComponentIdForConId");
      }

      return compID;
   }

   public static long getContainerAttribute(long containerId, String attrName) {
      long size = -1L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), containerId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutContainers", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayoutContainers");
            size = (Long)r.get(attrName);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error in getting container attribute method - getContainerAttribute");
      }

      return size;
   }

   public static String getContainerDetails(long containerId, String attrName) {
      String value = "";

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), containerId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutContainers", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayoutContainers");
            value = (String)r.get(attrName);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error in getting container details method - getContainerDetails");
      }

      return value;
   }

   public static void removeComponent(Long containerId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), containerId, 0);
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var2);
      }
   }
}
