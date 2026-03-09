package com.manageengine.adssp.server.configuration.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class ModificationRuleHandler {
   public static final String SULAYOUTVSMODIFYRULE = "SULayoutVsModifyRule";
   public static final String SUMODIFYRULES = "SUModifyRules";
   public static final String SUMRCONDITIONS = "SUMRConditions";
   public static final String SUMRASSIGNVALUES = "SUMRAssignValues";
   public static final String SUMRRELATIONALOPERATORS = "SUMRRelationalOperators";
   public static final String LAYOUT_ID = "LAYOUT_ID";
   public static final String MOD_RULE_ID = "MOD_RULE_ID";
   public static final String MOD_RULE_NAME = "MOD_RULE_NAME";
   public static final String IS_ENABLED = "IS_ENABLED";
   public static final String CONDITION_ID = "CONDITION_ID";
   public static final String ATTRIB_ACTION_ID = "ATTRIB_ACTION_ID";
   public static final String RELATIONAL_OPERATOR = "RELATIONAL_OPERATOR";
   public static final String ATTRIB_ACTION_VALUE = "ATTRIB_ACTION_VALUE";
   public static final String LOGICAL_OPERATOR = "LOGICAL_OPERATOR";
   public static final String ORDER_ID = "ORDER_ID";
   public static final String REL_OPERATOR_ID = "REL_OPERATOR_ID";
   public static final String REL_OPERATOR_NAME = "REL_OPERATOR_NAME";
   public static final String DISPLAY_NAME = "DISPLAY_NAME";
   public static final long CUSTOM_ATTRIBUTES = 8800L;
   public static final long GENERAL_ATTRIBUTES = 8000L;

   public static JSONArray getFields(ADSSPResourceBundle rb) {
      JSONArray fieldsList = new JSONArray();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADMPActionDetails", (Criteria)null);
         if (!obj.isEmpty()) {
            Criteria crit = new Criteria(Column.getColumn("ADMPActionDetails", "PARENT_ID"), new Long[]{8000L, 8800L}, 8);
            Iterator itr = obj.getRows("ADMPActionDetails", crit);

            while (itr.hasNext()) {
               JSONObject section = new JSONObject();
               Row r = (Row)itr.next();
               Long aId = (Long)r.get("ACTION_ID");
               section.put("SECTION_NAME", rb.getString((String)r.get("ACTION_NAME")));
               Criteria attribCrit = new Criteria(Column.getColumn("ADMPActionDetails", "PARENT_ID"), aId, 0);
               JSONArray fields = new JSONArray();
               Iterator itr1 = obj.getRows("ADMPActionDetails", attribCrit);

               while (itr1.hasNext()) {
                  JSONObject field = new JSONObject();
                  Row row = (Row)itr1.next();
                  field.put("FIELD_NAME", rb.getString((String)row.get("ACTION_NAME")));
                  field.put("FIELD_ID", row.get("ACTION_ID"));
                  fields.put(field);
               }

               section.put("SECTION_FIELDS", fields);
               fieldsList.put(section);
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return fieldsList;
   }

   public static SelectQuery getRulesQuery(Long layoutId, boolean adminView) {
      SelectQuery query = new SelectQueryImpl(Table.getTable("SULayoutVsModifyRule"));
      Criteria crit = new Criteria(Column.getColumn("SULayoutVsModifyRule", "LAYOUT_ID"), layoutId, 0);
      if (!adminView) {
         crit = crit.and(new Criteria(Column.getColumn("SUModifyRules", "IS_ENABLED"), true, 0));
      }

      Join layoutRuleJoin = new Join(
         Table.getTable("SULayoutVsModifyRule"), Table.getTable("SUModifyRules"), new String[]{"MOD_RULE_ID"}, new String[]{"MOD_RULE_ID"}, 2
      );
      Join ruleConditionJoin = new Join(
         Table.getTable("SUModifyRules"), Table.getTable("SUMRConditions"), new String[]{"MOD_RULE_ID"}, new String[]{"MOD_RULE_ID"}, 1
      );
      Join ruleModifyJoin = new Join(
         Table.getTable("SUModifyRules"), Table.getTable("SUMRAssignValues"), new String[]{"MOD_RULE_ID"}, new String[]{"MOD_RULE_ID"}, 1
      );
      query.addSelectColumn(new Column(null, "*"));
      query.addJoin(layoutRuleJoin);
      query.addJoin(ruleConditionJoin);
      query.addJoin(ruleModifyJoin);
      query.setCriteria(crit);
      query.addSortColumn(new SortColumn(Column.getColumn("SUModifyRules", "MOD_RULE_ID"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("SUMRConditions", "ORDER_ID"), true));
      return query;
   }

   public static JSONArray getMRRelationalOperators(ADSSPResourceBundle rb) {
      JSONArray critList = new JSONArray();

      try {
         DataObject critObj = CommonUtil.getPersistence().get("SUMRRelationalOperators", (Criteria)null);
         if (!critObj.isEmpty()) {
            Iterator itr = critObj.getRows("SUMRRelationalOperators");

            while (itr.hasNext()) {
               JSONObject crit = new JSONObject();
               Row row = (Row)itr.next();
               crit.put("REL_OPERATOR_ID", row.get("REL_OPERATOR_ID"));
               crit.put("REL_OPERATOR_NAME", rb.getString((String)row.get("REL_OPERATOR_NAME")));
               crit.put("DISPLAY_NAME", rb.getString((String)row.get("DISPLAY_NAME")));
               critList.put(crit);
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return critList;
   }

   public static JSONArray getLayoutRules(Long layoutID, boolean adminView, ADSSPResourceBundle rb) {
      JSONArray rulesList = new JSONArray();

      try {
         DataObject obj = getRulesDataObject(layoutID, adminView);
         DataObject fieldsObj = CommonUtil.getPersistence().get("ADMPActionDetails", (Criteria)null);
         Iterator itr = obj.getRows("SUModifyRules");

         while (itr.hasNext()) {
            JSONObject ruleDetails = new JSONObject();
            Row row = (Row)itr.next();
            Long ruleId = (Long)row.get("MOD_RULE_ID");
            Criteria Condcrit = new Criteria(Column.getColumn("SUMRConditions", "MOD_RULE_ID"), ruleId, 0);
            Criteria assignValCrit = new Criteria(Column.getColumn("SUMRAssignValues", "MOD_RULE_ID"), ruleId, 0);
            ruleDetails.put("MOD_RULE_ID", ruleId);
            ruleDetails.put("MOD_RULE_NAME", row.get("MOD_RULE_NAME"));
            ruleDetails.put("IS_ENABLED", row.get("IS_ENABLED"));
            ArrayList conditions = new ArrayList();
            ArrayList modifyList = new ArrayList();
            Iterator conditionItr = obj.getRows("SUMRConditions", Condcrit);

            while (conditionItr.hasNext()) {
               JSONObject condition = new JSONObject();
               Row r = (Row)conditionItr.next();
               condition.put("CONDITION_ID", r.get("CONDITION_ID"));
               condition.put("ATTRIB_ACTION_ID", r.get("ATTRIB_ACTION_ID"));
               condition.put("RELATIONAL_OPERATOR", r.get("RELATIONAL_OPERATOR"));
               condition.put("ATTRIB_ACTION_VALUE", r.get("ATTRIB_ACTION_VALUE"));
               condition.put("LOGICAL_OPERATOR", r.get("LOGICAL_OPERATOR"));
               condition.put("ORDER_ID", r.get("ORDER_ID"));
               conditions.add(condition);
            }

            conditionItr = obj.getRows("SUMRAssignValues", assignValCrit);

            while (conditionItr.hasNext()) {
               JSONObject modifyDetails = new JSONObject();
               Row r = (Row)conditionItr.next();
               Long actionId = (Long)r.get("ATTRIB_ACTION_ID");
               Criteria fieldCrit = new Criteria(Column.getColumn("ADMPActionDetails", "ACTION_ID"), actionId, 0);
               Row fieldRow = fieldsObj.getRow("ADMPActionDetails", fieldCrit);
               modifyDetails.put("ATTRIB_ACTION_ID", r.get("ATTRIB_ACTION_ID"));
               modifyDetails.put("ATTRIB_ACTION_VALUE", r.get("ATTRIB_ACTION_VALUE"));
               modifyDetails.put("MODIFY_FIELD", rb.getString((String)fieldRow.get("ACTION_NAME")));
               modifyList.add(modifyDetails);
            }

            ruleDetails.put("CONDITIONS", conditions);
            ruleDetails.put("MODIFY", modifyList);
            if (rb != null) {
               ruleDetails.put("FIELDS", getFields(rb));
            }

            rulesList.put(ruleDetails);
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      return rulesList;
   }

   public static void deleteModificationRules(Long layoutID) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("SULayoutVsModifyRule", "LAYOUT_ID"), layoutID, 0);
      DataObject rulesObj = CommonUtil.getPersistence().get("SULayoutVsModifyRule", crit);
      if (!rulesObj.isEmpty()) {
         ArrayList ruleIds = new ArrayList();
         Iterator itr = rulesObj.getRows("SULayoutVsModifyRule");

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            ruleIds.add(r.get("MOD_RULE_ID"));
         }

         Criteria delCrit = new Criteria(Column.getColumn("SUModifyRules", "MOD_RULE_ID"), ruleIds.toArray(), 8);
         CommonUtil.getPersistence().delete(delCrit);
      }
   }

   public static void saveModificationRules(Long layoutID, JSONArray rules) {
      try {
         deleteModificationRules(layoutID);

         for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.getJSONObject(i);
            updateRule(layoutID, rule);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void updateRule(Long layoutID, JSONObject rule) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         DataObject ruleObj = CommonUtil.getPersistence().constructDataObject();
         String ruleName = (String)rule.get("MOD_RULE_NAME");
         Boolean ruleStatus = (Boolean)rule.get("IS_ENABLED");
         Row row = new Row("SUModifyRules");
         row.set("MOD_RULE_NAME", ruleName);
         row.set("IS_ENABLED", ruleStatus);
         obj.addRow(row);
         CommonUtil.getPersistenceLite().update(obj);
         Long ruleId = (Long)row.get("MOD_RULE_ID");
         row = new Row("SULayoutVsModifyRule");
         row.set("MOD_RULE_ID", ruleId);
         row.set("LAYOUT_ID", layoutID);
         ruleObj.addRow(row);
         ArrayList<Long> allActionIDs = ReportAttributeHandler.getInstance().getAllActionIds();
         JSONArray conditions = (JSONArray)rule.get("CONDITIONS");

         for (int i = 0; i < conditions.length(); i++) {
            JSONObject condition = conditions.getJSONObject(i);
            if (condition.has("ATTRIB_ACTION_ID") && allActionIDs.contains(condition.getLong("ATTRIB_ACTION_ID"))) {
               Row condRow = new Row("SUMRConditions");
               condRow.set("MOD_RULE_ID", ruleId);
               condRow.set("ATTRIB_ACTION_ID", condition.getLong("ATTRIB_ACTION_ID"));
               condRow.set("RELATIONAL_OPERATOR", condition.get("RELATIONAL_OPERATOR"));
               condRow.set("ATTRIB_ACTION_VALUE", condition.optString("ATTRIB_ACTION_VALUE", ""));
               condRow.set("LOGICAL_OPERATOR", condition.get("LOGICAL_OPERATOR"));
               condRow.set("ORDER_ID", condition.getLong("ORDER_ID"));
               ruleObj.addRow(condRow);
            }
         }

         JSONArray modifications = (JSONArray)rule.get("MODIFY");

         for (int ix = 0; ix < modifications.length(); ix++) {
            JSONObject modify = modifications.getJSONObject(ix);
            if (allActionIDs.contains(modify.getLong("ATTRIB_ACTION_ID"))) {
               Row modifyRow = new Row("SUMRAssignValues");
               modifyRow.set("MOD_RULE_ID", ruleId);
               modifyRow.set("ATTRIB_ACTION_ID", modify.getLong("ATTRIB_ACTION_ID"));
               modifyRow.set("ATTRIB_ACTION_VALUE", modify.get("ATTRIB_ACTION_VALUE"));
               ruleObj.addRow(modifyRow);
            }
         }

         CommonUtil.getPersistenceLite().update(ruleObj);
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public static String getCountriesTxt() {
      StringBuilder str = new StringBuilder();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMCountriesList", "countryCode"), -1, 1);
         DataObject obj = CommonUtil.getPersistence().get("ADSMCountriesList", crit);
         Iterator it = obj.getRows("ADSMCountriesList");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            str.append(r.get("countryCode").toString()).append(",");
            str.append((String)r.get("co")).append("(");
            str.append((String)r.get("c")).append(")%");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return new String(str);
   }

   public static DataObject getRulesDataObject(long layoutId, boolean adminView) {
      DataObject obj = null;

      try {
         SelectQuery query = getRulesQuery(layoutId, adminView);
         obj = CommonUtil.getPersistence().get(query);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return obj;
   }
}
