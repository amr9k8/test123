package com.adventnet.beans.criteriatable;

public class Criteria implements Operand {
   public static final String AND = "AND";
   public static final String OR = "OR";
   public static final String NOT = "NOT";
   private Operand leftOperand;
   private String operator;
   private Operand rightOperand;
   private boolean negated;
   private boolean groupStartsBeforeThis;
   private boolean groupEndsAfterThis;

   public Criteria(Operand var1, Operand var2, String var3) {
      this(var1, var2, var3, false, false);
   }

   public Criteria(Operand var1, Operand var2, String var3, boolean var4, boolean var5) {
      this.leftOperand = var1;
      this.rightOperand = var2;
      this.operator = var3;
      this.groupStartsBeforeThis = var4;
      this.groupEndsAfterThis = var5;
   }

   public Operand getLeftOperand() {
      return this.leftOperand;
   }

   public Operand getRightOperand() {
      return this.rightOperand;
   }

   public String getOperator() {
      return this.operator;
   }

   public Operand and(Operand var1) {
      return new Criteria(this, var1, "AND");
   }

   public Operand or(Operand var1) {
      return new Criteria(this, var1, "OR");
   }

   public String toString() {
      String var1 = "";
      if (this.leftOperand instanceof Criteria) {
         var1 = var1 + "(";
      }

      if (this.leftOperand != null) {
         var1 = var1 + this.leftOperand.toString();
      } else {
         var1 = var1 + " [NULL] ";
      }

      if (this.leftOperand instanceof Criteria) {
         var1 = var1 + ")";
      }

      if (this.operator != null) {
         var1 = var1 + " " + this.operator + " ";
      } else {
         var1 = var1 + " [NULL] ";
      }

      if (this.rightOperand instanceof Criteria) {
         var1 = var1 + "(";
      }

      if (this.rightOperand != null) {
         var1 = var1 + this.rightOperand.toString();
      } else {
         var1 = var1 + " [NULL] ";
      }

      if (this.rightOperand instanceof Criteria) {
         var1 = var1 + ")";
      }

      if (this.isNegated()) {
         var1 = "NOT(" + var1 + ")";
      }

      return var1;
   }

   public String getString() {
      String var1 = "";
      if (this.leftOperand != null) {
         var1 = var1 + this.leftOperand.getString();
      } else {
         var1 = var1 + " [NULL] ";
      }

      if (this.operator != null) {
         var1 = var1 + " " + this.operator + " ";
      } else {
         var1 = var1 + " [NULL] ";
      }

      if (this.rightOperand != null) {
         var1 = var1 + this.rightOperand.getString();
      } else {
         var1 = var1 + " [NULL] ";
      }

      if (this.isNegated()) {
         var1 = "NOT(" + var1 + ")";
      }

      if (this.isGroupStartsBeforeThis()) {
         var1 = "(" + var1;
      }

      if (this.isGroupEndsAfterThis()) {
         var1 = var1 + ")";
      }

      return var1;
   }

   public Operand negate() {
      Criteria var1 = (Criteria)this.clone();
      var1.negated = !var1.isNegated();
      return var1;
   }

   public boolean isNegated() {
      return this.negated;
   }

   public void setGroupStartsBeforeThis(boolean var1) {
      this.groupStartsBeforeThis = var1;
   }

   public void setGroupEndsAfterThis(boolean var1) {
      this.groupEndsAfterThis = var1;
   }

   public boolean isGroupStartsBeforeThis() {
      return this.groupStartsBeforeThis;
   }

   public boolean isGroupEndsAfterThis() {
      return this.groupEndsAfterThis;
   }

   public Object clone() {
      Criteria var1 = null;

      try {
         var1 = (Criteria)super.clone();
         if (var1.leftOperand instanceof Criteria) {
            var1.leftOperand = (Operand)((Criteria)var1.leftOperand).clone();
         } else if (var1.leftOperand instanceof Criterion) {
            var1.leftOperand = (Operand)((Criterion)var1.leftOperand).clone();
         }

         if (var1.rightOperand instanceof Criteria) {
            var1.rightOperand = (Operand)((Criteria)var1.rightOperand).clone();
         } else if (var1.rightOperand instanceof Criterion) {
            var1.rightOperand = (Operand)((Criterion)var1.rightOperand).clone();
         }

         var1.operator = new String(this.operator);
         return var1;
      } catch (CloneNotSupportedException var3) {
         throw new Error(var3.getMessage());
      }
   }
}
