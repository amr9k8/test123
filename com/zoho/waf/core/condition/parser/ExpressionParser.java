package com.zoho.waf.core.condition.parser;

import com.zoho.waf.core.condition.LogicalExpression;
import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.condition.parser.error.ExpressionParseException;
import com.zoho.waf.core.rule.Condition;
import com.zoho.waf.util.function.FunctionWithException;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class ExpressionParser {
   private static final Logger LOGGER = Logger.getLogger(ExpressionParser.class.getName());
   private FunctionWithException<Object, ? extends Condition, ExpressionParseException> conditionProvider;

   public ExpressionParser(FunctionWithException<Object, ? extends Condition, ExpressionParseException> conditionProvider) {
      this.conditionProvider = conditionProvider;
   }

   public LogicalExpression parse(Object obj) throws ExpressionParseException {
      return this.parse(LogicalOperator.OR, obj);
   }

   protected abstract LogicalExpression parse(LogicalOperator var1, Object var2) throws ExpressionParseException;

   protected LogicalExpression parseExpr(LogicalOperator operator, Object left, Object right) throws ExpressionParseException {
      LogicalExpression leftExpr = this.parse(operator, left);
      LogicalExpression rightExpr = this.parse(operator, right);
      return this.newExprInstance(operator, leftExpr, rightExpr);
   }

   protected LogicalExpression parseCondition(Object conditionObj) throws ExpressionParseException {
      Condition condition = this.conditionProvider.apply(conditionObj);
      return this.newExprInstance(condition);
   }

   protected LogicalExpression newExprInstance(LogicalOperator operator, LogicalExpression leftExpr, LogicalExpression rightExpr) {
      return new LogicalExpression(leftExpr, operator, rightExpr);
   }

   protected LogicalExpression newExprInstance(Condition condition) {
      return new LogicalExpression(condition);
   }

   public static LogicalExpression parse(FunctionWithException<Object, Condition, ExpressionParseException> conditionProvider, String expression) throws ExpressionParseException {
      if (expression == null) {
         LOGGER.log(Level.SEVERE, "Expression is null");
         throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION);
      } else {
         ExpressionParser parser;
         if (!expression.startsWith("{") && !expression.startsWith("[")) {
            parser = new StringExpressionParser(conditionProvider);
         } else {
            parser = new JSONExpressionParser(conditionProvider);
         }

         return parser.parse(expression);
      }
   }
}
