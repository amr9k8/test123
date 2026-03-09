package com.adventnet.ds.query;

import com.adventnet.ds.query.util.QueryUtil;
import java.io.Serializable;

/** @deprecated */
public class MetaColumn extends Column implements Serializable, Cloneable {
   private static final long serialVersionUID = 4187190641488064119L;

   public MetaColumn(String tableName, String columnName, int columnIndex, String type) {
      super(tableName, columnName);
      super.setColumnIndex(columnIndex);
      super.setType(QueryUtil.getJavaSQLType(type));
   }

   @Override
   public void setTableAlias(String tableAlias) {
      throw new UnsupportedOperationException(
         "Table Name cannot be changed for this data-dictionary column " + this.getTableAlias() + "." + this.getColumnName()
      );
   }

   @Override
   public void setColumnIndex(int columnIndex) {
      throw new UnsupportedOperationException(
         "Column Index cannot be changed for this data-dictionary column " + this.getTableAlias() + "." + this.getColumnName()
      );
   }

   @Override
   public void setColumnName(String columnName) {
      throw new UnsupportedOperationException(
         "Column Name cannot be changed for this data-dictionary column " + this.getTableAlias() + "." + this.getColumnName()
      );
   }

   @Override
   public void setColumnAlias(String columnAlias) {
      throw new UnsupportedOperationException(
         "Column Alias cannot be changed for this data-dictionary column " + this.getTableAlias() + "." + this.getColumnName()
      );
   }
}
