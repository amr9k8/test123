package com.manageengine.ads.fw.common.util;

import java.util.ArrayList;
import java.util.List;

public class SingleKeyMultiValHolder<K, V> {
   protected K key = (K)null;
   protected List<V> values = null;

   public K getKey() {
      return this.key;
   }

   public void setKey(K key) {
      this.key = key;
   }

   public List<V> getValues() {
      return this.values;
   }

   public void setValues(List<V> values) {
      this.values = values;
   }

   public void addValue(V value) {
      if (this.values == null) {
         this.values = new ArrayList<>();
      }

      this.values.add(value);
   }

   public boolean containsValue(V value) {
      return this.values.contains(value);
   }
}
