package com.manageengine.ads.fw.templates;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class TemplateRules {
   public static Logger logger = Logger.getLogger("ADSLogger");

   public static void addRules(Long templateId, JSONArray ruleArray) {
      try {
         if (ruleArray.length() > 0) {
            WritableDataObject dObj = new WritableDataObject();

            for (int i = 0; i < ruleArray.length(); i++) {
               JSONObject ruleObj = ruleArray.getJSONObject(i);
               Row row = new Row("ADSTemplateRules");
               row.set("IS_DISABLED", ruleObj.optBoolean("IS_DISABLED", false));
               if (ruleObj.has("RULE_NAME")) {
                  row.set("RULE_NAME", ruleObj.optString("RULE_NAME", null));
               }

               row.set("TEMPLATE_ID", templateId);
               row.set("PRIORITY", i + 1);
               if (ruleObj.has("CONDITIONS")) {
                  WritableDataObject newWritable = new WritableDataObject();
                  Row fieldValueRow = new Row("ADSTemplateValueMap");
                  fieldValueRow.set("TEMPLATE_ID", templateId);
                  newWritable.addRow(fieldValueRow);
                  CommonUtil.getPersistenceLite().add(newWritable);
                  Long fieldValueMap = (Long)fieldValueRow.get("FIELD_VALUE_MAP_ID");
                  row.set("RULE_CONDITIONS", fieldValueMap);
                  JSONArray conditions = ruleObj.getJSONArray("CONDITIONS");

                  for (int j = 0; j < conditions.length(); j++) {
                     JSONObject condition = conditions.getJSONObject(j);
                     Row filterRow = new Row("ADSTemplateRuleInputDetails");
                     filterRow.set("RULE_ID", row.get("RULE_ID"));
                     filterRow.set("TEMPLATE_COMPONENT_ID", condition.getLong("TEMPLATE_COMPONENT_ID"));
                     filterRow.set("QUERY_CONST", condition.optInt("QUERY_CONST"));
                     filterRow.set("CONDITION", condition.optInt("AND_OR") == 0);
                     filterRow.set("CONDITION_INDEX", j + 1);
                     dObj.addRow(filterRow);
                     Object ruleFieldValueId = filterRow.get("RULE_FIELD_VALUE_ID");
                     updateComponentValues(
                        dObj, condition.getJSONObject("COMPONENT").getJSONArray("LAYOUT_DETAILS"), templateId, ruleFieldValueId, fieldValueMap
                     );
                  }
               }

               dObj.addRow(row);
               if (ruleObj.has("ASSIGN_VALUES")) {
                  WritableDataObject newWritable = new WritableDataObject();
                  Row fieldValueRow = new Row("ADSTemplateValueMap");
                  fieldValueRow.set("TEMPLATE_ID", templateId);
                  newWritable.addRow(fieldValueRow);
                  CommonUtil.getPersistenceLite().add(newWritable);
                  Long fieldValueMap = (Long)fieldValueRow.get("FIELD_VALUE_MAP_ID");
                  JSONArray values = ruleObj.getJSONArray("ASSIGN_VALUES");
                  int length = values.length();

                  for (int j = 0; j < length; j++) {
                     JSONObject value = values.getJSONObject(j);
                     Row row1 = new Row("ADSTemplateRuleComponents");
                     row1.set("TEMPLATE_COMPONENT_ID", value.getJSONObject("COMPONENT_DETAILS").getLong("TEMPLATE_COMPONENT_ID"));
                     row1.set("RULE_ID", row.get("RULE_ID"));
                     row1.set("PRIORITY", j + 1);
                     dObj.addRow(row1);
                     updateComponentValues(dObj, value.getJSONArray("LAYOUT_DETAILS"), templateId, null, fieldValueMap);
                  }

                  row.set("ASSIGN_VALUES", fieldValueMap);
                  dObj.updateRow(row);
               }
            }

            CommonUtil.getPersistenceLite().update(dObj);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, var14.getMessage(), (Throwable)var14);
      }
   }

   private static void updateComponentValues(DataObject dObj, JSONArray comps, Long templateId, Object ruleFieldValueId, Long fieldValueMap) {
      try {
         int len = comps.length();

         for (int i = 0; i < len; i++) {
            JSONObject field = comps.getJSONObject(i);
            if (field.optBoolean("IS_ENABLED") && field.optBoolean("IS_VISIBLE")) {
               if (field.has("VALUE") && StringUtils.isNotEmpty(field.optString("VALUE", null))) {
                  TemplateComponentGroups compsImpl;
                  if (field.has("COMPONENT_HANDLER")) {
                     compsImpl = (TemplateComponentGroups)Class.forName(field.optString("COMPONENT_HANDLER", null)).newInstance();
                  } else {
                     compsImpl = new TemplateComponentGroupsImpl();
                  }

                  if (field.has("DATA_TABLE_NAME")) {
                     compsImpl.setDataTableName(field.optString("DATA_TABLE_NAME", null));
                  }

                  if (field.has("FORMAT_ID")) {
                     compsImpl.setFormatId(field.getLong("FORMAT_ID"));
                  }

                  compsImpl.setFieldId(field.getLong("FIELD_ID"));
                  compsImpl.setValueMapId(fieldValueMap);
                  compsImpl.setTemplateId(templateId);
                  Object fieldValId = compsImpl.saveValue(dObj, field.optString("VALUE", null), field.optString("PARAM_DISPLAY_VALUE"));
                  if (ruleFieldValueId != null) {
                     Row row = new Row("ADSTemplateRuleMapping");
                     row.set("RULE_FIELD_VALUE_ID", ruleFieldValueId);
                     row.set("FIELD_VALUES_ID", fieldValId);
                     dObj.addRow(row);
                  }
               }

               if (field.has("CHILD_GROUPS")) {
                  updateComponentValues(dObj, field.getJSONArray("CHILD_GROUPS"), templateId, ruleFieldValueId, fieldValueMap);
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, var11.getMessage(), (Throwable)var11);
      }
   }

   public static JSONArray getRulesArray(Long templateId) {
      JSONArray rulesArray = new JSONArray();

      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSTemplateRules");
         tables.add("ADSTemplateRuleInputDetails");
         tables.add("ADSTemplateRuleComponents");
         tables.add("ADSTemplateRuleMapping");
         List<String> optional = new ArrayList<>();
         optional.add("ADSTemplateRuleInputDetails");
         optional.add("ADSTemplateRuleComponents");
         optional.add("ADSTemplateRuleMapping");
         DataObject dObj = CommonUtil.getPersistenceLite()
            .get(tables, optional, new Criteria(Column.getColumn("ADSTemplateRules", "TEMPLATE_ID"), templateId, 0));
         if (!dObj.isEmpty()) {
            dObj.sortRows("ADSTemplateRules", new SortColumn[]{new SortColumn(Column.getColumn("ADSTemplateRules", "PRIORITY"), true)});
            Iterator<Row> rows = dObj.getRows("ADSTemplateRules");

            while (rows.hasNext()) {
               Row row = rows.next();
               JSONObject rule = new JSONObject();
               rule.put("RULE_NAME", row.get("RULE_NAME"));
               rule.put("IS_DISABLED", row.get("IS_DISABLED"));
               Long ruleId = (Long)row.get("RULE_ID");
               if (row.get("RULE_CONDITIONS") != null) {
                  Long conditionsMapId = (Long)row.get("RULE_CONDITIONS");
                  Iterator<Row> ruleInputs = dObj.getRows(
                     "ADSTemplateRuleInputDetails", new Criteria(Column.getColumn("ADSTemplateRuleInputDetails", "RULE_ID"), ruleId, 0)
                  );
                  JSONArray conditions = new JSONArray();

                  while (ruleInputs.hasNext()) {
                     Row ruleInput = ruleInputs.next();
                     JSONObject condition = new JSONObject();
                     Long componentId = (Long)ruleInput.get("TEMPLATE_COMPONENT_ID");
                     condition.put("TEMPLATE_COMPONENT_ID", componentId);
                     condition.put("QUERY_CONST", ruleInput.get("QUERY_CONST"));
                     condition.put("AND_OR", ruleInput.get("CONDITION") ? 0 : 1);
                     JSONObject component = UIBuilder.getComponent(componentId);
                     List<String> compTable = new ArrayList<>();
                     compTable.add("ADSTemplateRuleMapping");
                     compTable.add("ADSTemplateCompDefinition");
                     compTable.add("ADSTemplateFieldValues");
                     compTable.add("ADSUIComponents");
                     List<String> compOptional = new ArrayList<>();
                     compOptional.add("ADSUIComponents");
                     Criteria criteria = new Criteria(
                        Column.getColumn("ADSTemplateRuleMapping", "RULE_FIELD_VALUE_ID"), ruleInput.get("RULE_FIELD_VALUE_ID"), 0
                     );
                     DataObject compDO = CommonUtil.getPersistenceLite().get(compTable, compOptional, criteria);
                     component.put("FIELD_VALUES", getFieldValues(compDO, templateId, conditionsMapId));
                     condition.put("COMPONENT", component);
                     conditions.put(condition);
                  }

                  rule.put("CONDITIONS", conditions);
               }

               if (row.get("ASSIGN_VALUES") != null) {
                  Long valuesMapId = (Long)row.get("ASSIGN_VALUES");
                  JSONArray assignVals = new JSONArray();
                  Iterator<Row> ruleComponents = dObj.getRows(
                     "ADSTemplateRuleComponents", new Criteria(Column.getColumn("ADSTemplateRuleComponents", "RULE_ID"), ruleId, 0)
                  );

                  while (ruleComponents.hasNext()) {
                     Row row1 = ruleComponents.next();
                     Long componentId = (Long)row1.get("TEMPLATE_COMPONENT_ID");
                     JSONObject component = UIBuilder.getComponent(componentId);
                     List<String> compTable = new ArrayList<>();
                     compTable.add("ADSTemplateCompMapping");
                     compTable.add("ADSTemplateCompDefinition");
                     compTable.add("ADSTemplateFieldValues");
                     compTable.add("ADSUIComponents");
                     List<String> compOptional = new ArrayList<>();
                     compOptional.add("ADSUIComponents");
                     Criteria criteria = new Criteria(Column.getColumn("ADSTemplateCompMapping", "TEMPLATE_COMPONENT_ID"), componentId, 0)
                        .and(new Criteria(Column.getColumn("ADSTemplateFieldValues", "FIELD_VALUE_MAP_ID"), valuesMapId, 0));
                     DataObject compDO = CommonUtil.getPersistenceLite().get(compTable, compOptional, criteria);
                     component.put("FIELD_VALUES", getFieldValues(compDO, templateId, valuesMapId));
                     assignVals.put(component);
                  }

                  rule.put("ASSIGN_VALUES", assignVals);
               }

               rulesArray.put(rule);
            }
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, var20.getMessage(), (Throwable)var20);
      }

      return rulesArray;
   }

   private static JSONArray getFieldValues(DataObject compDO, Long templateId, Long valueMapId) {
      JSONArray fieldValues = new JSONArray();

      try {
         Iterator<Row> fields = compDO.getRows("ADSTemplateCompDefinition");

         while (fields.hasNext()) {
            JSONObject fieldObj = new JSONObject();
            Row field = fields.next();
            Long fieldId = (Long)field.get("UNIQUE_ID");
            TemplateComponentGroups comps = null;
            if (field.get("UI_COMPONENT_ID") != null) {
               Row uiCompRow = compDO.getRow(
                  "ADSUIComponents", new Criteria(Column.getColumn("ADSUIComponents", "UI_COMPONENT_ID"), field.get("UI_COMPONENT_ID"), 0)
               );
               comps = (TemplateComponentGroups)Class.forName((String)uiCompRow.get("COMPONENT_HANDLER")).newInstance();
               fieldObj.put("COMPONENT_HANDLER", uiCompRow.get("COMPONENT_HANDLER"));
               if (uiCompRow.get("DATA_TABLE_NAME") != null) {
                  fieldObj.put("DATA_TABLE_NAME", uiCompRow.get("DATA_TABLE_NAME"));
                  comps.setDataTableName((String)uiCompRow.get("DATA_TABLE_NAME"));
               }
            } else {
               comps = new TemplateComponentGroupsImpl();
            }

            comps.setFieldId(fieldId);
            comps.setTemplateId(templateId);
            comps.setValueMapId(valueMapId);
            fieldObj.put("FIELD_ID", fieldId);
            fieldObj.put("PARAM_NAME", field.get("PARAM_NAME"));
            fieldObj.put("DATA_TYPE", field.get("DATA_TYPE"));
            fieldObj.put("VALUE", comps.getValue(compDO));
            fieldValues.put(fieldObj);
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, var10.getMessage(), (Throwable)var10);
      }

      return fieldValues;
   }

   public static void validate(JSONArray ruleArray, JSONObject values) {
      try {
         for (int i = 0; i < ruleArray.length(); i++) {
            JSONObject ruleObj = ruleArray.getJSONObject(i);
            Boolean result = null;
            logger.log(Level.INFO, "going to process rule " + ruleObj);
            if (ruleObj.has("CONDITIONS")) {
               JSONArray conditions = ruleObj.getJSONArray("CONDITIONS");

               for (int j = 0; j < conditions.length(); j++) {
                  JSONObject condition = conditions.getJSONObject(j);
                  JSONObject component = condition.getJSONObject("COMPONENT");
                  int queryConst = condition.optInt("QUERY_CONST");
                  boolean isAnd = condition.optInt("AND_OR") == 0;
                  Boolean compResult = validateComponent(component.getJSONArray("FIELD_VALUES"), queryConst, values);
                  if (result == null) {
                     result = compResult;
                  } else if (isAnd) {
                     result = result && compResult;
                  } else {
                     result = result || compResult;
                  }
               }
            }

            if ((result == null || result) && ruleObj.has("ASSIGN_VALUES")) {
               logger.log(Level.INFO, ruleObj + " SUCCESS ");
               JSONArray assignValues = ruleObj.getJSONArray("ASSIGN_VALUES");
               int length = assignValues.length();

               for (int jx = 0; jx < length; jx++) {
                  JSONObject value = assignValues.getJSONObject(jx);
                  JSONArray fieldValues = value.getJSONArray("FIELD_VALUES");
                  int len = fieldValues.length();

                  for (int k = 0; k < len; k++) {
                     JSONObject field = fieldValues.getJSONObject(k);
                     values.put(field.optString("PARAM_NAME"), field.optString("VALUE", null));
                  }
               }
            }
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, var13.getMessage(), (Throwable)var13);
      }
   }

   private static Boolean validateComponent(JSONArray fields, int queryConst, JSONObject vales) {
      Boolean result = Boolean.TRUE;

      try {
         int len = fields.length();

         for (int i = 0; i < len; i++) {
            JSONObject field = fields.getJSONObject(i);
            if (field.optBoolean("IS_ENABLED")
               && field.optBoolean("IS_VISIBLE")
               && field.has("VALUE")
               && StringUtils.isNotEmpty(field.optString("VALUE", null))) {
               TemplateComponentGroups compsImpl;
               if (field.has("COMPONENT_HANDLER")) {
                  compsImpl = (TemplateComponentGroups)Class.forName(field.optString("COMPONENT_HANDLER", null)).newInstance();
               } else {
                  compsImpl = new TemplateComponentGroupsImpl();
               }

               if (field.has("DATA_TABLE_NAME")) {
                  compsImpl.setDataTableName(field.optString("DATA_TABLE_NAME", null));
               }

               if (field.has("FORMAT_ID")) {
                  compsImpl.setFormatId(field.getLong("FORMAT_ID"));
               }

               compsImpl.setDataTableName(field.optString("PARAM_NAME", null));
               compsImpl.setFieldId(field.getLong("FIELD_ID"));
               result = result && compsImpl.validateValues(field.optString("VALUE", null), queryConst, vales);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, var8.getMessage(), (Throwable)var8);
      }

      return result;
   }
}
