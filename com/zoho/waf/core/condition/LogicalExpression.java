package com.zoho.waf.core.condition;

import com.zoho.waf.core.rule.Condition;
import com.zoho.waf.util.WAFCommonUtil;
import org.json.JSONObject;

public class LogicalExpression {
   private static final String LEFT = "left";
   private static final String RIGHT = "right";
   private static final String EXPRESSION = "expression";
   private static final String OP = "operator";
   private static final String CONDITION = "condtion";
   private String expression;
   private LogicalExpression leftExpr;
   private LogicalExpression rightExpr;
   protected LogicalOperator logicalOperator;
   protected Condition condition;

   public LogicalExpression(Condition condition) {
      this.condition = condition;
   }

   public LogicalExpression() {
   }

   public LogicalExpression(LogicalExpression left, LogicalOperator logicalOperator, LogicalExpression right) {
      this.leftExpr = left;
      this.logicalOperator = logicalOperator;
      this.rightExpr = right;
   }

   public String getExpression() {
      return this.expression;
   }

   public void setLeft(LogicalExpression left) {
      this.leftExpr = left;
   }

   public LogicalExpression getLeftExpr() {
      return this.leftExpr;
   }

   public void setRight(LogicalExpression right) {
      this.rightExpr = right;
   }

   public LogicalExpression getRightExpr() {
      return this.rightExpr;
   }

   public void setLogicalOperator(LogicalOperator logicalOperator) {
      this.logicalOperator = logicalOperator;
   }

   public LogicalOperator getLogicalOperator() {
      return this.logicalOperator;
   }

   public void setCondition(Condition condition) {
      this.condition = condition;
   }

   public Condition getCondition() {
      return this.condition;
   }

   public LogicalExpression append(LogicalOperator operator, Condition condition) {
      return this.append(operator, new LogicalExpression(condition));
   }

   @Deprecated
   public LogicalExpression and(LogicalExpression expr) {
      return this.append0(LogicalOperator.AND, expr);
   }

   @Deprecated
   public LogicalExpression or(LogicalExpression expr) {
      return this.append0(LogicalOperator.OR, expr);
   }

   public LogicalExpression AND(LogicalExpression expr) {
      return this.append(LogicalOperator.AND, expr);
   }

   public LogicalExpression OR(LogicalExpression expr) {
      return this.append(LogicalOperator.OR, expr);
   }

   @Deprecated
   private LogicalExpression append0(LogicalOperator operator, LogicalExpression expr) {
      this.logicalOperator = operator;
      this.leftExpr = new LogicalExpression(this.getCondition());
      this.rightExpr = expr;
      return this.rightExpr;
   }

   public LogicalExpression append(LogicalOperator operator, LogicalExpression expr) {
      return this.newInstance(this, operator, expr);
   }

   protected LogicalExpression newInstance(LogicalExpression left, LogicalOperator logicalOperator, LogicalExpression right) {
      return new LogicalExpression(left, logicalOperator, right);
   }

   public void setExpr(LogicalExpression leftExpr, LogicalOperator operator, LogicalExpression rightExpr) {
      this.leftExpr = leftExpr;
      this.logicalOperator = operator;
      this.rightExpr = rightExpr;
   }

   public JSONObject toJSONObject() {
      JSONObject object = new JSONObject();
      if (WAFCommonUtil.isValid(this.expression)) {
         object.put("expression", this.expression);
      }

      if (this.logicalOperator != null) {
         if (this.leftExpr != null) {
            JSONObject leftObject = this.leftExpr.toJSONObject();
            object.put("left", leftObject);
         }

         if (this.rightExpr != null) {
            JSONObject rightObject = this.rightExpr.toJSONObject();
            object.put("right", rightObject);
         }

         if (this.logicalOperator != null) {
            object.put("operator", this.logicalOperator.name());
         }

         if (this.logicalOperator != null) {
            object.put("operator", this.logicalOperator.getValue());
         }
      } else if (this.condition != null) {
         object.put("condtion", this.condition.toJSONObject());
      }

      return object;
   }
}
