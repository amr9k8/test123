package com.zoho.waf.util.containers;

import com.zoho.waf.util.HashCodeUtil;
import java.util.Objects;

public class Triplet<T1, T2, T3> extends Tuple<T1, T2> {
   public final T3 t3;

   public Triplet(T1 t1, T2 t2, T3 t3) {
      super(t1, t2);
      this.t3 = t3;
   }

   public T3 t3() {
      return this.t3;
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      } else if (o == null || this.getClass() != o.getClass()) {
         return false;
      } else if (!super.equals(o)) {
         return false;
      } else {
         Triplet<?, ?, ?> triplet = (Triplet<?, ?, ?>)o;
         return Objects.equals(this.t3, triplet.t3);
      }
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hashCode(super.hashCode(), this.t3);
   }

   @Override
   public String toString() {
      return this.t1 + " : " + this.t2 + " : " + this.t3;
   }
}
