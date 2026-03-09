package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.customization.WidgetOptions;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class BaseWidgetEditHandler extends WidgetEditHandler {
   private static final Logger LOGGER = Logger.getLogger(BaseWidgetEditHandler.class.getName());

   @Override
   public JSONObject getEditWidgetDetails(JSONObject containerComponent, ADSResourceBundle rb) throws Exception {
      JSONObject widgetOptions = new JSONObject();
      JSONObject conOptions = new ContainerOptions().getDataModel(containerComponent.getLong("CONTAINER_ID"));
      if (conOptions.has("TYPE") && conOptions.getJSONObject("TYPE").keys().hasNext()) {
         Object priority = conOptions.getJSONObject("TYPE").keys().next();
         JSONObject type = conOptions.getJSONObject("TYPE").getJSONObject((String)priority);
         widgetOptions.put("GRAPH_TYPE", type.get("TYPE"));
         widgetOptions.put("CHART_COLOR", type.opt("CHART_COLOR"));
      }

      JSONObject container = new Container().getDataModel(containerComponent.getLong("CONTAINER_ID"));
      boolean isTranslationNeeded = container.optBoolean("IS_TRANSLATION_NEEDED", true);
      widgetOptions.put("CONTAINER_NAME", isTranslationNeeded ? rb.getString((String)container.get("CONTAINER_NAME")) : container.get("CONTAINER_NAME"));
      widgetOptions.put("COMPONENT_NAME", rb.getString((String)containerComponent.get("COMPONENT_DISPLAY_NAME")));
      widgetOptions.put("COMPONENT_ID", containerComponent.get("COMP_ID"));
      widgetOptions.put("MODULE_ID", containerComponent.getLong("MODULE_ID"));
      widgetOptions.put("IS_GRAPH", containerComponent.getBoolean("IS_GRAPH"));
      widgetOptions.put("IS_TILE", containerComponent.getBoolean("IS_TILE"));
      return widgetOptions;
   }

   @Override
   public void updateComponent(JSONObject updateWidgetParams, JSONObject durations) {
      try {
         Long conId = updateWidgetParams.getLong("CONTAINER_ID");
         Long componentId = updateWidgetParams.getLong("COMPONENT_ID");
         Long moduleId = updateWidgetParams.getLong("MODULE_ID");
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("ADSTabVsContainer");
         tablesList.add("ADSLayoutContainers");
         tablesList.add("ADSContainerVsComponent");
         tablesList.add("ADSModuleVsComponent");
         tablesList.add("ADSContainerVsType");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"), Long.parseLong(updateWidgetParams.optString("LAYOUT_ID", null)), 0);
         c = c.and(new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), conId, 0));
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSContainerVsComponent");
            r.set("MODULE_ID", moduleId);
            r.set("COMPONENT_ID", componentId);
            dataobject.updateRow(r);
            Row containerTypeRow;
            if (dataobject.containsTable("ADSContainerVsType")) {
               containerTypeRow = dataobject.getFirstRow("ADSContainerVsType");
            } else {
               containerTypeRow = new Row("ADSContainerVsType");
               containerTypeRow.set("CONTAINER_ID", conId);
               containerTypeRow.set("TYPE", "bar");
               dataobject.addRow(containerTypeRow);
            }

            if (updateWidgetParams.has("GRAPH_TYPE")) {
               containerTypeRow.set("TYPE", updateWidgetParams.get("GRAPH_TYPE"));
               containerTypeRow.set("CHART_COLOR", updateWidgetParams.opt("COLOR"));
               dataobject.updateRow(containerTypeRow);
            }

            CommonUtil.getPersistence().update(dataobject);
         }

         if (durations != null && durations.length() > 0) {
            String[] compDurations = (String[])durations.get("VALID");
            String[] invalidDurations = (String[])durations.get("INVALID");
            WidgetOptions.setDurations(compDurations, invalidDurations);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured at BaseWidgetEditHandler : ", (Throwable)var13);
      }
   }
}
