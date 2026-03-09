package com.zoho.waf.util.stats;

import com.zoho.waf.util.wrapper.MutableInteger;
import java.util.concurrent.atomic.AtomicInteger;

public interface IntWrapper {
   void add(int var1);

   int get();

   void reset();

   static IntWrapper[] getWrapper(boolean atomic, int size) {
      IntWrapper[] wrapper = new IntWrapper[size];
      if (atomic) {
         for (int i = 0; i < size; i++) {
            wrapper[i] = new IntWrapper.AtomicIntWrapper();
         }
      } else {
         for (int i = 0; i < size; i++) {
            wrapper[i] = new IntWrapper.MutableIntWrapper();
         }
      }

      return wrapper;
   }

   public static class AtomicIntWrapper implements IntWrapper {
      private AtomicInteger count = new AtomicInteger();

      @Override
      public void add(int count) {
         this.count.addAndGet(count);
      }

      @Override
      public int get() {
         return this.count.get();
      }

      @Override
      public void reset() {
         this.count.set(0);
      }
   }

   public static class MutableIntWrapper implements IntWrapper {
      private MutableInteger count = new MutableInteger();

      @Override
      public void add(int count) {
         this.count.add(count);
      }

      @Override
      public int get() {
         return this.count.intValue();
      }

      @Override
      public void reset() {
         this.count.setValue(0);
      }
   }
}
