package com.adventnet.iam.security;

import java.util.Iterator;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LRUCacheMap<K, V> {
   private int maxSize;
   private int evictionBatchSize;
   private int idleTime;
   private TimeUnit idleTimeUnit;
   private AtomicInteger currentSize = new AtomicInteger();
   private Lock lock;
   private ConcurrentHashMap<K, LRUCacheMap.ValueWrap<K, V>> conmap;
   private Enum full;
   private Metrics metrics;
   private static Logger logger = Logger.getLogger(LRUCacheMap.class.getName());

   public LRUCacheMap(int maxSize, int evictionBatchSize, int idleTime, TimeUnit idleTimeUnit) {
      this.maxSize = maxSize;
      this.conmap = new ConcurrentHashMap<>(maxSize);
      this.evictionBatchSize = evictionBatchSize;
      this.idleTime = idleTime;
      this.idleTimeUnit = idleTimeUnit;
      this.lock = new ReentrantLock();
   }

   protected void setMetric(Metrics metrics, Enum full) {
      this.full = full;
      this.metrics = metrics;
   }

   public int size() {
      return this.currentSize.get();
   }

   public Object put(K key, V value) {
      LRUCacheMap.ValueWrap<K, V> wrap = new LRUCacheMap.ValueWrap<>(key, value);
      LRUCacheMap.ValueWrap<K, V> oldWrap = this.conmap.put(key, wrap);
      if (oldWrap == null && this.currentSize.incrementAndGet() > this.maxSize) {
         this.lockAndClean(this.idleTime, this.idleTimeUnit);
      }

      return wrap;
   }

   public Object putIfAbsent(K key, V value) {
      LRUCacheMap.ValueWrap<K, V> wrap = new LRUCacheMap.ValueWrap<>(key, value);
      LRUCacheMap.ValueWrap<K, V> oldWrap = this.conmap.putIfAbsent(key, wrap);
      if (oldWrap == null && this.currentSize.incrementAndGet() > this.maxSize) {
         this.lockAndClean(this.idleTime, this.idleTimeUnit);
      }

      wrap = oldWrap == null ? wrap : oldWrap;
      return wrap.value;
   }

   public int removeIdleEntries(long idleTime, TimeUnit idleTimeUnit) {
      return this.removeIdleEntries(idleTime, idleTimeUnit, false);
   }

   private int removeIdleEntries(long idleTime, TimeUnit idleTimeUnit, boolean forceClean) {
      int removedEntries = 0;

      try {
         long idleTimeMillis = System.currentTimeMillis() - idleTimeUnit.toMillis(idleTime);
         long least_recent = Long.MAX_VALUE;
         long most_recent = Long.MIN_VALUE;
         Set<Entry<K, LRUCacheMap.ValueWrap<K, V>>> set = this.conmap.entrySet();
         Iterator<Entry<K, LRUCacheMap.ValueWrap<K, V>>> it = set.iterator();

         while (it.hasNext()) {
            Entry<K, LRUCacheMap.ValueWrap<K, V>> entry = it.next();
            long lastAccessTime = entry.getValue().getAccessTime();
            if (lastAccessTime < idleTimeMillis) {
               it.remove();
               removedEntries++;
            }

            most_recent = lastAccessTime > most_recent ? lastAccessTime : most_recent;
            least_recent = lastAccessTime < least_recent ? lastAccessTime : least_recent;
         }

         if (forceClean && removedEntries < this.evictionBatchSize) {
            int removed = this.splitIntoBucketsAndClean(least_recent, most_recent, this.evictionBatchSize - removedEntries);
            removedEntries += removed;
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, "HARMLESS", (Throwable)var20);
      } finally {
         this.currentSize.set(this.conmap.size());
      }

      return removedEntries;
   }

   private int splitIntoBucketsAndClean(long least_recent, long most_recent, int more_to_be_removed) {
      int removed = 0;
      int no_of_buckets = 20;
      long range = most_recent - least_recent;
      range = range == 0L ? 1L : range;
      int[] bucket_counter = new int[no_of_buckets];
      Object[][] buckets = new Object[no_of_buckets][more_to_be_removed];

      for (Entry<K, LRUCacheMap.ValueWrap<K, V>> entry : this.conmap.entrySet()) {
         long n = entry.getValue().getAccessTime() - least_recent;
         int bucketNo = (int)(n * no_of_buckets / range);
         bucketNo = bucketNo < 0 ? 0 : bucketNo;
         bucketNo = bucketNo >= no_of_buckets ? no_of_buckets - 1 : bucketNo;
         int pos = bucket_counter[bucketNo];
         if (pos < more_to_be_removed) {
            buckets[bucketNo][pos] = entry;
            bucket_counter[bucketNo] = ++pos;
         }

         if (bucket_counter[0] > more_to_be_removed) {
            break;
         }
      }

      for (int i = 0; i < no_of_buckets; i++) {
         for (int j = 0; j < bucket_counter[i]; j++) {
            Entry<K, LRUCacheMap.ValueWrap<K, V>> entry = (Entry<K, LRUCacheMap.ValueWrap<K, V>>)buckets[i][j];
            Object val = this.conmap.remove(entry.getKey());
            if (val != null) {
               removed++;
            }

            if (removed >= more_to_be_removed) {
               return removed;
            }
         }
      }

      return removed;
   }

   public boolean containsKey(K key) {
      return this.getWrap(key) != null;
   }

   public V get(K key) {
      LRUCacheMap.ValueWrap<K, V> wrap = this.getWrap(key);
      return wrap == null ? null : wrap.value;
   }

   LRUCacheMap.ValueWrap<K, V> getWrap(K key) {
      LRUCacheMap.ValueWrap<K, V> wrap = this.conmap.get(key);
      if (wrap == null) {
         return null;
      } else {
         wrap.updateAccessTime();
         return wrap;
      }
   }

   public V remove(K key) {
      LRUCacheMap.ValueWrap<K, V> wrap = this.conmap.remove(key);
      if (wrap != null) {
         this.currentSize.decrementAndGet();
      }

      return wrap == null ? null : wrap.value;
   }

   private void lockAndClean(long idleTime, TimeUnit idleTimeUnit) {
      boolean didLock = this.lock.tryLock();
      if (didLock) {
         try {
            if (this.metrics != null && this.full != null) {
               this.metrics.inc(this.full);
            }

            int totalEntriesCount = this.size();
            int totalRemoved = this.removeIdleEntries(idleTime, idleTimeUnit, true);
            logger.log(Level.INFO, "Total Entries Count : {0}, Removed Entries Count : {1}", new Object[]{totalEntriesCount, totalRemoved});
         } finally {
            this.lock.unlock();
         }
      }
   }

   @Override
   public String toString() {
      return "LRUCacheMap [maxSize="
         + this.maxSize
         + ", evictionBatchSize="
         + this.evictionBatchSize
         + ", idleTime="
         + this.idleTime
         + ", idleTimeUnit="
         + this.idleTimeUnit
         + ", currentSize="
         + this.currentSize
         + "]";
   }

   Set<Entry<K, LRUCacheMap.ValueWrap<K, V>>> getAllEntriesSet() {
      return this.conmap.entrySet();
   }

   static class ValueWrap<K, V> implements Comparable<LRUCacheMap.ValueWrap<K, V>> {
      V value;
      K key;
      private long accessTime;
      private long prevCheckTime;
      private long createdTime = System.currentTimeMillis();
      private long cacheVersion;

      ValueWrap(K key, V value) {
         this.key = key;
         this.value = value;
         this.updateAccessTime();
         this.prevCheckTime = this.createdTime;
      }

      void updateAccessTime() {
         this.accessTime = System.currentTimeMillis();
      }

      public void setPreviousCheckTime(long prevCheckTime) {
         this.prevCheckTime = prevCheckTime;
      }

      public long getPreviousCheckTime() {
         return this.prevCheckTime;
      }

      public void setCacheVersion(Long cacheVersion) {
         this.cacheVersion = cacheVersion;
      }

      public long getCacheVersion() {
         return this.cacheVersion;
      }

      public long getCreatedTime() {
         return this.createdTime;
      }

      public long getAccessTime() {
         return this.accessTime;
      }

      public int compareTo(LRUCacheMap.ValueWrap<K, V> val) {
         return (int)(this.accessTime - val.accessTime);
      }

      @Override
      public String toString() {
         return "ValueWrap [value=" + this.value + ", key=" + this.key + ", accessTime=" + this.accessTime + "cacheVersion  " + this.cacheVersion + "]";
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public int compareTo(Object var1) {
         return this.compareTo((LRUCacheMap.ValueWrap<K, V>)var1);
      }
   }
}
