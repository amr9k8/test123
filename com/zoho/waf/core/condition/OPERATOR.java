package com.zoho.waf.core.condition;

import com.zoho.waf.core.type.OperatorInterface;
import com.zoho.waf.core.type.ReferenceFormat;
import com.zoho.waf.core.type.def.NumericDefinition;
import com.zoho.waf.core.type.def.StringDefinition;

public enum OPERATOR implements OperatorInterface {
   EQUAL_TO("equal_to", "eq", "="),
   NOT_EQUAL("not_equal", "ne", "!="),
   RANGE("range", "ra", NumericDefinition.NUMERIC_REFERENCE_FORMAT.RANGE),
   STARTS_WITH("starts_with", "sw"),
   ENDS_WITH("ends_with", "ew"),
   CONTAINS("contains", "cs"),
   NOT_CONTAINS("not_contains", "ncs"),
   IN("in", "in", StringDefinition.STRING_REFERENCE_FORMAT.LIST),
   NOT_IN("not_in", "nin", StringDefinition.STRING_REFERENCE_FORMAT.LIST),
   REGEX_FIND("regex_find", "ref", StringDefinition.STRING_REFERENCE_FORMAT.REGEX),
   REGEX_MATCH("regex_match", "rem", StringDefinition.STRING_REFERENCE_FORMAT.REGEX),
   PARALLEL_MATCH("parallel_match", "pm", StringDefinition.STRING_REFERENCE_FORMAT.LIST),
   TEMPLATE_MATCH("template_match", "tm", StringDefinition.STRING_REFERENCE_FORMAT.TEMPLATE),
   GREATER_EQUAL("greater_equal", "ge", ">="),
   LESS_EQUAL("less_equal", "le", "<="),
   GREATER_THAN("greater_than", "gt", ">"),
   LESS_THAN("less_than", "lt", "<"),
   BETWEEN("between", false),
   IS_VALID("is_valid", false),
   HAS("has", false),
   NOT_HAS("not_has", false),
   IS_EMPTY("is_empty", false),
   LIKE("like", false),
   NOT_LIKE("not_like", false);

   private final String name;
   private final String shortName;
   private final String symbol;
   private final boolean hasReference;
   private ReferenceFormat referenceFormat;

   private OPERATOR(String name, boolean hasReference) {
      this(name, null, null, hasReference);
   }

   private OPERATOR(String name, String shortName) {
      this(name, shortName, null, true);
   }

   private OPERATOR(String name, String shortName, String symbol) {
      this(name, shortName, symbol, true);
   }

   private OPERATOR(String name, String shortName, ReferenceFormat referenceFormat) {
      this(name, shortName, null, true);
      this.referenceFormat = referenceFormat;
   }

   private OPERATOR(String name, String shortName, String symbol, boolean hasReference) {
      this.name = name;
      this.shortName = shortName;
      this.symbol = symbol;
      this.hasReference = hasReference;
   }

   public String getName() {
      return this.name;
   }

   public String getShortName() {
      return this.shortName;
   }

   @Override
   public String getSymbol() {
      return this.symbol;
   }

   public boolean hasReference() {
      return this.hasReference;
   }

   public ReferenceFormat getReferenceFormat() {
      return this.referenceFormat;
   }

   @Override
   public String getValue() {
      return this.getName();
   }

   public static OPERATOR getOperator(String name) {
      for (OPERATOR operator : values()) {
         if (operator.name.equalsIgnoreCase(name)) {
            return operator;
         }

         if (operator.shortName != null && operator.shortName.equalsIgnoreCase(name)) {
            return operator;
         }

         if (operator.symbol != null && operator.symbol.equalsIgnoreCase(name)) {
            return operator;
         }
      }

      return null;
   }

   // $VF: synthetic method
   private static OPERATOR[] $values() {
      return new OPERATOR[]{
         EQUAL_TO,
         NOT_EQUAL,
         RANGE,
         STARTS_WITH,
         ENDS_WITH,
         CONTAINS,
         NOT_CONTAINS,
         IN,
         NOT_IN,
         REGEX_FIND,
         REGEX_MATCH,
         PARALLEL_MATCH,
         TEMPLATE_MATCH,
         GREATER_EQUAL,
         LESS_EQUAL,
         GREATER_THAN,
         LESS_THAN,
         BETWEEN,
         IS_VALID,
         HAS,
         NOT_HAS,
         IS_EMPTY,
         LIKE,
         NOT_LIKE
      };
   }
}
