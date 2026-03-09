package com.zoho.waf.util.function;

import java.util.Iterator;
import java.util.NoSuchElementException;

public class CheckedMappingIterator<T, R, E extends Exception> {
   private final Iterator<T> inputIterator;
   private FunctionWithException<T, R, E> mappingFunction;

   public CheckedMappingIterator(Iterator<T> originalIterator, FunctionWithException<T, R, E> mappingFunction) {
      this.inputIterator = originalIterator;
      this.mappingFunction = mappingFunction;
   }

   public boolean hasNext() {
      return this.inputIterator.hasNext();
   }

   public R next() throws E {
      if (!this.hasNext()) {
         throw new NoSuchElementException();
      } else {
         T nextItem = this.inputIterator.next();
         return this.mappingFunction.apply(nextItem);
      }
   }
}
