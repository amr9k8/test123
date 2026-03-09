package com.zoho.waf.util.function;

@FunctionalInterface
public interface CheckedBiConsumer<T, U, X extends Throwable> {
   void accept(T var1, U var2) throws X;

   static <T, U, X extends Throwable> CheckedBiConsumer<T, U, X> NULL() {
      return (t, u) -> {
      };
   }
}
