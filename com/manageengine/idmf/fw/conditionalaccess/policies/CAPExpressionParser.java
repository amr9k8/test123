package com.manageengine.idmf.fw.conditionalaccess.policies;

import com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers.CAPFactorAnalyzerInterface;
import com.manageengine.idmf.fw.util.expressionparser.lexer.Operator;
import java.util.HashMap;
import java.util.List;
import java.util.Stack;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CAPExpressionParser {
   private static Logger logger = Logger.getLogger(CAPExpressionParser.class.getName());

   public static boolean parsePostfixNotation(String postfixNotation, HashMap<Integer, List<CAPFactorAnalyzerInterface>> analyzerOperands) {
      Stack stack = new Stack();

      for (String token : postfixNotation.split(",")) {
         if (isDigits(token)) {
            stack.push(analyzerOperands.get(Integer.parseInt(token)));
         } else if (token.length() == 1) {
            Object rightOperand = stack.pop();
            switch (Operator.getOperator(token.charAt(0))) {
               case OR: {
                  Object leftOperand = stack.pop();
                  stack.push(getFactorAnalyzerResult(leftOperand) || getFactorAnalyzerResult(rightOperand));
                  break;
               }
               case AND: {
                  Object leftOperand = stack.pop();
                  stack.push(getFactorAnalyzerResult(leftOperand) && getFactorAnalyzerResult(rightOperand));
                  break;
               }
               case NOT:
                  stack.push(!getFactorAnalyzerResult(rightOperand));
            }
         }
      }

      return !stack.isEmpty() && getFactorAnalyzerResult(stack.peek());
   }

   private static boolean getFactorAnalyzerResult(Object operand) {
      if (operand instanceof Boolean) {
         return (Boolean)operand;
      } else {
         for (CAPFactorAnalyzerInterface factorInstance : (List)operand) {
            if (factorInstance.isMatches()) {
               logger.log(Level.INFO, "Factor Analyzer Result for the factor tag_id {0} is {1}", new Object[]{factorInstance.getFactorTagId(), true});
               return true;
            }

            logger.log(Level.INFO, "Factor Analyzer Result for the factor tag_id {0} is {1}", new Object[]{factorInstance.getFactorTagId(), false});
         }

         return false;
      }
   }

   public static boolean isDigits(String str) {
      if (str != null && str.length() != 0) {
         for (int i = 0; i < str.length(); i++) {
            if (!Character.isDigit(str.charAt(i))) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }
}
