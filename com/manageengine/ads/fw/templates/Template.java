package com.manageengine.ads.fw.templates;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class Template implements TemplateConstants {
   protected static Logger logger = Logger.getLogger("ADSLogger");
   public Long templateId = null;
   public Long userId = null;
   public Long templateTypeId = null;
   protected JSONObject template = null;
   protected Boolean isNew = Boolean.FALSE;
   protected ADSResourceBundle rb = null;
   protected HashSet<Long> availableComps = new HashSet<>();
   protected DataObject templateDO = null;
   public boolean disableAllComps = false;

   public DataObject constructDO(Long templateId) {
      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSUITemplates");
         tables.add("ADSUITemplateVsTabs");
         tables.add("ADSTemplateTabGroups");
         tables.add("ADSTemplateTabGroupComps");
         tables.add("ADSTemplateComponents");
         tables.add("ADSTemplateCompMapping");
         tables.add("ADSTemplateCompDefinition");
         tables.add("ADSTemplateCompDefaultValues");
         tables.add("ADSUIComponents");
         tables.add("ADSTemplateFieldValues");
         List<String> optional = new ArrayList<>();
         optional.add("ADSTemplateTabGroupComps");
         optional.add("ADSTemplateComponents");
         optional.add("ADSTemplateCompMapping");
         optional.add("ADSTemplateCompDefinition");
         optional.add("ADSTemplateCompDefaultValues");
         optional.add("ADSUIComponents");
         optional.add("ADSTemplateFieldValues");
         this.templateDO = CommonUtil.getPersistenceLite()
            .get(tables, optional, new Criteria(Column.getColumn("ADSUITemplates", "TEMPLATE_ID"), templateId, 0));
         this.templateDO.sortRows("ADSTemplateCompDefinition", new SortColumn[]{new SortColumn("ADSTemplateCompDefinition", "PRIORITY", true)});
         this.templateDO.sortRows("ADSUITemplateVsTabs", new SortColumn[]{new SortColumn("ADSUITemplateVsTabs", "PRIORITY", true)});
         this.templateDO.sortRows("ADSTemplateTabGroups", new SortColumn[]{new SortColumn("ADSTemplateTabGroups", "PRIORITY", true)});
         this.templateDO
            .sortRows(
               "ADSTemplateTabGroupComps",
               new SortColumn[]{new SortColumn("ADSTemplateTabGroupComps", "PRIORITY", true), new SortColumn("ADSTemplateTabGroupComps", "COLUMN", true)}
            );
      } catch (Exception var4) {
         logger.log(Level.INFO, var4.getMessage(), (Throwable)var4);
      }

      return this.templateDO;
   }

   public void init(Long templateId) throws Exception {
      this.templateId = templateId;
      this.template = new JSONObject();
      this.template.put("TEMPLATE_ID", templateId);
      DataObject templateDO = this.constructDO(templateId);
      if (templateDO.size("ADSUITemplates") > 0) {
         Row templateRow = templateDO.getFirstRow("ADSUITemplates");
         this.template.put("TEMPLATE_NAME", templateRow.get("TEMPLATE_NAME"));
         this.templateTypeId = (Long)templateRow.get("TEMPLATE_TYPE_ID");
         if (templateDO.size("ADSUITemplateVsTabs") > 0) {
            this.template.put("UI_ITEMS", this.setGroupComponents(templateDO, null, new JSONArray()));
         }

         this.template.put("LAYOUT_RULES", UIBuilder.layoutRules(this.availableComps));
      } else {
         throw new Exception("No templates found");
      }
   }

   public JSONArray setGroupComponents(DataObject templateDO, Long parentTabType, JSONArray tabsArray) throws Exception {
      Iterator<Row> rows = templateDO.getRows("ADSUITemplateVsTabs", new Criteria(Column.getColumn("ADSUITemplateVsTabs", "PARENT_TAB_ID"), parentTabType, 0));

      while (rows.hasNext()) {
         JSONObject tab = new JSONObject();
         Row templateTab = rows.next();
         Long tabTypeId = (Long)templateTab.get("TEMPLATE_TAB_ID");
         Long templateTabId = (Long)templateDO.getRow(
               "ADSUITemplateVsTabs", new Criteria(Column.getColumn("ADSUITemplateVsTabs", "TEMPLATE_TAB_ID"), tabTypeId, 0)
            )
            .get("TEMPLATE_TAB_ID");
         tab.put("TEMPLATE_TAB_ID", templateTabId);
         tab.put("TAB_ID", tabTypeId);
         tab.put("TAB_NAME", templateTab.get("TAB_NAME"));
         tab.put("PRIORITY", templateTab.get("PRIORITY"));
         JSONArray childArray = this.setGroupComponents(templateDO, tabTypeId, new JSONArray());
         if (childArray.length() > 0) {
            tab.put("CHILD_TABS", childArray);
         }

         JSONArray groupArray = new JSONArray();
         Iterator<Row> tabGroups = templateDO.getRows(
            "ADSTemplateTabGroups", new Criteria(Column.getColumn("ADSTemplateTabGroups", "TEMPLATE_TAB_ID"), templateTabId, 0)
         );

         while (tabGroups.hasNext()) {
            Row groupRow = tabGroups.next();
            Long tabGroupId = (Long)groupRow.get("TEMPLATE_TAB_GRP_ID");
            JSONObject group = new JSONObject();
            group.put("GROUP_NAME", groupRow.get("GROUP_NAME"));
            group.put("STYLE_CLASSES", groupRow.get("STYLE_CLASSES"));
            group.put("COLUMNS", groupRow.get("COLUMNS"));
            group.put("PRIORITY", groupRow.get("PRIORITY"));
            group.put("TEMPLATE_TAB_GRP_ID", tabGroupId);
            JSONArray colsArray = new JSONArray();

            for (int i = 1; i <= Integer.parseInt(groupRow.get("COLUMNS").toString()); i++) {
               Iterator<Row> componentsRow = templateDO.getRows(
                  "ADSTemplateTabGroupComps",
                  new Criteria(Column.getColumn("ADSTemplateTabGroupComps", "TEMPLATE_TAB_GRP_ID"), tabGroupId, 0)
                     .and(new Criteria(Column.getColumn("ADSTemplateTabGroupComps", "COLUMN"), i, 0))
               );
               JSONArray compsArray = new JSONArray();

               while (componentsRow.hasNext()) {
                  Row componentRow = componentsRow.next();
                  Long compId = (Long)componentRow.get("TEMPLATE_COMPONENT_ID");
                  Row compRow = templateDO.getRow(
                     "ADSTemplateComponents", new Criteria(Column.getColumn("ADSTemplateComponents", "TEMPLATE_COMPONENT_ID"), compId, 0)
                  );
                  JSONObject comps = new JSONObject();
                  comps.put("STYLE_CLASSES", componentRow.get("STYLE_CLASSES"));
                  comps.put("PRIORITY", componentRow.get("PRIORITY"));
                  comps.put("LABEL", componentRow.get("LABEL"));
                  comps.put("COLUMN", componentRow.get("COLUMN"));
                  comps.put("TEMPLATE_COMPONENT_ID", compId);
                  comps.put("COMPONENT_NAME", compRow.get("COMPONENT_NAME"));
                  comps.put("LAYOUT_DETAILS", this.buildComponent(templateDO, compId));
                  this.availableComps.add(compId);
                  compsArray.put(comps);
               }

               JSONObject newComsGroup = new JSONObject();
               newComsGroup.put("COLUMN", i);
               newComsGroup.put("COMPONENTS_LIST", compsArray);
               colsArray.put(newComsGroup);
            }

            if (colsArray.length() > 0) {
               group.put("COLUMN_LIST", colsArray);
            }

            groupArray.put(group);
         }

         if (groupArray.length() > 0) {
            tab.put("GROUPS", groupArray);
         }

         tabsArray.put(tab);
      }

      return tabsArray;
   }

   public JSONArray buildComponent(DataObject templateDo, Long templateCompId) {
      try {
         Iterator<Row> fieldRows = templateDo.getRows(
            "ADSTemplateCompMapping", new Criteria(Column.getColumn("ADSTemplateCompMapping", "TEMPLATE_COMPONENT_ID"), templateCompId, 0)
         );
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

         while (fieldRows.hasNext()) {
            Row fieldRow = fieldRows.next();
            Long filedId = (Long)fieldRow.get("TEMPLATE_COMP_UNIQUE_ID");
            this.templateDO.sortRows("ADSTemplateCompDefinition", new SortColumn[]{new SortColumn("ADSTemplateCompDefinition", "PRIORITY", true)});
            Iterator<Row> defnRows = templateDo.getRows(
               "ADSTemplateCompDefinition",
               new Criteria(Column.getColumn("ADSTemplateCompDefinition", "PARENT_ID"), null, 0)
                  .and(new Criteria(Column.getColumn("ADSTemplateCompDefinition", "UNIQUE_ID"), filedId, 0))
            );

            while (defnRows.hasNext()) {
               Row defnRow = defnRows.next();
               Long uniqueId = (Long)defnRow.get("UNIQUE_ID");
               Row row = templateDo.getRow(
                  "ADSUIComponents", new Criteria(Column.getColumn("ADSUIComponents", "UI_COMPONENT_ID"), defnRow.get("UI_COMPONENT_ID"), 0)
               );
               String compHandler = null;
               if (row != null) {
                  compHandler = row.get("COMPONENT_HANDLER").toString();
               }

               queue.add(this.componentToJSON(templateDo, compHandler, uniqueId));
            }
         }

         for (JSONObject jObj = queue.poll(); jObj != null; jObj = queue.poll()) {
            layouts.put(jObj);
         }

         return layouts;
      } catch (Exception var13) {
         logger.log(Level.INFO, var13.getMessage(), (Throwable)var13);
         return null;
      }
   }

   public JSONArray buildComponent(Long templateCompId) {
      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSTemplateCompMapping");
         tables.add("ADSTemplateCompDefinition");
         tables.add("ADSUIComponents");
         tables.add("ADSTemplateCompDefaultValues");
         tables.add("ADSTemplateFieldValues");
         List<String> optionalTables = new ArrayList<>();
         optionalTables.add("ADSUIComponents");
         optionalTables.add("ADSTemplateCompDefaultValues");
         optionalTables.add("ADSTemplateFieldValues");
         DataObject compDO = CommonUtil.getPersistence()
            .get(tables, optionalTables, new Criteria(Column.getColumn("ADSTemplateCompMapping", "TEMPLATE_COMPONENT_ID"), templateCompId, 0));
         JSONArray layouts = new JSONArray();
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

               layouts.put(this.componentToJSON(compDO, compHandler, uniqueId));
            }
         }

         return layouts;
      } catch (Exception var11) {
         logger.log(Level.INFO, var11.getMessage(), (Throwable)var11);
         return null;
      }
   }

   public JSONObject componentToJSON(DataObject compDO, String compHandler, Long fieldGroupId) {
      try {
         TemplateComponentGroups layout;
         if (compHandler == null) {
            layout = new TemplateComponentGroupsImpl();
         } else {
            layout = (TemplateComponentGroups)Class.forName(compHandler).newInstance();
         }

         layout.setResourceBundler(this.rb);
         layout.setTemplateId(this.templateId);
         layout.setDisableAllComps(this.disableAllComps);
         layout.init(compDO, fieldGroupId);
         return layout.toJSON();
      } catch (Exception var5) {
         logger.log(Level.INFO, var5.getMessage(), (Throwable)var5);
         return null;
      }
   }

   public JSONObject toJSONObject() {
      return this.template;
   }
}
