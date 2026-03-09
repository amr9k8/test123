package com.zoho.toolkit.commons.internal.process;

import lombok.Generated;

public class ProcessResult<R> {
   private final int exitValue;
   private final ErrorState.STATE errorState;
   private final boolean cleanup;
   private final R result;

   @Generated
   @Override
   public String toString() {
      return "ProcessResult(exitValue="
         + this.exitValue()
         + ", errorState="
         + this.errorState()
         + ", cleanup="
         + this.cleanup()
         + ", result="
         + this.result()
         + ")";
   }

   @Generated
   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof ProcessResult)) {
         return false;
      } else {
         ProcessResult<?> other = (ProcessResult<?>)o;
         if (!other.canEqual(this)) {
            return false;
         } else if (this.exitValue() != other.exitValue()) {
            return false;
         } else if (this.cleanup() != other.cleanup()) {
            return false;
         } else {
            Object this$errorState = this.errorState();
            Object other$errorState = other.errorState();
            if (this$errorState == null ? other$errorState == null : this$errorState.equals(other$errorState)) {
               Object this$result = this.result();
               Object other$result = other.result();
               return this$result == null ? other$result == null : this$result.equals(other$result);
            } else {
               return false;
            }
         }
      }
   }

   @Generated
   protected boolean canEqual(Object other) {
      return other instanceof ProcessResult;
   }

   @Generated
   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = 1;
      result = result * 59 + this.exitValue();
      result = result * 59 + (this.cleanup() ? 79 : 97);
      Object $errorState = this.errorState();
      result = result * 59 + ($errorState == null ? 43 : $errorState.hashCode());
      Object $result = this.result();
      return result * 59 + ($result == null ? 43 : $result.hashCode());
   }

   @Generated
   public int exitValue() {
      return this.exitValue;
   }

   @Generated
   public ErrorState.STATE errorState() {
      return this.errorState;
   }

   @Generated
   public boolean cleanup() {
      return this.cleanup;
   }

   @Generated
   public R result() {
      return this.result;
   }

   @Generated
   public ProcessResult(int exitValue, ErrorState.STATE errorState, boolean cleanup, R result) {
      this.exitValue = exitValue;
      this.errorState = errorState;
      this.cleanup = cleanup;
      this.result = result;
   }
}
