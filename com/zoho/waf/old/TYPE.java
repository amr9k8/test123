package com.zoho.waf.old;

public enum TYPE {
   BOOLEAN,
   INTEGER,
   SHORT(0),
   INT(1),
   LONG(2),
   FLOAT(3),
   DOUBLE(4),
   BIGINT,
   STRING,
   JSONOBJECT,
   JSONARRAY;

   private int precedence;

   private TYPE() {
      this.precedence = -1;
   }

   private TYPE(int priority) {
      this.precedence = priority;
   }

   public int getPrecedence() {
      return this.precedence;
   }

   public static boolean isPrimitiveType(TYPE type) {
      switch (type) {
         case BIGINT:
         case BOOLEAN:
         case DOUBLE:
         case FLOAT:
         case INT:
         case INTEGER:
         case LONG:
         case SHORT:
         case STRING:
            return true;
         default:
            return false;
      }
   }

   // $VF: synthetic method
   private static TYPE[] $values() {
      return new TYPE[]{BOOLEAN, INTEGER, SHORT, INT, LONG, FLOAT, DOUBLE, BIGINT, STRING, JSONOBJECT, JSONARRAY};
   }
}
