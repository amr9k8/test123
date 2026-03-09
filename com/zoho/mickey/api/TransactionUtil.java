package com.zoho.mickey.api;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.Transaction;
import javax.transaction.TransactionManager;

/** @deprecated */
public class TransactionUtil {
   private static final Logger LOGGER = Logger.getLogger(TransactionUtil.class.getName());
   public static final int REQUIRES = 1;
   public static final int REQUIRESNEW = 2;
   public static final int SUPPORTS = 3;
   public static final int NOSUPPORT = 4;
   private static final TransactionManager TRANSACTION_MANAGER = DataAccess.getTransactionManager();
   private static final int DEFAULT_TIMEOUT = Integer.parseInt(PersistenceInitializer.getConfigurationValue("TransactionTimeOut"));

   public static void withTransaction(TransactionUtil.TransactionalRunnable transactional) throws Throwable {
      transactional(transactional, 1, DEFAULT_TIMEOUT);
   }

   public static void withTransaction(TransactionUtil.TransactionalRunnable transactional, int timeout) throws Throwable {
      boolean isTransactionPresent = TRANSACTION_MANAGER.getTransaction() != null;

      try {
         transactional(transactional, 1, timeout);
      } catch (Throwable var4) {
         if (isTransactionPresent) {
            LOGGER.log(Level.FINE, "Ignoring supplied timeout of [{0}] sec since transaction was already begun", timeout);
         }

         throw var4;
      }
   }

   public static void withNewTransaction(TransactionUtil.TransactionalRunnable transactional) throws Throwable {
      transactional(transactional, 2, DEFAULT_TIMEOUT);
   }

   public static void withNewTransaction(TransactionUtil.TransactionalRunnable transactional, int timeout) throws Throwable {
      transactional(transactional, 2, timeout);
   }

   public static void withIgnoreTransaction(TransactionUtil.TransactionalRunnable transactional) throws Throwable {
      transactional(transactional, 3, DEFAULT_TIMEOUT);
   }

   public static void withoutTransaction(TransactionUtil.TransactionalRunnable transactional) throws Throwable {
      transactional(transactional, 4, DEFAULT_TIMEOUT);
   }

   public static void transactional(TransactionUtil.TransactionalRunnable transactional, int transactionType, int timeout) throws Throwable {
      TransactionUtil.TransactionalCallable<Void> transactionalCallable = () -> {
         transactional.execute();
         return null;
      };
      transactional(transactionalCallable, transactionType, timeout);
   }

   public static <R> R withTransaction(TransactionUtil.TransactionalCallable<R> transactional) throws Throwable {
      return transactional(transactional, 1, DEFAULT_TIMEOUT);
   }

   public static <R> R withTransaction(TransactionUtil.TransactionalCallable<R> transactional, int timeout) throws Throwable {
      boolean isTransactionPresent = TRANSACTION_MANAGER.getTransaction() != null;

      try {
         return transactional(transactional, 1, timeout);
      } catch (Throwable var4) {
         if (isTransactionPresent) {
            LOGGER.log(Level.FINE, "Ignoring supplied timeout of [{0}] sec since transaction was already begun", timeout);
         }

         throw var4;
      }
   }

   public static <R> R withNewTransaction(TransactionUtil.TransactionalCallable<R> transactional) throws Throwable {
      return transactional(transactional, 2, DEFAULT_TIMEOUT);
   }

   public static <R> R withNewTransaction(TransactionUtil.TransactionalCallable<R> transactional, int timeout) throws Throwable {
      return transactional(transactional, 2, timeout);
   }

   public static <R> R withIgnoreTransaction(TransactionUtil.TransactionalCallable<R> transactional) throws Throwable {
      return transactional(transactional, 3, DEFAULT_TIMEOUT);
   }

   public static <R> R withoutTransaction(TransactionUtil.TransactionalCallable<R> transactional) throws Throwable {
      return transactional(transactional, 4, DEFAULT_TIMEOUT);
   }

   public static <R> R transactional(TransactionUtil.TransactionalCallable<R> transactional, int transactionType, int timeout) throws Throwable {
      Objects.requireNonNull(transactional, "Transactional object cannot be null");
      R result;
      switch (transactionType) {
         case 1:
            Transaction ttx = TRANSACTION_MANAGER.getTransaction();
            if (ttx == null) {
               boolean commit = false;
               TRANSACTION_MANAGER.setTransactionTimeout(timeout);
               TRANSACTION_MANAGER.begin();

               try {
                  result = transactional.execute();
                  commit = true;
               } finally {
                  doCommit(commit);
               }
            } else {
               result = transactional.execute();
            }
            break;
         case 2:
            Transaction existingTx = null;
            if (TRANSACTION_MANAGER.getTransaction() != null) {
               existingTx = TRANSACTION_MANAGER.suspend();
            }

            boolean commit = false;
            boolean transactionStarted = false;

            try {
               TRANSACTION_MANAGER.setTransactionTimeout(timeout);
               TRANSACTION_MANAGER.begin();
               transactionStarted = true;
               result = transactional.execute();
               commit = true;
               break;
            } finally {
               try {
                  if (transactionStarted) {
                     doCommit(commit);
                  }
               } finally {
                  if (existingTx != null) {
                     TRANSACTION_MANAGER.resume(existingTx);
                  }
               }
            }
         case 3:
         default:
            result = transactional.execute();
            break;
         case 4:
            Transaction existingTx = null;

            try {
               if (TRANSACTION_MANAGER.getTransaction() != null) {
                  existingTx = TRANSACTION_MANAGER.suspend();
               }

               result = transactional.execute();
            } finally {
               if (existingTx != null) {
                  TRANSACTION_MANAGER.resume(existingTx);
               }
            }
      }

      return result;
   }

   private static void doCommit(boolean commit) throws Throwable {
      int txnStatus = TRANSACTION_MANAGER.getStatus();
      if (txnStatus != 1 && commit) {
         TRANSACTION_MANAGER.commit();
      } else {
         TRANSACTION_MANAGER.rollback();
      }
   }

   @Deprecated
   @FunctionalInterface
   public interface TransactionalCallable<R> {
      R execute() throws Throwable;
   }

   @Deprecated
   @FunctionalInterface
   public interface TransactionalRunnable {
      void execute() throws Throwable;
   }
}
