package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.layout.customization.WidgetsHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class ContainerComponent implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(ContainerComponent.class.getName());

   public JSONObject getDataModel(Long conId) {
      JSONObject containerComponent = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), conId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSContainerVsComponent");
         tableList.add("ADSLayoutModules");
         tableList.add("ADSModuleVsComponent");
         DataObject dO = CommonUtil.getPersistence().get(tableList, c);
         if (!dO.isEmpty()) {
            Row componentRow = dO.getRow("ADSContainerVsComponent");

            for (String col : componentRow.getColumns()) {
               if (col.equalsIgnoreCase("component_id")) {
                  String compId = WidgetsHandler.getComponentId(conId);
                  if (compId == null) {
                     compId = String.valueOf(componentRow.get(col));
                  }

                  containerComponent.put(col, compId);
               } else {
                  containerComponent.put(col, componentRow.get(col));
               }
            }

            Row moduleComponentRow = dO.getRow("ADSModuleVsComponent");

            for (String colx : moduleComponentRow.getColumns()) {
               if (!colx.equalsIgnoreCase("component_id")) {
                  containerComponent.put(colx, moduleComponentRow.get(colx));
               } else {
                  containerComponent.put("COMP_ID", moduleComponentRow.get(colx));
               }
            }

            Row moduleRow = dO.getRow("ADSLayoutModules");

            for (String colxx : moduleRow.getColumns()) {
               containerComponent.put(colxx, moduleRow.get(colxx));
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured at ContainerComponent : ", (Throwable)var12);
      }

      return containerComponent;
   }

   public JSONObject getDataModelForComponent(Long componentId) {
      JSONObject component = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence()
            .get(
               Arrays.asList("ADSLayoutModules", "ADSModuleVsComponent"),
               new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), componentId, 0)
            );
         if (!dO.isEmpty()) {
            Row moduleComponentRow = dO.getRow("ADSModuleVsComponent");

            for (Object col : moduleComponentRow.getColumns()) {
               if (!col.toString().equalsIgnoreCase("COMPONENT_ID")) {
                  component.put(col.toString(), moduleComponentRow.get(col.toString()));
               } else {
                  String moduleTable = (String)moduleComponentRow.get("MODULE_TABLE_NAME");
                  String critCol = (String)moduleComponentRow.get("CRITERIA_COLUMN");
                  String reqCol = (String)moduleComponentRow.get("REQUIRED_COLUMN");
                  String criteria = (String)moduleComponentRow.get("COMPONENT_NAME");
                  String compID = WidgetsHandler.getComponentId(moduleTable, critCol, reqCol, criteria);
                  if (compID == null) {
                     compID = String.valueOf(moduleComponentRow.get(col.toString()));
                  }

                  component.put("COMP_ID", moduleComponentRow.get(col.toString()));
                  component.put("COMPONENT_ID", compID);
               }
            }

            Row moduleRow = dO.getRow("ADSLayoutModules");

            for (Object colx : moduleRow.getColumns()) {
               component.put(colx.toString(), moduleRow.get(colx.toString()));
            }
         }
      } catch (JSONException | DataAccessException var12) {
         LOGGER.log(Level.SEVERE, "Exception occured at ContainerComponent : ", (Throwable)var12);
      }

      return component;
   }
}
