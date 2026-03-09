package com.adventnet.ds.query;

import com.adventnet.persistence.internal.AppResources;
import java.util.Objects;

public class Function extends Column {
   private String functionName = null;
   private Object[] functionArgs = null;
   boolean isArgument = false;

   Function(String functionName, Object... args) {
      if (functionName != null && functionName.trim().length() != 0) {
         this.functionName = functionName;
         this.functionArgs = args;

         for (Object arg : args) {
            if (arg instanceof Function) {
               ((Function)arg).isArgument = true;
            } else if (arg instanceof Operation) {
               ((Operation)arg).isArgument = true;
            }
         }
      } else {
         throw new IllegalArgumentException("FunctionName cannot be null/empty");
      }
   }

   public boolean isArgument() {
      return this.isArgument;
   }

   public String getFunctionName() {
      return this.functionName;
   }

   public Object[] getFunctionArguments() {
      return this.functionArgs;
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append(this.functionName);
      if (this.functionArgs != null) {
         sb.append("(");

         for (int index = 0; index < this.functionArgs.length; index++) {
            if (index != 0) {
               sb.append(", ");
            }

            sb.append(this.functionArgs[index]);
         }

         sb.append(")");
      }

      return sb.toString();
   }

   @Override
   public int hashCode() {
      return this.hashCode(this.functionName, this.functionArgs);
   }

   private int hashCode(Object functionName, Object[] functionArgs) {
      int hash = 0;

      for (Object i : functionArgs) {
         hash += i == null ? 0 : i.hashCode();
      }

      return hash + (functionName == null ? 0 : functionName.hashCode());
   }

   @Override
   public boolean equals(Object obj) {
      if (!(obj instanceof Function)) {
         return false;
      } else {
         Function func = (Function)obj;
         if (this.getColumnAlias() != null && !this.getColumnAlias().equals(func.getColumnAlias())) {
            return false;
         } else {
            if (!AppResources.EXPR_EQUALS_IGNORE_ARGUMENTS) {
               if (this.getFunctionArguments().length != func.getFunctionArguments().length) {
                  return false;
               }

               Object[] presentObj = this.getFunctionArguments();
               Object[] passedObj = func.getFunctionArguments();

               for (int i = 0; i < presentObj.length; i++) {
                  if (presentObj[i] == null && passedObj[i] != null
                     || presentObj[i] != null && passedObj[i] == null
                     || presentObj[i] != null && passedObj[i] != null && !presentObj[i].equals(passedObj[i])) {
                     return false;
                  }
               }
            }

            return true;
         }
      }
   }

   public static class ReservedParameter {
      private String paramValue;

      public ReservedParameter(String paramValue) {
         this.paramValue = paramValue;
      }

      public String getParamValue() {
         return this.paramValue;
      }

      @Override
      public String toString() {
         return this.paramValue;
      }

      @Override
      public boolean equals(Object obj) {
         if (this == obj) {
            return true;
         } else {
            return obj instanceof Function.ReservedParameter ? Objects.equals(this.paramValue, ((Function.ReservedParameter)obj).paramValue) : false;
         }
      }

      @Override
      public int hashCode() {
         return Objects.hashCode(this.paramValue);
      }
   }
}
