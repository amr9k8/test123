package com.zoho.waf.util.function;

import java.util.Objects;

public interface Predicate {
   static <T> java.util.function.Predicate<T> not(java.util.function.Predicate<? super T> target) {
      Objects.requireNonNull(target);
      return (java.util.function.Predicate<T>)target.negate();
   }
}
