package com.adventnet.persistence.cache;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LRUMap<K, V> extends HashMap<K, Object> {
   private static final Logger LOGGER = Logger.getLogger(LRUMap.class.getName());
   private int maxSize = 1000;
   private CacheStatsUtil cacheStats = null;
   private boolean isCacheStatusEnabled = false;

   public LRUMap(int maxSize, CacheStatsUtil cacheStats) {
      super(maxSize);
      this.maxSize = maxSize;
      if (cacheStats == null) {
         LOGGER.log(Level.INFO, "CacheStatsUtil is null");
      } else {
         this.cacheStats = cacheStats;
         this.isCacheStatusEnabled = true;
         LOGGER.log(Level.INFO, "CacheStatsUtil is " + this.cacheStats + " and CacheStatusEnabled is " + this.isCacheStatusEnabled);
      }
   }

   @Override
   public V get(Object key) {
      LRUMap.ValueWrap<K, V> wrap = (LRUMap.ValueWrap<K, V>)super.get(key);
      if (wrap != null) {
         wrap.accessTime = System.currentTimeMillis();
         return wrap.value;
      } else {
         return null;
      }
   }

   @Override
   public Object put(K key, Object value) {
      LRUMap.ValueWrap<K, V> wrap = new LRUMap.ValueWrap<>(key, (V)value);
      wrap.accessTime = System.currentTimeMillis();
      if (super.size() >= this.maxSize) {
         this.sortAndRemoveOldestKey();
      }

      super.put(key, (V)wrap);
      return wrap.value;
   }

   private void sortAndRemoveOldestKey() {
      long oldestTime = System.currentTimeMillis();
      List<K> keysToBeRemoved = new ArrayList<>();
      LRUMap.ValueWrap<K, V> vw = null;

      for (Object o : super.values()) {
         vw = (LRUMap.ValueWrap<K, V>)o;
         if (vw.accessTime < oldestTime) {
            oldestTime = vw.accessTime;
            keysToBeRemoved.clear();
            keysToBeRemoved.add(vw.key);
         } else if (vw.accessTime == oldestTime) {
            keysToBeRemoved.add(vw.key);
         }
      }

      LOGGER.log(Level.FINE, "Clearing [{0}] {1} entries from the LRUMap", new Object[]{keysToBeRemoved.size(), vw.value.getClass()});

      for (K key : keysToBeRemoved) {
         super.remove(key);
      }
   }

   static class ValueWrap<K, V> implements Comparable {
      V value;
      K key;
      long accessTime = -1L;

      ValueWrap(K key, V value) {
         this.key = key;
         this.value = value;
      }

      @Override
      public String toString() {
         StringBuilder buff = new StringBuilder();
         buff.append("[KEY = ").append(this.key);
         buff.append(", VALUE = ").append(this.value);
         buff.append(" AccessTime = ").append(String.valueOf(this.accessTime));
         buff.append("]");
         return buff.toString();
      }

      @Override
      public int compareTo(Object obj) {
         if (obj == null) {
            return -1;
         } else if (obj instanceof LRUMap.ValueWrap) {
            LRUMap.ValueWrap val = (LRUMap.ValueWrap)obj;
            if (val.accessTime == this.accessTime) {
               return 0;
            } else {
               return val.accessTime < this.accessTime ? 1 : -1;
            }
         } else {
            return -1;
         }
      }
   }
}
