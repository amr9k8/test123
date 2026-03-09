package com.manageengine.ads.fw.common.layout.customization;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.delegation.EndpointInterface;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.layout.ContainerOptions;
import com.manageengine.ads.fw.common.layout.CustomizationHandler;
import com.manageengine.ads.fw.common.layout.LayoutBean;
import com.manageengine.ads.fw.common.layout.LayoutConstants;
import com.manageengine.ads.fw.common.layout.LayoutSubModules;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class WidgetOptions implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(WidgetOptions.class.getName());

   public static void setDurations(JSONObject durations) {
      try {
         String[] compDurations = (String[])durations.get("VALID");
         String[] invalidDurations = (String[])durations.get("INVALID");
         setDurations(compDurations, invalidDurations);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error in setting durations method - setDurations");
      }
   }

   public static void setDurations(String[] compDurations, String[] invalidDurations) {
      try {
         int compPriority = 1;

         for (int i = 0; i < compDurations.length; i++) {
            Criteria c = new Criteria(Column.getColumn("ADSContainerVsDuration", "UNIQUE_ID"), compDurations[i], 0);
            DataObject dataobject = CommonUtil.getPersistence().get("ADSContainerVsDuration", c);
            Row r = dataobject.getFirstRow("ADSContainerVsDuration");
            r.set("PRIORITY_ID", compPriority);
            dataobject.updateRow(r);
            CommonUtil.getPersistence().update(dataobject);
            compPriority++;
         }

         compPriority = -1;

         for (int i = 0; i < invalidDurations.length; i++) {
            Criteria c = new Criteria(Column.getColumn("ADSContainerVsDuration", "UNIQUE_ID"), invalidDurations[i], 0);
            DataObject dataobject = CommonUtil.getPersistence().get("ADSContainerVsDuration", c);
            Row r = dataobject.getFirstRow("ADSContainerVsDuration");
            r.set("PRIORITY_ID", compPriority);
            dataobject.updateRow(r);
            CommonUtil.getPersistence().update(dataobject);
            compPriority--;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error in setting durations method - setDurations");
      }
   }

   public static JSONArray getUnusedSubModules(long moduleId, long layoutId, long placeHolder) {
      JSONArray subModules = new JSONArray();

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("ADSTabVsContainer");
         tablesList.add("ADSLayoutTabs");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         Iterator<?> it = dataobject.getRows("ADSTabVsContainer", c);
         ArrayList<String> usedWidgets = new ArrayList<>();

         while (it.hasNext()) {
            Row s = (Row)it.next();
            long cId = (Long)s.get("CONTAINER_ID");
            usedWidgets.add(String.valueOf(cId));
         }

         tablesList = new ArrayList<>();
         tablesList.add("ADSLayoutContainers");
         tablesList.add("ADSLayoutRHS");
         isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria layoutCriteria = new Criteria(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"), layoutId, 0);
         query = QueryConstructor.get(tablesList, isLeftJoins, layoutCriteria);
         dataobject = CommonUtil.getPersistence().get(query);
         it = dataobject.getRows("ADSLayoutRHS", layoutCriteria);

         while (it.hasNext()) {
            Row s = (Row)it.next();
            long cId = (Long)s.get("CONTAINER_ID");
            usedWidgets.add(String.valueOf(cId));
         }

         c = null;

         for (int i = 0; i < usedWidgets.size(); i++) {
            if (c == null) {
               c = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), usedWidgets.get(i), 1);
            } else {
               c = c.and(new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), usedWidgets.get(i), 1));
            }
         }

         tablesList = new ArrayList<>();
         tablesList.add("ADSContainerVsComponent");
         tablesList.add("ADSLayoutContainers");
         isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         if (c != null) {
            c = c.and(layoutCriteria);
         } else {
            c = layoutCriteria;
         }

         query = QueryConstructor.get(tablesList, isLeftJoins, c);
         dataobject = CommonUtil.getPersistence().get(query);
         it = dataobject.getRows("ADSContainerVsComponent", c);
         c = null;

         while (it.hasNext()) {
            Row s = (Row)it.next();
            long compId = (Long)s.get("COMPONENT_ID");
            if (c == null) {
               c = new Criteria(Column.getColumn("ADSContainerVsComponent", "COMPONENT_ID"), compId, 0);
            } else {
               c = c.or(new Criteria(Column.getColumn("ADSContainerVsComponent", "COMPONENT_ID"), compId, 0));
            }
         }

         if (c == null) {
            return subModules;
         }

         tablesList = new ArrayList<>();
         tablesList.add("ADSModuleVsComponent");
         tablesList.add("ADSContainerVsComponent");
         isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         query = QueryConstructor.get(tablesList, isLeftJoins, c);
         dataobject = CommonUtil.getPersistence().get(query);
         it = dataobject.getRows("ADSModuleVsComponent");

         while (it.hasNext()) {
            Row s = (Row)it.next();
            long mId = (Long)s.get("MODULE_ID");
            long layoutPlaceHolder = (Long)s.get("MODULE_PLACEHOLDER");
            if (mId == moduleId && layoutPlaceHolder == placeHolder) {
               JSONObject mod = new JSONObject();
               mod.put("COMP_ID", String.valueOf(s.get("COMPONENT_ID")));
               mod.put("COMP_DNAME", String.valueOf(s.get("COMPONENT_DISPLAY_NAME")));
               subModules.put(mod);
            }
         }
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Error in getting unused sub-modules method - getUnusedSubModules ", (Throwable)var21);
      }

      return subModules;
   }

   public static JSONArray getUnusedComponents(Long moduleId, Long tabId, LayoutSubModules module, ADSResourceBundle rb) {
      JSONArray unusedComponents = new JSONArray();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSTabVsContainer");
         tableList.add("ADSLayoutContainers");
         tableList.add("ADSContainerVsComponent");
         tableList.add("ADSModuleVsComponent");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria criteria = new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSTabVsContainer", "IS_HEADER"), false, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("ADSModuleVsComponent", "MODULE_PLACEHOLDER"), module.getPlaceHolder(), 0));
         criteria = criteria.and(new Criteria(Column.getColumn("ADSModuleVsComponent", "IS_DEFAULT"), true, 0));
         DataObject dataObject = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, criteria));
         List<Long> usedComponents = new ArrayList<>();
         Iterator<?> adsConVsCompRows = dataObject.getRows("ADSContainerVsComponent");

         while (adsConVsCompRows.hasNext()) {
            Row row = (Row)adsConVsCompRows.next();
            usedComponents.add((Long)row.get("COMPONENT_ID"));
         }

         criteria = new Criteria(Column.getColumn("ADSModuleVsComponent", "MODULE_ID"), moduleId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSModuleVsComponent", "IS_DEFAULT"), true, 0));
         tableList = new ArrayList<>();
         tableList.add("ADSModuleVsComponent");
         EndpointInterface endPoint = ObjectFactory.getEndpoint();
         if (endPoint != null) {
            criteria = endPoint.getComponentCriteria(tableList, criteria);
         }

         dataObject = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, criteria));
         Iterator<?> adsModuleComponents = dataObject.getRows("ADSModuleVsComponent");

         while (adsModuleComponents.hasNext()) {
            Row adsModuleComponentRow = (Row)adsModuleComponents.next();
            JSONObject temp = new JSONObject();
            temp.put("COMP_ID", adsModuleComponentRow.get("COMPONENT_ID"));
            temp.put("COMP_DNAME", rb.getString((String)adsModuleComponentRow.get("COMPONENT_DISPLAY_NAME")));
            temp.put("MODULE_ID", moduleId);
            unusedComponents.put(temp);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in getting getUnusedComponents ", (Throwable)var15);
      }

      return unusedComponents;
   }

   public static JSONObject getModules() {
      JSONObject modules = new JSONObject();

      try {
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutModules", (Criteria)null);
         Iterator<?> it = dataobject.getRows("ADSLayoutModules", (Criteria)null);

         while (it.hasNext()) {
            Row s = (Row)it.next();
            modules.put(String.valueOf(s.get("MODULE_ID")), (String)s.get("DISPLAY_NAME"));
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error in getting modules method - getModules");
      }

      return modules;
   }

   public static Long getModuleId(String moduleName) {
      try {
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutModules", new Criteria(Column.getColumn("ADSLayoutModules", "NAME"), moduleName, 0));
         Iterator<?> it = dataobject.getRows("ADSLayoutModules");
         if (it.hasNext()) {
            Row s = (Row)it.next();
            return (Long)s.get("MODULE_ID");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error in getting modules method - getModuleId");
      }

      return -1L;
   }

   public static JSONArray getCustomizableModule() {
      JSONArray modules = new JSONArray();
      Criteria criteria = new Criteria(Column.getColumn("ADSLayoutModules", "IS_CUSTOMIZABLE_MODULE"), true, 0);

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("ADSLayoutModules", criteria);
         Iterator<?> iter = dataObject.getRows("ADSLayoutModules");

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            JSONObject module = new JSONObject();

            for (Object column : row.getColumns()) {
               module.put((String)column, row.get((String)column));
            }

            module.put("columnValue", row.get("NAME"));
            modules.put(module);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getCustomizableModule", (Throwable)var8);
      }

      return modules;
   }

   public static JSONObject getDurationDetails(long layoutId, boolean isComponent) {
      JSONObject durationDetails = new JSONObject();
      ContainerOptions cOpt = new ContainerOptions();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"), layoutId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutContainers", c);
         Iterator<?> it = dataobject.getRows("ADSLayoutContainers", c);

         while (it.hasNext()) {
            Row s = (Row)it.next();
            long cId = (Long)s.get("CONTAINER_ID");
            JSONObject optDataModel = cOpt.getDataModelWithHiddenOptions(cId);
            JSONObject constraintDataModel = cOpt.getDataModel(cId);
            optDataModel.put("DURATION_COUNT", constraintDataModel.getJSONObject("DURATION").length());
            int len = optDataModel.getJSONObject("DURATION").length() - constraintDataModel.getJSONObject("DURATION").length();
            if (len < 0) {
               len = -len;
            }

            optDataModel.put("DURATION_COUNT_EXCLUDED", len);
            optDataModel.put("TYPE_COUNT", optDataModel.getJSONObject("TYPE").length());
            optDataModel.put("COMPONENT_DETAILS", WidgetsHandler.getComponentDetails(cId));
            String compId = WidgetsHandler.getComponentIdForConId(cId);
            if (isComponent) {
               durationDetails.put(compId, optDataModel);
            } else {
               durationDetails.put(String.valueOf(cId), optDataModel);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Error in getting durations details method - getDurationDetails");
      }

      return durationDetails;
   }

   public static JSONObject getDurationDetailsForContainers(long layoutId) {
      return getDurationDetails(layoutId, false);
   }

   public static JSONObject getDurationDetails(long layoutId) {
      return getDurationDetails(layoutId, true);
   }

   public static DataObject cloneWidgets(long layoutId, DataObject definedDataObject, DataObject clonedDataobject, JSONObject containerDetails) {
      try {
         JSONObject newQLCons = new JSONObject();
         Iterator<?> it = definedDataObject.getRows("ADSLayoutContainers");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            long cId = (Long)r.get("CONTAINER_ID");
            r.set("LAYOUT_ID", layoutId);
            r = CustomizationHandler.copyRow(r, "ADSLayoutContainers", new String[]{"CONTAINER_ID"});
            clonedDataobject.addRow(r);
            CommonUtil.getPersistence().add(clonedDataobject);
            clonedDataobject = CommonUtil.getPersistence().constructDataObject();
            long newConId = (Long)r.get("CONTAINER_ID");
            newQLCons.put(String.valueOf(cId), newConId);
            Criteria c = new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), cId, 0);
            Row row = definedDataObject.getRow("ADSContainerVsComponent", c);
            row = CustomizationHandler.copyRow(row, "ADSContainerVsComponent", new String[]{"CONTAINER_ID"});
            row.set("CONTAINER_ID", newConId);
            clonedDataobject.addRow(row);
            c = new Criteria(Column.getColumn("ADSContainerVsMenu", "CONTAINER_ID"), cId, 0);
            Iterator<?> dataModel = definedDataObject.getRows("ADSContainerVsMenu", c);

            while (dataModel.hasNext()) {
               r = (Row)dataModel.next();
               r = CustomizationHandler.copyRow(r, "ADSContainerVsMenu", new String[]{"CONTAINER_ID"});
               r.set("CONTAINER_ID", newConId);
               clonedDataobject.addRow(r);
            }

            c = new Criteria(Column.getColumn("ADSContainerVsType", "CONTAINER_ID"), cId, 0);
            dataModel = definedDataObject.getRows("ADSContainerVsType", c);

            while (dataModel.hasNext()) {
               r = (Row)dataModel.next();
               r = CustomizationHandler.copyRow(r, "ADSContainerVsType", new String[]{"CONTAINER_ID", "UNIQUE_ID"});
               r.set("CONTAINER_ID", newConId);
               clonedDataobject.addRow(r);
            }

            c = new Criteria(Column.getColumn("ADSContainerVsDuration", "CONTAINER_ID"), cId, 0);
            dataModel = definedDataObject.getRows("ADSContainerVsDuration", c);

            while (dataModel.hasNext()) {
               r = (Row)dataModel.next();
               r = CustomizationHandler.copyRow(r, "ADSContainerVsDuration", new String[]{"CONTAINER_ID", "UNIQUE_ID"});
               r.set("CONTAINER_ID", newConId);
               clonedDataobject.addRow(r);
            }

            c = new Criteria(Column.getColumn("ADSLayoutRHS", "CONTAINER_ID"), cId, 0);
            dataModel = definedDataObject.getRows("ADSLayoutRHS", c);

            while (dataModel.hasNext()) {
               r = (Row)dataModel.next();
               row = new Row("ADSLayoutRHS");
               row.set("LAYOUT_ID", layoutId);
               row.set("CONTAINER_ID", newConId);
               row.set("PRIORITY_ID", r.get("PRIORITY_ID"));
               clonedDataobject.addRow(row);
            }

            if (containerDetails.has(String.valueOf(cId))) {
               c = new Criteria(Column.getColumn("ADSTabVsContainer", "CONTAINER_ID"), cId, 0);
               c = c.and(new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), containerDetails.getLong(String.valueOf(cId)), 0));
               DataObject newDO = CommonUtil.getPersistence().get("ADSTabVsContainer", c);
               dataModel = newDO.getRows("ADSTabVsContainer", c);

               while (dataModel.hasNext()) {
                  r = (Row)dataModel.next();
                  r.set("CONTAINER_ID", newConId);
                  newDO.updateRow(r);
               }

               CommonUtil.getPersistence().update(newDO);
            }
         }

         it = definedDataObject.getRows("ADSQuickLinks");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Row row = CustomizationHandler.copyRow(r, "ADSQuickLinks", new String[]{"UNIQUE_ID", "CONTAINER_ID"});
            long oldConId = (Long)r.get("CONTAINER_ID");
            row.set("CONTAINER_ID", newQLCons.get(String.valueOf(oldConId)));
            clonedDataobject.addRow(row);
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetOptions : ", (Throwable)var16);
      }

      return clonedDataobject;
   }

   public static void setDuration(JSONObject dataModel) {
      try {
         Long containerId = dataModel.getLong("CONTAINER_ID");
         DataObject dO = CommonUtil.getPersistence().get("ADSContainerVsDuration", (Criteria)null);
         Row row = new Row("ADSContainerVsDuration");
         row.set("CONTAINER_ID", containerId);
         row.set("DURATION", dataModel.getLong("FIRST_GRAPH_DURATION"));
         row.set("TOOL_TIP_TEXT", dataModel.optString("TOOL_TIP_TEXT", null));
         row.set("ONCLICK_FUNC", dataModel.optString("ONCLICK_FUNC", null));
         row.set("PRIORITY_ID", 1L);
         dO.addRow(row);
         Row rw = new Row("ADSContainerVsDuration");
         rw.set("CONTAINER_ID", containerId);
         rw.set("DURATION", dataModel.getLong("SECOND_GRAPH_DURATION"));
         rw.set("TOOL_TIP_TEXT", dataModel.optString("TOOL_TIP_TEXT", null));
         rw.set("ONCLICK_FUNC", dataModel.optString("ONCLICK_FUNC", null));
         rw.set("PRIORITY_ID", 2L);
         dO.addRow(rw);
         CommonUtil.getPersistence().update(dO);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetOptions : ", (Throwable)var5);
      }
   }

   public static void setMenu(JSONObject dataModel) {
      try {
         Long containerId = 0L;
         DataObject dObj = CommonUtil.getPersistence().get("ADSMenu", (Criteria)null);
         JSONArray menuId = new JSONArray();
         if (!dObj.isEmpty()) {
            Iterator<Row> it = dObj.getRows("ADSMenu");

            while (it.hasNext()) {
               Row conRow = it.next();
               menuId.put(conRow.get("MENU_ID"));
            }
         }

         containerId = dataModel.getLong("CONTAINER_ID");
         DataObject dO = CommonUtil.getPersistence().get("ADSContainerVsMenu", (Criteria)null);

         for (int count = 0; count < menuId.length(); count++) {
            Row row = new Row("ADSContainerVsMenu");
            row.set("CONTAINER_ID", containerId);
            row.set("MENU_ID", menuId.get(count));
            row.set("PRIORITY_ID", menuId.get(count));
            dO.addRow(row);
         }

         CommonUtil.getPersistence().update(dO);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetOptions : ", (Throwable)var7);
      }
   }

   public static JSONObject getUnusedWidgetDetails(JSONObject params, ADSResourceBundle rb) {
      JSONObject unUsedWidgets = new JSONObject();

      try {
         JSONArray usedWidgets = new JSONArray(params.optString("USED_WIDGETS", new JSONArray().toString()));
         Long[] usedList = new Long[usedWidgets.length()];

         for (int i = 0; i < usedWidgets.length(); i++) {
            usedList[i] = getComponentId(usedWidgets.getLong(i));
         }

         LayoutBean layout = new LayoutBean();
         Long productId = CommonUtil.getProductId();
         Criteria c = new Criteria(Column.getColumn("ADSModuleVsComponent", "MODULE_PLACEHOLDER"), params.getLong("MODULE_PLACEHOLDER"), 0);
         c = c.and(new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), usedList, 9));
         DataObject dO = CommonUtil.getPersistence().get("ADSModuleVsComponent", c);
         Iterator i = dO.getRows("ADSModuleVsComponent", c);

         while (i.hasNext()) {
            try {
               Row r = (Row)i.next();
               JSONObject widgetDetails = new JSONObject();
               JSONObject componentDetails = new JSONObject();
               componentDetails.put("COMPONENT_DISPLAY_NAME", rb.getString(String.valueOf(r.get("COMPONENT_DISPLAY_NAME"))));
               long cmpId = (Long)r.get("COMPONENT_ID");
               componentDetails.put("COMPONENT_ID", cmpId);
               componentDetails.put("PRODUCT_ID", productId);
               long containerId = getContainerId(cmpId);
               Criteria cri = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), containerId, 0);
               DataObject dataObj = CommonUtil.getPersistence().get("ADSLayoutContainers", cri);
               Row row = dataObj.getFirstRow("ADSLayoutContainers");
               JSONObject containerDetails = new JSONObject();

               for (String col : row.getColumns()) {
                  if (!col.equals("CONTAINER_NAME")) {
                     containerDetails.put(col, row.get(col));
                  } else {
                     containerDetails.put(col, rb.getString((String)row.get(col)));
                  }
               }

               containerDetails.put("PRODUCT_ID", productId);
               containerDetails.put("PRODUCT_NAME", CommonUtil.getProductName());
               JSONObject conOptions = layout.getContainerOptions(containerId);
               widgetDetails.put("COMPONENTDETAILS", componentDetails);
               widgetDetails.put("CONTAINERDETAILS", containerDetails);
               widgetDetails.put("CONTAINEROPTIONS", conOptions);
               unUsedWidgets.put(String.valueOf(cmpId), widgetDetails);
            } catch (Exception var24) {
               LOGGER.log(Level.SEVERE, "Exception occured at WidgetOptions : ", (Throwable)var24);
            }
         }
      } catch (Exception var25) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetOptions : ", (Throwable)var25);
      }

      return unUsedWidgets;
   }

   public static long getContainerId(Long componentId) {
      long containerId = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSContainerVsComponent", "COMPONENT_ID"), componentId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSContainerVsComponent", c);
         Row r = dataObj.getFirstRow("ADSContainerVsComponent");
         containerId = (Long)r.get("CONTAINER_ID");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetOptions : ", (Throwable)var6);
      }

      return containerId;
   }

   public static long getComponentId(long containerId) {
      long componentId = 0L;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), containerId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSContainerVsComponent", crit);
         Row row = dataObj.getFirstRow("ADSContainerVsComponent");
         componentId = (Long)row.get("COMPONENT_ID");
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getting component ID", (Throwable)var7);
      }

      return componentId;
   }

   public static JSONObject getWidgetsBasedOnCriteria(Criteria customizationCriteria, ADSResourceBundle resourceBundle) {
      JSONObject responseObject = new JSONObject();

      try {
         JSONObject componentList = new JSONObject();
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayoutModules"));
         Criteria criteria = new Criteria(Column.getColumn("ADSModuleVsComponent", "IS_GENERIC"), true, 0);
         if (customizationCriteria != null) {
            criteria = criteria.and(customizationCriteria);
         }

         selectQuery.setCriteria(criteria);
         Join join1 = new Join("ADSLayoutModules", "ADSModuleVsComponent", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1);
         selectQuery.addJoin(join1);
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutModules", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSModuleVsComponent", "*"));
         DataObject componentDataObject = CommonUtil.getPersistence().get(selectQuery);
         if (!componentDataObject.isEmpty()) {
            Iterator iterator = componentDataObject.getRows("ADSModuleVsComponent");

            while (iterator.hasNext()) {
               JSONObject component = new JSONObject();
               Row componentRow = (Row)iterator.next();
               Long componentID = (Long)componentRow.get("COMPONENT_ID");
               Long moduleID = (Long)componentRow.get("MODULE_ID");
               String componentName = (String)componentRow.get("COMPONENT_NAME");
               component.put("COMP_NAME", componentName);
               component.put("COMP_ID", componentID);
               component.put("COMP_DISPLAY_NAME", resourceBundle.getString(String.valueOf(componentRow.get("COMPONENT_DISPLAY_NAME"))));
               component.put("MODULE_ID", moduleID);
               Criteria moduleIdCriteria = new Criteria(Column.getColumn("ADSLayoutModules", "MODULE_ID"), moduleID, 0);
               component.put("IS_GRAPH_ALLOWED", componentDataObject.getRow("ADSLayoutModules", moduleIdCriteria).get("IS_GRAPH"));
               component.put("MODULE_NAME", componentDataObject.getRow("ADSLayoutModules", moduleIdCriteria).get("NAME"));
               componentList.put(String.valueOf(componentID), component);
            }

            responseObject.put("LHS_COMPONENTS", componentList);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in getting components", (Throwable)var15);
      }

      return responseObject;
   }

   public static JSONObject getComponentProductData(Long containerId) {
      JSONObject returnJson = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSDashboardCustomization", "CONTAINER_ID"), containerId, 0);
         Row adsDashboardCustomizationRow = DBUtil.getRowFromTable("ADSDashboardCustomization", criteria);
         returnJson.put("MAPPING_KEY", adsDashboardCustomizationRow.get("POINT_PRODUCT_COMPONENT_KEY"));
         returnJson.put("PRODUCT_ID", adsDashboardCustomizationRow.get("POINT_PRODUCT_ID"));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getting point product component details", (Throwable)var4);
      }

      return returnJson;
   }

   public static JSONObject getWidgetOptionsForComponentProduct(Long containerID) {
      JSONObject containerObject = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence()
            .get(
               Arrays.asList("ADSLayoutContainers", "ADSContainerVsType", "ADSDashboardCustomization"),
               new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), containerID, 0)
            );
         if (!dataObject.isEmpty()) {
            Row adsContainerPointProductComponentRow = dataObject.getRow("ADSDashboardCustomization");
            Row containerTypeRow = dataObject.getRow("ADSContainerVsType");
            Row containerRow = dataObject.getRow("ADSLayoutContainers");
            String chartType = (String)containerTypeRow.get("TYPE");
            containerObject.put("CHART_COLOR", containerTypeRow.get("CHART_COLOR"));
            containerObject.put("GRAPH_TYPE", chartType);
            containerObject.put("CONTAINER_NAME", I18N.getInstance().getBundle().getString((String)containerRow.get("CONTAINER_NAME")));
            containerObject.put("POINT_PRODUCT_ID", adsContainerPointProductComponentRow.get("POINT_PRODUCT_ID"));
            containerObject.put("POINT_PRODUCT_COMPONENT_KEY", adsContainerPointProductComponentRow.get("POINT_PRODUCT_COMPONENT_KEY"));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getting the widget options", (Throwable)var7);
      }

      return containerObject;
   }

   public static JSONObject getAvailableDurations(Long containerId) {
      JSONObject durationDataModel = new JSONObject();

      try {
         boolean isFwDashboard = CommonUtil.getProductParamValue(CommonUtil.getProductId(), "FW_DASHBOARD") != null;
         Criteria criteria = new Criteria(Column.getColumn("ADSContainerVsDuration", "CONTAINER_ID"), containerId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSContainerVsDuration", "PRIORITY_ID"), -1, 1));
         Iterator<Row> rowIterator = null;
         DataObject dataObject = CommonUtil.getPersistence().get("ADSContainerVsDuration", criteria);
         if (!dataObject.isEmpty()) {
            rowIterator = dataObject.getRows("ADSContainerVsDuration");
         }

         while (rowIterator != null && rowIterator.hasNext()) {
            JSONObject duration = new JSONObject();
            Row durationRow = rowIterator.next();
            String toolTipText = (String)durationRow.get("TOOL_TIP_TEXT");

            for (String col : durationRow.getColumns()) {
               duration.put(col, durationRow.get(col));
            }

            if (toolTipText != null && !toolTipText.isEmpty() && isFwDashboard) {
               CalendarRangeOffset durationToolTipText = CalendarRangeOffset.getCalendarRangeOffset(duration.getLong("DURATION"));
               duration.put("TOOL_TIP_TEXT", durationToolTipText != null ? durationToolTipText.getKey() : toolTipText);
            }

            durationDataModel.put(String.valueOf(duration.getLong("PRIORITY_ID")), duration);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in getting available durations", (Throwable)var12);
      }

      return durationDataModel;
   }
}
