package com.manageengine.ads.fw.layout.customization;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.SchemaBrowserUtil;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class WidgetsHandler extends com.manageengine.ads.fw.common.layout.customization.WidgetsHandler {
   private static final Logger LOGGER = Logger.getLogger(WidgetsHandler.class.getName());
   private static List<String> containerTables = Arrays.asList(
      "ADSLayoutContainers",
      "ADSContainerVsDuration",
      "ADSTabVsContainer",
      "ADSContainerVsMenu",
      "ADSContainerVsType",
      "ADSContainerVsComponent",
      "ADSQuickLinks",
      "ADSEmbedWidgetDetails",
      "ADSLayoutRHSPromotion",
      "ADSDashboardCustomization"
   );
   private static JSONObject layoutRestoreConfig = new JSONObject();

   public static void restoreLayout(Long layoutId) {
      LOGGER.log(Level.INFO, "restoreLayout called");
      JSONObject json = getRestoreLayoutConfig();
      ArrayList<Long> tabIds = getLayoutTabIds(layoutId, json);

      for (int i = 0; i < tabIds.size(); i++) {
         restoreLayoutTab(tabIds.get(i));
      }

      restoreRHSContainers(layoutId);
   }

   public static void restoreLayoutTab(Long tabId) {
      LOGGER.log(Level.INFO, "restoreLayoutTab called");
      JSONObject json = getRestoreLayoutConfig();
      String xmlFile = json.optJSONObject("ADSTabVsContainer").optString("data_file");
      ArrayList containerIds = getLayoutData(xmlFile, "ADSTabVsContainer", "CONTAINER_ID", "TAB_ID", tabId);
      restoreContainers(containerTables, containerIds, json);
   }

   public static void restoreRHSContainers(Long layoutId) {
      String tableName = "ADSLayoutRHS";
      JSONObject json = getRestoreLayoutConfig();
      String xmlFile = json.optJSONObject(tableName).optString("data_file");
      ArrayList containerIds = getLayoutData(xmlFile, tableName, "CONTAINER_ID", "LAYOUT_ID", layoutId);
      restoreContainers(containerTables, containerIds, json);
      restoreContainers(Arrays.asList(tableName), containerIds, json);
   }

   public static void restoreContainers(List<String> tableList, ArrayList containerIds, JSONObject layoutConfigTables) {
      try {
         for (String tableName : tableList) {
            JSONObject tableConf = layoutConfigTables.optJSONObject(tableName);
            String xmlFile = tableConf.optString("data_file", null);
            String[] uvhColumnNames = tableConf.optString("uvh_columns").split(",");
            restoreData(xmlFile, tableName, Arrays.asList(uvhColumnNames), "CONTAINER_ID", containerIds);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var8);
      }
   }

   public static void restoreData(String xmlFile, String tableName, List<String> uvhColumns, String critCol, ArrayList critValueList) {
      try {
         JSONArray jsonArray = convertXml2Json(xmlFile, tableName, uvhColumns);
         Map defValues = getDefaultValues(tableName);
         DataObject existingObj = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         DataObject newDOObj = CommonUtil.getPersistence().constructDataObject();

         for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject json = jsonArray.getJSONObject(i);
            Long contId = json.optLong(critCol);
            if (critValueList.contains(contId)) {
               Criteria idCriteria = new Criteria(Column.getColumn(tableName, critCol), contId, 0);

               for (String col : uvhColumns) {
                  idCriteria = idCriteria.and(new Criteria(Column.getColumn(tableName, col), json.opt(col), 0));
               }

               Row existingRow = existingObj.getRow(tableName, idCriteria);
               if (existingRow != null) {
                  existingRow = updateRow(json, existingRow, uvhColumns, defValues);
                  existingObj.updateRow(existingRow);
               } else {
                  Row r = new Row(tableName);
                  r = addRow(json, r);
                  newDOObj.addRow(r);
               }
            }
         }

         CommonUtil.getPersistence().update(existingObj);
         if (!newDOObj.isEmpty()) {
            CommonUtil.getPersistence().add(newDOObj);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var15);
      }
   }

   public static Row addRow(JSONObject json, Row row) {
      for (String col : row.getColumns()) {
         if (json.has(col)) {
            row.set(col, json.opt(col));
         }
      }

      return row;
   }

   public static Row updateRow(JSONObject json, Row row, List uvhColumns, Map defValues) {
      for (String col : row.getColumns()) {
         if (row.getTableName().equalsIgnoreCase("ADSLayoutContainers")) {
            if (defValues.containsKey(col)) {
               row.set(col, defValues.get(col));
            } else if (!uvhColumns.contains(col)) {
               if (json.has(col)) {
                  row.set(col, json.opt(col));
               } else {
                  row.set(col, null);
               }
            }
         } else if (defValues.containsKey(col)) {
            row.set(col, defValues.get(col));
         } else if (!uvhColumns.contains(col)) {
            if (json.has(col)) {
               row.set(col, json.opt(col));
            } else {
               row.set(col, null);
            }
         }
      }

      return row;
   }

   public static ArrayList getLayoutTabIds(Long layoutId, JSONObject layoutConfigTables) {
      String tableName = "ADSLayoutLHS";
      String confFile = layoutConfigTables.optJSONObject(tableName).optString("data_file");
      return getLayoutData(confFile, tableName, "TAB_ID", "LAYOUT_ID", layoutId);
   }

   public static ArrayList getLayoutData(String xmlFile, String tableName, String requiredCol, String criCol, Long criValue) {
      ArrayList ids = new ArrayList();

      try {
         DataObject obj = Xml2DoConverter.transform(System.getProperty("server.home") + File.separator + "conf" + File.separator + xmlFile);
         if (!obj.isEmpty()) {
            Criteria cri = new Criteria(Column.getColumn(tableName, criCol), criValue, 0);
            Iterator itr = obj.getRows(tableName, cri);

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               ids.add(row.get(requiredCol));
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var10);
      }

      return ids;
   }

   public static JSONObject getRestoreLayoutConfig() {
      if (layoutRestoreConfig.length() <= 0) {
         try {
            DataObject obj = CommonUtil.getPersistence().get("ADSLayoutResetConfig", (Criteria)null);
            if (!obj.isEmpty()) {
               Iterator it = obj.getRows("ADSLayoutResetConfig");

               while (it.hasNext()) {
                  JSONObject jsonRow = ((Row)it.next()).getAsJSON();
                  layoutRestoreConfig.put(jsonRow.optString("table_name"), jsonRow);
               }
            }
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var3);
         }
      }

      return layoutRestoreConfig;
   }

   public static JSONArray convertXml2Json(String xmlFile, String tableName, List uvhColumns) {
      JSONArray jsonArray = new JSONArray();

      try {
         if (new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + xmlFile).exists()) {
            XMLHandler xml = new XMLHandler(xmlFile);
            jsonArray = getJSONArray(xml, tableName, uvhColumns);
         } else {
            LOGGER.log(Level.INFO, "File {0} is not available. So skipping table {1} restore", new String[]{xmlFile, tableName});
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var6);
      }

      return jsonArray;
   }

   public static JSONArray getJSONArray(XMLHandler xml, String tagName, List uvhColumns) {
      JSONArray jsonArray = new JSONArray();

      try {
         Element rootElement = xml.getRootElement();
         if (rootElement != null) {
            NodeList nlist = rootElement.getElementsByTagName(tagName);

            for (int j = 0; j < nlist.getLength(); j++) {
               JSONObject json = new JSONObject();
               Node nl = nlist.item(j);
               NamedNodeMap attrMap = ((Element)nl).getAttributes();

               for (int i = 0; i < attrMap.getLength(); i++) {
                  Node attr = attrMap.item(i);
                  String colName = attr.getNodeName();
                  Object colValue = attr.getNodeValue();
                  if (uvhColumns != null && uvhColumns.contains(colName)) {
                     Object uvhValue = DBUtil.getUVHValues((String)colValue, null);
                     colValue = uvhValue != null ? uvhValue : colValue;
                  }

                  json.put(colName, colValue);
               }

               jsonArray.put(json);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetsHandler : ", (Throwable)var15);
      }

      return jsonArray;
   }

   public static Map getDefaultValues(String tableName) {
      Map defValues = new HashMap();

      try {
         TableDefinition tabDef = SchemaBrowserUtil.getTableDefinition(tableName);

         for (String colName : tabDef.getColumnNames()) {
            ColumnDefinition colDef = tabDef.getColumnDefinitionByName(colName);
            Object val = colDef.getDefaultValue();
            if (val != null) {
               defValues.put(colName, val);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred at WidgetsHandler : ", (Throwable)var8);
      }

      return defValues;
   }
}
