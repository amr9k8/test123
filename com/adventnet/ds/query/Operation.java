package com.adventnet.ds.query;

import com.adventnet.persistence.internal.AppResources;

public class Operation extends Column {
   private Operation.operationType operation = null;
   private Object lhsArg = null;
   private Object rhsArg = null;
   boolean isArgument = false;

   Operation(Operation.operationType oType, Object lhsArgument, Object rhsArgument) {
      if (lhsArgument == null || rhsArgument == null) {
         throw new IllegalArgumentException("Arguments in the operation cannot be null");
      } else if (oType == null) {
         throw new IllegalArgumentException("operationType cannot be null");
      } else {
         this.operation = oType;
         this.lhsArg = lhsArgument;
         this.rhsArg = rhsArgument;
         if (this.lhsArg instanceof Function) {
            ((Function)this.lhsArg).isArgument = true;
         } else if (this.lhsArg instanceof Operation) {
            ((Operation)this.lhsArg).isArgument = true;
         }

         if (this.rhsArg instanceof Operation) {
            ((Operation)this.rhsArg).isArgument = true;
         } else if (this.rhsArg instanceof Function) {
            ((Function)this.rhsArg).isArgument = true;
         }
      }
   }

   public boolean isArgument() {
      return this.isArgument;
   }

   public Operation.operationType getOperation() {
      return this.operation;
   }

   public static Operation.operationType getOperationFor(String operStr) {
      if (operStr == null) {
         throw new IllegalArgumentException("operationString cannot be null");
      } else {
         try {
            return Operation.operationType.valueOf(Operation.operationType.class, operStr);
         } catch (Exception var2) {
            throw new IllegalArgumentException(
               "Operation String [" + operStr + "] is not a valid one. Valid ones are :: [ADD/SUBTRACT/MULTIPLY/DIVIDE/MODULO]", var2
            );
         }
      }
   }

   public Object getLHSArgument() {
      return this.lhsArg;
   }

   public Object getRHSArgument() {
      return this.rhsArg;
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("(");
      sb.append(this.lhsArg);
      sb.append(this.operation.toString());
      sb.append(this.rhsArg);
      sb.append(")");
      return sb.toString();
   }

   @Override
   public int hashCode() {
      return this.hashCode(this.operation, this.lhsArg, this.rhsArg);
   }

   private int hashCode(Object operation, Object lhsArg, Object rhsArg) {
      return (operation == null ? 0 : operation.hashCode()) + (lhsArg == null ? 0 : lhsArg.hashCode()) + (rhsArg == null ? 0 : rhsArg.hashCode());
   }

   @Override
   public boolean equals(Object obj) {
      if (!(obj instanceof Operation)) {
         return false;
      } else {
         Operation op = (Operation)obj;
         return AppResources.EXPR_EQUALS_IGNORE_ARGUMENTS
            || (this.getLHSArgument() == null || this.getLHSArgument().equals(op.getLHSArgument()))
               && (this.getRHSArgument() == null || this.getRHSArgument().equals(op.getRHSArgument()))
               && (this.getOperation() == null || this.getOperation().equals(op.getOperation()));
      }
   }

   public static enum operationType {
      ADD,
      SUBTRACT,
      MULTIPLY,
      DIVIDE,
      MODULO;
   }
}
