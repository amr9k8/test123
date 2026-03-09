package com.zoho.waf.util;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.regex.Pattern;

public class StringOrPatternKeyMap<K, V> extends LinkedHashMap<String, V> {
   protected Map<String, V> map = new LinkedHashMap<>(4);
   protected Map<String, Pattern> patternMapping = new LinkedHashMap<>(4);

   public V put(String key, V value) {
      return this.map.put(key, value);
   }

   public V put(String key, Pattern pattern, V value) {
      return pattern == null ? this.put(key, value) : this.put(pattern, value);
   }

   public V put(String key, V value, boolean isPattern) {
      if (!isPattern) {
         return this.map.put(key, value);
      } else {
         Pattern pattern = Pattern.compile(key);
         return this.put(pattern, value);
      }
   }

   private V put(Pattern pattern, V value) {
      String patternString = pattern.pattern();
      this.patternMapping.put(patternString, pattern);
      return this.map.put(patternString, value);
   }

   @Override
   public V get(Object key) {
      String keyStr = key.toString();
      V value = this.map.get(keyStr);
      if (value == null) {
         for (Entry<String, Pattern> entry : this.patternMapping.entrySet()) {
            if (entry.getValue().matcher(keyStr).matches()) {
               return this.map.get(entry.getKey());
            }
         }
      }

      return value;
   }

   public V get(String key) {
      V value = this.map.get(key);
      if (value == null) {
         for (Entry<String, Pattern> entry : this.patternMapping.entrySet()) {
            if (entry.getValue().matcher(key).matches()) {
               return this.map.get(entry.getKey());
            }
         }
      }

      return value;
   }

   public V getValue(String key) {
      return this.map.get(key);
   }

   @Override
   public Set<Entry<String, V>> entrySet() {
      return this.map.entrySet();
   }

   @Override
   public Collection<V> values() {
      return this.map.values();
   }

   @Override
   public boolean isEmpty() {
      return this.map.size() != 0 ? false : this.patternMapping.size() == 0;
   }

   public boolean containsKey(String key) {
      return this.map.containsKey(key);
   }

   public V remove(String key) {
      return this.map.remove(key);
   }

   @Override
   public int size() {
      return this.map.size();
   }

   public Map<String, V> getMap() {
      return this.map;
   }

   public Map<String, Pattern> getPatternMapping() {
      return this.patternMapping;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object put(Object var1, Object var2) {
      return this.put((String)var1, (V)var2);
   }
}
