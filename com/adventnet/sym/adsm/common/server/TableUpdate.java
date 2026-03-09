package com.adventnet.sym.adsm.common.server;

import com.adventnet.persistence.Row;
import java.util.Hashtable;

public class TableUpdate {
   private static TableUpdate instance = null;
   private Hashtable queues = null;
   private Hashtable keyVsQueueMap = null;

   private TableUpdate() {
      this.queues = new Hashtable();
      this.keyVsQueueMap = new Hashtable();
   }

   public static TableUpdate getInstance() {
      if (instance == null) {
         synchronized (TableUpdate.class) {
            if (instance == null) {
               instance = new TableUpdate();
            }
         }
      }

      return instance;
   }

   public void registerForUpdation(String tableName, Object key) {
      TableQueue queue = null;
      if (this.queues.get(tableName) == null) {
         queue = new TableQueue();
         this.queues.put(tableName, queue);
      } else {
         queue = (TableQueue)this.queues.get(tableName);
      }

      queue.setProps(key, tableName);
      if (this.keyVsQueueMap.get(key) == null) {
         this.keyVsQueueMap.put(key, queue);
      }
   }

   public void deRegister(Object key, String tableName) {
      this.keyVsQueueMap.remove(key);
      TableQueue tableQueue = (TableQueue)this.queues.get(tableName);
      if (tableQueue != null) {
         tableQueue.shutDown();
      }

      this.queues.remove(tableName);
   }

   public void add(Object key, String tableKey, Row r) {
      TableQueue queue = (TableQueue)this.keyVsQueueMap.get(key);
      queue.addToQueue(key, tableKey, r);
   }

   public void checkForNextUpdate(Object key) {
      TableQueue queue = (TableQueue)this.keyVsQueueMap.get(key);
      queue.checkForNextUpdate();
   }

   public boolean isCompleted(Object key) {
      TableQueue queue = (TableQueue)this.keyVsQueueMap.get(key);
      return queue == null ? true : queue.isCompleted(key);
   }
}
