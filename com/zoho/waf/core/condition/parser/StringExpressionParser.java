package com.zoho.waf.core.condition.parser;

import com.zoho.waf.core.condition.LogicalExpression;
import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.condition.parser.error.ExpressionParseException;
import com.zoho.waf.core.rule.Condition;
import com.zoho.waf.util.function.FunctionWithException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StringExpressionParser extends ExpressionParser {
   private static final Logger LOGGER = Logger.getLogger(StringExpressionParser.class.getName());

   public StringExpressionParser(FunctionWithException<Object, Condition, ExpressionParseException> conditionProvider) {
      super(conditionProvider);
   }

   @Override
   protected LogicalExpression parse(LogicalOperator operator, Object obj) throws ExpressionParseException {
      String expr = (String)obj;
      return this.parse(expr);
   }

   public LogicalExpression parse(String expr) throws ExpressionParseException {
      expr = this.trimBraces(expr);
      int operatorIndex = -1;
      LogicalOperator operator = null;
      int index = expr.length() - 1;

      while (true) {
         label64: {
            if (index >= 0) {
               char character = expr.charAt(index);
               if (character == ')') {
                  int openingBraceIndex = this.findCorrespondingOpeningBrace(expr, index);
                  if (openingBraceIndex == -1) {
                     LOGGER.log(Level.SEVERE, "No opening brace found for closing brace at \"{0}\" for expression \"{1}\"", new Object[]{index, expr});
                     throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
                  }

                  index = openingBraceIndex;
                  break label64;
               }

               if (character == '(') {
                  LOGGER.log(Level.SEVERE, "No closing brace found for opening brace at \"{0}\" for expression \"{1}\"", new Object[]{index, expr});
                  throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
               }

               if (character != '|') {
                  if (character == '&') {
                     if (index - 1 < 0) {
                        LOGGER.log(Level.SEVERE, "Expected: \"&\" Found: \"EOF\"");
                        throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
                     }

                     char nextChar = expr.charAt(index);
                     if (nextChar != '&') {
                        LOGGER.log(Level.SEVERE, "Expected: \"&\" Found: \"{0}\"", nextChar);
                        throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
                     }

                     operatorIndex = --index;
                     operator = LogicalOperator.AND;
                  } else if (character < 'A' || character > 'Z') {
                     LOGGER.log(Level.SEVERE, "Non alphabetic character \"{0}\" found at \"{1}\" for expression \"{2}\"", new Object[]{character, index, expr});
                     throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
                  }
                  break label64;
               }

               if (index - 1 < 0) {
                  LOGGER.log(Level.SEVERE, "Expected: \"|\" Found: \"EOF\"");
                  throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
               }

               char nextChar = expr.charAt(index);
               if (nextChar != '|') {
                  LOGGER.log(Level.SEVERE, "Expected: \"|\" Found: \"{0}\"", nextChar);
                  throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
               }

               operatorIndex = --index;
               operator = LogicalOperator.OR;
            }

            if (operatorIndex == -1) {
               return this.parseCondition(expr);
            }

            String left = expr.substring(0, operatorIndex);
            String right = expr.substring(operatorIndex + 2);
            return this.parseExpr(operator, left, right);
         }

         index--;
      }
   }

   private String trimBraces(String expr) throws ExpressionParseException {
      if (expr.charAt(expr.length() - 1) == ')') {
         int openingBraceIndex = this.findCorrespondingOpeningBrace(expr, expr.length() - 1);
         if (openingBraceIndex == -1) {
            LOGGER.log(Level.SEVERE, "No opening brace found for closing brace at \"{0}\" for expression \"{1}\"", new Object[]{expr.length() - 1, expr});
            throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
         }

         if (openingBraceIndex == 0) {
            expr = this.trimBraces(expr.substring(1, expr.length() - 1));
         }
      }

      return expr;
   }

   private int findCorrespondingOpeningBrace(String expr, int index) {
      if (expr != null) {
         int noOfBraces = 0;

         while (index >= 0) {
            Character currentChar = expr.charAt(index);
            if (expr.charAt(index) == '(') {
               noOfBraces--;
            } else if (currentChar == ')') {
               noOfBraces++;
            }

            if (noOfBraces == 0) {
               return index;
            }

            index--;
         }
      }

      return -1;
   }
}
