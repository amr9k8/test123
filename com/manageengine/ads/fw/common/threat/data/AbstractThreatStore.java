package com.manageengine.ads.fw.common.threat.data;

import com.manageengine.ads.fw.common.threat.Configuration;
import java.util.HashMap;
import java.util.List;
import java.util.NavigableMap;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

abstract class AbstractThreatStore<E, K extends Comparable<K>> implements ThreatStore<E, K, K> {
   private final Logger logger = Logger.getLogger(this.getClass().getName());
   protected boolean isLockRequired;
   private final ReentrantLock commitLock = new ReentrantLock();
   private final AtomicBoolean commitLockTryOptimisation = new AtomicBoolean(false);
   private final HashMap<String, NavigableMap<K, K>> mapCache = new HashMap<>();
   private final HashMap<String, Set<E>> setCache = new HashMap<>();

   public AbstractThreatStore() {
      this.isLockRequired = true;
      this.onOpen(true);
      Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
         @Override
         public void run() {
            AbstractThreatStore.this.logger.log(Level.INFO, "Shutdown hook received by ThreatStore");
            AbstractThreatStore.this.onCommit();
            AbstractThreatStore.this.onClose();
            AbstractThreatStore.this.logger.log(Level.INFO, "ThreatStore Shutdown hook processing completed");
         }
      }));
   }

   @Override
   public final boolean exists(String treeName) {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         boolean var3;
         try {
            return this.existsLocked(treeName);
         } catch (NullPointerException var9) {
            var3 = false;
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }

         return var3;
      } else {
         try {
            return this.existsLocked(treeName);
         } catch (NullPointerException var8) {
            return false;
         }
      }
   }

   public boolean existsLocked(String treeName) {
      return this.mapCache.containsKey(treeName) || this.setCache.containsKey(treeName);
   }

   @Override
   public String getStats() {
      try {
         JSONObject stats = new JSONObject();

         for (Entry<String, NavigableMap<K, K>> entry : this.mapCache.entrySet()) {
            stats.put(entry.getKey(), entry.getValue().size());
         }

         for (Entry<String, Set<E>> entry : this.setCache.entrySet()) {
            stats.put(entry.getKey(), entry.getValue().size());
         }

         return stats.toString(4);
      } catch (JSONException var4) {
         return null;
      }
   }

   @Override
   public final boolean isOpen() {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         boolean var2;
         try {
            return this.isOpenLocked();
         } catch (NullPointerException var8) {
            var2 = false;
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }

         return var2;
      } else {
         try {
            return this.isOpenLocked();
         } catch (NullPointerException var7) {
            return false;
         }
      }
   }

   @Override
   public boolean isLocked() {
      return this.commitLockTryOptimisation.get();
   }

   public abstract boolean isOpenLocked();

   @Override
   public final NavigableMap<K, K> getMap(String treeName, boolean cache) {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         NavigableMap<K, K> map;
         try {
            if (!cache || !this.mapCache.containsKey(treeName)) {
               map = this.getMapLocked(treeName);
               this.mapCache.put(treeName, map);
               return map;
            }

            map = this.mapCache.get(treeName);
         } catch (NullPointerException var10) {
            return null;
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }

         return map;
      } else {
         try {
            if (cache && this.mapCache.containsKey(treeName)) {
               return this.mapCache.get(treeName);
            } else {
               NavigableMap<K, K> map = this.getMapLocked(treeName);
               this.mapCache.put(treeName, map);
               return map;
            }
         } catch (NullPointerException var9) {
            return null;
         }
      }
   }

   public abstract NavigableMap<K, K> getMapLocked(String var1);

   @Override
   public final Set<E> getSet(String treeName, boolean cache) {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         Set<E> set;
         try {
            if (!cache || !this.setCache.containsKey(treeName)) {
               set = this.getSetLocked(treeName);
               this.setCache.put(treeName, set);
               return set;
            }

            set = this.setCache.get(treeName);
         } catch (NullPointerException var10) {
            return null;
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }

         return set;
      } else {
         try {
            if (cache && this.setCache.containsKey(treeName)) {
               return this.setCache.get(treeName);
            } else {
               Set<E> set = this.getSetLocked(treeName);
               this.setCache.put(treeName, set);
               return set;
            }
         } catch (NullPointerException var9) {
            return null;
         }
      }
   }

   public abstract Set<E> getSetLocked(String var1);

   @Override
   public void removeOldVersionTrees(Configuration.MapDBMapName mapDBMapName, long providerId, long currentFullVersion) {
   }

   @Override
   public final void removeTree(String treeName) {
      try {
         this.removeTreeSafe(treeName);
      } catch (IllegalAccessError | NullPointerException var3) {
         this.getMap(treeName, false);
         this.getSet(treeName, false);
         this.removeTreeSafe(treeName);
      } catch (Exception | Error var4) {
         if (!this.isOpen()) {
            this.onOpen(true);
            this.removeTreeSafe(treeName);
         }
      }

      this.onRemoveTree();
   }

   public void removeTreeSafe(String treeName) {
      NavigableMap<K, K> treeMap = this.getMap(treeName, true);
      if (treeMap != null) {
         treeMap.clear();
      }

      Set<E> treeSet = this.getSet(treeName, true);
      if (treeSet != null) {
         treeSet.clear();
      }
   }

   @Override
   public final void onOpen(boolean create) {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         try {
            this.onOpenLocked(create);
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }
      } else {
         this.onOpenLocked(create);
      }
   }

   public abstract void onOpenLocked(boolean var1);

   @Override
   public final void onAdd() {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         try {
            this.onAddLocked();
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }
      } else {
         this.onAddLocked();
      }
   }

   public abstract void onAddLocked();

   @Override
   public final void onPut() {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         try {
            this.onPutLocked();
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }
      } else {
         this.onPutLocked();
      }
   }

   public abstract void onPutLocked();

   @Override
   public final void onRemoveTree() {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         try {
            this.onRemoveTreeLocked();
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }
      } else {
         this.onRemovedLocked();
      }
   }

   public abstract void onRemoveTreeLocked();

   @Override
   public final void onRemove() {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         try {
            this.onRemovedLocked();
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }
      } else {
         this.onRemovedLocked();
      }
   }

   public abstract void onRemovedLocked();

   @Override
   public final void onCommit() {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         try {
            this.onCommitLocked();
         } catch (NullPointerException var7) {
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }
      } else {
         try {
            this.onCommitLocked();
         } catch (NullPointerException var6) {
         }
      }
   }

   public abstract void onCommitLocked();

   @Override
   public final void onClose() {
      if (this.isLockRequired) {
         this.commitLockTryOptimisation.set(true);
         this.commitLock.lock();

         try {
            this.onCloseLocked();
         } catch (NullPointerException var7) {
         } finally {
            this.commitLock.unlock();
            this.commitLockTryOptimisation.set(false);
         }
      } else {
         try {
            this.onCloseLocked();
         } catch (NullPointerException var6) {
         }
      }
   }

   public abstract void onCloseLocked();

   public final void remove(String treeName, K key) {
      try {
         this.removeSafe(treeName, key);
      } catch (IllegalAccessError var4) {
         this.getMap(treeName, false);
         this.getSet(treeName, false);
         this.removeSafe(treeName, key);
      } catch (Exception | Error var5) {
         if (!this.isOpen()) {
            this.onOpen(true);
            this.removeSafe(treeName, key);
         }
      }
   }

   public void removeSafe(String treeName, K key) {
      NavigableMap<K, K> treeMap = this.getMap(treeName, true);
      if (treeMap != null) {
         treeMap.remove(key);
      }
   }

   public final void put(String treeName, K key, K value) {
      try {
         this.putSafe(treeName, key, value);
      } catch (IllegalAccessError var5) {
         this.getMap(treeName, false);
         this.getSet(treeName, false);
         this.putSafe(treeName, key, value);
      } catch (Exception | Error var6) {
         if (!this.isOpen()) {
            this.onOpen(true);
            this.putSafe(treeName, key, value);
         }
      }

      this.onPut();
   }

   public void putSafe(String treeName, K key, K value) {
      NavigableMap<K, K> treeMap = this.getMap(treeName, true);
      if (treeMap != null) {
         treeMap.put(key, value);
      }
   }

   public final boolean isOverlapped(String treeName, K key) {
      try {
         return this.isOverlappedSafe(treeName, key);
      } catch (IllegalAccessError var4) {
         this.getMap(treeName, false);
         this.getSet(treeName, false);
         return this.isOverlappedSafe(treeName, key);
      } catch (Exception | Error var5) {
         if (!this.isOpen()) {
            this.onOpen(true);
            return this.isOverlappedSafe(treeName, key);
         } else {
            return false;
         }
      }
   }

   public boolean isOverlappedSafe(String treeName, K key) {
      NavigableMap<K, K> treeMap = this.getMap(treeName, true);
      if (treeMap == null) {
         return false;
      } else {
         Entry<K, K> floorEntry = treeMap.floorEntry(key);
         return floorEntry != null && key.compareTo(floorEntry.getValue()) <= 0;
      }
   }

   public final Entry<K, K> floorEntry(String treeName, K key) {
      try {
         return this.floorEntrySafe(treeName, key);
      } catch (IllegalAccessError var4) {
         this.getMap(treeName, false);
         this.getSet(treeName, false);
         return this.floorEntrySafe(treeName, key);
      } catch (Exception | Error var5) {
         if (!this.isOpen()) {
            this.onOpen(true);
            return this.floorEntrySafe(treeName, key);
         } else {
            return null;
         }
      }
   }

   public Entry<K, K> floorEntrySafe(String treeName, K key) {
      NavigableMap<K, K> treeMap = this.getMap(treeName, true);
      return treeMap == null ? null : treeMap.floorEntry(key);
   }

   @Override
   public final void add(String treeName, E entry) {
      try {
         this.addSafe(treeName, entry);
      } catch (IllegalAccessError var4) {
         this.getMap(treeName, false);
         this.getSet(treeName, false);
         this.addSafe(treeName, entry);
      } catch (Exception | Error var5) {
         if (!this.isOpen()) {
            this.onOpen(true);
            this.addSafe(treeName, entry);
         }
      }

      this.onAdd();
   }

   public void addSafe(String treeName, E entry) {
      Set<E> treeSet = this.getSet(treeName, true);
      if (treeSet != null) {
         treeSet.add(entry);
      }
   }

   @Override
   public final void removeS(String treeName, E entry) {
      try {
         this.removeSSafe(treeName, entry);
      } catch (IllegalAccessError var4) {
         this.getMap(treeName, false);
         this.getSet(treeName, false);
         this.removeSSafe(treeName, entry);
      } catch (Exception | Error var5) {
         if (!this.isOpen()) {
            this.onOpen(true);
            this.removeSSafe(treeName, entry);
         }
      }

      this.onRemove();
   }

   public void removeSSafe(String treeName, E entry) {
      Set<E> treeSet = this.getSet(treeName, true);
      treeSet.remove(entry);
   }

   @Override
   public final boolean contains(String treeName, E entry) {
      try {
         return this.containsSafe(treeName, entry);
      } catch (IllegalAccessError var4) {
         this.getMap(treeName, false);
         this.getSet(treeName, false);
         return this.containsSafe(treeName, entry);
      } catch (Exception | Error var5) {
         if (!this.isOpen()) {
            this.onOpen(true);
            return this.containsSafe(treeName, entry);
         } else {
            return false;
         }
      }
   }

   @Override
   public Set<E> contains(String treeName, List<E> entries) {
      return null;
   }

   public boolean containsSafe(String treeName, E entry) {
      Set<E> treeSet = this.getSet(treeName, true);
      return treeSet.contains(entry);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Entry floorEntry(String var1, Object var2) {
      return this.floorEntry(var1, (K)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public boolean isOverlapped(String var1, Object var2) {
      return this.isOverlapped(var1, (K)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void put(String var1, Object var2, Object var3) {
      this.put(var1, (K)var2, (K)var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void remove(String var1, Object var2) {
      this.remove(var1, (K)var2);
   }
}
