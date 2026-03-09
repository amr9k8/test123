package com.manageengine.ads.fw.common.antlr.searchquery.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

public class CriteriaBuilderUtil {
   public static final String EQUAL = "=";
   public static final String NOT_EQUAL = "!=";
   public static final String LESS_THAN = "<";
   public static final String GREATER_THAN = ">";
   public static final String CONTAINS = "CONTAINS";
   public static final String NOT_CONTAINS = "NOT_CONTAINS";
   public static final String BETWEEN = "BETWEEN";
   public static final String NOT_BETWEEN = "NOT_BETWEEN";
   public static final String STARTS_WITH = "STARTS_WITH";
   public static final String NOT_STARTS = "NOT_STARTS";
   public static final String ENDS_WITH = "ENDS_WITH";
   public static final String NOT_ENDS = "NOT_ENDS";
   public static final String NUMBER = "NUMBER";
   public static final String TEXT = "TEXT";
   public static final String SELECT = "SELECT";
   public static final String AND = "AND";
   public static final String OR = "OR";
   public static final HashMap<String, Integer> CONDITIONAL_OPERATOR_MAPPING = new HashMap<String, Integer>() {
      {
         this.put("=", 1);
         this.put("!=", 2);
         this.put("STARTS_WITH", 3);
         this.put("CONTAINS", 4);
         this.put("BETWEEN", 5);
         this.put("NOT_STARTS", 8);
         this.put("NOT_CONTAINS", 9);
         this.put("<", 11);
         this.put(">", 12);
         this.put("ENDS_WITH", 15);
         this.put("NOT_ENDS", 16);
         this.put("NOT_BETWEEN", 10);
      }
   };
   public static final HashMap<String, Integer> TYPE_OPERATOR_MAPPING = new HashMap<String, Integer>() {
      {
         this.put("NUMBER", 101);
         this.put("TEXT", 102);
         this.put("SELECT", 103);
      }
   };
   public static final HashMap<String, Integer> EXPRESSION_OPERATOR_MAPPING = new HashMap<String, Integer>() {
      {
         this.put("AND", 111);
         this.put("OR", 100);
      }
   };
   public static final ArrayList<String> ALL_TYPE_FIELDS = new ArrayList<>(Arrays.asList("SEVERITY", "FACILITY"));
   public static final ArrayList<String> ALL_NUMERIC_FIELDS = new ArrayList<>();

   public static int getType(String field) {
      if (ALL_NUMERIC_FIELDS.contains(field)) {
         return TYPE_OPERATOR_MAPPING.get("NUMBER");
      } else {
         return ALL_TYPE_FIELDS.contains(field) ? TYPE_OPERATOR_MAPPING.get("SELECT") : TYPE_OPERATOR_MAPPING.get("TEXT");
      }
   }
}
