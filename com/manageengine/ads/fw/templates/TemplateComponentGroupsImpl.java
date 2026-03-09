package com.manageengine.ads.fw.templates;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TemplateComponentGroupsImpl extends TemplateComponentGroups {
   @Override
   public boolean getDisableAllComps() {
      return this.disableAllComps;
   }

   @Override
   public void setDisableAllComps(boolean disableAllComps) {
      this.disableAllComps = disableAllComps;
   }

   @Override
   public void setFieldId(Long fieldId) {
      this.fieldGroupId = fieldId;
   }

   @Override
   public void setDataTableName(String dataTableName) {
      this.dataTableName = dataTableName;
   }

   @Override
   public void init(Long fieldGroupId) {
      this.fieldGroupId = fieldGroupId;

      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSTemplateCompDefinition");
         tables.add("ADSUIComponents");
         tables.add("ADSTemplateFieldValues");
         List<String> optionalTables = new ArrayList<>();
         optionalTables.add("ADSUIComponents");
         optionalTables.add("ADSTemplateFieldValues");
         DataObject compDefn = CommonUtil.getPersistence()
            .get(tables, optionalTables, new Criteria(Column.getColumn("ADSTemplateCompDefinition", "UNIQUE_ID"), fieldGroupId, 0));
         DataObject childCompDefn = CommonUtil.getPersistence()
            .get(tables, optionalTables, new Criteria(Column.getColumn("ADSTemplateCompDefinition", "UNIQUE_ID"), fieldGroupId, 0));
         Row parentInputGroup = compDefn.getRow(
            "ADSTemplateCompDefinition", new Criteria(Column.getColumn("ADSTemplateCompDefinition", "UNIQUE_ID"), fieldGroupId, 0)
         );
         if (parentInputGroup.get("VALUE") != null) {
            this.value = (String)parentInputGroup.get("VALUE");
         }

         if (parentInputGroup.get("IS_MANDATORY") != null) {
            this.isMandatory = (Boolean)parentInputGroup.get("IS_MANDATORY");
         }

         this.label = this.getI18nString((String)parentInputGroup.get("LABEL"));
         if (parentInputGroup.get("IS_ENABLED") != null) {
            this.isEnabled = (Boolean)parentInputGroup.get("IS_ENABLED");
         }

         if (parentInputGroup.get("IS_VISIBLE") != null) {
            this.isVisible = (Boolean)parentInputGroup.get("IS_VISIBLE");
         }

         this.priority = (Long)parentInputGroup.get("PRIORITY");
         this.htmlTagName = (String)parentInputGroup.get("HTML_TAG_NAME");
         this.styleClasses = (String)parentInputGroup.get("STYLE_CLASSES");
         this.margin = (String)parentInputGroup.get("MARGIN");
         this.padding = (String)parentInputGroup.get("PADDING");
         this.border = (String)parentInputGroup.get("BORDER");
         this.inlineStyles = (String)parentInputGroup.get("INLINE_STYLES");
         this.placeHolder = (String)parentInputGroup.get("PLACE_HOLDER_TEXT");
         this.toolTip = (String)parentInputGroup.get("TOOL_TIP");
         this.inputFieldType = (String)parentInputGroup.get("INPUT_FIELD_TYPE");
         this.macros = (String)parentInputGroup.get("MACROS");
         this.paramName = (String)parentInputGroup.get("PARAM_NAME");
         this.dataType = (Long)parentInputGroup.get("DATA_TYPE");
         this.extendedProperties = (String)parentInputGroup.get("EXTENDED_PROPERTIES");
         this.paramDisplayName = (String)parentInputGroup.get("PARAM_DISPLAY_NAME");
         if (parentInputGroup.get("UI_COMPONENT_ID") != null) {
            Row uiCompRow = compDefn.getRow(
               "ADSUIComponents", new Criteria(Column.getColumn("ADSUIComponents", "UI_COMPONENT_ID"), parentInputGroup.get("UI_COMPONENT_ID"), 0)
            );
            this.emberComponent = (String)uiCompRow.get("COMPONENT");
            this.componentHandler = (String)uiCompRow.get("COMPONENT_HANDLER");
            this.dataTableName = (String)uiCompRow.get("DATA_TABLE_NAME");
         }

         if (!childCompDefn.isEmpty()) {
            Iterator<Row> childGroups = childCompDefn.getRows(
               "ADSTemplateCompDefinition", new Criteria(Column.getColumn("ADSTemplateCompDefinition", "PARENT_ID"), fieldGroupId, 0)
            );

            while (childGroups.hasNext()) {
               Row childGroupRow = childGroups.next();
               Long uiCompId = (Long)childGroupRow.get("UI_COMPONENT_ID");
               Row uiCompRow = compDefn.getRow("ADSUIComponents", new Criteria(Column.getColumn("ADSUIComponents", "UI_COMPONENT_ID"), uiCompId, 0));
               String compHandler = null;
               if (uiCompRow != null) {
                  compHandler = (String)uiCompRow.get("COMPONENT_HANDLER");
               }

               this.constructChildren(null, compHandler, (Long)childGroupRow.get("UNIQUE_ID"));
            }
         }

         this.isInitCompleted = true;
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception :", (Throwable)var12);
      }
   }

   @Override
   public void init(DataObject compDefn, Long fieldGroupId) {
      if (compDefn != null && !compDefn.isEmpty()) {
         this.fieldGroupId = fieldGroupId;

         try {
            Row parentInputGroup = compDefn.getRow(
               "ADSTemplateCompDefinition", new Criteria(Column.getColumn("ADSTemplateCompDefinition", "UNIQUE_ID"), fieldGroupId, 0)
            );
            if (parentInputGroup.get("VALUE") != null) {
               this.value = (String)parentInputGroup.get("VALUE");
            }

            if (parentInputGroup.get("IS_MANDATORY") != null) {
               this.isMandatory = (Boolean)parentInputGroup.get("IS_MANDATORY");
            }

            this.label = this.getI18nString((String)parentInputGroup.get("LABEL"));
            if (parentInputGroup.get("IS_ENABLED") != null) {
               this.isEnabled = (Boolean)parentInputGroup.get("IS_ENABLED");
            }

            if (parentInputGroup.get("IS_VISIBLE") != null) {
               this.isVisible = (Boolean)parentInputGroup.get("IS_VISIBLE");
            }

            this.priority = (Long)parentInputGroup.get("PRIORITY");
            this.htmlTagName = (String)parentInputGroup.get("HTML_TAG_NAME");
            this.styleClasses = (String)parentInputGroup.get("STYLE_CLASSES");
            this.margin = (String)parentInputGroup.get("MARGIN");
            this.padding = (String)parentInputGroup.get("PADDING");
            this.border = (String)parentInputGroup.get("BORDER");
            this.inlineStyles = (String)parentInputGroup.get("INLINE_STYLES");
            this.placeHolder = (String)parentInputGroup.get("PLACE_HOLDER_TEXT");
            this.toolTip = (String)parentInputGroup.get("TOOL_TIP");
            this.inputFieldType = (String)parentInputGroup.get("INPUT_FIELD_TYPE");
            this.macros = (String)parentInputGroup.get("MACROS");
            this.paramName = (String)parentInputGroup.get("PARAM_NAME");
            this.dataType = (Long)parentInputGroup.get("DATA_TYPE");
            this.extendedProperties = (String)parentInputGroup.get("EXTENDED_PROPERTIES");
            this.paramDisplayName = (String)parentInputGroup.get("PARAM_DISPLAY_NAME");
            if (parentInputGroup.get("UI_COMPONENT_ID") != null) {
               Row uiCompRow = compDefn.getRow(
                  "ADSUIComponents", new Criteria(Column.getColumn("ADSUIComponents", "UI_COMPONENT_ID"), parentInputGroup.get("UI_COMPONENT_ID"), 0)
               );
               this.emberComponent = (String)uiCompRow.get("COMPONENT");
               this.componentHandler = (String)uiCompRow.get("COMPONENT_HANDLER");
               this.dataTableName = (String)uiCompRow.get("DATA_TABLE_NAME");
            }

            Iterator<Row> childGroups = compDefn.getRows(
               "ADSTemplateCompDefinition", new Criteria(Column.getColumn("ADSTemplateCompDefinition", "PARENT_ID"), fieldGroupId, 0)
            );

            while (childGroups.hasNext()) {
               Row childGroupRow = childGroups.next();
               Long uiCompId = (Long)childGroupRow.get("UI_COMPONENT_ID");
               Row uiCompRow = compDefn.getRow("ADSUIComponents", new Criteria(Column.getColumn("ADSUIComponents", "UI_COMPONENT_ID"), uiCompId, 0));
               String compHandler = null;
               if (uiCompRow != null) {
                  compHandler = (String)uiCompRow.get("COMPONENT_HANDLER");
               }

               this.constructChildren(compDefn, compHandler, (Long)childGroupRow.get("UNIQUE_ID"));
            }

            this.isInitCompleted = true;
         } catch (Exception var9) {
            logger.log(Level.INFO, "Exception :", (Throwable)var9);
         }
      }
   }

   @Override
   public void constructChildren(DataObject compDefn, String compHandler, Long fieldGroupId) throws Exception {
      TemplateComponentGroups child = null;
      if (compHandler != null) {
         child = getComponent(compHandler);
      } else {
         child = new TemplateComponentGroupsImpl();
      }

      if (this.templateId != null) {
         child.setTemplateId(this.templateId);
      }

      if (this.userId != null) {
         child.setUserId(this.userId);
      }

      if (compDefn != null) {
         child.init(compDefn, fieldGroupId);
      } else {
         child.init(fieldGroupId);
      }

      this.childComponentGroups.add(child);
   }

   public static TemplateComponentGroups getComponent(String handlerClass) throws Exception {
      return (TemplateComponentGroups)(StringUtils.isNotBlank(handlerClass)
         ? (TemplateComponentGroups)Class.forName(handlerClass).getConstructor().newInstance()
         : new TemplateComponentGroupsImpl());
   }

   @Override
   public void init(Long parentFieldGroupId, Long fieldGroupId) {
      this.parentFieldGroupId = parentFieldGroupId;
      this.init(fieldGroupId);
   }

   @Override
   public String toString() {
      return this.toJSON().toString();
   }

   @Override
   public JSONObject toJSON() {
      JSONObject result = new JSONObject();

      try {
         result.put("COMPONENT_GROUP_ID", this.fieldGroupId);
         result.put("FIELD_ID", this.fieldGroupId);
         if (this.parentFieldGroupId != -1L) {
            result.put("PARENT_GROUP_ID", this.parentFieldGroupId);
         }

         if (!this.childComponentGroups.isEmpty()) {
            result.put("CHILD_GROUPS", this.childrenToJSON(this.childComponentGroups));
         }

         result.put("LABEL", this.label);
         result.put("IS_ENABLED", this.isEnabled);
         result.put("IS_VISIBLE", this.isVisible);
         result.put("PRIORITY", this.priority);
         result.put("HTML_TAG_NAME", this.htmlTagName);
         result.put("STYLE_CLASSES", this.styleClasses);
         result.putOpt("IS_MANDATORY", this.isMandatory);
         result.putOpt("MARGIN", this.margin);
         result.putOpt("MACROS", this.macros);
         result.putOpt("PADDING", this.padding);
         result.putOpt("BORDER", this.border);
         result.putOpt("PLACE_HOLDER_TEXT", this.getI18nString(this.placeHolder));
         result.putOpt("TOOL_TIP", this.getI18nString(this.toolTip));
         result.putOpt("INPUT_FIELD_TYPE", this.inputFieldType);
         result.putOpt("VALUE", this.value);
         result.putOpt("PARAM_NAME", this.paramName);
         result.putOpt("PARAM_DISPLAY_NAME", this.getI18nString(this.paramDisplayName));
         result.putOpt("DATA_TYPE", this.dataType);
         result.putOpt("INLINE_STYLES", this.inlineStyles);
         result.putOpt("EXTENDED_PROPERTIES", this.extendedProperties);
      } catch (JSONException var3) {
         logger.log(Level.INFO, var3.getMessage(), (Throwable)var3);
      }

      return result;
   }

   @Override
   public void setValueMapId(Long valueMapId) {
      this.valueMapId = valueMapId;
   }

   @Override
   public String getValue(DataObject templateDO) {
      try {
         Iterator<Row> fieldProps = templateDO.getRows(
            "ADSTemplateFieldValues",
            new Criteria(Column.getColumn("ADSTemplateFieldValues", "FIELD_VALUE_MAP_ID"), this.valueMapId, 0)
               .and(new Criteria(Column.getColumn("ADSTemplateFieldValues", "TEMPLATE_COMP_UNIQUE_ID"), this.fieldGroupId, 0))
         );
         if (fieldProps.hasNext()) {
            Row extRow = fieldProps.next();
            if (extRow != null) {
               return (String)extRow.get("VALUE");
            }

            return (String)templateDO.getRow(
                  "ADSTemplateCompDefinition", new Criteria(Column.getColumn("ADSTemplateCompDefinition", "UNIQUE_ID"), this.fieldGroupId, 0)
               )
               .get("VALUE");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception :", (Throwable)var4);
      }

      return null;
   }

   @Override
   public Object saveValue(DataObject valueDo, String value, String valueDisplayName) {
      if (this.isInitCompleted) {
         this.value = value;
      } else {
         try {
            Row row = valueDo.getRow(
               "ADSTemplateFieldValues", new Criteria(Column.getColumn("ADSTemplateFieldValues", "TEMPLATE_COMP_UNIQUE_ID"), this.fieldGroupId, 0)
            );
            if (row != null) {
               row.set("VALUE", value);
               valueDo.updateRow(row);
            } else {
               row = new Row("ADSTemplateFieldValues");
               row.set("TEMPLATE_COMP_UNIQUE_ID", this.fieldGroupId);
               row.set("FIELD_VALUE_MAP_ID", this.valueMapId);
               row.set("VALUE", value);
               valueDo.addRow(row);
            }

            return row.get("FIELD_VALUES_ID");
         } catch (Exception var5) {
            logger.log(Level.INFO, "Exception :", (Throwable)var5);
         }
      }

      return null;
   }

   @Override
   public JSONArray childrenToJSON(ArrayList childComponentGroups) {
      JSONArray childGroups = new JSONArray();

      for (Object childFieldGroup : childComponentGroups) {
         childGroups.put(((TemplateComponentGroups)childFieldGroup).toJSON());
      }

      return childGroups;
   }

   @Override
   public String getDisplayValue(DataObject templateDO) {
      return null;
   }
}
