package com.zoho.toolkit.commons.internal.process;

import lombok.Generated;

public class ErrorState {
   private ErrorState.STATE errorState = ErrorState.STATE.NO_ERROR;

   public synchronized void errorState(ErrorState.STATE state) {
      if (this.errorState != ErrorState.STATE.ERROR_FATAL) {
         this.errorState = state;
      }
   }

   @Generated
   public ErrorState(ErrorState.STATE errorState) {
      this.errorState = errorState;
   }

   @Generated
   public ErrorState() {
   }

   @Generated
   public ErrorState.STATE errorState() {
      return this.errorState;
   }

   @Generated
   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof ErrorState)) {
         return false;
      } else {
         ErrorState other = (ErrorState)o;
         if (!other.canEqual(this)) {
            return false;
         } else {
            Object this$errorState = this.errorState();
            Object other$errorState = other.errorState();
            return this$errorState == null ? other$errorState == null : this$errorState.equals(other$errorState);
         }
      }
   }

   @Generated
   protected boolean canEqual(Object other) {
      return other instanceof ErrorState;
   }

   @Generated
   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = 1;
      Object $errorState = this.errorState();
      return result * 59 + ($errorState == null ? 43 : $errorState.hashCode());
   }

   @Generated
   @Override
   public String toString() {
      return "ErrorState(errorState=" + this.errorState() + ")";
   }

   public static enum STATE {
      NO_ERROR,
      ERROR,
      ERROR_FATAL;
   }
}
