package com.manageengine.ads.fw.util.queue;

import java.io.IOException;
import java.io.Serializable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

class ObjectStore<T> implements Serializable {
   private static final long serialVersionUID = 1L;
   private final AtomicInteger tail = new AtomicInteger(0);
   private final AtomicInteger head = new AtomicInteger(0);
   private int maxLimit;
   private T[] dataStore = null;
   private final AtomicBoolean stopread = new AtomicBoolean(false);
   private final AtomicBoolean stopBulkUpload = new AtomicBoolean(false);

   private ObjectStore() {
   }

   public ObjectStore(int maxLimit) {
      this.maxLimit = maxLimit;
   }

   private static long applyAsLong(long count) {
      return count - 1L;
   }

   public ObjectStore init() {
      this.dataStore = (T[])(new Object[this.maxLimit]);
      return this;
   }

   public boolean bulkReload(ObjectStore store) throws IOException {
      if (this.stopBulkUpload.get()) {
         return false;
      } else {
         this.dataStore = store.dataStore;
         this.tail.set(store.tail.get());
         this.head.set(store.head.get());
         return true;
      }
   }

   public ObjectStore copyAndReset() {
      ObjectStore store = new ObjectStore();
      store.maxLimit = this.maxLimit;
      store.dataStore = this.dataStore;
      store.tail.set(this.tail.get());
      store.head.set(this.head.get());
      this.dataStore = (T[])(new Object[this.maxLimit]);
      this.tail.set(0);
      this.head.set(0);
      return store;
   }

   public boolean store(T data) {
      int pos = this.tail.get();
      if (this.dataStore[pos] == null) {
         this.dataStore[pos] = data;
         this.tail.set(this.getNextPosition(pos));
         return true;
      } else {
         return false;
      }
   }

   public T take() {
      if (this.dataStore != null && !this.stopread.get()) {
         int pos = this.head.get();
         T data = this.dataStore[pos];
         if (data != null) {
            this.head.set(this.getNextPosition(pos));
            this.dataStore[pos] = null;
            return data;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private int getNextPosition(int current) {
      return current == this.maxLimit - 1 ? 0 : current + 1;
   }

   public int getMaxLimit() {
      return this.maxLimit;
   }

   public boolean isEmpty() {
      return this.dataStore == null || this.dataStore[this.head.get()] == null;
   }

   public void blockRead() {
      this.stopread.set(true);
   }

   public void allowRead() {
      this.stopread.set(false);
   }

   public void blockBulkUpload() {
      this.stopBulkUpload.set(true);
   }

   public boolean isReadBlocked() {
      return this.stopread.get();
   }

   public int size() {
      return (this.maxLimit - this.tail.get() + this.head.get()) % this.maxLimit;
   }
}
