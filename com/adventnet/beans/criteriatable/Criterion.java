package com.adventnet.beans.criteriatable;

public class Criterion implements Operand {
   private Object attributeObject;
   private String comparator;
   private Object value;
   private boolean negated;
   private boolean groupStartsBeforeThis;
   private boolean groupEndsAfterThis;

   public Criterion(Object var1, String var2, Object var3) {
      this(var1, var2, var3, false, false);
   }

   public Criterion(Object var1, String var2, Object var3, boolean var4, boolean var5) {
      this.attributeObject = var1;
      this.comparator = var2;
      this.value = var3;
      this.groupStartsBeforeThis = var4;
      this.groupEndsAfterThis = var5;
   }

   public Object getAttributeObject() {
      return this.attributeObject;
   }

   public String getComparator() {
      return this.comparator;
   }

   public Object getValue() {
      return this.value;
   }

   public Operand and(Operand var1) {
      return new Criteria(this, var1, "AND");
   }

   public Operand or(Operand var1) {
      return new Criteria(this, var1, "OR");
   }

   public String toString() {
      String var1 = "[" + this.attributeObject.toString() + " / " + this.comparator + " / " + this.value + "]";
      if (this.isNegated()) {
         var1 = "NOT( " + var1 + " )";
      }

      return var1;
   }

   public String getString() {
      String var1 = "[" + this.attributeObject.toString() + " / " + this.comparator + " / " + this.value + "]";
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
      Criterion var1 = (Criterion)this.clone();
      var1.negated = !var1.isNegated();
      return var1;
   }

   public boolean isNegated() {
      return this.negated;
   }

   public Object clone() {
      Object var1 = null;

      try {
         return (Criterion)super.clone();
      } catch (CloneNotSupportedException var3) {
         throw new Error(var3.getMessage());
      }
   }

   public boolean isGroupStartsBeforeThis() {
      return this.groupStartsBeforeThis;
   }

   public void setGroupStartsBeforeThis(boolean var1) {
      this.groupStartsBeforeThis = var1;
   }

   public void setGroupEndsAfterThis(boolean var1) {
      this.groupEndsAfterThis = var1;
   }

   public boolean isGroupEndsAfterThis() {
      return this.groupEndsAfterThis;
   }
}
