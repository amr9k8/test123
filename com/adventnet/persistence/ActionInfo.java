package com.adventnet.persistence;

import com.adventnet.ds.query.Criteria;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;

public class ActionInfo implements Serializable, Cloneable {
   private static final long serialVersionUID = -7801659079333907751L;
   public static final int INSERT = 1;
   public static final int UPDATE = 2;
   public static final int DELETE = 3;
   public static final int ON_DELETE_CASCADE = 4;
   private int operation;
   private Row value;
   private Criteria condition;
   private int cause = -1;

   public ActionInfo(int operation, Row value) {
      this(operation, value, null);
   }

   public ActionInfo(int operation, Row value, Criteria condition) {
      this.setOperation(operation);
      this.setValue(value);
      this.setCondition(condition);
   }

   public ActionInfo(int operation, Row value, Criteria condition, int cause) {
      this.setOperation(operation);
      this.setValue(value);
      this.setCondition(condition);
      this.setCause(cause);
   }

   public int getOperation() {
      return this.operation;
   }

   void setOperation(int v) {
      this.operation = v;
   }

   public Row getValue() {
      return this.value;
   }

   void setValue(Row v) {
      this.value = v;
   }

   public Criteria getCondition() {
      return this.condition;
   }

   public void setCondition(Criteria v) {
      this.condition = v;
   }

   public int getCause() {
      return this.cause;
   }

   public void setCause(int v) {
      this.cause = v;
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      String oper = this.getOperationStr(this.operation);
      buff.append("<").append(oper);
      if (this.condition != null) {
         buff.append(" CRITERIA= \"").append(this.condition).append("\" ");
      }

      if (this.cause != -1) {
         buff.append(" CAUSE= \"").append(this.cause).append("\" ");
      }

      buff.append(">");
      buff.append(this.value.getPKValues());
      buff.append("</").append(oper).append(">");
      return buff.toString();
   }

   @Override
   public Object clone() {
      return this.doClone(true);
   }

   public Object doClone(boolean isRowValue) {
      ActionInfo info = null;

      try {
         info = (ActionInfo)super.clone();
         info.operation = this.operation;
         info.value = this.value == null ? null : (Row)this.value.doClone(isRowValue);
         info.condition = this.condition == null ? null : (Criteria)this.condition.clone();
      } catch (CloneNotSupportedException var4) {
      }

      return info;
   }

   private String getOperationStr(int oper) {
      String retStr;
      switch (oper) {
         case 1:
            retStr = "INSERT";
            break;
         case 2:
            retStr = "UPDATE";
            break;
         case 3:
            retStr = "DELETE";
            break;
         case 4:
            retStr = "ON_DELETE_CASCADE";
            break;
         default:
            retStr = "Unknown Operation";
      }

      return retStr;
   }

   @Override
   public boolean equals(Object obj) {
      if (!(obj instanceof ActionInfo)) {
         return false;
      } else {
         ActionInfo action = (ActionInfo)obj;
         return this.operation == action.getOperation() ? this.value.equals(action.getValue()) : false;
      }
   }

   @Override
   public int hashCode() {
      return this.operation + this.value.hashCode();
   }

   private void writeObject(ObjectOutputStream out) throws IOException {
      out.defaultWriteObject();
      out.writeInt(this.operation);
      out.writeObject(this.value);
      out.writeInt(this.cause);
      out.writeObject(this.condition);
   }

   private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
      in.defaultReadObject();
      this.operation = in.readInt();
      this.value = (Row)in.readObject();
      this.cause = in.readInt();
      this.condition = (Criteria)in.readObject();
   }
}
