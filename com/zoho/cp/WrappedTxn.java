package com.zoho.cp;

import com.adventnet.cp.ClientFilter;
import com.adventnet.cp.MultiDSUtil;
import com.adventnet.persistence.PersistenceInitializer;
import javax.transaction.HeuristicMixedException;
import javax.transaction.HeuristicRollbackException;
import javax.transaction.RollbackException;
import javax.transaction.Synchronization;
import javax.transaction.SystemException;
import javax.transaction.Transaction;
import javax.transaction.xa.XAResource;

public class WrappedTxn implements Transaction {
   private int i;
   private MultiTxMgrTxn[] transactions = new MultiTxMgrTxn[3];

   public WrappedTxn() {
      this.i = 0;

      for (int i = 0; i < 3; i++) {
         this.transactions[i] = null;
      }
   }

   public void addTxn(MultiTxMgrTxn txn) {
      this.transactions[this.i++] = txn;
   }

   public MultiTxMgrTxn getTxn(int i) {
      return this.transactions[i];
   }

   private MultiTxMgrTxn getDefaultTxn() {
      Integer readDBIndex = ClientFilter.getThreadLocalDB();
      return readDBIndex != null && MultiDSUtil.isMultiDataSourceEnabled()
         ? this.transactions[readDBIndex]
         : this.transactions[PersistenceInitializer.getMWSRConfigCount() - 1];
   }

   public void commit() throws RollbackException, HeuristicMixedException, HeuristicRollbackException, SecurityException, SystemException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            this.transactions[i].commit();
         }
      } else {
         this.getDefaultTxn().commit();
      }
   }

   public boolean delistResource(XAResource arg0, int arg1) throws IllegalStateException, SystemException {
      return this.getDefaultTxn().delistResource(arg0, arg1);
   }

   public boolean enlistResource(XAResource arg0) throws RollbackException, IllegalStateException, SystemException {
      return this.getDefaultTxn().enlistResource(arg0);
   }

   public int getStatus() throws SystemException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.transactions[i].getStatus() == 1) {
               return 1;
            }
         }
      }

      return this.getDefaultTxn().getStatus();
   }

   public void registerSynchronization(Synchronization arg0) throws RollbackException, IllegalStateException, SystemException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            this.transactions[i].registerSynchronization(arg0);
         }
      } else {
         this.getDefaultTxn().registerSynchronization(arg0);
      }
   }

   public void rollback() throws IllegalStateException, SystemException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            this.transactions[i].rollback();
         }
      } else {
         this.getDefaultTxn().rollback();
      }
   }

   public void setRollbackOnly() throws IllegalStateException, SystemException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            this.transactions[i].setRollbackOnly();
         }
      } else {
         this.getDefaultTxn().setRollbackOnly();
      }
   }
}
