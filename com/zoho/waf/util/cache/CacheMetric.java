package com.zoho.waf.util.cache;

import com.github.benmanes.caffeine.cache.RemovalCause;
import com.github.benmanes.caffeine.cache.RemovalListener;
import com.github.benmanes.caffeine.cache.Weigher;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.github.benmanes.caffeine.cache.stats.StatsCounter;
import java.util.concurrent.atomic.LongAdder;

public abstract class CacheMetric<K, V> implements StatsCounter, RemovalListener<K, V>, Weigher<K, V> {
   private final LongAdder cacheHitCount = new LongAdder();
   private final LongAdder serverUploadedCount = new LongAdder();
   private final LongAdder loadFailureCount = new LongAdder();
   private final LongAdder garbageCollectedCount = new LongAdder();
   private final LongAdder statsLossCount = new LongAdder();
   private final LongAdder inMemoryEntryCount = new LongAdder();

   public void recordHits(int count) {
      this.cacheHitCount.add(count);
   }

   public void recordMisses(int count) {
      this.cacheHitCount.add(count);
      this.inMemoryEntryCount.increment();
   }

   public void onRemoval(K key, V value, RemovalCause cause) {
      this.inMemoryEntryCount.decrement();
      int removedEntryWeight = 1;
      if (value != null) {
         removedEntryWeight = this.weigh(key, value);
      }

      if (cause == RemovalCause.EXPLICIT) {
         this.serverUploadedCount.add(removedEntryWeight);
      } else {
         if (cause == RemovalCause.COLLECTED) {
            this.garbageCollectedCount.add(removedEntryWeight);
         } else {
            this.statsLossCount.add(removedEntryWeight);
         }
      }
   }

   public void recordLoadSuccess(long loadTime) {
   }

   public void recordLoadFailure(long loadTime) {
      this.loadFailureCount.increment();
      this.inMemoryEntryCount.decrement();
   }

   public void recordEviction() {
   }

   public void recordEviction(int weight, RemovalCause cause) {
   }

   public CacheStats snapshot() {
      return CacheStats.empty();
   }

   public long getCacheHitCount() {
      return this.cacheHitCount.sum();
   }

   public long getServerUploadedCount() {
      return this.serverUploadedCount.sum();
   }

   public long getlLoadFailureCount() {
      return this.loadFailureCount.sum();
   }

   public long getGarbageCollectedCount() {
      return this.garbageCollectedCount.sum();
   }

   public long getStatsLossCount() {
      return this.statsLossCount.sum();
   }

   public long getInMemoryEntryCount() {
      return this.inMemoryEntryCount.sum();
   }
}
