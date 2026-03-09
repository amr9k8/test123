package com.zoho.toolkit.commons.internal.process;

import java.util.List;
import lombok.Generated;

class StreamContentImpl implements StreamContent {
   private final List<String> inputContent;
   private final List<String> errorContent;

   @Generated
   @Override
   public List<String> inputContent() {
      return this.inputContent;
   }

   @Generated
   @Override
   public List<String> errorContent() {
      return this.errorContent;
   }

   @Generated
   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof StreamContentImpl)) {
         return false;
      } else {
         StreamContentImpl other = (StreamContentImpl)o;
         if (!other.canEqual(this)) {
            return false;
         } else {
            Object this$inputContent = this.inputContent();
            Object other$inputContent = other.inputContent();
            if (this$inputContent == null ? other$inputContent == null : this$inputContent.equals(other$inputContent)) {
               Object this$errorContent = this.errorContent();
               Object other$errorContent = other.errorContent();
               return this$errorContent == null ? other$errorContent == null : this$errorContent.equals(other$errorContent);
            } else {
               return false;
            }
         }
      }
   }

   @Generated
   protected boolean canEqual(Object other) {
      return other instanceof StreamContentImpl;
   }

   @Generated
   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = 1;
      Object $inputContent = this.inputContent();
      result = result * 59 + ($inputContent == null ? 43 : $inputContent.hashCode());
      Object $errorContent = this.errorContent();
      return result * 59 + ($errorContent == null ? 43 : $errorContent.hashCode());
   }

   @Generated
   @Override
   public String toString() {
      return "StreamContentImpl(inputContent=" + this.inputContent() + ", errorContent=" + this.errorContent() + ")";
   }

   @Generated
   public StreamContentImpl(List<String> inputContent, List<String> errorContent) {
      this.inputContent = inputContent;
      this.errorContent = errorContent;
   }
}
