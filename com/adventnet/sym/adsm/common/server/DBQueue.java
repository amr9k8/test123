package com.adventnet.sym.adsm.common.server;

import com.adventnet.sym.adsm.common.server.reports.ReportQueue;
import java.util.Hashtable;

public class DBQueue {
   private Hashtable queues = null;
   private Hashtable generationIdQueueMap = null;
   private static DBQueue instance = null;

   public static DBQueue getInstance() {
      if (instance == null) {
         synchronized (DBQueue.class) {
            if (instance == null) {
               instance = new DBQueue();
            }
         }
      }

      return instance;
   }

   private DBQueue() {
      this.queues = new Hashtable();
      this.generationIdQueueMap = new Hashtable();
   }

   public void registerForUpdation(String tableName, Long generationId, Hashtable prop) {
      System.out.println("Registering to the Queue with TableName : " + tableName + ", Generation ID : " + generationId + ", Properties : " + prop);
      ReportQueue queue = null;
      if (this.queues.get(tableName) == null) {
         queue = new ReportQueue();
         this.queues.put(tableName, queue);
      } else {
         queue = (ReportQueue)this.queues.get(tableName);
      }

      queue.setProps(generationId, prop);
      if (this.generationIdQueueMap.get(generationId) == null) {
         this.generationIdQueueMap.put(generationId, queue);
      }
   }

   public void deRegister(Long generationId) {
      this.generationIdQueueMap.remove(generationId);
   }

   public void add(Long generationId, String guid, Hashtable singleRowMap, Hashtable multiRowMap) {
      ReportQueue queue = (ReportQueue)this.generationIdQueueMap.get(generationId);
      queue.addToQueue(generationId, guid, singleRowMap, multiRowMap);
   }

   public void checkForNextUpdate(Long generationId) {
      ReportQueue queue = (ReportQueue)this.generationIdQueueMap.get(generationId);
      queue.checkForNextUpdate();
   }

   public boolean isCompleted(Long generationId) {
      ReportQueue queue = (ReportQueue)this.generationIdQueueMap.get(generationId);
      return queue.isCompleted(generationId);
   }
}
