package com.manageengine.idmf.fw.util.expressionparser.lexer;

public class Symbol {
   boolean isOperand;
   Operator operator;
   Object operand;

   public Symbol(Operator operator) {
      this.operator = operator;
      this.isOperand = false;
   }

   public Symbol(Object operand) {
      this.operand = operand;
      this.isOperand = true;
   }

   public boolean isOperand() {
      return this.isOperand;
   }

   public Operator getOperator() {
      return this.operator;
   }

   public Object getOperand() {
      return this.operand;
   }

   @Override
   public String toString() {
      return this.isOperand ? this.operand.toString() : this.operator.toString();
   }
}
