package com.zoho.toolkit.commons;

import java.util.Iterator;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.NonNull;

public interface CloseableIterator<E> extends Iterator<E>, AutoCloseable {
   @Override
   void close();

   default Spliterator<E> spliterator() {
      return Spliterators.spliteratorUnknownSize(this, 0);
   }

   default Stream<E> stream() {
      return StreamSupport.stream(this.spliterator(), false).onClose(this::close);
   }

   default <T> CloseableIterator<T> map(@NonNull final Function<E, T> function) {
      Objects.requireNonNull(function, "function is marked non-null but is null");
      return new CloseableIterator<T>() {
         @Override
         public void close() {
            CloseableIterator.this.close();
         }

         @Override
         public boolean hasNext() {
            return CloseableIterator.this.hasNext();
         }

         @Override
         public T next() {
            return function.apply((E)CloseableIterator.this.next());
         }

         @Override
         public void remove() {
            CloseableIterator.this.remove();
         }
      };
   }

   static <E> CloseableIterator<E> of(@NonNull final Iterator<E> iterator, @NonNull final Runnable onClose) {
      Objects.requireNonNull(iterator, "iterator is marked non-null but is null");
      Objects.requireNonNull(onClose, "onClose is marked non-null but is null");
      return new CloseableIterator<E>() {
         @Override
         public void close() {
            onClose.run();
         }

         @Override
         public boolean hasNext() {
            return iterator.hasNext();
         }

         @Override
         public E next() {
            return iterator.next();
         }

         @Override
         public void remove() {
            iterator.remove();
         }

         @Override
         public void forEachRemaining(Consumer<? super E> action) {
            iterator.forEachRemaining(action);
         }
      };
   }
}
