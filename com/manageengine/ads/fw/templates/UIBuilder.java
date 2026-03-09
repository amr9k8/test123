package com.manageengine.ads.fw.templates;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class UIBuilder implements TemplateConstants {
   protected static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONArray layoutRules(HashSet<Long> templateCompId) {
      JSONArray rules = new JSONArray();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         SelectQuery derivedQuery = new SelectQueryImpl(Table.getTable("ADSTemplateCompMapping"));
         derivedQuery.addSelectColumn(Column.getColumn("ADSTemplateCompMapping", "TEMPLATE_COMP_UNIQUE_ID"));
         derivedQuery.setCriteria(new Criteria(Column.getColumn("ADSTemplateCompMapping", "TEMPLATE_COMPONENT_ID"), templateCompId.toArray(), 8));
         DerivedColumn dc = new DerivedColumn("TEMPLATE_COMP_UNIQUE_ID", derivedQuery);
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTemplateCompConstraints"));
         selectQuery.addSelectColumn(Column.getColumn("ADSTemplateCompConstraints", "*"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSTemplateCompConstraints", "TRIGGER_COMPONENT_ID"), dc, 8));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            JSONObject rule = new JSONObject();
            rule.put("UNIQUE_ID", dataSet.getAsLong("UNIQUE_ID"));
            rule.put("TARGET_COMPONENT_ID", dataSet.getAsLong("TARGET_COMPONENT_ID"));
            rule.put("TRIGGER_COMPONENT_ID", dataSet.getAsLong("TRIGGER_COMPONENT_ID"));
            rule.put("VALUE", dataSet.getAsString("VALUE"));
            rule.put("CONDITION", dataSet.getAsString("CONDITION"));
            rule.put("SUCCESS_ACTION", dataSet.getAsString("SUCCESS_ACTION"));
            rule.put("FAILURE_ACTION", dataSet.getAsString("FAILURE_ACTION"));
            rules.put(rule);
         }
      } catch (Exception var21) {
         logger.log(Level.INFO, "Exception :", (Throwable)var21);
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (Exception var20) {
            logger.log(Level.INFO, "Exception :", (Throwable)var20);
         }

         try {
            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var19) {
            logger.log(Level.INFO, "Exception :", (Throwable)var19);
         }
      }

      return rules;
   }

   public static JSONObject getComponent(Long compId) {
      JSONObject component = new JSONObject();

      try {
         DataObject dObj = CommonUtil.getPersistenceLite()
            .get("ADSTemplateComponents", new Criteria(Column.getColumn("ADSTemplateComponents", "TEMPLATE_COMPONENT_ID"), compId, 0));
         if (!dObj.isEmpty()) {
            Row compRow = dObj.getFirstRow("ADSTemplateComponents");
            JSONObject comps = new JSONObject();
            if (compRow.get("LABEL") != null) {
               comps.put("LABEL", compRow.get("LABEL"));
            }

            comps.put("TEMPLATE_COMPONENT_ID", compId);
            comps.put("COMPONENT_NAME", compRow.get("COMPONENT_NAME"));
            comps.put("IS_WRAPPER", compRow.get("IS_WRAPPER"));
            comps.put("IS_MANDATORY", compRow.get("IS_MANDATORY"));
            comps.put("TOOL_TIP", compRow.get("TOOL_TIP"));
            component.putOpt("COMPONENT_DETAILS", comps);
            component.putOpt("LAYOUT_DETAILS", constructComponent(compId));
            HashSet<Long> compsList = new HashSet<>();
            compsList.add(compId);
            component.putOpt("LAYOUT_RULES", layoutRules(compsList));
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, var6.getMessage(), (Throwable)var6);
      }

      return component;
   }

   public static JSONArray constructComponent(Long templateCompId) {
      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSTemplateComponents");
         tables.add("ADSTemplateCompMapping");
         tables.add("ADSTemplateCompDefinition");
         tables.add("ADSUIComponents");
         tables.add("ADSTemplateFieldValues");
         List<String> optionalTables = new ArrayList<>();
         optionalTables.add("ADSTemplateCompMapping");
         optionalTables.add("ADSTemplateCompDefinition");
         optionalTables.add("ADSUIComponents");
         optionalTables.add("ADSTemplateFieldValues");
         DataObject compDO = CommonUtil.getPersistence()
            .get(tables, optionalTables, new Criteria(Column.getColumn("ADSTemplateComponents", "TEMPLATE_COMPONENT_ID"), templateCompId, 0));
         JSONArray layouts = new JSONArray();
         PriorityQueue<JSONObject> queue = new PriorityQueue<>(11, new Comparator<JSONObject>() {
            public int compare(JSONObject obj1, JSONObject obj2) {
               return obj1.optInt("PRIORITY") - obj2.optInt("PRIORITY");
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public int compare(Object var1, Object var2) {
               return this.compare((JSONObject)var1, (JSONObject)var2);
            }
         });
         if (!compDO.isEmpty()) {
            compDO.sortRows("ADSTemplateCompDefinition", new SortColumn[]{new SortColumn("ADSTemplateCompDefinition", "PRIORITY", true)});
            Iterator<Row> defnRows = compDO.getRows(
               "ADSTemplateCompDefinition", new Criteria(Column.getColumn("ADSTemplateCompDefinition", "PARENT_ID"), null, 0)
            );

            while (defnRows.hasNext()) {
               Row defnRow = defnRows.next();
               Long uniqueId = (Long)defnRow.get("UNIQUE_ID");
               Row row = compDO.getRow(
                  "ADSUIComponents", new Criteria(Column.getColumn("ADSUIComponents", "UI_COMPONENT_ID"), defnRow.get("UI_COMPONENT_ID"), 0)
               );
               String compHandler = null;
               if (row != null) {
                  compHandler = row.get("COMPONENT_HANDLER").toString();
               }

               queue.add(childToJSON(compDO, compHandler, uniqueId));
            }
         }

         for (JSONObject jObj = queue.poll(); jObj != null; jObj = queue.poll()) {
            layouts.put(jObj);
         }

         return layouts;
      } catch (Exception var11) {
         logger.log(Level.INFO, var11.getMessage(), (Throwable)var11);
         return null;
      }
   }

   public static JSONObject childToJSON(DataObject compDefn, String compHandler, Long fieldGroupId) {
      Object object = constructChildComponent(compDefn, compHandler, fieldGroupId, null, null);
      return object != null ? ((TemplateComponentGroups)object).toJSON() : null;
   }

   public static Object constructChildComponent(DataObject compDefn, String compHandler, Long fieldGroupId, Long templateId, Long userId) {
      TemplateComponentGroups child = null;

      try {
         if (!StringUtils.isNotBlank(compHandler)) {
            child = (TemplateComponentGroups)Class.forName(compHandler).getConstructor().newInstance();
         } else {
            child = new TemplateComponentGroupsImpl();
         }

         if (templateId != null) {
            child.setTemplateId(templateId);
         }

         if (userId != null) {
            child.setUserId(userId);
         }

         if (compDefn != null) {
            child.init(compDefn, fieldGroupId);
         } else {
            child.init(fieldGroupId);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception :", (Throwable)var7);
      }

      return child;
   }
}
