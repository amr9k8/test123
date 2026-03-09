package com.zoho.mickey.api;

import com.adventnet.persistence.DataAccess;
import com.zoho.mickey.datasource.DSThreadLocal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.HeuristicMixedException;
import javax.transaction.HeuristicRollbackException;
import javax.transaction.InvalidTransactionException;
import javax.transaction.NotSupportedException;
import javax.transaction.RollbackException;
import javax.transaction.SystemException;
import javax.transaction.Transaction;
import javax.transaction.TransactionManager;
import org.apache.commons.collections4.ListUtils;

class DefaultCodeBlock implements CodeBlock {
   private final OptionalInt timeout;
   private final CodeBlock.TransactionType transactionType;
   private final List<Supplier<CodeBlock.Handler>> handlers;
   private final String dataSourceName;
   static final DefaultCodeBlock NEW_CODE_BLOCK = new DefaultCodeBlock();
   static final DefaultCodeBlock CODE_BLOCK_WITH_TRANSACTION = new DefaultCodeBlock(CodeBlock.TransactionType.REQUIRES, Collections.singletonList(() -> {
      return new DefaultCodeBlock.WithTransaction();
   }));
   static final DefaultCodeBlock CODE_BLOCK_WITH_NEW_TRANSACTION = new DefaultCodeBlock(
      CodeBlock.TransactionType.REQUIRES_NEW, Collections.singletonList(() -> {
         return new DefaultCodeBlock.WithNewTransaction();
      })
   );

   private DefaultCodeBlock() {
      this(null, Collections.emptyList());
   }

   private DefaultCodeBlock(CodeBlock.TransactionType transactionType, List<Supplier<CodeBlock.Handler>> handlers) {
      this.timeout = OptionalInt.empty();
      this.transactionType = transactionType;
      this.handlers = handlers;
      this.dataSourceName = null;
   }

   @Override
   public CodeBlock addHandler(Supplier<CodeBlock.Handler> handler) {
      List<Supplier<CodeBlock.Handler>> newHandlers = this.handlers.isEmpty()
         ? Collections.singletonList(handler)
         : Collections.unmodifiableList(ListUtils.union(this.handlers, Collections.singletonList(handler)));
      return this.withHandlers(newHandlers);
   }

   @Override
   public CodeBlock addHandlers(List<Supplier<CodeBlock.Handler>> handlers) {
      List<Supplier<CodeBlock.Handler>> newHandlers = this.handlers.isEmpty() ? handlers : ListUtils.union(this.handlers, handlers);
      return this.withHandlers(Collections.unmodifiableList(newHandlers));
   }

   @Override
   public CodeBlock timeout(int timeout) {
      if (this.isTransactionSet()) {
         throw new IllegalStateException(
            "Transaction is already set to type [" + this.transactionType + "]. This API should be invoked before setting the transaction."
         );
      } else {
         return this.withTimeout(OptionalInt.of(timeout));
      }
   }

   @Override
   public boolean isTransactionSet() {
      return this.transactionType != null;
   }

   @Override
   public CodeBlock dataSourceName(String dataSourceName) {
      if (this.isTransactionSet()) {
         throw new IllegalStateException(
            "Transaction is already set to type [" + this.transactionType + "]. This API should be invoked before setting the transaction."
         );
      } else {
         return this.withDataSourceName(dataSourceName).addHandler(() -> {
            return new DefaultCodeBlock.DataSourceHandler(dataSourceName);
         });
      }
   }

   @Override
   public CodeBlock transactionType(CodeBlock.TransactionType transactionType) {
      if (this == NEW_CODE_BLOCK) {
         if (transactionType == CodeBlock.TransactionType.REQUIRES) {
            return CODE_BLOCK_WITH_TRANSACTION;
         }

         if (transactionType == CodeBlock.TransactionType.REQUIRES_NEW) {
            return CODE_BLOCK_WITH_NEW_TRANSACTION;
         }
      }

      if (this.isTransactionSet()) {
         throw new IllegalStateException("TransactionType is already set to [" + this.transactionType + "]. Once set cannot be overwritten.");
      } else {
         Supplier<CodeBlock.Handler> handlerSupplier;
         switch (transactionType) {
            case REQUIRES:
               handlerSupplier = () -> {
                  return new DefaultCodeBlock.WithTransaction();
               };
               break;
            case REQUIRES_NEW:
               handlerSupplier = () -> {
                  return new DefaultCodeBlock.WithNewTransaction();
               };
               break;
            case NO_SUPPORT:
               handlerSupplier = () -> {
                  return new DefaultCodeBlock.WithoutTransaction();
               };
               break;
            case SUPPORTS:
            default:
               handlerSupplier = () -> {
                  return new DefaultCodeBlock.WithIgnoreTransaction();
               };
         }

         return this.withTransactionType(transactionType).addHandler(handlerSupplier);
      }
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   @Override
   public <R, T extends Throwable> R execute(FailableCallable<R, T> codeBlock) throws T {
      int n = this.handlers.size();
      if (n == 0) {
         return codeBlock.call();
      } else if (n == 1) {
         CodeBlock.Handler handler = this.handlers.get(0).get();

         Object var24;
         try {
            handler.invokeBefore(this);
            R result = codeBlock.call();
            handler.invokeOnSuccess(this);
            var24 = result;
         } catch (Throwable var18) {
            handler.invokeOnFailure(this, var18);
            throw var18;
         } finally {
            handler.invokeFinally(this);
         }

         return (R)var24;
      } else {
         List<CodeBlock.Handler> handlers = new ArrayList<>(n);
         this.handlers.forEach(handler -> {
            handlers.add(handler.get());
         });
         boolean var13 = false /* VF: Semaphore variable */;

         Object var5;
         try {
            var13 = true;
            handlers.forEach(handler -> {
               handler.invokeBefore(this);
            });
            R throwable = codeBlock.call();
            handlers.forEach(handler -> {
               handler.invokeOnSuccess(this);
            });
            var5 = throwable;
            var13 = false;
         } catch (Throwable var20) {
            handlers.forEach(handler -> {
               handler.invokeOnFailure(this, var20);
            });
            throw var20;
         } finally {
            if (var13) {
               for (int index = handlers.size() - 1; index >= 0; index--) {
                  handlers.get(index).invokeFinally(this);
               }
            }
         }

         for (int index = handlers.size() - 1; index >= 0; index--) {
            handlers.get(index).invokeFinally(this);
         }

         return (R)var5;
      }
   }

   @Override
   public OptionalInt timeout() {
      return this.timeout;
   }

   @Override
   public CodeBlock.TransactionType transactionType() {
      return this.transactionType;
   }

   @Override
   public List<Supplier<CodeBlock.Handler>> handlers() {
      return this.handlers;
   }

   @Override
   public String dataSourceName() {
      return this.dataSourceName;
   }

   private DefaultCodeBlock withTimeout(OptionalInt timeout) {
      return this.timeout == timeout ? this : new DefaultCodeBlock(timeout, this.transactionType, this.handlers, this.dataSourceName);
   }

   private DefaultCodeBlock withTransactionType(CodeBlock.TransactionType transactionType) {
      return this.transactionType == transactionType ? this : new DefaultCodeBlock(this.timeout, transactionType, this.handlers, this.dataSourceName);
   }

   private DefaultCodeBlock withHandlers(List<Supplier<CodeBlock.Handler>> handlers) {
      return this.handlers == handlers ? this : new DefaultCodeBlock(this.timeout, this.transactionType, handlers, this.dataSourceName);
   }

   private DefaultCodeBlock withDataSourceName(String dataSourceName) {
      return this.dataSourceName == dataSourceName ? this : new DefaultCodeBlock(this.timeout, this.transactionType, this.handlers, dataSourceName);
   }

   private DefaultCodeBlock(OptionalInt timeout, CodeBlock.TransactionType transactionType, List<Supplier<CodeBlock.Handler>> handlers, String dataSourceName) {
      this.timeout = timeout;
      this.transactionType = transactionType;
      this.handlers = handlers;
      this.dataSourceName = dataSourceName;
   }

   private static class DataSourceHandler implements CodeBlock.Handler {
      private String dataSourceName;
      private String oldDataSourceName;

      DataSourceHandler(String dataSourceName) {
         this.dataSourceName = dataSourceName;
      }

      @Override
      public void invokeBefore(CodeBlock codeBlock) {
         CodeBlock.TransactionType txnType = codeBlock.transactionType();
         if (txnType == CodeBlock.TransactionType.REQUIRES_NEW) {
            this.oldDataSourceName = DSThreadLocal.getDSName();
         }

         try {
            boolean isDSNameDifferent = false;
            if (DSThreadLocal.getDSName() != null) {
               isDSNameDifferent = !DSThreadLocal.getDSName().equals(this.dataSourceName);
            }

            if (DataAccess.getTransactionManager().getTransaction() != null && txnType != CodeBlock.TransactionType.REQUIRES_NEW && isDSNameDifferent) {
               throw new IllegalArgumentException("Already a transaction has begun in this thread. So datasource name cannot be changed.");
            }
         } catch (SystemException var4) {
            throw new RuntimeException(var4);
         }

         DSThreadLocal.setDSName(this.dataSourceName);
      }

      @Override
      public void invokeOnSuccess(CodeBlock codeBlock) {
      }

      @Override
      public void invokeOnFailure(CodeBlock codeBlock, Throwable t) {
      }

      @Override
      public void invokeFinally(CodeBlock codeBlock) {
         DSThreadLocal.clearThreadLocal();
         if (this.oldDataSourceName != null) {
            DSThreadLocal.setDSName(this.oldDataSourceName);
         }
      }
   }

   abstract static class TransactionHandler implements CodeBlock.Handler {
      private final TransactionManager manager = DataAccess.getTransactionManager();

      final Transaction getTransaction() {
         try {
            return this.manager.getTransaction();
         } catch (SystemException var2) {
            throw new RuntimeException(var2);
         }
      }

      final void setTransactionTimeout(int timeout) {
         try {
            this.manager.setTransactionTimeout(timeout);
         } catch (SystemException var3) {
            throw new RuntimeException(var3);
         }
      }

      final void begin() {
         try {
            this.manager.begin();
         } catch (SystemException | NotSupportedException var2) {
            throw new RuntimeException(var2);
         }
      }

      final void resume(Transaction transaction) {
         try {
            this.manager.resume(transaction);
         } catch (SystemException | InvalidTransactionException var3) {
            throw new RuntimeException(var3);
         }
      }

      final Transaction suspend() {
         try {
            return this.manager.suspend();
         } catch (SystemException var2) {
            throw new RuntimeException(var2);
         }
      }

      final void doCommit(boolean commit) {
         try {
            int txnStatus = this.manager.getStatus();
            if (txnStatus != 1 && commit) {
               this.manager.commit();
            } else {
               this.manager.rollback();
            }
         } catch (SecurityException | SystemException | RollbackException | HeuristicMixedException | HeuristicRollbackException | IllegalStateException var3) {
            throw new RuntimeException(var3);
         }
      }
   }

   private static class WithIgnoreTransaction extends DefaultCodeBlock.TransactionHandler {
      private static final Logger LOGGER = Logger.getLogger(DefaultCodeBlock.WithIgnoreTransaction.class.getName());
      private Transaction existingTx = null;

      private WithIgnoreTransaction() {
      }

      @Override
      public void invokeBefore(CodeBlock codeBlock) {
         this.existingTx = this.getTransaction();
         if (this.existingTx != null && codeBlock.timeout().isPresent()) {
            LOGGER.log(Level.WARNING, "Timeout cannot be set for this block, because a transaction has been already started");
         }
      }

      @Override
      public void invokeOnSuccess(CodeBlock codeBlock) {
      }

      @Override
      public void invokeOnFailure(CodeBlock codeBlock, Throwable t) {
      }

      @Override
      public void invokeFinally(CodeBlock codeBlock) {
      }
   }

   private static class WithNewTransaction extends DefaultCodeBlock.TransactionHandler {
      private Transaction existingTx = null;
      private boolean commit = false;
      private boolean transactionStarted = false;

      private WithNewTransaction() {
      }

      @Override
      public void invokeBefore(CodeBlock codeBlock) {
         if (this.getTransaction() != null) {
            this.existingTx = this.suspend();
         }

         codeBlock.timeout().ifPresent(this::setTransactionTimeout);
         this.begin();
         this.transactionStarted = true;
      }

      @Override
      public void invokeOnSuccess(CodeBlock codeBlock) {
         this.commit = true;
      }

      @Override
      public void invokeOnFailure(CodeBlock codeBlock, Throwable t) {
      }

      @Override
      public void invokeFinally(CodeBlock codeBlock) {
         try {
            if (this.transactionStarted) {
               this.doCommit(this.commit);
            }
         } finally {
            if (this.existingTx != null) {
               this.resume(this.existingTx);
            }
         }
      }
   }

   private static class WithTransaction extends DefaultCodeBlock.TransactionHandler {
      private static final Logger LOGGER = Logger.getLogger(DefaultCodeBlock.WithTransaction.class.getName());
      private Transaction existingTx = null;
      private boolean commit = false;

      private WithTransaction() {
      }

      @Override
      public void invokeBefore(CodeBlock codeBlock) {
         this.existingTx = this.getTransaction();
         if (this.existingTx == null) {
            codeBlock.timeout().ifPresent(this::setTransactionTimeout);
            this.begin();
         } else if (codeBlock.timeout().isPresent()) {
            LOGGER.log(Level.WARNING, "Timeout cannot be set for this block, because a transaction has been already started");
         }
      }

      @Override
      public void invokeOnSuccess(CodeBlock codeBlock) {
         this.commit = true;
      }

      @Override
      public void invokeOnFailure(CodeBlock codeBlock, Throwable t) {
      }

      @Override
      public void invokeFinally(CodeBlock codeBlock) {
         if (this.existingTx == null) {
            this.doCommit(this.commit);
         }
      }
   }

   private static class WithoutTransaction extends DefaultCodeBlock.TransactionHandler {
      private Transaction existingTx = null;

      private WithoutTransaction() {
      }

      @Override
      public void invokeBefore(CodeBlock codeBlock) {
         if (this.getTransaction() != null) {
            this.existingTx = this.suspend();
         }
      }

      @Override
      public void invokeOnSuccess(CodeBlock codeBlock) {
      }

      @Override
      public void invokeOnFailure(CodeBlock codeBlock, Throwable t) {
      }

      @Override
      public void invokeFinally(CodeBlock codeBlock) {
         if (this.existingTx != null) {
            this.resume(this.existingTx);
         }
      }
   }
}
