package com.zoho.waf.util;

import com.google.common.base.Preconditions;
import java.util.AbstractList;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.ListIterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import org.json.JSONArray;

public class Iterators {
   public static <E> Iterator<E> forJSONArray(final JSONArray jsonArray) {
      Objects.requireNonNull(jsonArray);
      return new Iterators.AbstractIndexedListIterator<E>(jsonArray.length()) {
         @Override
         protected E get(int index) {
            return (E)jsonArray.get(index);
         }
      };
   }

   public static <T> Iterators.UnmodifiableIterator<T> forEnumeration(final Enumeration<T> enumeration) {
      return new Iterators.UnmodifiableIterator<T>() {
         @Override
         public boolean hasNext() {
            return enumeration.hasMoreElements();
         }

         @Override
         public T next() {
            return enumeration.nextElement();
         }
      };
   }

   public static Iterable<Object> iterable(final Object first, final Object[] rest) {
      return new AbstractList<Object>() {
         @Override
         public int size() {
            return rest.length + 1;
         }

         @Override
         public Object get(int index) {
            switch (index) {
               case 0:
                  return first;
               default:
                  return rest[index - 1];
            }
         }
      };
   }

   public static Iterable<Object> iterable(final Object first, final Object second, final Object[] rest, final Object last) {
      return new AbstractList<Object>() {
         @Override
         public int size() {
            return rest.length + 3;
         }

         @Override
         public Object get(int index) {
            switch (index) {
               case 0:
                  return first;
               case 1:
                  return second;
               default:
                  return index > rest.length + 1 ? last : rest[index - 2];
            }
         }
      };
   }

   public static Iterable<Object> iterable(final Object[] values, final Object second, final Object rest) {
      return new AbstractList<Object>() {
         @Override
         public int size() {
            return values.length + 2;
         }

         @Override
         public Object get(int index) {
            if (index < values.length) {
               return values[index];
            } else {
               int index2 = index - values.length;
               switch (index2) {
                  case 0:
                     return second;
                  case 1:
                     return rest;
                  default:
                     return values[index];
               }
            }
         }
      };
   }

   public static Iterable<Object> iterable(final Object first, final Object second, final Object[] rest) {
      return new AbstractList<Object>() {
         @Override
         public int size() {
            return rest.length + 2;
         }

         @Override
         public Object get(int index) {
            switch (index) {
               case 0:
                  return first;
               case 1:
                  return second;
               default:
                  return rest[index - 2];
            }
         }
      };
   }

   abstract static class AbstractIndexedListIterator<E> extends Iterators.UnmodifiableListIterator<E> {
      private final int size;
      private int position;

      protected abstract E get(int var1);

      protected AbstractIndexedListIterator(int size) {
         this(size, 0);
      }

      protected AbstractIndexedListIterator(int size, int position) {
         Preconditions.checkPositionIndex(position, size);
         this.size = size;
         this.position = position;
      }

      @Override
      public final boolean hasNext() {
         return this.position < this.size;
      }

      @Override
      public final E next() {
         if (!this.hasNext()) {
            throw new NoSuchElementException();
         } else {
            return this.get(this.position++);
         }
      }

      @Override
      public final int nextIndex() {
         return this.position;
      }

      @Override
      public final boolean hasPrevious() {
         return this.position > 0;
      }

      @Override
      public final E previous() {
         if (!this.hasPrevious()) {
            throw new NoSuchElementException();
         } else {
            return this.get(--this.position);
         }
      }

      @Override
      public final int previousIndex() {
         return this.position - 1;
      }
   }

   abstract static class UnmodifiableIterator<E> implements Iterator<E> {
      @Override
      public final void remove() {
         throw new UnsupportedOperationException();
      }
   }

   abstract static class UnmodifiableListIterator<E> extends Iterators.UnmodifiableIterator<E> implements ListIterator<E> {
      @Override
      public final void add(E e) {
         throw new UnsupportedOperationException();
      }

      @Override
      public final void set(E e) {
         throw new UnsupportedOperationException();
      }
   }
}
