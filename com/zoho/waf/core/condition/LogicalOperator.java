package com.zoho.waf.core.condition;

import com.zoho.waf.core.type.OperatorInterface;

public enum LogicalOperator implements OperatorInterface {
   AND("AND", "&&"),
   OR("OR", "||");

   private String value;
   private String symbol;

   private LogicalOperator(String value, String symbol) {
      this.value = value;
      this.symbol = symbol;
   }

   @Override
   public String getValue() {
      return this.value;
   }

   @Override
   public String getSymbol() {
      return this.symbol;
   }

   public boolean compare(Object input, Object reference) {
      throw new RuntimeException("Method should not be called");
   }

   // $VF: synthetic method
   private static LogicalOperator[] $values() {
      return new LogicalOperator[]{AND, OR};
   }
}
