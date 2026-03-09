package com.adventnet.ds.query;

public interface QueryConstants {
   int EQUAL = 0;
   int NOT_EQUAL = 1;
   int LIKE = 2;
   int NOT_LIKE = 3;
   int GREATER_EQUAL = 4;
   int GREATER_THAN = 5;
   int LESS_EQUAL = 6;
   int LESS_THAN = 7;
   int IN = 8;
   int NOT_IN = 9;
   /** @deprecated */
   int STARTS_WITH = 10;
   /** @deprecated */
   int ENDS_WITH = 11;
   /** @deprecated */
   int CONTAINS = 12;
   /** @deprecated */
   int NOT_CONTAINS = 13;
   int BETWEEN = 14;
   int NOT_BETWEEN = 15;
   int BEGIN_WITH = 20;
   int FINISH_WITH = 21;
   int CONSISTS_OF = 22;
   int NOT_CONSISTS_OF = 23;
   int EXISTS = 24;
   int NOT_EXISTS = 25;
   QueryConstants.PreparedStmtConstRepr PREPARED_STMT_CONST = QueryConstants.PreparedStmtConstRepr.getInstance();

   static String getString(int comparator) {
      switch (comparator) {
         case 0:
            return " = ";
         case 1:
            return " != ";
         case 2:
            return " LIKE ";
         case 3:
            return " NOT LIKE ";
         case 4:
            return " >= ";
         case 5:
            return " > ";
         case 6:
            return " <= ";
         case 7:
            return " < ";
         case 8:
            return " IN ";
         case 9:
            return " NOT IN ";
         case 10:
            return " STARTS WITH ";
         case 11:
            return " ENDS WITH ";
         case 12:
            return " CONTAINS ";
         case 13:
            return " NOT CONTAINS ";
         case 14:
            return " BETWEEN ";
         case 15:
            return " NOT BETWEEN ";
         case 16:
         case 17:
         case 18:
         case 19:
         default:
            return null;
         case 20:
            return " BEGIN_WITH ";
         case 21:
            return " FINISH_WITH ";
         case 22:
            return " CONSISTS_OF ";
         case 23:
            return " NOT_CONSISTS_OF ";
         case 24:
            return " EXISTS ";
         case 25:
            return " NOT EXISTS ";
      }
   }

   public static class PreparedStmtConstRepr {
      private static QueryConstants.PreparedStmtConstRepr psInst = null;

      static QueryConstants.PreparedStmtConstRepr getInstance() {
         if (psInst == null) {
            psInst = new QueryConstants.PreparedStmtConstRepr();
         }

         return psInst;
      }

      @Override
      public String toString() {
         return "?";
      }
   }
}
