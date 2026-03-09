package com.manageengine.ads.fw.db.adapter.oracle;

import com.adventnet.db.adapter.Jdbc20DBAdapter;
import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.ds.query.QueryConstructionException;
import com.zoho.cp.LogicalConnection;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import oracle.sql.BLOB;

public class ADSOracleDBAdapter extends Jdbc20DBAdapter {
   Logger out = Logger.getLogger(ADSOracleDBAdapter.class.getName());

   public ADSOracleDBAdapter() {
      try {
         Field dbTypeField = Jdbc20DBAdapter.class.getDeclaredField("dbType");
         dbTypeField.setAccessible(true);
         dbTypeField.set(this, "oracle");
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   /** @deprecated */
   protected ResultSet getTablesFromDB(DatabaseMetaData metaData) throws SQLException {
      return this.getTablesFromDB(metaData, metaData.getUserName());
   }

   protected ResultSet getTablesFromDB(DatabaseMetaData metaData, String schemaName) throws SQLException {
      return metaData.getTables(null, schemaName, "%", new String[]{"TABLE"});
   }

   protected String getUniqueKeyName(String ukName) {
      return "";
   }

   protected ResultSetAdapter getResultSetAdapter(ResultSet rs) throws SQLException {
      ResultSetAdapter ra = new ADSOracleResultSetAdapter(rs);
      ra.setRangeHandled(true);
      return ra;
   }

   public void dropTable(Statement stmt, String tableName, boolean cascade, List relatedTables) throws SQLException {
      try {
         if (tableName != null) {
            this.execute(stmt, this.sqlGen.getSQLForLock(tableName));
         }

         if (relatedTables != null && !relatedTables.isEmpty()) {
            int relSize = relatedTables.size();

            for (int i = 0; i < relSize; i++) {
               String lockSQL = this.sqlGen.getSQLForLock((String)relatedTables.get(i));

               try {
                  this.execute(stmt, lockSQL);
               } catch (SQLException var9) {
                  this.out.log(Level.FINER, "Table already dropped");
               }
            }
         }

         String dropSQL = this.sqlGen.getSQLForDrop(tableName, cascade);
         this.execute(stmt, dropSQL);
      } catch (QueryConstructionException var10) {
         throw new SQLException(var10.getMessage());
      }
   }

   public void createTable(Statement stmt, String createSQL, List relatedTables) throws SQLException {
      try {
         if (relatedTables != null && !relatedTables.isEmpty()) {
            int relSize = relatedTables.size();

            for (int i = 0; i < relSize; i++) {
               String lockSQL = this.sqlGen.getSQLForLock((String)relatedTables.get(i));
               this.execute(stmt, lockSQL);
            }
         }

         this.execute(stmt, createSQL);
      } catch (QueryConstructionException var7) {
         throw new SQLException(var7.getMessage());
      }
   }

   public void createTable(Statement stmt, TableDefinition tabDefn, String createTableOptions, List relatedTables) throws SQLException {
      super.createTable(stmt, tabDefn, createTableOptions, relatedTables);
   }

   private void createIndexes(Statement stmt, TableDefinition tabDefn) throws SQLException {
      List fkList = tabDefn.getForeignKeyList();
      String tableName = tabDefn.getTableName();
      PrimaryKeyDefinition pkDef = tabDefn.getPrimaryKey();
      if (fkList != null && fkList.size() != 0) {
         int fkSize = fkList.size();

         for (int i = 0; i < fkSize; i++) {
            ForeignKeyDefinition fkDefn = (ForeignKeyDefinition)fkList.get(i);
            List fkColumns = fkDefn.getFkColumns();
            if (!fkColumns.equals(pkDef.getColumnList())) {
               List uniqueKeys = tabDefn.getUniqueKeys();
               if (uniqueKeys != null) {
                  int uqSize = uniqueKeys.size();

                  for (int u = 0; u < uqSize; u++) {
                     UniqueKeyDefinition uqDef = (UniqueKeyDefinition)uniqueKeys.get(u);
                     if (fkColumns.equals(uqDef.getColumns())) {
                     }
                  }
               }

               String fkName = fkDefn.getName();
               String indexName = tableName + "_IDX" + i;
               if (indexName.length() > 30) {
                  indexName = fkName + "_IDX";
               }

               StringBuffer idxBuffer = new StringBuffer();
               idxBuffer.append("CREATE INDEX ").append(indexName).append(" ON ").append(tableName).append(" (");
               List fkCols = fkDefn.getForeignKeyColumns();
               int fkColsSize = fkCols.size();

               for (int j = 0; j < fkColsSize; j++) {
                  ForeignKeyColumnDefinition fkColDefn = (ForeignKeyColumnDefinition)fkCols.get(j);
                  ColumnDefinition colDefn = fkColDefn.getLocalColumnDefinition();
                  String colName = colDefn.getColumnName();
                  if (j != 0) {
                     idxBuffer.append(",");
                  }

                  idxBuffer.append(colName);
               }

               idxBuffer.append(")");

               try {
                  this.execute(stmt, idxBuffer.toString());
               } catch (SQLException var19) {
                  int errCode = var19.getErrorCode();
                  Throwable cause = var19.getCause();
                  if (cause != null && cause instanceof SQLException) {
                     errCode = cause != null ? ((SQLException)cause).getErrorCode() : errCode;
                  }

                  if (errCode != 1408) {
                     throw var19;
                  }

                  this.out.log(Level.FINER, "Index already defined for this column(s)");
               }
            }
         }
      }
   }

   public void setValue(PreparedStatement ps, int columnIndex, int sqlType, Object value) throws SQLException {
      if (sqlType == 2004 && value != null) {
         BLOB newblob = BLOB.createTemporary(((LogicalConnection)ps.getConnection()).getPhysicalConnection(), true, 10);
         BufferedInputStream bis = null;

         try {
            InputStream is = (InputStream)value;
            bis = new BufferedInputStream(is, 2048);
            int bytesRead = 0;
            long offset = 1L;
            byte[] bytes = new byte[2048];

            do {
               bytesRead = bis.read(bytes);
               newblob.putBytes(offset, bytes, bytesRead);
               offset += bytesRead;
            } while (bytesRead == 2048);
         } catch (IOException var23) {
            throw new SQLException(var23.getMessage());
         } finally {
            try {
               if (bis != null) {
                  bis.close();
               }
            } catch (Exception var20) {
               this.out.log(Level.INFO, "Exception has occured while closing the stream :" + var20);
            }
         }

         ps.setObject(columnIndex, newblob);
      } else if (sqlType == 16) {
         if (value == null) {
            ps.setNull(columnIndex, 1);
         } else {
            ps.setString(columnIndex, value.toString().equalsIgnoreCase("false") ? "0" : "1");
         }
      } else if (sqlType == 93 && value != null) {
         try {
            value = new Timestamp(Long.parseLong(value.toString()));
         } catch (NumberFormatException var22) {
            value = Timestamp.valueOf(value.toString());
         }

         SimpleDateFormat sdf = new SimpleDateFormat("dd-MMM-yyyy hh:mm:ss.SSS a");
         ps.setString(columnIndex, sdf.format(value));
      } else if (sqlType == 91 && value != null) {
         try {
            value = new Date(Long.parseLong(value.toString()));
         } catch (NumberFormatException var21) {
            value = Date.valueOf(value.toString());
         }

         SimpleDateFormat sdf = new SimpleDateFormat("dd-MMM-yyyy");
         ps.setString(columnIndex, sdf.format(value));
      } else if ((sqlType == 1 || sqlType == 12) && value != null && value.toString().length() == 0) {
         ps.setObject(columnIndex, "${{empty}}");
      } else {
         super.setValue(ps, columnIndex, sqlType, value);
      }
   }

   public void connectTo(Connection connection, String schemaName) throws SQLException {
      Statement stmt = connection.createStatement();

      try {
         this.execute(stmt, "ALTER SESSION SET CURRENT_SCHEMA=" + schemaName);
      } finally {
         stmt.close();
      }
   }

   public void createDB(Connection connection, String dbName, String userName, String passWord) throws SQLException {
      Statement stmt = connection.createStatement();

      try {
         this.execute(stmt, "CREATE USER " + userName + " IDENTIFIED BY " + passWord);
         this.execute(stmt, "GRANT CONNECT, RESOURCE TO " + userName);
      } finally {
         stmt.close();
      }
   }

   public String getDefaultDB(Connection connection) throws SQLException {
      return connection.getMetaData().getUserName();
   }

   public String getDBName(Connection connection) throws SQLException {
      return connection.getMetaData().getUserName();
   }

   protected int getBatchFailureIndex(BatchUpdateException bue) {
      int[] updateCounts = bue.getUpdateCounts();
      return updateCounts != null ? updateCounts.length : -1;
   }

   protected void dropTableDetailsFK(Connection connection) throws SQLException {
      this.out.log(Level.WARNING, "dropTableDetailsFK is not implemented");
   }

   public void dropAllTables(Connection connection, boolean onlyProductTables) throws SQLException, MetaDataException {
      Statement stmt = null;

      try {
         try {
            stmt = connection.createStatement();
            String deleteSQL = this.sqlGen.getSQLForDelete("DominantTableConfig", null);
            this.execute(stmt, deleteSQL);
         } catch (Exception var12) {
            var12.printStackTrace();
         }

         super.dropAllTables(connection, onlyProductTables);
      } finally {
         try {
            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }
   }

   public boolean isActive(Connection c) {
      Statement s = null;

      boolean e;
      try {
         s = c.createStatement();
         return s.execute("SELECT 1 FROM DUAL");
      } catch (Exception var14) {
         e = false;
      } finally {
         if (s != null) {
            try {
               s.close();
            } catch (Exception var13) {
               var13.printStackTrace();
            }
         }
      }

      return e;
   }

   protected String getErrorCodeTableName() {
      return "OracleErrorCode";
   }

   public Map splitConnectionURL(String databaseURL) {
      Map properties = super.splitConnectionURL(databaseURL);
      if (properties.get("Port") == null) {
         properties.put("Port", new Integer(1521));
      }

      return properties;
   }

   public String getIdentifiersFileName() {
      return "oracle_identifiers.txt";
   }

   public boolean isTablePresentInDB(Connection c, String schemaName, String tableName) throws SQLException {
      return this.isTableExists(c, schemaName, tableName.toUpperCase(Locale.ENGLISH));
   }

   public boolean isTableNotFoundException(SQLException sqle) {
      return false;
   }

   public String getDBSpecificSQLModifierName() throws Exception {
      return ADSOracleSQLModifier.class.getName();
   }

   public boolean validateVersion(Connection c) {
      return true;
   }
}
