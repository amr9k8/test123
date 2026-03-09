package com.adventnet.cache.dataobject;

public class CASObject {
   private long casUnique = 0L;
   private Object cachedObject = null;

   public CASObject(long casUnique, Object cachedObject) {
      this.casUnique = casUnique;
      this.cachedObject = cachedObject;
   }

   public Object getCachedObject() {
      return this.cachedObject;
   }

   public void setCachedObject(Object cachedObject) {
      this.cachedObject = cachedObject;
   }

   public long getCasUnique() {
      return this.casUnique;
   }

   public void setCasUnique(long casUnique) {
      this.casUnique = casUnique;
   }
}
