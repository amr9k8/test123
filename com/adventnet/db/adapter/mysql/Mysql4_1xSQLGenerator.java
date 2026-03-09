package com.adventnet.db.adapter.mysql;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.ds.query.QueryConstructionException;

public class Mysql4_1xSQLGenerator extends MysqlSQLGenerator {
   @Override
   protected String processColumnDefn(ColumnDefinition colDefn) throws QueryConstructionException {
      StringBuilder colBuffer = new StringBuilder(60);
      String columnName = this.getDBSpecificColumnName(colDefn.getColumnName());
      String dataType = colDefn.getDataType();
      Object defaultVal = colDefn.getDefaultValue();
      boolean nullable = colDefn.isNullable();
      colBuffer.append(columnName);
      colBuffer.append(" ");
      colBuffer.append(this.getDBDataType(colDefn));
      if (colDefn.getDataType().equals("SCHAR")) {
         colBuffer.append(" CHARACTER SET LATIN1");
      }

      if (defaultVal != null) {
         colBuffer.append(" DEFAULT " + this.getDefaultValue(dataType, defaultVal, colDefn));
      }

      if (!nullable) {
         colBuffer.append(" NOT NULL");
      }

      return colBuffer.toString();
   }
}
