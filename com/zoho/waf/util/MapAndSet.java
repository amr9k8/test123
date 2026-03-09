package com.zoho.waf.util;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

public class MapAndSet<K, V, S> {
   private Map<K, V> map;
   private Set<S> set;

   public MapAndSet(Map<K, V> map, Set<S> set) {
      this.map = map;
      this.set = set;
   }

   public boolean addEntry(K key, V value) {
      if (value == null) {
         return false;
      } else if (!this.map.containsKey(key)) {
         this.map.put(key, value);
         return true;
      } else {
         return false;
      }
   }

   public boolean addEntry(S value) {
      if (value == null) {
         return false;
      } else {
         this.set.add(value);
         return true;
      }
   }

   public Collection<?> getAllValues() {
      if (this.set != null) {
         return this.set;
      } else {
         return this.map != null ? this.map.values() : null;
      }
   }

   public V getMapEntry(K key) {
      return key != null ? this.map.get(key) : null;
   }

   public Set<S> getSet() {
      return this.set;
   }

   public Map<K, V> getMap() {
      return this.map;
   }
}
