package com.zoho.security.wrapper;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.regex.Pattern;

public class RegexHashMap<K extends String, V> extends HashMap<K, V> {
   private static final long serialVersionUID = -3498411871333835955L;
   private List<Pattern> patterns = new LinkedList<>();

   @Override
   public boolean containsKey(Object key) {
      if (super.containsKey(key)) {
         return true;
      } else {
         for (Pattern pattern : this.patterns) {
            if (pattern.matcher(key.toString()).matches()) {
               return true;
            }
         }

         return false;
      }
   }

   public V get(Object key, boolean includePattern) {
      V value = this.get(key);
      if (includePattern && value == null) {
         for (Pattern pattern : this.patterns) {
            if (pattern.matcher(key.toString()).matches()) {
               value = this.get(pattern.toString());
               break;
            }
         }
      }

      return value;
   }

   public V put(K key, V value, Pattern keyPattern) {
      V oldValue = this.put(key, value);
      if (oldValue == null) {
         this.patterns.add(keyPattern);
      }

      return oldValue;
   }

   @Override
   public V remove(Object key) {
      V oldValue = super.remove(key);
      if (oldValue != null) {
         for (Pattern pattern : this.patterns) {
            if (key.equals(pattern.toString())) {
               this.patterns.remove(pattern);
               break;
            }
         }
      }

      return oldValue;
   }
}
