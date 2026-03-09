package com.adventnet.iam.security;

import com.zoho.waf.util.StringUtil;
import java.util.regex.Pattern;

public class BlacklistRule {
   private String value;
   private Pattern valuePattern;
   private BlacklistRule.Operator operator = BlacklistRule.Operator.STRINGEQUALS;

   public BlacklistRule(String value, String operator) {
      this.value = value;
      if (SecurityUtil.isValid(operator)) {
         this.operator = BlacklistRule.Operator.valueOf(StringUtil.toUpperCase(operator));
         if (this.operator == BlacklistRule.Operator.REGEXFIND || this.operator == BlacklistRule.Operator.REGEXMATCHES) {
            this.valuePattern = Pattern.compile(value);
         }
      }
   }

   public String getValue() {
      return this.value;
   }

   public Pattern getValuePattern() {
      return this.valuePattern;
   }

   public BlacklistRule.Operator getOperator() {
      return this.operator;
   }

   @Override
   public String toString() {
      return "{Value :" + this.value + " Operator: " + this.operator + "}";
   }

   static enum Operator {
      STRINGEQUALS("stringequals"),
      STRINGCONTAINS("stringcontains"),
      REGEXMATCHES("regexmatches"),
      REGEXFIND("regexfind"),
      STARTSWITH("startswith"),
      ENDSWITH("endswith");

      private String operator = null;

      private Operator(String operator) {
         this.operator = operator;
      }

      public String getOperator() {
         return this.operator;
      }
   }
}
