package com.manageengine.ads.fw.common.criteria;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class JSONCriteriaBuilder {
   private List<JSONCriteriaBuilder> list;
   private boolean isChild;
   private Integer logic;
   private JSONCriteriaBuilder.CriteriaParam crit;

   public static JSONCriteriaBuilder fetchCriteriaBuilder(JSONObject criteria) throws JSONException {
      if (!criteria.has("isArr")) {
         return null;
      } else {
         boolean isArr = criteria.getBoolean("isArr");
         if (isArr) {
            JSONCriteriaBuilder criteriaBuilder = null;
            JSONArray critArr = criteria.getJSONArray("crit");

            for (int i = 0; i < critArr.length(); i++) {
               JSONObject childObj = critArr.getJSONObject(i);
               int logic = childObj.getInt("logic");
               JSONCriteriaBuilder builder = fetchCriteriaBuilder(childObj);
               if (criteriaBuilder == null) {
                  criteriaBuilder = builder;
               } else {
                  criteriaBuilder.addAsGroup(logic, builder);
               }
            }

            return criteriaBuilder;
         } else {
            String field = criteria.getString("key");
            int condition = criteria.getInt("condi");
            Integer fieldType = criteria.optInt("type", 102);
            Object value = criteria.get("value");
            return new JSONCriteriaBuilder(getQueryCompareOperator(condition), field, fieldType, value);
         }
      }
   }

   public JSONCriteriaBuilder(Integer queryCondition, String fieldName, Integer fieldType, Object... values) {
      this(null, queryCondition, fieldName, fieldType, values);
   }

   public JSONCriteriaBuilder(Integer logic, Integer queryCondition, String fieldName, Integer fieldType, Object... values) {
      this.processCriteria(logic, queryCondition, fieldName, fieldType, values);
   }

   public void addAsGroup(Integer logic, JSONCriteriaBuilder... criteriaBuilders) {
      this.processCriteria(true, logic, criteriaBuilders);
   }

   private void processCriteria(Integer logic, Integer queryCondition, String fieldName, Integer fieldType, Object values) {
      this.crit = new JSONCriteriaBuilder.CriteriaParam();
      this.crit.fieldName = fieldName;
      this.crit.fieldType = fieldType;
      this.crit.value = (Object[])values;
      this.crit.queryCondition = queryCondition;
      if (logic != null) {
         this.crit.logic = logic;
      }
   }

   private void processCriteria(boolean isChild, Integer logic, JSONCriteriaBuilder... criteriaBuilders) {
      if (this.list == null) {
         this.list = new ArrayList<>();
      }

      for (JSONCriteriaBuilder criteriaBuilder : criteriaBuilders) {
         if (isChild) {
            criteriaBuilder.isChild = true;
         }

         criteriaBuilder.logic = logic;
         this.list.add(criteriaBuilder);
      }
   }

   public JSONCriteriaBuilder.CriteriaParam getCriteriaParamObj() {
      return this.crit;
   }

   public List<JSONCriteriaBuilder> getList() {
      return this.list;
   }

   public boolean getIsChild() {
      return this.isChild;
   }

   public Integer getLogic() {
      return this.logic;
   }

   public static int getQueryCompareOperator(int condition) {
      switch (condition) {
         case 2:
            return 1;
         case 3:
            return 10;
         case 4:
            return 12;
         case 5:
            return 14;
         case 6:
         case 7:
         case 8:
         case 13:
         case 14:
         case 16:
         case 18:
         case 19:
         default:
            return 0;
         case 9:
            return 13;
         case 10:
            return 15;
         case 11:
            return 7;
         case 12:
            return 5;
         case 15:
            return 11;
         case 17:
            return 4;
         case 20:
            return 8;
      }
   }

   public static class CriteriaParam {
      private Integer logic;
      private Object[] value;
      private String fieldName;
      private Integer fieldType;
      private Integer queryCondition;

      public Integer getCriteriaParamLogic() {
         return this.logic;
      }

      public Object getCriteriaParamValue() {
         return this.value;
      }

      public String getCriteriaParamFieldName() {
         return this.fieldName;
      }

      public Integer getCriteriaParamFieldType() {
         return this.fieldType;
      }

      public Integer getCriteriaParamQueryCondition() {
         return this.queryCondition;
      }
   }

   public interface JSONCriteriaConstants {
      String LOGIC = "logic";
      String IS_ARRAY = "isArr";
      String CRITERIA = "crit";
      String KEY = "key";
      String VALUE = "value";
      String CONDITION = "condi";
      String TYPE = "type";
      String VALUE1 = "value1";
      String VALUE2 = "value2";
      String SAME_GROUP = "sameGroup";
      int AND = 111;
      int OR = 100;
      int EQUALS = 1;
      int NOT_EQUALS = 2;
      int STARTS = 3;
      int CONTAINS = 4;
      int BETWEEN = 5;
      int NOT_CONTAINS = 9;
      int NOT_BETWEEN = 10;
      int LESS_THAN = 11;
      int GREATOR_THAN = 12;
      int ENDS = 15;
      int GREATER_EQUALS = 17;
      int IN = 20;
   }
}
