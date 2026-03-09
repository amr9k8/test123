package com.manageengine.ads.fw.util;

import java.lang.ref.SoftReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ADSCache<E, T> {
   private final Map<E, SoftReference<T>> cache = new ConcurrentHashMap<>();

   public T get(E key) {
      SoftReference<T> softRef = this.cache.get(key);
      return softRef != null && softRef.get() != null ? softRef.get() : null;
   }

   public void put(E key, T value) {
      if (key != null && value != null) {
         SoftReference<T> softRef = new SoftReference<>(value);
         this.cache.put(key, softRef);
      }
   }

   public void remove(E key) {
      if (key != null) {
         this.cache.remove(key);
      }
   }

   public void clear() {
      this.cache.clear();
   }

   public boolean containsKey(E key) {
      return this.cache.containsKey(key);
   }

   public boolean containsValue(T value) {
      return this.cache.containsValue(value);
   }
}
