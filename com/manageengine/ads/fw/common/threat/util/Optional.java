package com.manageengine.ads.fw.common.threat.util;

import java.util.NoSuchElementException;
import java.util.Objects;

public final class Optional<T> {
   private static final Optional<?> EMPTY = new Optional();
   private final T value;

   private Optional() {
      this.value = null;
   }

   public static <T> Optional<T> empty() {
      return (Optional<T>)EMPTY;
   }

   private Optional(T value) {
      this.value = Objects.requireNonNull(value);
   }

   public static <T> Optional<T> of(T value) {
      return new Optional<>(value);
   }

   public T get() {
      if (this.value == null) {
         throw new NoSuchElementException("No value present");
      } else {
         return this.value;
      }
   }

   public boolean isPresent() {
      return this.value != null;
   }

   public void ifPresent(Consumer<? super T> consumer) {
      if (this.value != null) {
         consumer.accept(this.value);
      }
   }
}
