package com.adventnet.db.persistence.metadata;

public class MetaDataPreChangeEvent {
   private Object object = null;
   private int operationType = 0;

   public MetaDataPreChangeEvent(Object object, int operationType) {
      this.object = object;
      this.operationType = operationType;
   }

   public Object getObject() {
      return this.object;
   }

   public int getOperationType() {
      return this.operationType;
   }
}
