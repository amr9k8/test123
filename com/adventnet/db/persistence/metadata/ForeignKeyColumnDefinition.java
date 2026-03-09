package com.adventnet.db.persistence.metadata;

import java.io.Serializable;
import org.json.JSONException;
import org.json.JSONObject;

public class ForeignKeyColumnDefinition implements Serializable, Cloneable {
   private static final long serialVersionUID = 1177248734327750840L;
   private ColumnDefinition localColumnDefinition;
   private ColumnDefinition referencedColumnDefinition;

   public ColumnDefinition getLocalColumnDefinition() {
      return this.localColumnDefinition;
   }

   public void setLocalColumnDefinition(ColumnDefinition localColumnDefinition) {
      this.localColumnDefinition = localColumnDefinition;
   }

   public ColumnDefinition getReferencedColumnDefinition() {
      return this.referencedColumnDefinition;
   }

   public void setReferencedColumnDefinition(ColumnDefinition referencedColumnDefinition) {
      this.referencedColumnDefinition = referencedColumnDefinition;
      this.localColumnDefinition.setParentColumn(referencedColumnDefinition);
      this.referencedColumnDefinition.setChildColumn(this.localColumnDefinition);
      ColumnDefinition rootCol = referencedColumnDefinition;
      ColumnDefinition refRoot = referencedColumnDefinition.getRootColumn();
      if (refRoot != null) {
         rootCol = refRoot;
      }

      this.localColumnDefinition.setRootColumn(rootCol);
   }

   @Override
   public String toString() {
      StringBuffer buffer = new StringBuffer("<\n\t\t\t\t<Foreign-Key-Column-Definition>");
      buffer.append("\n\t\t\t\t\t<local-column-name>").append(this.localColumnDefinition.getColumnName()).append("</local-column-name>");
      buffer.append("\n\t\t\t\t\t<referenced-column-name>").append(this.referencedColumnDefinition.getColumnName()).append("</referenced-column-name>");
      buffer.append("\n\t\t\t\t</Foreign-Key-Column-Definition>");
      return buffer.toString();
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      ForeignKeyColumnDefinition copy = (ForeignKeyColumnDefinition)super.clone();
      copy.localColumnDefinition = (ColumnDefinition)this.localColumnDefinition.clone();
      copy.referencedColumnDefinition = (ColumnDefinition)this.referencedColumnDefinition.clone();
      return copy;
   }

   private boolean isEquals(Object o1, Object o2) {
      return o1 == null ? o2 == null : o1.equals(o2);
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      } else {
         if (o instanceof ForeignKeyColumnDefinition) {
            ForeignKeyColumnDefinition fkColDef = (ForeignKeyColumnDefinition)o;
            if (this.isEquals(fkColDef.localColumnDefinition, this.localColumnDefinition)
               && this.isEquals(fkColDef.referencedColumnDefinition, this.referencedColumnDefinition)) {
               return true;
            }
         }

         return false;
      }
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("localcolumnname", this.localColumnDefinition.getColumnName());
      jsonObject.put("referencedcolumnname", this.referencedColumnDefinition.getColumnName());
      return jsonObject;
   }
}
