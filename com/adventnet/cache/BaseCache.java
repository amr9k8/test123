package com.adventnet.cache;

public abstract class BaseCache implements Cache {
   private String name = null;

   public BaseCache() {
      this.name = "";
   }

   public void setName(String name) {
      this.name = name;
   }

   @Override
   public String getName() {
      return this.name;
   }
}
