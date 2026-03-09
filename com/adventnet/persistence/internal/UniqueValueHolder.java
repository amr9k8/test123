package com.adventnet.persistence.internal;

import java.io.Serializable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UniqueValueHolder implements Serializable, Cloneable, Comparable {
   private static final long serialVersionUID = -5791770358146344773L;
   private static final Logger OUT = Logger.getLogger(UniqueValueHolder.class.getName());
   Object value;
   String generatorName;
   boolean generated;
   String tableName;

   public Object getValue() {
      return this.value;
   }

   public void setValue(Object v) {
      this.value = v;
   }

   public String getGeneratorName() {
      return this.generatorName;
   }

   public void setGeneratorName(String genName) {
      this.generatorName = genName;
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      if (this.value != null) {
         buff.append("[").append(this.value).append("]UVH@").append(super.hashCode());
      } else {
         buff.append("UVH@").append(super.hashCode());
      }

      return buff.toString();
   }

   public boolean isGenerated() {
      return this.generated;
   }

   public void setGenerated(boolean flag) {
      this.generated = flag;
   }

   public String getTableName() {
      return this.tableName;
   }

   public void setTableName(String name) {
      this.tableName = name;
   }

   @Override
   public Object clone() {
      Object newUvh = null;

      try {
         newUvh = super.clone();
      } catch (CloneNotSupportedException var3) {
         OUT.log(Level.FINE, "Exception {0} occured while cloning UniqueValueHolder {1}", new Object[]{var3.getMessage(), this});
      }

      return newUvh;
   }

   @Override
   public int compareTo(Object o) {
      return o instanceof UniqueValueHolder && o.equals(this) ? 0 : -1;
   }
}
