package com.adventnet.mfw.bean;

import com.zoho.mickey.api.CodeBlock;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;

public class BeanProxy implements InvocationHandler {
   private Object obj;
   private int txType;
   private Object dist;

   public BeanProxy() {
   }

   @Deprecated
   public BeanProxy(Object obj, int txType) {
      this.obj = obj;
      this.txType = txType;
   }

   public void setParams(Object obj, int txType, Object dist, int operation) throws Exception {
      this.obj = obj;
      this.txType = txType;
      this.dist = dist;
   }

   @Override
   public Object invoke(Object proxy, Method m, Object[] args) throws Throwable {
      CodeBlock cd;
      if (this.dist instanceof CodeBlock) {
         cd = (CodeBlock)this.dist;
         if (!cd.isTransactionSet()) {
            cd = cd.transactionType(this.txType);
         }
      } else {
         cd = CodeBlock.newBlock().transactionType(this.txType);
      }

      return cd.execute(() -> {
         try {
            return m.invoke(this.obj, args);
         } catch (Exception var4x) {
            throw var4x.getCause();
         }
      });
   }
}
