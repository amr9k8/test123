package com.zoho.waf.util.containers;

import com.google.common.base.Objects;
import com.zoho.waf.util.HashCodeUtil;

public class Tuple<T1, T2> {
   public final T1 t1;
   public final T2 t2;

   public Tuple(T1 t1, T2 t2) {
      this.t1 = t1;
      this.t2 = t2;
   }

   public T1 t1() {
      return this.t1;
   }

   public T2 t2() {
      return this.t2;
   }

   @Override
   public String toString() {
      return this.t1 + " : " + this.t2;
   }

   public static <T1, T2> Tuple<T1, T2> newTuple(T1 t1, T2 t2) {
      return new Tuple<>(t1, t2);
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      } else if (o != null && this.getClass() == o.getClass()) {
         Tuple<?, ?> tuple = (Tuple<?, ?>)o;
         return Objects.equal(this.t1, tuple.t1) && Objects.equal(this.t2, tuple.t2);
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hashCode(this.t1, this.t2);
   }
}
