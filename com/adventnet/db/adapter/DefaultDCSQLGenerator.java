package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultDCSQLGenerator implements DCSQLGenerator {
   private static final Logger LOGGER = Logger.getLogger(DefaultDCSQLGenerator.class.getName());
   protected SQLGenerator sqlGenerator = null;

   @Override
   public void getColumnsBufferForInsert(String tableName, Map<Column, Object> values, StringBuilder buffer) throws QueryConstructionException {
      Set dyKeys = values.keySet();
      Iterator itr = dyKeys.iterator();

      while (itr.hasNext()) {
         Column column = (Column)itr.next();
         Object value = values.get(column);
         String columnName = this.getDCSpecificColumnName(column.getColumnName());
         buffer.append(columnName);
         if (itr.hasNext()) {
            buffer.append(",");
         }
      }
   }

   @Override
   public List<String> getDCColumnNames(Map<Column, Object> values) throws QueryConstructionException {
      List<String> columnNames = new ArrayList<>(values.size());
      int i = 0;

      for (Column column : values.keySet()) {
         Object value = values.get(column);
         columnNames.add(column.getColumnName());
      }

      return columnNames;
   }

   @Override
   public void getValueBufferForInsert(String tableName, Map<Column, Object> values, StringBuilder valueBuffer) throws QueryConstructionException {
      Set dyKeys = values.keySet();
      Iterator itr = dyKeys.iterator();

      while (itr.hasNext()) {
         Column column = (Column)itr.next();
         Object value = values.get(column);
         if (value == QueryConstants.PREPARED_STMT_CONST) {
            valueBuffer.append(this.sqlGenerator.getDBSpecificEncryptionString(column, "?"));
         } else {
            int type = column.getType();
            if (this.isNumeric(type)) {
               if (!this.isNumeric(value)) {
                  throw new QueryConstructionException("Column Type and value doesn't match");
               }

               valueBuffer.append(value.toString());
            } else {
               valueBuffer.append("'");
               valueBuffer.append(value.toString());
               valueBuffer.append("'");
            }
         }

         if (itr.hasNext()) {
            valueBuffer.append(",");
         }
      }
   }

   @Override
   public String getDCSpecificColumnName(String columnName) {
      return this.sqlGenerator.getDBSpecificColumnName(columnName);
   }

   @Override
   public String getDCSpecificColumnName(String tableName, String columnName) {
      return this.getDCSpecificColumnName(columnName);
   }

   @Override
   public String getSQLForCast(String columnString, Column column) {
      return columnString;
   }

   @Override
   public String getDCDataType(String columnName) {
      throw new UnsupportedOperationException("Not supported for defaultdc");
   }

   @Override
   public int getDCSQLType(String columnName) {
      throw new UnsupportedOperationException("Not supported for defaultdc");
   }

   @Override
   public Map getModifiedValueForUpdate(String tableName, Map<Column, Object> dyValues) throws MetaDataException {
      return dyValues;
   }

   @Override
   public boolean isUniqueKeySupported() {
      return true;
   }

   @Override
   public void initSQLGenerator(SQLGenerator sqlGenerator) {
      if (this.sqlGenerator == null) {
         this.sqlGenerator = sqlGenerator;
      } else {
         LOGGER.log(Level.WARNING, "SQLGenerator has already been initialized. Existing value :: {0}", this.sqlGenerator);
      }
   }

   protected boolean isNumeric(Object value) {
      return value instanceof Number;
   }

   protected boolean isNumeric(int type) {
      return type == 12 ? false : type == 4 || type == -5 || type == 6 || type == 8 || type == 2 || type == 3 || type == -6;
   }

   @Override
   public String getSQLForArchiveTableCheckConstraint(String invisibleTable, List<ColumnDefinition> colDefs) {
      throw new UnsupportedOperationException("DefaultDCSQLGenerator: Check constraint sql for archive table not supported.");
   }
}
