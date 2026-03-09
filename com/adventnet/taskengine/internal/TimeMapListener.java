package com.adventnet.taskengine.internal;

import com.adventnet.persistence.DataObject;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.util.PersistenceUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.RollbackException;
import javax.transaction.Synchronization;
import javax.transaction.Transaction;

public class TimeMapListener {
   private static Map txTable = new Hashtable();
   private static Logger logger = Logger.getLogger(TimeMapListener.class.getName());

   public boolean taskAdded(TaskContext ctx) throws Exception {
      return true;
   }

   public boolean gotTaskForExecution(TaskContext ctx) throws Exception {
      return true;
   }

   public void newTaskAdded(DataObject taskInput) throws Exception {
      Transaction txn = PersistenceUtil.getTransactionManager().getTransaction();
      if (txn != null) {
         TimeMapListener.Synchronizer sync = (TimeMapListener.Synchronizer)txTable.get(txn);
         if (sync == null) {
            sync = new TimeMapListener.Synchronizer();

            try {
               txn.registerSynchronization(sync);
               sync.putInTable(txn);
            } catch (RollbackException var5) {
               logger.log(Level.INFO, "OptimizedPublisher: Already set for rollback. Dropping notification to ");
            }
         }

         sync.addTaskInput(taskInput);
      }
   }

   protected void notifyAddToSynchronizerList(Map map) throws Exception {
   }

   protected boolean notifyRemoveFromSynchronizerList(Map map) throws Exception {
      return true;
   }

   private class Synchronizer implements Synchronization {
      private List taskInputs = new ArrayList();
      private Transaction txn;

      public Synchronizer() {
      }

      void putInTable(Transaction txn) {
         this.txn = txn;
         TimeMapListener.txTable.put(txn, this);
      }

      void addTaskInput(DataObject taskInput) throws Exception {
         HashMap map = new HashMap();
         map.put("TaskInput", taskInput);
         TimeMapListener.this.notifyAddToSynchronizerList(map);
         this.taskInputs.add(map);
      }

      public void afterCompletion(int status) {
         try {
            TimeMapListener.txTable.remove(this.txn);
            if (status == 3) {
               int size = this.taskInputs.size();

               for (int i = 0; i < size; i++) {
                  TimeMapListener.logger.log(Level.FINE, "About to add into TimeMap");
                  Map map = (Map)this.taskInputs.get(i);
                  DataObject taskInput = (DataObject)map.get("TaskInput");
                  boolean bool = TimeMapListener.this.notifyRemoveFromSynchronizerList(map);
                  if (bool) {
                     Long poolId = (Long)taskInput.getFirstRow("Task_Input").get("POOL_ID");
                     String poolname = null;
                     if (poolId != null) {
                        poolname = PersistenceUtil.getPoolName(poolId);
                     }

                     TimeMap.getInstance(poolname).addToTimeMap(taskInput);
                  }
               }
            }
         } catch (Exception var9) {
            TimeMapListener.logger.log(Level.INFO, "Exception occurred in TimeMapListener.Synchronizer.afterCompletion method :: {0}", (Throwable)var9);
         }
      }

      public void beforeCompletion() {
      }
   }
}
