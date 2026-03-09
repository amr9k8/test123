package com.zoho.waf.agent;

public class ThreadLocalContext implements WAFContext {
   ThreadLocal<Transaction> threadLocal = new ThreadLocal<>();

   @Override
   public void set(Transaction t) {
      this.threadLocal.set(t);
   }

   @Override
   public Transaction get() {
      return this.threadLocal.get();
   }

   @Override
   public void clear() {
      Transaction t = this.get();
      if (t != null) {
         t.completed();
      }

      this.threadLocal.remove();
   }
}
