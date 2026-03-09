package com.adventnet.db.persistence.metadata;

public class MetaDataChangeEvent {
   private Object object = null;
   private int operationType = 0;

   public MetaDataChangeEvent(Object object, int operationType) {
      this.object = object;
      this.operationType = operationType;
   }

   public Object getObject() {
      return this.object;
   }

   public int getOperationType() {
      return this.operationType;
   }

   @Override
   public String toString() {
      StringBuilder b = new StringBuilder();
      b.append("\noperation-type : " + this.operationType);
      b.append("\nObject : " + this.object);
      return b.toString();
   }
}
