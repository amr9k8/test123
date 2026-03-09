package com.zoho.toolkit.commons.archive;

import lombok.Generated;

class EntryImpl implements Entry {
   private final String entryName;
   private final boolean isEncrypted;

   @Generated
   public static EntryImpl.EntryImplBuilder builder() {
      return new EntryImpl.EntryImplBuilder();
   }

   @Generated
   public EntryImpl(String entryName, boolean isEncrypted) {
      this.entryName = entryName;
      this.isEncrypted = isEncrypted;
   }

   @Generated
   @Override
   public String toString() {
      return "EntryImpl(entryName=" + this.entryName() + ", isEncrypted=" + this.isEncrypted() + ")";
   }

   @Generated
   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof EntryImpl)) {
         return false;
      } else {
         EntryImpl other = (EntryImpl)o;
         if (!other.canEqual(this)) {
            return false;
         } else if (this.isEncrypted() != other.isEncrypted()) {
            return false;
         } else {
            Object this$entryName = this.entryName();
            Object other$entryName = other.entryName();
            return this$entryName == null ? other$entryName == null : this$entryName.equals(other$entryName);
         }
      }
   }

   @Generated
   protected boolean canEqual(Object other) {
      return other instanceof EntryImpl;
   }

   @Generated
   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = 1;
      result = result * 59 + (this.isEncrypted() ? 79 : 97);
      Object $entryName = this.entryName();
      return result * 59 + ($entryName == null ? 43 : $entryName.hashCode());
   }

   @Generated
   @Override
   public String entryName() {
      return this.entryName;
   }

   @Generated
   @Override
   public boolean isEncrypted() {
      return this.isEncrypted;
   }

   @Generated
   public static class EntryImplBuilder {
      @Generated
      private String entryName;
      @Generated
      private boolean isEncrypted;

      @Generated
      EntryImplBuilder() {
      }

      @Generated
      public EntryImpl.EntryImplBuilder entryName(String entryName) {
         this.entryName = entryName;
         return this;
      }

      @Generated
      public EntryImpl.EntryImplBuilder isEncrypted(boolean isEncrypted) {
         this.isEncrypted = isEncrypted;
         return this;
      }

      @Generated
      public EntryImpl build() {
         return new EntryImpl(this.entryName, this.isEncrypted);
      }

      @Generated
      @Override
      public String toString() {
         return "EntryImpl.EntryImplBuilder(entryName=" + this.entryName + ", isEncrypted=" + this.isEncrypted + ")";
      }
   }
}
