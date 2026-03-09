package com.adventnet.persistence.cache;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;

public class SyncMap<K, V> implements Map<K, V> {
   private Map<K, V> map;
   private Lock readLock;
   private Lock writeLock;

   public SyncMap(Map<K, V> map, ReadWriteLock rwl) {
      this.map = map;
      this.readLock = rwl.readLock();
      this.writeLock = rwl.writeLock();
   }

   public Lock readLock() {
      return this.readLock;
   }

   public Lock writeLock() {
      return this.writeLock;
   }

   @Override
   public int size() {
      this.readLock.lock();

      int var1;
      try {
         var1 = this.map.size();
      } finally {
         this.readLock.unlock();
      }

      return var1;
   }

   @Override
   public boolean isEmpty() {
      this.readLock.lock();

      boolean var1;
      try {
         var1 = this.map.isEmpty();
      } finally {
         this.readLock.unlock();
      }

      return var1;
   }

   @Override
   public boolean containsKey(Object key) {
      this.readLock.lock();

      boolean var2;
      try {
         var2 = this.map.containsKey(key);
      } finally {
         this.readLock.unlock();
      }

      return var2;
   }

   @Override
   public boolean containsValue(Object value) {
      this.readLock.lock();

      boolean var2;
      try {
         var2 = this.map.containsValue(value);
      } finally {
         this.readLock.unlock();
      }

      return var2;
   }

   @Override
   public V get(Object key) {
      this.readLock.lock();

      Object var2;
      try {
         var2 = this.map.get(key);
      } finally {
         this.readLock.unlock();
      }

      return (V)var2;
   }

   @Override
   public V put(K key, V value) {
      this.writeLock.lock();

      Object var3;
      try {
         var3 = this.map.put(key, value);
      } finally {
         this.writeLock.unlock();
      }

      return (V)var3;
   }

   @Override
   public V remove(Object key) {
      this.writeLock.lock();

      Object var2;
      try {
         var2 = this.map.remove(key);
      } finally {
         this.writeLock.unlock();
      }

      return (V)var2;
   }

   @Override
   public void putAll(Map<? extends K, ? extends V> t) {
      this.writeLock.lock();

      try {
         this.map.putAll(t);
      } finally {
         this.writeLock.unlock();
      }
   }

   @Override
   public void clear() {
      this.writeLock.lock();

      try {
         this.map.clear();
      } finally {
         this.writeLock.unlock();
      }
   }

   @Override
   public Set<K> keySet() {
      this.readLock.lock();

      Set var1;
      try {
         var1 = this.map.keySet();
      } finally {
         this.readLock.unlock();
      }

      return var1;
   }

   @Override
   public Collection<V> values() {
      this.readLock.lock();

      Collection var1;
      try {
         var1 = this.map.values();
      } finally {
         this.readLock.unlock();
      }

      return var1;
   }

   @Override
   public Set<Entry<K, V>> entrySet() {
      this.readLock.lock();

      Set var1;
      try {
         var1 = this.map.entrySet();
      } finally {
         this.readLock.unlock();
      }

      return var1;
   }
}
