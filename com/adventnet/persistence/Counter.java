package com.adventnet.persistence;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.cache.LRUMap;
import com.adventnet.persistence.cache.SyncMap;
import com.zoho.mickey.api.CodeBlock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.Synchronization;
import javax.transaction.Transaction;

public class Counter implements Synchronization {
   private static final Logger OUT = Logger.getLogger(Counter.class.getName());
   private ThreadLocal<Long> counterVal = new ThreadLocal<>();
   private String context = "default";
   private static final ReadWriteLock RWL = new ReentrantReadWriteLock();
   private static SyncMap instance_cache = new SyncMap<>(new LRUMap(2500, null), RWL);
   private long currVal;
   boolean isMarkedForDelete;

   private Counter(String context, long initialValue) throws DataAccessException {
      this.init(context, initialValue);
   }

   public static long nextValue(String context) throws DataAccessException {
      return nextValue(context, 0L);
   }

   public static long nextValueInNewTransaction(String context) throws DataAccessException {
      return nextValueInNewTransaction(context, 0L);
   }

   public static long nextValue(String context, long initialValue) throws DataAccessException {
      Counter c = null;
      RWL.readLock().lock();

      try {
         c = (Counter)instance_cache.get(context);
      } finally {
         RWL.readLock().unlock();
      }

      if (c == null) {
         RWL.writeLock().lock();

         try {
            if (instance_cache.get(context) == null) {
               instance_cache.put(context, new Counter(context, initialValue));
            }

            c = (Counter)instance_cache.get(context);
         } finally {
            RWL.writeLock().unlock();
         }
      }

      return c.nextValue();
   }

   public static long nextValueInNewTransaction(String context, long initialValue) throws DataAccessException {
      Counter c = null;
      RWL.readLock().lock();

      try {
         c = (Counter)instance_cache.get(context);
      } finally {
         RWL.readLock().unlock();
      }

      if (c == null) {
         RWL.writeLock().lock();

         try {
            c = new Counter(context, initialValue);
            instance_cache.put(context, c);
         } finally {
            RWL.writeLock().unlock();
         }
      }

      return c.nextValueInNewTransaction();
   }

   public static long currentValue(String context) throws DataAccessException {
      return currentValue(context, 0L);
   }

   public static long currentValue(String context, long initialValue) throws DataAccessException {
      Counter c = null;
      RWL.readLock().lock();

      try {
         c = (Counter)instance_cache.get(context);
      } finally {
         RWL.readLock().unlock();
      }

      if (c == null) {
         RWL.writeLock().lock();

         try {
            if (instance_cache.get(context) == null) {
               instance_cache.put(context, new Counter(context, initialValue));
            }

            c = (Counter)instance_cache.get(context);
         } finally {
            RWL.writeLock().unlock();
         }
      }

      return c.currentValue();
   }

   public void beforeCompletion() {
      if (!this.isMarkedForDelete) {
         try {
            DataObject dob = this.getDO(this.context);
            Row row = dob.getRow("SeqGenState");
            Long retVal = this.counterVal.get();
            if (retVal == null) {
               return;
            }

            OUT.log(Level.FINER, "Before completion, value to be updated in counter table is {0}", retVal);
            row.set(2, retVal);
            dob.updateRow(row);
            DataAccess.update(dob);
            this.currVal = retVal;
         } catch (Exception var4) {
            OUT.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
         }
      } else {
         OUT.log(Level.FINER, " Nothing to do in beforeCompletion for removing SequenceName from DB/HashMap ");
      }
   }

   public void afterCompletion(int status) {
      if (!this.isMarkedForDelete) {
         this.counterVal.set(null);
      } else {
         RWL.writeLock().lock();

         try {
            instance_cache.remove(this.context);
         } finally {
            RWL.writeLock().unlock();
         }
      }
   }

   private DataObject getDO(String context) throws DataAccessException {
      Row contextRow = new Row("SeqGenState");
      contextRow.set(1, context);
      return DataAccess.get("SeqGenState", contextRow);
   }

   private void init(String name, long initialValue) throws DataAccessException {
      this.context = name;
      DataObject contextDO = this.getDO(this.context);
      OUT.log(Level.FINER, "ContextDO fetched is {0}", contextDO);
      if (contextDO.isEmpty()) {
         Row contextRow = new Row("SeqGenState");
         contextRow.set(1, this.context);
         contextRow.set(2, initialValue);
         contextDO.addRow(contextRow);

         try {
            CodeBlock.newBlock().withNewTransaction().execute(() -> {
               return DataAccess.add(contextDO);
            });
         } catch (DataAccessException var7) {
            if (var7.getErrorCode() != 1001) {
               throw var7;
            }

            OUT.log(Level.INFO, "The specified context is already present in SeqGenState table. So, intialize of the context {0} is skipped", this.context);
         }

         this.currVal = initialValue;
      } else {
         this.currVal = (Long)contextDO.getRow("SeqGenState").get("CURRENTBATCHEND");
      }
   }

   private long nextValueInNewTransaction() {
      if (this.isMarkedForDelete) {
         OUT.log(Level.SEVERE, "Exception occured due to context name was already removed by some thread.");
         throw new RuntimeException("Exception occured due to context name was already by some thread.");
      } else {
         try {
            return this.currVal = CodeBlock.newBlock().withNewTransaction().execute(() -> {
               UpdateQuery uq = new UpdateQueryImpl("SeqGenState");
               Column seqGenCol = Column.getColumn("SeqGenState", "SEQNAME");
               uq.setUpdateColumn("SEQNAME", this.context);
               Criteria ct = new Criteria(seqGenCol, this.context, 0);
               uq.setCriteria(ct);
               DataAccess.update(uq);
               DataObject dob = this.getDO(this.context);
               if (!dob.isEmpty()) {
                  Row row = dob.getRow("SeqGenState");
                  Long genVal = (Long)row.get(2);
                  genVal = genVal + 1L;
                  row.set(2, genVal);
                  dob.updateRow(row);
                  DataAccess.update(dob);
                  this.counterVal.set(null);
                  return genVal;
               } else {
                  this.counterVal.set(null);
                  instance_cache.remove(this.context);
                  OUT.log(Level.WARNING, "Previous transaction has been rollbacked, hence reinitializing the value");
                  return nextValueInNewTransaction(this.context);
               }
            });
         } catch (DataAccessException var2) {
            throw new RuntimeException(var2);
         }
      }
   }

   private long nextValue() {
      if (!this.isMarkedForDelete) {
         boolean inTxn = false;

         try {
            Long retVal = this.counterVal.get();
            if (retVal == null) {
               Transaction txn = DataAccess.getTransactionManager().getTransaction();
               if (txn != null && txn.getStatus() == 0) {
                  inTxn = true;
                  txn.registerSynchronization(this);
               } else {
                  this.beginTransaction();
               }

               UpdateQuery uq = new UpdateQueryImpl("SeqGenState");
               Column seqGenCol = Column.getColumn("SeqGenState", "SEQNAME");
               uq.setUpdateColumn("SEQNAME", this.context);
               Criteria ct = new Criteria(seqGenCol, this.context, 0);
               uq.setCriteria(ct);
               DataAccess.update(uq);
               DataObject dob = this.getDO(this.context);
               if (!dob.isEmpty()) {
                  Row row = dob.getRow("SeqGenState");
                  Long genVal = (Long)row.get(2);
                  genVal = genVal + 1L;
                  if (!inTxn) {
                     OUT.log(Level.FINER, "Not in transcation so updating the counter value {0} directly ", genVal);
                     row.set(2, genVal);
                     dob.updateRow(row);
                     DataAccess.update(dob);
                     retVal = genVal;
                     this.counterVal.set(null);
                     this.commitTransaction();
                  } else {
                     retVal = genVal;
                     this.counterVal.set(genVal);
                  }
               } else {
                  this.counterVal.set(null);
                  instance_cache.remove(this.context);
                  OUT.log(Level.WARNING, "Previous transaction has been rollbacked, hence reinitializing the value");
                  retVal = nextValue(this.context);
                  if (!inTxn) {
                     this.commitTransaction();
                  }
               }
            } else {
               retVal = retVal + 1L;
               this.counterVal.set(retVal);
            }

            this.currVal = retVal;
            return retVal;
         } catch (Exception var10) {
            if (!inTxn) {
               this.rollbackTransaction();
            }

            OUT.log(Level.SEVERE, "Exception occured during nextValue generation", (Throwable)var10);
            throw new RuntimeException(var10.getMessage());
         }
      } else {
         OUT.log(Level.SEVERE, "Exception occured due to context name was already removed by some thread.");
         throw new RuntimeException("Exception occured due to context name was already by some thread.");
      }
   }

   private long currentValue() {
      if (!this.isMarkedForDelete) {
         try {
            Long retVal = this.counterVal.get();
            if (retVal == null) {
               DataObject dob = this.getDO(this.context);
               if (!dob.isEmpty()) {
                  Row row = dob.getRow("SeqGenState");
                  return (Long)row.get(2);
               } else {
                  OUT.log(Level.SEVERE, "Exception occured due to the given SequenceName is not present in DB");
                  throw new DataAccessException("Exception occured due to the given SequenceName is not present in DB");
               }
            } else {
               return retVal;
            }
         } catch (Exception var4) {
            OUT.log(Level.SEVERE, "Exception occured when fetching current value", (Throwable)var4);
            throw new RuntimeException(var4.getMessage());
         }
      } else {
         OUT.log(Level.SEVERE, "Exception occured due to context name was already removed by some thread.");
         throw new RuntimeException("Exception occured due to context name was already removed by some thread.");
      }
   }

   private void beginTransaction() {
      try {
         DataAccess.getTransactionManager().begin();
      } catch (Exception var2) {
         OUT.log(Level.SEVERE, "Exception during transaction begin", (Throwable)var2);
      }
   }

   private void commitTransaction() {
      try {
         DataAccess.getTransactionManager().commit();
      } catch (Exception var2) {
         OUT.log(Level.SEVERE, "Exception during transaction commit", (Throwable)var2);
      }
   }

   private void rollbackTransaction() {
      try {
         DataAccess.getTransactionManager().rollback();
      } catch (Exception var2) {
         OUT.log(Level.SEVERE, "Exception during transaction begin", (Throwable)var2);
      }
   }

   public static long getCurrentValue(String context, long initialValue) throws DataAccessException {
      Counter c = null;
      RWL.readLock().lock();

      try {
         c = (Counter)instance_cache.get(context);
      } finally {
         RWL.readLock().unlock();
      }

      if (c == null) {
         RWL.writeLock().lock();

         try {
            c = new Counter(context, initialValue);
            instance_cache.put(context, c);
         } finally {
            RWL.writeLock().unlock();
         }
      }

      return c.currVal;
   }

   public static void remove(String context) throws DataAccessException {
      Counter c = null;
      RWL.writeLock().lock();

      try {
         c = (Counter)instance_cache.get(context);
         if (c == null) {
            OUT.log(Level.SEVERE, "No such SequenceName present in the HashMap/DB [{0}]", context);
            throw new DataAccessException("No such SequenceName present in the HashMap/DB " + context);
         }

         c.removeCounter(context);
      } finally {
         RWL.writeLock().unlock();
      }
   }

   private void removeCounter(String context) throws DataAccessException {
      boolean inTxn = false;

      try {
         Transaction txn = DataAccess.getTransactionManager().getTransaction();
         if (txn != null && txn.getStatus() == 0) {
            inTxn = true;
            txn.registerSynchronization(this);
         } else {
            this.beginTransaction();
         }

         Row contextRow = new Row("SeqGenState");
         contextRow.set("SEQNAME", context);
         DataAccess.delete(contextRow);
         OUT.log(Level.FINER, "removeSequence completed for sequence name [{0}]", context);
         this.isMarkedForDelete = true;
         if (!inTxn) {
            this.commitTransaction();
            instance_cache.remove(context);
         }
      } catch (Exception var5) {
         if (!inTxn) {
            this.rollbackTransaction();
         }

         OUT.log(Level.SEVERE, "Exception occured during removing sequencename from DB", (Throwable)var5);
         throw new RuntimeException(var5.getMessage());
      }
   }

   public static void renameSequenceName(String oldName, String newName) throws DataAccessException {
      OUT.log(Level.INFO, "Going to update SeqName '{0}' to '{1}' in SeqGenState table.", new String[]{oldName, newName});
      UpdateQuery uq = new UpdateQueryImpl("SeqGenState");
      uq.setUpdateColumn("SEQNAME", newName);
      Criteria criteria = new Criteria(Column.getColumn("SeqGenState", "SEQNAME"), oldName, 0);
      uq.setCriteria(criteria);
      DataAccess.update(uq);
      Object lastValue = instance_cache.remove(oldName);
      instance_cache.put(newName, lastValue);
   }
}
