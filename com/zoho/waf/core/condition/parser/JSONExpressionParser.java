package com.zoho.waf.core.condition.parser;

import com.zoho.waf.core.condition.LogicalExpression;
import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.condition.parser.error.ExpressionParseException;
import com.zoho.waf.core.rule.Condition;
import com.zoho.waf.util.function.FunctionWithException;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class JSONExpressionParser extends ExpressionParser {
   private static final Logger LOGGER = Logger.getLogger(JSONExpressionParser.class.getName());

   public JSONExpressionParser(FunctionWithException<Object, ? extends Condition, ExpressionParseException> conditionProvider) {
      super(conditionProvider);
   }

   @Override
   public LogicalExpression parse(Object obj) throws ExpressionParseException {
      if (obj instanceof String) {
         String conditionsAsString = ((String)obj).trim();

         try {
            return conditionsAsString.startsWith("{")
               ? super.parse(JSONFactory.library().desJSONObject(conditionsAsString))
               : super.parse(JSONFactory.library().desJSONArray(conditionsAsString));
         } catch (IOException var4) {
            LOGGER.log(Level.SEVERE, "Expression parsing failed with exception :{0}", var4.getMessage());
            throw new ExpressionParseException(ExpressionParseException.ErrorCode.INVALID_EXPRESSION, var4);
         }
      } else {
         return super.parse(obj);
      }
   }

   public LogicalExpression parse(JSONArray jsonarray) throws ExpressionParseException {
      return this.parse(LogicalOperator.OR, jsonarray);
   }

   public LogicalExpression parse(JSONObject jsonObj) throws ExpressionParseException {
      return this.parseCondition(jsonObj);
   }

   @Override
   protected LogicalExpression parse(LogicalOperator operator, Object obj) throws ExpressionParseException {
      if (obj instanceof LogicalExpression) {
         return (LogicalExpression)obj;
      } else if (obj instanceof JSONObject) {
         return this.parseCondition(obj);
      } else if (obj instanceof JSONArray) {
         JSONArray jsonArray = (JSONArray)obj;
         LogicalOperator nextOperator = operator == LogicalOperator.AND ? LogicalOperator.OR : LogicalOperator.AND;
         if (jsonArray.length() == 1) {
            return this.parse(nextOperator, jsonArray.get(0));
         } else {
            LogicalExpression expression = null;

            for (int i = 0; i < jsonArray.length(); i++) {
               Object left;
               Object right;
               if (expression == null) {
                  left = jsonArray.get(i);
                  right = jsonArray.get(++i);
               } else {
                  left = expression;
                  right = jsonArray.get(i);
               }

               expression = this.parseExpr(nextOperator, left, right);
            }

            return expression;
         }
      } else {
         LOGGER.log(Level.WARNING, "Invalid object \"{0}\"", obj);
         return null;
      }
   }
}
