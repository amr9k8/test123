package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.layout.customization.WidgetOptions;
import com.manageengine.ads.fw.common.layout.customization.WidgetsHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CustomizationHandler implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(CustomizationHandler.class.getName());

   public static long getMaxPriorityId(String tableName, String critCol, String critColValue) {
      long priority = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, critCol), critColValue, 0);
         DataObject dataobject = CommonUtil.getPersistence().get(tableName, c);
         Iterator<?> it = dataobject.getRows(tableName, c);

         while (it.hasNext()) {
            Row s = (Row)it.next();
            long pid = (Long)s.get("PRIORITY_ID");
            if (pid > priority) {
               priority = pid;
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Error in getting priority id method - getMaxPriorityId", (Throwable)var11);
      }

      return priority;
   }

   public static JSONObject getLayouts() {
      JSONObject layouts = new JSONObject();
      JSONObject layoutTabs = new JSONObject();
      JSONObject layoutDetails = new JSONObject();

      try {
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayout", (Criteria)null);
         Iterator<?> it = dataobject.getRows("ADSLayout");

         while (it.hasNext()) {
            Row s = (Row)it.next();
            layouts.put(String.valueOf(s.get("LAYOUT_ID")), (String)s.get("LAYOUT_NAME"));
            layoutTabs.put(String.valueOf(s.get("LAYOUT_ID")), TabsHandler.getTabIdWithLowestPriority((Long)s.get("LAYOUT_ID")));
         }

         layoutDetails.put("layouts", layouts);
         layoutDetails.put("layoutTabs", layoutTabs);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error in getting layouts method - getLayouts", (Throwable)var6);
      }

      return layoutDetails;
   }

   public static void addOrUpdateLayout(String layoutName, String layoutDesc, Long layoutId) {
      try {
         ADSResourceBundle i18n = I18N.getInstance().getBundle();
         boolean isUpdate = false;
         long layoutID = 0L;
         if (layoutId != null) {
            isUpdate = true;
            layoutID = layoutId;
            LOGGER.log(Level.INFO, "Updating layout with id {0}", layoutID);
            Criteria c = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
            DataObject dataobject = CommonUtil.getPersistence().get("ADSLayout", c);
            Row r = dataobject.getFirstRow("ADSLayout");
            r.set("LAYOUT_NAME", layoutName);
            r.set("DESCRIPTION", layoutDesc);
            dataobject.updateRow(r);
            CommonUtil.getPersistence().update(dataobject);
         } else {
            long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();
            DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
            Row r = new Row("ADSLayout");
            r.set("LAYOUT_NAME", layoutName);
            r.set("DESCRIPTION", layoutDesc);
            r.set("USER_ID", userId);
            dataobject.addRow(r);
            CommonUtil.getPersistence().add(dataobject);
            layoutID = (Long)r.get("LAYOUT_ID");
            TabsHandler.addTab(layoutID, "ads.home.layout.flat.default_tab_name", true);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var12);
      }
   }

   public static DataObject getLayoutDataObject(Long userId, String layoutName) {
      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("ADSLayout");
         tablesList.add("ADSLayoutTabs");
         tablesList.add("ADSLayoutContainers");
         tablesList.add("ADSLayoutLHS");
         tablesList.add("ADSLayoutRHS");
         tablesList.add("ADSTabVsContainer");
         tablesList.add("ADSContainerVsMenu");
         tablesList.add("ADSContainerVsType");
         tablesList.add("ADSContainerVsDuration");
         tablesList.add("ADSContainerVsComponent");
         tablesList.add("ADSModuleVsComponent");
         tablesList.add("ADSLayoutModules");
         tablesList.add("ADSQuickLinks");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), layoutName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0));
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         return CommonUtil.getPersistence().get(query);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var7);
         return null;
      }
   }

   public static JSONObject getLayoutDataModel(Long userId, String layoutName) {
      JSONObject dataModel = new JSONObject();

      try {
         DataObject layoutDO = getLayoutDataObject(userId, layoutName);
         if (!layoutDO.isEmpty()) {
            Row r = layoutDO.getFirstRow("ADSLayout");
            Long layoutId = (Long)r.get("LAYOUT_ID");
            dataModel.put("LAYOUT_ID", layoutId);
            dataModel.put("USER_ID", userId);
            dataModel.put("LAYOUT_NAME", layoutName);
            new JSONObject();
            JSONObject tabsDataModel = new JSONObject();
            new JSONObject();
            Tabs tabsObj = new Tabs();
            JSONObject tabs = tabsObj.getDataModel(layoutId);
            Iterator<?> keys = tabs.keys();

            while (keys.hasNext()) {
               String pId = (String)keys.next();
               JSONObject tabDetails = tabs.getJSONObject(pId);
               Long tabId = tabDetails.getLong("TAB_ID");
               JSONObject containersDataModel = WidgetsHandler.getContainerDetails(tabId);
               tabDetails.put("PRIORITY_ID", pId);
               tabDetails.put("CONTAINERS", containersDataModel);
               tabsDataModel.put(pId, tabDetails);
            }

            dataModel.put("TABS", tabsDataModel);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var15);
      }

      return dataModel;
   }

   public static synchronized long copyLayout(Long srcUserId, Long dstnUserId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), dstnUserId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_GROUP_ID"), null, 0));
         DataObject dataobject = CommonUtil.getPersistence().get(Arrays.asList("ADSLayout", "ADSLayoutTabs"), c);
         if (dataobject.isEmpty()) {
            return cloneLayout(srcUserId, dstnUserId);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var4);
      }

      return -1L;
   }

   public static synchronized long cloneLayout(Long srcUserId, Long dstnUserId) {
      long newLayoutId = -1L;

      try {
         DataObject definedDataObject = getLayoutDataObject(srcUserId, getLayoutName(srcUserId));
         if (definedDataObject.containsTable("ADSLayoutTabs")) {
            DataObject clonedDataobject = CommonUtil.getPersistence().constructDataObject();
            JSONObject newTabsCons = new JSONObject();
            Row r = definedDataObject.getFirstRow("ADSLayout");
            r.set("USER_ID", dstnUserId);
            r.set("LAYOUT_NAME", "LAYOUT_" + String.valueOf(dstnUserId));
            r = copyRow(r, "ADSLayout", new String[]{"LAYOUT_ID"});
            clonedDataobject.addRow(r);
            CommonUtil.getPersistence().add(clonedDataobject);
            clonedDataobject = CommonUtil.getPersistence().constructDataObject();
            long layoutId = (Long)r.get("LAYOUT_ID");
            newLayoutId = layoutId;
            long pId = 1L;
            Iterator<?> it = definedDataObject.getRows("ADSLayoutTabs");

            while (it.hasNext()) {
               r = (Row)it.next();
               r.set("LAYOUT_ID", layoutId);
               long oldTabId = (Long)r.get("TAB_ID");
               r = copyRow(r, "ADSLayoutTabs", new String[]{"TAB_ID"});
               clonedDataobject.addRow(r);
               CommonUtil.getPersistence().add(clonedDataobject);
               clonedDataobject = CommonUtil.getPersistence().constructDataObject();
               long tabId = (Long)r.get("TAB_ID");
               pId = Long.parseLong(TabsHandler.getLHSTabDetails(oldTabId, "PRIORITY_ID"));
               r = new Row("ADSLayoutLHS");
               r.set("LAYOUT_ID", layoutId);
               r.set("TAB_ID", tabId);
               r.set("PRIORITY_ID", pId);
               clonedDataobject.addRow(r);
               Criteria c = new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), oldTabId, 0);
               Iterator<?> it2 = definedDataObject.getRows("ADSTabVsContainer", c);

               while (it2.hasNext()) {
                  Row oldRow = (Row)it2.next();
                  r = new Row("ADSTabVsContainer");
                  r.set("CONTAINER_ID", oldRow.get("CONTAINER_ID"));
                  r.set("TAB_ID", tabId);
                  r.set("PRIORITY_ID", oldRow.get("PRIORITY_ID"));
                  r.set("IS_HEADER", oldRow.get("IS_HEADER"));
                  clonedDataobject.addRow(r);
                  newTabsCons.put(String.valueOf(oldRow.get("CONTAINER_ID")), tabId);
               }
            }

            clonedDataobject = WidgetOptions.cloneWidgets(layoutId, definedDataObject, clonedDataobject, newTabsCons);
            CommonUtil.getPersistence().add(clonedDataobject);
         } else {
            Criteria criteria = new Criteria(Column.getColumn("ADSTabTemplates", "IS_DEFAULT"), true, 0);
            DataObject dataObject = CommonUtil.getPersistenceLite().get("ADSTabTemplates", criteria);
            if (dataObject.containsTable("ADSTabTemplates")) {
               Iterator<?> rows = dataObject.getRows("ADSTabTemplates");

               while (rows.hasNext()) {
                  Row row = (Row)rows.next();
                  Long templateId = (Long)row.get("ID");
                  if (!definedDataObject.containsTable("ADSLayout")) {
                     Row adsLayoutRow = new Row("ADSLayout");
                     adsLayoutRow.set("LAYOUT_NAME", "LAYOUT_" + String.valueOf(dstnUserId));
                     adsLayoutRow.set("USER_ID", dstnUserId);
                     definedDataObject.addRow(adsLayoutRow);
                     CommonUtil.getPersistence().update(definedDataObject);
                  }

                  LayoutAdapter layoutAdapter = (LayoutAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_ADAPTER_IMPL_CLASS");
                  TabsHandler.addTemplateToTab(
                     (Long)definedDataObject.getFirstValue("ADSLayout", "LAYOUT_ID"), null, templateId, null, layoutAdapter.isTabVsTemplateMappingNeeded()
                  );
               }
            }
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var20);
      }

      return newLayoutId;
   }

   public static Row copyRow(Row srcRow, String tableName, String[] excludeCols) {
      Row dstnRow = new Row(tableName);

      for (String col : srcRow.getColumns()) {
         if (!Arrays.asList(excludeCols).contains(col)) {
            dstnRow.set(col, srcRow.get(col));
         }
      }

      return dstnRow;
   }

   public static String getLayoutName(long userId) {
      String layoutName = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayout", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayout");
            layoutName = String.valueOf(r.get("LAYOUT_NAME"));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var6);
      }

      return layoutName;
   }

   public static Long CheckLayoutIdExists(long userId, long layoutIdFromRequest) {
      long layoutId = -1L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutIdFromRequest, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayout", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayout");
            layoutId = (Long)r.get("LAYOUT_ID");
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var9);
      }

      return layoutId;
   }

   public static Long getLoginUserLayoutId(long layoutIdFromRequest) {
      long layoutId = -1L;

      try {
         long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();
         layoutId = CheckLayoutIdExists(userId, layoutIdFromRequest);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var6);
      }

      return layoutId;
   }

   public static Long getLayoutId(long userId) {
      long layoutId = -1L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_GROUP_ID"), null, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayout", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayout");
            layoutId = (Long)r.get("LAYOUT_ID");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var7);
      }

      return layoutId;
   }

   public static Long getLayoutIdFromTabId(long tabId) {
      Long layoutId = -1L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutTabs", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayoutTabs");
            layoutId = (Long)r.get("LAYOUT_ID");
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, " Exception while getting layout id from tab id ", (Throwable)var6);
      }

      return layoutId;
   }

   public static Long getLoginUserLayoutId() {
      long layoutId = -1L;

      try {
         long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();
         layoutId = getLayoutId(userId);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var4);
      }

      return layoutId;
   }

   public static void setLayoutContainers(JSONObject dataModel) {
      try {
         if (!dataModel.has("CONTAINER_ID")) {
            LOGGER.log(Level.INFO, "Adding widget - {0}", dataModel);
            if (!dataModel.has("MODULE_TABLE_NAME")) {
               dataModel.put("MODULE_TABLE_NAME", "MODULE_TABLE_NAME");
            }

            if (!dataModel.has("CRITERIA_COLUMN")) {
               dataModel.put("CRITERIA_COLUMN", "CRITERIA_COLUMN");
            }

            if (!dataModel.has("REQUIRED_COLUMN")) {
               dataModel.put("REQUIRED_COLUMN", "REQUIRED_COLUMN");
            }

            DataObject dO = CommonUtil.getPersistence().get("ADSModuleVsComponent", (Criteria)null);
            Row row = new Row("ADSModuleVsComponent");
            row.set("COMPONENT_NAME", dataModel.optString("COMPONENT_ID", null));
            row.set("COMPONENT_DISPLAY_NAME", dataModel.optString("CONTAINER_NAME", null));
            row.set("MODULE_ID", dataModel.getLong("MODULE_ID"));
            row.set("MODULE_TABLE_NAME", dataModel.optString("MODULE_TABLE_NAME", null));
            row.set("CRITERIA_COLUMN", dataModel.optString("CRITERIA_COLUMN", null));
            row.set("REQUIRED_COLUMN", dataModel.optString("REQUIRED_COLUMN", null));
            row.set("MODULE_PLACEHOLDER", 1L);
            dO.addRow(row);
            CommonUtil.getPersistence().update(dO);
            dataModel.put("COMPONENT_ID", String.valueOf((Long)row.get("COMPONENT_ID")));
            dO = CommonUtil.getPersistence().get("ADSLayoutContainers", (Criteria)null);
            String layoutName = dataModel.optString("LAYOUT_NAME", null);
            JSONObject layout = new Layout().getDataModel(dataModel.getLong("USER_ID"), layoutName);
            row = new Row("ADSLayoutContainers");
            row.set("LAYOUT_ID", layout.getLong("LAYOUT_ID"));
            row.set("CONTAINER_NAME", dataModel.optString("CONTAINER_NAME", null));
            if (dataModel.has("WIDTH")) {
               row.set("WIDTH", dataModel.optString("WIDTH", null));
            }

            dO.addRow(row);
            CommonUtil.getPersistence().update(dO);
            Long conId = (Long)row.get("CONTAINER_ID");
            dataModel.put("CONTAINER_ID", conId);
            TabsHandler.setNewTabComponent(dataModel);
            WidgetOptions.setDuration(dataModel);
            TabsHandler.setTabContainer(dataModel);
            WidgetOptions.setMenu(dataModel);
         } else {
            LOGGER.log(Level.INFO, "Updating widget - {0}", dataModel);
            Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), dataModel.getLong("CONTAINER_ID"), 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSLayoutContainers", c);
            Row row = dO.getFirstRow("ADSLayoutContainers");
            row.set("CONTAINER_NAME", dataModel.get("CONTAINER_NAME"));
            dO.updateRow(row);
            CommonUtil.getPersistence().update(dO);
            Criteria crit = new Criteria(Column.getColumn("ADSContainerVsDuration", "CONTAINER_ID"), dataModel.getLong("CONTAINER_ID"), 0);
            DataObject dataObj = CommonUtil.getPersistence().get("ADSContainerVsDuration", crit);
            Iterator iterator = dataObj.getRows("ADSContainerVsDuration");
            Row r = (Row)iterator.next();
            r.set("DURATION", dataModel.get("FIRST_GRAPH_DURATION"));
            dataObj.updateRow(r);
            Row rw = (Row)iterator.next();
            rw.set("DURATION", dataModel.get("SECOND_GRAPH_DURATION"));
            dataObj.updateRow(rw);
            CommonUtil.getPersistence().update(dataObj);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at CustomizationHandler : ", (Throwable)var9);
      }
   }
}
