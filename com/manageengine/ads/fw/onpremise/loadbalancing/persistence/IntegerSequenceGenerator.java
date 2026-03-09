package com.manageengine.ads.fw.onpremise.loadbalancing.persistence;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.PersistenceException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.Transaction;

public class IntegerSequenceGenerator extends com.adventnet.db.persistence.IntegerSequenceGenerator {
   protected String dbType = null;
   protected ADSSequenceGenBean adsSequenceGenBean = null;

   public void init(String name) throws PersistenceException {
      this.dbType = RelationalAPI.getInstance().getDBAdapter().getDBType();
      this.adsSequenceGenBean = new ADSSequenceGenBean();
      super.init(name);
   }

   protected void getNextBatch() throws PersistenceException {
      Logger.getLogger("ADLogger").log(Level.FINEST, "{0} Inside getNextBatch...", this);
      Long[] newState = null;
      Transaction oldTransaction = null;

      try {
         oldTransaction = suspendTransaction();

         try {
            DataAccess.getTransactionManager().begin();
            newState = this.adsSequenceGenBean.getNextBatch(this, this.dbType);
            DataAccess.getTransactionManager().commit();
         } catch (Exception var10) {
            try {
               if (DataAccess.getTransactionManager().getTransaction() != null) {
                  DataAccess.getTransactionManager().rollback();
               }
            } catch (Exception var9) {
               Logger.getLogger("ADSLogger").log(Level.INFO, "Error while rollback : ", (Throwable)var9);
            }

            throw new PersistenceException(var10.getMessage(), var10);
         }
      } finally {
         resumeTransaction(oldTransaction);
      }

      this.batchEnd = newState[1].intValue();
      this.currVal = newState[0].intValue() - 1;
      Logger.getLogger("ADSLogger").log(Level.FINEST, "{0} Returning from getNextBatch...", this);
   }

   private static void resumeTransaction(Transaction oldTransaction) throws PersistenceException {
      if (oldTransaction != null) {
         try {
            DataAccess.getTransactionManager().resume(oldTransaction);
         } catch (Exception var2) {
            Logger.getLogger("ADSLogger").log(Level.WARNING, var2.getMessage(), (Throwable)var2);
            throw new PersistenceException(var2.getMessage());
         }
      }
   }

   private static Transaction suspendTransaction() throws PersistenceException {
      try {
         return DataAccess.getTransactionManager().suspend();
      } catch (Exception var1) {
         Logger.getLogger("ADSLogger").log(Level.WARNING, var1.getMessage(), (Throwable)var1);
         throw new PersistenceException(var1.getMessage());
      }
   }
}
