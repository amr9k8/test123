package com.manageengine.ads.fw.common.layout.customization;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.delegation.EndpointInterface;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.CustomizationHandler;
import com.manageengine.ads.fw.common.layout.LayoutConstants;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class TabsHandler implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(TabsHandler.class.getName());

   public static void setTabsPriority(long layoutId, JSONArray tabDetails) {
      try {
         JSONObject currentTabs = new JSONObject();

         for (int i = 0; i < tabDetails.length(); i++) {
            JSONObject container = tabDetails.getJSONObject(i);
            currentTabs.put(String.valueOf(container.getLong("TAB_ID")), container.getLong("PRIORITY_ID"));
         }

         long newPriorityId = tabDetails.length() + 1;
         JSONObject layoutTabDataModel = getLayoutTabs(layoutId);
         Iterator<?> keys = layoutTabDataModel.keys();

         while (keys.hasNext()) {
            String pId = (String)keys.next();
            long tabId = layoutTabDataModel.getLong(pId);
            if (!currentTabs.has(String.valueOf(tabId))) {
               Criteria c = new Criteria(Column.getColumn("ADSLayoutLHS", "TAB_ID"), tabId, 0);
               c = c.and(new Criteria(Column.getColumn("ADSLayoutLHS", "LAYOUT_ID"), layoutId, 0));
               DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutLHS", c);
               Row r = dataobject.getFirstRow("ADSLayoutLHS");
               r.set("PRIORITY_ID", newPriorityId++);
               dataobject.updateRow(r);
               CommonUtil.getPersistence().update(dataobject);
            } else {
               Criteria c = new Criteria(Column.getColumn("ADSLayoutLHS", "TAB_ID"), tabId, 0);
               c = c.and(new Criteria(Column.getColumn("ADSLayoutLHS", "LAYOUT_ID"), layoutId, 0));
               DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutLHS", c);
               Row r = dataobject.getFirstRow("ADSLayoutLHS");
               r.set("PRIORITY_ID", currentTabs.getLong(String.valueOf(tabId)));
               dataobject.updateRow(r);
               CommonUtil.getPersistence().update(dataobject);
            }
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var14);
      }
   }

   public static JSONObject getLayoutTabs(long layoutId) {
      JSONObject layoutTabs = new JSONObject();
      int order = 1;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0);
         EndpointInterface endPoint = ObjectFactory.getEndpoint();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSLayoutTabs");
         if (endPoint != null) {
            c = endPoint.getAdsLayoutTabsCriteria(tableList, c);
         }

         DataObject dataobject = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, c));

         for (Iterator<?> it = dataobject.getRows("ADSLayoutTabs"); it.hasNext(); order++) {
            Row s = (Row)it.next();
            Long tabId = (Long)s.get("TAB_ID");
            layoutTabs.put(String.valueOf(order), tabId);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var12);
      }

      return layoutTabs;
   }

   public static JSONArray getLayoutTabsDetails(Long layoutId, Long selectedTabId, ADSResourceBundle rb) {
      JSONArray layoutTabs = new JSONArray();

      try {
         Row r = new Row("ADSLayoutTabs");
         List columns = r.getColumns();
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSLayoutTabs");
         tableList.add("ADSLayoutLHS");
         EndpointInterface endPoint = ObjectFactory.getEndpoint();
         if (endPoint != null) {
            c = endPoint.getAdsLayoutTabsCriteria(tableList, c);
         }

         DataObject dataobject = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, c));
         dataobject.sortRows("ADSLayoutLHS", new SortColumn[]{new SortColumn(Column.getColumn("ADSLayoutLHS", "PRIORITY_ID"), true)});
         Iterator it = dataobject.getRows("ADSLayoutTabs");

         while (it.hasNext()) {
            r = (Row)it.next();
            JSONObject tab = new JSONObject();

            for (int i = 0; i < columns.size(); i++) {
               String column = (String)columns.get(i);
               if (column.equals("TAB_ID") && selectedTabId != null) {
                  Long tabId = (Long)r.get(column);
                  if (tabId.equals(selectedTabId)) {
                     tab.put("IS_SELECTED", true);
                  }
               }

               tab.put(column, column.equals("TAB_NAME") ? rb.getString((String)r.get(column)) : r.get(column));
            }

            layoutTabs.put(tab);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var15);
      }

      return layoutTabs;
   }

   public static String getTabProductName(Long tabID) {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSLayoutTabsVsProducts");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabsVsProducts", "TAB_ID"), tabID, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSLayoutTabsVsProducts", c);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSLayoutTabsVsProducts");
            Criteria cr = new Criteria(Column.getColumn("ADSLayoutTabsVsProducts", "PRODUCT_ID"), r.get("PRODUCT_ID"), 0);
            cr = cr.and(new Criteria(Column.getColumn("ADSProducts", "IS_ENABLED"), true, 0));
            DataObject dObj = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, cr));
            if (!dObj.isEmpty()) {
               return CommonUtil.getProductName((Long)r.get("PRODUCT_ID"));
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var8);
      }

      return null;
   }

   public static String getTabName(Long tabId, ADSResourceBundle rb) {
      String tabName = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0);
         Row tabRow = DBUtil.getFirstRow("ADSLayoutTabs", c);
         if ((Boolean)tabRow.get("IS_TRANSLATION_NEEDED")) {
            tabName = rb.getString((String)tabRow.get("TAB_NAME"));
         } else {
            tabName = (String)tabRow.get("TAB_NAME");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error in getting tab name", (Throwable)var5);
      }

      return tabName;
   }

   public static JSONObject getEmptyTabs(long layoutId) {
      JSONObject emptyTabs = new JSONObject();
      int order = 1;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutTabs", c);
         Iterator<?> it = dataobject.getRows("ADSLayoutTabs", c);

         while (it.hasNext()) {
            Row s = (Row)it.next();
            Long tabId = (Long)s.get("TAB_ID");
            if (isEmptyTab(tabId)) {
               emptyTabs.put(String.valueOf(order), tabId);
               order++;
            }
         }

         emptyTabs.put("COUNT", order - 1);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var11);
      }

      return emptyTabs;
   }

   public static boolean isEmptyTab(long tabId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSTabVsContainer", c);
         if (!dataObject.isEmpty()) {
            return false;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var4);
      }

      return true;
   }

   public static long updateTab(long layoutId, long tabId, String tabName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutTabs", c);
         Row r = dataobject.getFirstRow("ADSLayoutTabs");
         String oldTabName = (String)r.get("TAB_NAME");
         if (!oldTabName.equals(tabName)) {
            r.set("TAB_NAME", tabName);
            r.set("IS_TRANSLATION_NEEDED", false);
            dataobject.updateRow(r);
            CommonUtil.getPersistence().update(dataobject);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error in updating tab method - updateTab", (Throwable)var9);
      }

      return tabId;
   }

   public static void removeTab(Long layoutId, Long tabId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0));
         c = c.and(new Criteria(Column.getColumn("ADSLayoutTabs", "IS_CUSTOMIZABLE"), true, 0));
         CommonUtil.getPersistence().delete(c);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var3);
      }
   }

   public static long addTab(long layoutId, String tabName, boolean isTranslationNeeded) {
      long tabId = 0L;

      try {
         DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("ADSLayoutTabs");
         r.set("LAYOUT_ID", layoutId);
         r.set("TAB_NAME", tabName);
         r.set("IS_TRANSLATION_NEEDED", isTranslationNeeded);
         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
         dataobject = CommonUtil.getPersistence().constructDataObject();
         tabId = (Long)r.get("TAB_ID");
         r = new Row("ADSLayoutLHS");
         r.set("LAYOUT_ID", layoutId);
         r.set("TAB_ID", tabId);
         r.set("PRIORITY_ID", CustomizationHandler.getMaxPriorityId("ADSLayoutLHS", "LAYOUT_ID", String.valueOf(layoutId)) + 1L);
         dataobject.addRow(r);
         LOGGER.log(Level.INFO, "Generating tab with id {0}", tabId);
         EndpointInterface endPoint = ObjectFactory.getEndpoint();
         if (endPoint != null) {
            endPoint.addFwLayoutTabsVsEndpoints(tabId, dataobject);
         }

         CommonUtil.getPersistence().add(dataobject);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error in adding tab method - addTab", (Throwable)var9);
      }

      return tabId;
   }

   public static long addTab(long layoutId, String tabName) {
      return addTab(layoutId, tabName, false);
   }

   public static Long addTemplateToTab(Long layoutId, String tabName, Long templateId) throws Exception {
      return addTemplateToTab(layoutId, tabName, templateId, null);
   }

   public static Long addTemplateToTab(Long layoutId, String tabName, Long templateId, Long priorityId) throws Exception {
      return addTemplateToTab(layoutId, tabName, templateId, priorityId, false);
   }

   public static Long addTemplateToTab(Long layoutId, String tabName, Long templateId, Long priorityId, boolean isTemplateMappingNeeded) throws Exception {
      String confFile = getConfFilePath(templateId);
      if (confFile != null && !confFile.isEmpty()) {
         confFile = System.getProperty("server.dir").replaceAll("/", "\\\\") + confFile;
         confFile = confFile.replaceAll("\\\\", "/");
         DataObject dataObject = Xml2DoConverter.transform(confFile);
         DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
         Row tabRow = dataObject.getFirstRow("ADSLayoutTabs");
         Row r = new Row("ADSLayoutTabs");

         for (Object col : r.getColumns()) {
            if (col.equals("LAYOUT_ID")) {
               r.set(col.toString(), layoutId);
            } else {
               r.set(col.toString(), tabRow.get(col.toString()));
            }
         }

         r.set("LAYOUT_ID", layoutId);
         r.set("TAB_NAME", tabName != null ? tabName : tabRow.get("TAB_NAME"));
         r.set("IS_TRANSLATION_NEEDED", tabName == null);
         if (isTemplateMappingNeeded) {
            r.set("TEMPLATE_ID", templateId);
         }

         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
         Long tabId = (Long)r.get("TAB_ID");
         Iterator<?> iterator = dataObject.getRows("ADSLayoutTabs");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            dataObject.deleteRowIgnoreFK(row);
         }

         iterator = dataObject.getRows("ADSLayoutLHS");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            row.set("TAB_ID", tabId);
            row.set("LAYOUT_ID", layoutId);
            row.set(
               "PRIORITY_ID",
               priorityId != null ? priorityId : CustomizationHandler.getMaxPriorityId("ADSLayoutLHS", "LAYOUT_ID", String.valueOf(layoutId)) + 1L
            );
            dataObject.updateRow(row);
         }

         iterator = dataObject.getRows("ADSLayoutTabsVsPromotion");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            row.set("TAB_ID", tabId);
            dataObject.updateRow(row);
         }

         iterator = dataObject.getRows("ConfFile");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            dataObject.deleteRowIgnoreFK(row);
         }

         iterator = dataObject.getRows("ADSLayoutContainers");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            row.set("LAYOUT_ID", layoutId);
            dataObject.updateRow(row);
         }

         iterator = dataObject.getRows("ADSTabVsContainer");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            row.set("TAB_ID", tabId);
            dataObject.updateRow(row);
         }

         EndpointInterface endPoint = ObjectFactory.getEndpoint();
         if (endPoint != null) {
            iterator = dataObject.getRows("FwLayoutTabsVsEndpoints");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               row.set("TAB_ID", tabId);
               dataobject.updateRow(row);
            }
         }

         CommonUtil.getPersistence().update(dataObject);
         return tabId;
      } else {
         return null;
      }
   }

   public static String getConfFilePath(Long templateId) {
      Criteria c = new Criteria(Column.getColumn("ADSTabTemplates", "ID"), templateId, 0);
      Row templateRow = DBUtil.getFirstRow("ADSTabTemplates", c);
      String confFilePath = null;
      if (templateRow != null) {
         confFilePath = (String)templateRow.get("CONF_FILE_PATH");
      }

      return confFilePath;
   }

   /** @deprecated */
   public static long getDefaultTabId(long layoutId) {
      long tabId = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutLHS", "LAYOUT_ID"), layoutId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayoutLHS", "PRIORITY_ID"), 1L, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutLHS", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayoutLHS");
            tabId = (Long)r.get("TAB_ID");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error in getting default tab id method - getDefaultTabId", (Throwable)var7);
      }

      return tabId;
   }

   public static boolean isTabInLayout(Long tabId, Long layoutId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutLHS", "LAYOUT_ID"), layoutId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0));
         EndpointInterface endPoint = ObjectFactory.getEndpoint();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSLayoutTabs");
         tableList.add("ADSLayoutLHS");
         if (endPoint != null) {
            c = endPoint.getAdsLayoutTabsCriteria(tableList, c);
         }

         DataObject dataobject = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, c));
         return !dataobject.isEmpty();
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error in isTabInLayout method", (Throwable)var6);
         return false;
      }
   }

   public static long getTabIdWithLowestPriority(long layoutId) {
      long tabId = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutLHS", "LAYOUT_ID"), layoutId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSLayoutLHS");
         tableList.add("ADSLayoutTabs");
         EndpointInterface endPoint = ObjectFactory.getEndpoint();
         if (endPoint != null) {
            c = endPoint.getAdsLayoutTabsCriteria(tableList, c);
         }

         DataObject dataobject = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, c));
         dataobject.sortRows("ADSLayoutLHS", new SortColumn[]{new SortColumn(Column.getColumn("ADSLayoutLHS", "PRIORITY_ID"), true)});
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayoutLHS");
            tabId = (Long)r.get("TAB_ID");
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error in getting tab id with lowest priority. Method - getTabIdWithLowestPriority", (Throwable)var9);
      }

      return tabId;
   }

   public static String getTabDetails(long tabId, String attrName) {
      String value = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutTabs", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayoutTabs");
            if (r.get(attrName) != null) {
               value = r.get(attrName).toString();
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error in getting tab details method - getTabDetails", (Throwable)var7);
      }

      return value;
   }

   public static String getLHSTabDetails(long tabId, String attrName) {
      String value = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutLHS", "TAB_ID"), tabId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutLHS", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSLayoutLHS");
            value = String.valueOf(r.get(attrName));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error in getting lhs tab details method - getLHSTabDetails", (Throwable)var7);
      }

      return value;
   }

   public static void setTabContainer(JSONObject dataModel) {
      try {
         Long containerId = dataModel.getLong("CONTAINER_ID");
         Long priorityId = 1L;
         DataObject dO = CommonUtil.getPersistence().get("ADSTabVsContainer", (Criteria)null);
         Iterator<Row> it = dO.getRows("ADSTabVsContainer");

         while (it.hasNext()) {
            Row conRow = it.next();
            if (priorityId < (Long)conRow.get("PRIORITY_ID")) {
               priorityId = (Long)conRow.get("PRIORITY_ID");
            }
         }

         Row row = new Row("ADSTabVsContainer");
         row.set("TAB_ID", dataModel.getLong("TAB_ID"));
         row.set("CONTAINER_ID", containerId);
         row.set("PRIORITY_ID", priorityId + 1L);
         dO.addRow(row);
         CommonUtil.getPersistence().update(dO);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var6);
      }
   }

   public static void setNewTabComponent(JSONObject dataModel) {
      try {
         Long containerId = dataModel.getLong("CONTAINER_ID");
         DataObject dO = CommonUtil.getPersistence().get("ADSContainerVsComponent", (Criteria)null);
         Row row = new Row("ADSContainerVsComponent");
         row.set("CONTAINER_ID", containerId);
         row.set("COMPONENT_ID", dataModel.getLong("COMPONENT_ID"));
         row.set("MODULE_ID", dataModel.getLong("MODULE_ID"));
         dO.addRow(row);
         CommonUtil.getPersistence().update(dO);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabsHandler : ", (Throwable)var4);
      }
   }

   public static JSONArray getAllDashboards(ADSResourceBundle rb) throws Exception {
      Criteria c = null;
      EndpointInterface endPoint = ObjectFactory.getEndpoint();
      List<String> tableList = new ArrayList<>();
      tableList.add("ADSTabTemplates");
      if (endPoint != null) {
         c = endPoint.getAdsTabTemplatesCriteria(tableList, c);
      }

      DataObject dataObject = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, c));
      dataObject.sortRows("ADSTabTemplates", new SortColumn[]{new SortColumn(Column.getColumn("ADSTabTemplates", "PRIORITY_ID"), true)});
      JSONArray dashboards = JSONUtil.getTableDataAsJSON(dataObject, "ADSTabTemplates");
      JSONArray retArray = new JSONArray();
      JSONArray tempArray = new JSONArray();

      for (int i = 0; i < dashboards.length(); i++) {
         if (i != 0 && i % 7 == 0) {
            retArray.put(tempArray);
            tempArray = new JSONArray();
         }

         dashboards.getJSONObject(i).put("NAME", rb.getString(dashboards.getJSONObject(i).optString("NAME", null)));
         dashboards.getJSONObject(i).put("DESCRIPTION", rb.getString(dashboards.getJSONObject(i).optString("DESCRIPTION", null)));
         dashboards.getJSONObject(i).remove("CONF_FILE_PATH");
         String availableWidgets = dashboards.getJSONObject(i).optString("AVAILABLE_WIDGETS", null);
         if (availableWidgets != null) {
            String splitter = "\\s*,\\s*";
            availableWidgets = rb.getString(availableWidgets);
            if (availableWidgets.indexOf("、") >= 0) {
               splitter = "、";
            }

            dashboards.getJSONObject(i).put("AVAILABLE_WIDGETS", new JSONArray(Arrays.asList(availableWidgets.split(splitter))));
         }

         tempArray.put(dashboards.getJSONObject(i));
      }

      if (tempArray.length() > 0) {
         retArray.put(tempArray);
      }

      return retArray;
   }

   public static HashMap<Long, Long> getProductTypesBasedOnTab(Long tabId) {
      HashMap<Long, Long> productVsTypeMapping = new HashMap<>();

      try {
         DataObject dataObject = CommonUtil.getPersistence()
            .get(
               Arrays.asList("ADSProducts", "ADSProductsVsTypes", "ADSTabVsContainer", "ADSLayoutContainers", "ADSDashboardCustomization"),
               new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0)
            );
         Iterator iterator = dataObject.getRows("ADSProductsVsTypes");

         while (iterator.hasNext()) {
            Row productTypeRow = (Row)iterator.next();
            Long pointProductId = (Long)productTypeRow.get("PRODUCT_ID");
            Long productType = (Long)productTypeRow.get("PRODUCT_TYPE");
            productVsTypeMapping.put(pointProductId, productType);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting the product types in a tab", (Throwable)var7);
      }

      return productVsTypeMapping;
   }
}
