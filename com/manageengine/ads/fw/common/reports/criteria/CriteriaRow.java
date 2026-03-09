package com.manageengine.ads.fw.common.reports.criteria;

import org.json.JSONException;
import org.json.JSONObject;

public class CriteriaRow {
   private int condition;
   private int logic = 111;
   private int type = 102;
   private String field;
   private String value;
   private int order = 0;

   public CriteriaRow(String field, int condition, String value) {
      this.condition = condition;
      this.field = field;
      this.value = value;
   }

   public CriteriaRow(int logic, String field, int condition, String value) {
      this.condition = condition;
      this.field = field;
      this.value = value;
      this.logic = logic;
   }

   public CriteriaRow(int logic, String field, int condition, String value, int type) {
      this.condition = condition;
      this.field = field;
      this.value = value;
      this.logic = logic;
      this.type = type;
   }

   public void setLogic(int logic) {
      this.logic = logic;
   }

   public String getValue() {
      return this.value;
   }

   public int getLogic() {
      return this.logic;
   }

   public String getField() {
      return this.field;
   }

   public void setField(String field) {
      this.field = field;
   }

   public int getCondition() {
      return this.condition;
   }

   public JSONObject getJSON() throws JSONException {
      JSONObject result = new JSONObject();
      result.put("logic", this.logic);
      result.put("key", this.field);
      result.put("condi", this.condition);
      result.put("value", this.value);
      result.put("isArr", false);
      if (this.field.equals("SEVERITY")) {
         result.put("type", 103);
      } else {
         result.put("type", this.type);
      }

      return result;
   }

   public static CriteriaRow populate(JSONObject row) throws JSONException {
      String field = row.optString("key", null);
      String value = row.optString("value", null);
      int condition = row.getInt("condi");
      int logic = 111;
      int type = 102;
      if (row.has("logic")) {
         logic = row.getInt("logic");
      }

      if (row.has("type")) {
         type = row.getInt("type");
      }

      return new CriteriaRow(logic, field, condition, value, type);
   }
}
