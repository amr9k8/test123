package com.manageengine.idmf.fw.util.expressionparser.lexer;

import com.manageengine.idmf.fw.util.expressionparser.ast.NonTerminal;
import com.manageengine.idmf.fw.util.expressionparser.ast.nonterminal.And;
import com.manageengine.idmf.fw.util.expressionparser.ast.nonterminal.Not;
import com.manageengine.idmf.fw.util.expressionparser.ast.nonterminal.Or;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

public enum Operator {
   OPEN_PARAN("OPEN_PARAM", '(', 0, null),
   CLOSE_PARAN("CLOSE_PARAM", ')', 0, null),
   NOT("NOT", '!', 1, Not.class, true),
   AND("AND", '&', 2, And.class),
   OR("OR", '|', 3, Or.class);

   private String operatorName;
   private char operator;
   private int precedence;
   private boolean isUnary;
   private Constructor operatorConstructor;

   private Operator(String operatorName, char operator, int precedence, Class operatorClass) {
      this(operatorName, operator, precedence, operatorClass, false);
   }

   private Operator(String operatorName, char operator, int precedence, Class operatorClass, boolean isUnary) {
      this.operatorName = operatorName;
      this.operator = operator;
      this.precedence = precedence;
      this.isUnary = isUnary;

      try {
         this.operatorConstructor = operatorClass.getConstructor();
      } catch (Exception var9) {
      }
   }

   public static Operator getOperator(char value) {
      for (Operator v : values()) {
         if (v.getOperator() == value) {
            return v;
         }
      }

      throw new IllegalArgumentException();
   }

   public String getOperatorName() {
      return this.operatorName;
   }

   public char getOperator() {
      return this.operator;
   }

   public int getPrecedence() {
      return this.precedence;
   }

   public boolean isUnary() {
      return this.isUnary;
   }

   public NonTerminal getOperatorInstance() throws IllegalAccessException, InvocationTargetException, InstantiationException {
      return (NonTerminal)this.operatorConstructor.newInstance();
   }
}
