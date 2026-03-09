package com.adventnet.iam.security;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicIntegerArray;

public class Metrics<E extends Enum> {
   private E[] values;
   private AtomicIntegerArray array;

   public Metrics(Class<E> enumClass) {
      this.values = enumClass.getEnumConstants();
      this.reset();
   }

   public void inc(E e) {
      int index = e.ordinal();
      this.array.incrementAndGet(index);
   }

   public void inc(E e, int delta) {
      int index = e.ordinal();
      this.array.getAndAdd(index, delta);
   }

   public void set(E e, int newValue) {
      int index = e.ordinal();
      this.array.set(index, newValue);
   }

   public int getAndSet(E e, int newValue) {
      int index = e.ordinal();
      return this.array.getAndSet(index, newValue);
   }

   public int get(E e) {
      int index = e.ordinal();
      return this.array.get(index);
   }

   public void reset() {
      this.array = new AtomicIntegerArray(this.values.length);
   }

   public Map<E, Integer> getNumbers() {
      Map<E, Integer> map = new TreeMap<>();

      for (E e : this.values) {
         map.put(e, this.get(e));
      }

      return map;
   }
}
