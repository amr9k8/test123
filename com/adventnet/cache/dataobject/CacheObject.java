package com.adventnet.cache.dataobject;

import java.io.Serializable;

public class CacheObject implements Serializable {
   private Object sourceDetails = null;
   private Object value = null;

   public CacheObject(Object sourceDetails, Object value) {
      this.sourceDetails = sourceDetails;
      this.value = value;
   }

   public Object getSourceDetails() {
      return this.sourceDetails;
   }

   public void setSourceDetails(Object sourceDetails) {
      this.sourceDetails = sourceDetails;
   }

   public Object getValue() {
      return this.value;
   }

   public void setValue(Object value) {
      this.value = value;
   }
}
