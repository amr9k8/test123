package com.adventnet.db.persistence;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.Transaction;

public class LongSequenceGenerator implements SequenceGenerator {
   private static final Logger OUT = Logger.getLogger(LongSequenceGenerator.class.getName());
   protected long batchEnd;
   protected long currVal;
   protected int batchSize = 300;
   protected long startValue = 0L;
   protected String name;
   protected static SequenceGeneratorBean seqApi;

   protected static void initSeqApi() throws PersistenceException {
      seqApi = new SequenceGeneratorBean();
   }

   @Override
   public void init(String name) throws PersistenceException {
      this.name = name;
      if (name != null && name.trim().length() != 0) {
         String seqGenBatchSize = PersistenceInitializer.getConfigurationValue("SeqGenBatchSize");
         String seqGenStartValue = PersistenceInitializer.getConfigurationValue("SeqGenStartValue");
         if (seqGenBatchSize != null) {
            this.batchSize = Integer.parseInt(seqGenBatchSize);
         }

         if (seqGenStartValue != null) {
            this.startValue = Long.parseLong(seqGenStartValue);
         }

         long sv = (Long)this.getStartValue();
         long mv = (Long)this.getMaxValue();
         if (sv > mv) {
            throw new IllegalArgumentException(
               "startValue :: [" + sv + "] cannot be more than maxValue :: [" + mv + "] in the sequence generator :: [" + name + "]"
            );
         } else {
            if (seqApi == null) {
               initSeqApi();
            }

            this.getNextBatch();
            OUT.log(Level.FINEST, "{0} : after init", this);
         }
      } else {
         throw new IllegalArgumentException("SeqName cannot be null or empty");
      }
   }

   protected void getNextBatch() throws PersistenceException {
      OUT.log(Level.FINEST, "{0} Inside getNextBatch...", this);
      Long[] newState = null;
      Transaction oldTransaction = null;

      try {
         oldTransaction = suspendTransaction();

         try {
            DataAccess.getTransactionManager().begin();
            newState = seqApi.getNextBatch(this);
            DataAccess.getTransactionManager().commit();
         } catch (Exception var10) {
            try {
               if (DataAccess.getTransactionManager().getTransaction() != null) {
                  DataAccess.getTransactionManager().rollback();
               }
            } catch (Exception var9) {
               OUT.log(Level.INFO, "Error while rollback : ", (Throwable)var9);
            }

            throw new PersistenceException(var10.getMessage(), var10);
         }
      } finally {
         resumeTransaction(oldTransaction);
      }

      this.batchEnd = newState[1];
      this.currVal = newState[0] - 1L;
      OUT.log(Level.FINEST, "{0} Returning from getNextBatch...", this);
   }

   @Override
   public synchronized Object setValue(Object val) throws DataAccessException {
      OUT.log(Level.FINE, " Current Val {0} Set Val {1}", new Object[]{new Long(this.currVal), val});
      Long longVal = (Long)val;
      long plongVal = longVal;
      if (this.batchEnd < plongVal) {
         OUT.log(Level.FINER, "{0} Incoming value {1} is greater than the batchEnd. So recalculating the batchEnd", new Object[]{this, plongVal});
         Transaction oldTransaction = null;

         try {
            oldTransaction = suspendTransaction();

            try {
               DataAccess.getTransactionManager().begin();
               long multiplier = plongVal / this.getBatchSize();
               this.batchEnd = new Long(this.getBatchSize() * ++multiplier);
               OUT.log(Level.FINER, "{0} BatchEnd calculated as {1}", new Object[]{this, this.batchEnd});
               seqApi.setBatchEnd(this.name, this.batchEnd);
               DataAccess.getTransactionManager().commit();
            } catch (Exception var18) {
               try {
                  if (DataAccess.getTransactionManager().getTransaction() != null) {
                     DataAccess.getTransactionManager().rollback();
                  }
               } catch (Exception var17) {
                  OUT.log(Level.INFO, "Error while rollback : ", (Throwable)var17);
               }

               throw new PersistenceException(var18.getMessage(), var18);
            }
         } catch (PersistenceException var19) {
            throw new DataAccessException(var19.getMessage(), var19);
         } finally {
            try {
               resumeTransaction(oldTransaction);
            } catch (PersistenceException var16) {
               throw new DataAccessException(var16.getMessage(), var16);
            }
         }
      }

      this.currVal = this.currVal < plongVal ? plongVal : this.currVal;
      OUT.log(Level.FINEST, " Assigned Current Val is {0}", this.currVal);
      return this.currVal;
   }

   @Override
   public synchronized Object nextValue() throws RuntimeException {
      if (this.batchEnd <= this.currVal) {
         try {
            this.getNextBatch();
         } catch (PersistenceException var2) {
            throw new RuntimeException(var2.getMessage(), var2);
         }
      }

      this.currVal++;
      OUT.log(Level.FINE, "{0} :  RETURNING {1}", new Object[]{this, this.currVal});
      return this.currVal;
   }

   @Override
   public void cleanup() throws PersistenceException {
      OUT.log(Level.FINEST, "{0} : cleanup called.", this);
   }

   @Override
   public void remove() throws PersistenceException {
      OUT.log(Level.FINEST, "{0} : remove called.", this);
      Transaction oldTransaction = null;

      try {
         oldTransaction = suspendTransaction();

         try {
            DataAccess.getTransactionManager().begin();
            seqApi.removeSequence(this.name, "BIGINT");
            DataAccess.getTransactionManager().commit();
         } catch (Exception var10) {
            try {
               if (DataAccess.getTransactionManager().getTransaction() != null) {
                  DataAccess.getTransactionManager().rollback();
               }
            } catch (Exception var9) {
               OUT.log(Level.INFO, "Error while rollback : ", (Throwable)var9);
            }

            throw new PersistenceException(var10.getMessage(), var10);
         }

         OUT.log(Level.FINEST, "{0} : Successfully removed sequence", this);
      } catch (Exception var11) {
         throw new PersistenceException("Exception when removing sequence", var11);
      } finally {
         resumeTransaction(oldTransaction);
      }
   }

   @Override
   public String toString() {
      return "<" + super.toString() + " NAME=\"" + this.name + "\" CURRENT_VALUE=\"" + this.currVal + "\" BATCH_END=\"" + this.batchEnd + "\" />";
   }

   private static Transaction suspendTransaction() throws PersistenceException {
      try {
         Transaction tx = DataAccess.getTransactionManager().getTransaction();
         return tx != null ? DataAccess.getTransactionManager().suspend() : null;
      } catch (Exception var1) {
         OUT.log(Level.WARNING, var1.getMessage(), (Throwable)var1);
         throw new PersistenceException(var1.getMessage());
      }
   }

   private static void resumeTransaction(Transaction oldTransaction) throws PersistenceException {
      if (oldTransaction != null) {
         try {
            DataAccess.getTransactionManager().resume(oldTransaction);
         } catch (Exception var2) {
            OUT.log(Level.WARNING, var2.getMessage(), (Throwable)var2);
            throw new PersistenceException(var2.getMessage());
         }
      }
   }

   @Override
   public Object getCurrentValue() {
      return this.currVal;
   }

   @Override
   public int getBatchSize() {
      return this.batchSize;
   }

   @Override
   public Object getStartValue() {
      return this.startValue;
   }

   @Override
   public Object getMaxValue() {
      return Long.MAX_VALUE;
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public void renameTo(String newName) throws PersistenceException {
      try {
         seqApi.renameSequenceName(this.name, newName);
      } catch (DataAccessException var3) {
         throw new PersistenceException(var3.getMessage(), var3);
      }

      this.name = newName;
   }
}
