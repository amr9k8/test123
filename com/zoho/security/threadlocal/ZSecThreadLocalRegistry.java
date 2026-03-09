package com.zoho.security.threadlocal;

import java.util.HashSet;
import java.util.Set;

public class ZSecThreadLocalRegistry {
   private static ThreadLocal<Set<ThreadLocal<?>>> threadLocalSet = ThreadLocal.withInitial(HashSet::new);

   public static void registerThreadLocal(ThreadLocal<?> t) {
      threadLocalSet.get().add(t);
   }

   public static void resetThreadLocals() {
      Set<ThreadLocal<?>> threadLocals = threadLocalSet.get();

      for (ThreadLocal<?> threadLocal : threadLocals) {
         threadLocal.remove();
      }

      threadLocals.clear();
      threadLocalSet.remove();
   }
}
