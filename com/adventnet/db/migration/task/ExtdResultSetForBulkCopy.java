package com.adventnet.db.migration.task;

import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.adapter.TypeTransformer;
import com.adventnet.db.adapter.mssql.MssqlResultSetAdapter;
import com.adventnet.db.adapter.mssql.MssqlSQLGenerator;
import com.adventnet.db.adapter.mysql.MysqlResultSetAdapter;
import com.adventnet.db.adapter.postgres.PostgresResultSetAdapter;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.zoho.mickey.api.DataTypeUtil;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.function.IntFunction;

class ExtdResultSetForBulkCopy {
   public static ResultSet of(ResultSet rs, TableDefinition tableDef) throws SQLException {
      return of(rs, tableDef, null);
   }

   public static ResultSet of(ResultSet rs, List<String> destDataTypes) throws SQLException {
      return of(rs, null, destDataTypes);
   }

   private static ResultSet of(ResultSet rs, TableDefinition tableDefinition, List<String> destDataTypes) throws SQLException {
      boolean isCharTreatedAsNChar = ((MssqlSQLGenerator)DBMigrationUtil.getDestDBAdapter().getSQLGenerator()).isCharTreatedAsNChar();
      IntFunction<String> dataTypeFunction = column -> {
         if (tableDefinition != null) {
            ColumnDefinition cd = (ColumnDefinition)tableDefinition.getColumnList().get(column - 1);
            String dataType = cd.getDataType();
            return DataTypeUtil.isEDT(dataType) ? DataTypeManager.getDataTypeDefinition(dataType).getBaseType() : dataType;
         } else {
            return destDataTypes.get(column - 1);
         }
      };
      if (DBMigrationUtil.getSrcDBType() == DBMigrationUtil.DBType.POSTGRES) {
         TypeTransformer transformer = (orginalType, alteredType, column, rsmd) -> {
            if (orginalType != 1111) {
               if (orginalType == -2) {
                  return -3;
               } else {
                  return orginalType != 91 && orginalType != 92 ? orginalType : 93;
               }
            } else {
               String dataType = dataTypeFunction.apply(column);
               return !dataType.equals("NCHAR") && !dataType.equalsIgnoreCase("nvarchar") && (!dataType.equals("CHAR") || !isCharTreatedAsNChar) ? 12 : -9;
            }
         };
         return new PostgresResultSetAdapter(rs, transformer);
      } else if (DBMigrationUtil.getSrcDBType() == DBMigrationUtil.DBType.MYSQL) {
         TypeTransformer transformer = (orginalType, alteredType, columnPos, rsmd) -> {
            if (orginalType != 12) {
               if (orginalType == -1) {
                  String dataType = dataTypeFunction.apply(columnPos);
                  return dataType.equals("SCHAR") ? -4 : -1;
               } else {
                  return orginalType != 91 && orginalType != 92 ? orginalType : 93;
               }
            } else {
               String dataType = dataTypeFunction.apply(columnPos);
               return !dataType.equals("NCHAR") && !dataType.equalsIgnoreCase("nvarchar") && (!dataType.equals("CHAR") || !isCharTreatedAsNChar) ? 12 : -9;
            }
         };
         return new MysqlResultSetAdapter(rs, transformer);
      } else if (DBMigrationUtil.getSrcDBType() == DBMigrationUtil.DBType.MSSQL) {
         TypeTransformer transformer = (orginalType, alteredType, columnPos, rsmd) -> {
            return orginalType == -151 ? 93 : orginalType;
         };
         return new MssqlResultSetAdapter(rs, transformer);
      } else {
         return new ResultSetAdapter(rs);
      }
   }
}
