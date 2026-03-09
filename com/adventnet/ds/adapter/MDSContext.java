package com.adventnet.ds.adapter;

import java.util.HashMap;

public class MDSContext {
   private HashMap context = new HashMap();

   public void add(Object key, Object value) {
      this.context.put(key, value);
   }

   public Object get(Object key) {
      return this.context.get(key);
   }

   public Object remove(Object key) {
      return this.context.remove(key);
   }

   @Override
   public String toString() {
      return super.toString() + this.context;
   }
}
