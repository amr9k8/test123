package com.zoho.waf.util.wrapper;

public abstract class KeyBase {
   private int hashCode;
   private boolean hashed = false;

   @Override
   public final int hashCode() {
      if (!this.hashed) {
         this.hashCode = this.hash();
         this.hashed = true;
      }

      return this.hashCode;
   }

   @Override
   public final boolean equals(Object obj) {
      return this.equal(obj);
   }

   public abstract int hash();

   public abstract boolean equal(Object var1);
}
