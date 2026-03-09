package com.zoho.mickey.api;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Supplier;

public interface CodeBlock {
   default CodeBlock maxTimeout() {
      return this.timeout(Integer.MAX_VALUE);
   }

   CodeBlock timeout(int var1);

   OptionalInt timeout();

   List<Supplier<CodeBlock.Handler>> handlers();

   default CodeBlock withTransaction() {
      return this.transactionType(CodeBlock.TransactionType.REQUIRES);
   }

   default CodeBlock withNewTransaction() {
      return this.transactionType(CodeBlock.TransactionType.REQUIRES_NEW);
   }

   default CodeBlock withoutTransaction() {
      return this.transactionType(CodeBlock.TransactionType.NO_SUPPORT);
   }

   default CodeBlock withIgnoreTransaction() {
      return this.transactionType(CodeBlock.TransactionType.SUPPORTS);
   }

   default CodeBlock transactionType(int transactionType) {
      return this.transactionType(CodeBlock.TransactionType.valueOf(transactionType));
   }

   CodeBlock transactionType(CodeBlock.TransactionType var1);

   CodeBlock.TransactionType transactionType();

   boolean isTransactionSet();

   CodeBlock dataSourceName(String var1);

   String dataSourceName();

   default CodeBlock addHandler(Supplier<CodeBlock.Handler> handler) {
      return this.addHandlers(Collections.singletonList(handler));
   }

   default CodeBlock addHandlers(Supplier<CodeBlock.Handler>... handlers) {
      return this.addHandlers(Arrays.asList(handlers));
   }

   CodeBlock addHandlers(List<Supplier<CodeBlock.Handler>> var1);

   default <T extends Throwable> void execute(FailableRunnable<T> codeBlock) throws T {
      FailableCallable<Void, T> newCodeBlock = () -> {
         codeBlock.run();
         return null;
      };
      this.execute(newCodeBlock);
   }

   <R, T extends Throwable> R execute(FailableCallable<R, T> var1) throws T;

   static CodeBlock newBlock() {
      return DefaultCodeBlock.NEW_CODE_BLOCK;
   }

   public interface Handler {
      CodeBlock.Handler NO_OP_HANDLER = new CodeBlock.Handler() {
         @Override
         public void invokeBefore(CodeBlock codeBlock) {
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
      };
      Supplier<CodeBlock.Handler> NO_OP_HANDLER_SUPPLIER = () -> {
         return NO_OP_HANDLER;
      };

      void invokeBefore(CodeBlock var1);

      void invokeOnSuccess(CodeBlock var1);

      void invokeOnFailure(CodeBlock var1, Throwable var2);

      void invokeFinally(CodeBlock var1);
   }

   public static enum TransactionType {
      REQUIRES(1),
      REQUIRES_NEW(2),
      SUPPORTS(3),
      NO_SUPPORT(4);

      private final int type;

      public static CodeBlock.TransactionType valueOf(int transactionType) {
         if (transactionType == REQUIRES.type) {
            return REQUIRES;
         } else if (transactionType == REQUIRES_NEW.type) {
            return REQUIRES_NEW;
         } else {
            return transactionType == NO_SUPPORT.type ? NO_SUPPORT : SUPPORTS;
         }
      }

      private TransactionType(int type) {
         this.type = type;
      }

      public int type() {
         return this.type;
      }
   }
}
