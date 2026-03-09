package com.adventnet.cp;

import com.adventnet.persistence.PersistenceInitializer;
import java.sql.Array;
import java.sql.Blob;
import java.sql.CallableStatement;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.NClob;
import java.sql.PreparedStatement;
import java.sql.SQLClientInfoException;
import java.sql.SQLException;
import java.sql.SQLWarning;
import java.sql.SQLXML;
import java.sql.Savepoint;
import java.sql.Statement;
import java.sql.Struct;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WrappedConnection implements Connection {
   static Logger OUT = Logger.getLogger(WrappedConnection.class.getName());
   private int i;
   private Connection[] dbConnections = new Connection[3];

   public WrappedConnection() {
      this.i = 0;

      for (int i = 0; i < 3; i++) {
         this.dbConnections[i] = null;
      }
   }

   public void addConnection(Connection conn) {
      this.dbConnections[this.i++] = conn;
   }

   public Connection getConnection(int i) {
      return this.dbConnections[i];
   }

   private Connection getReadConnection() {
      Integer readDBIndex = ClientFilter.getThreadLocalDB();
      return readDBIndex != null && MultiDSUtil.isMultiDataSourceEnabled() ? this.dbConnections[readDBIndex] : this.dbConnections[0];
   }

   private Connection getDefaultConnection() {
      return this.dbConnections[0];
   }

   @Override
   public Statement createStatement() {
      Statement stmt = new WrappedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedStatement)stmt).addStatement(this.dbConnections[i].createStatement());
               }
            }
         } else {
            ((WrappedStatement)stmt).addStatement(this.getDefaultConnection().createStatement());
         }
      } catch (SQLException var3) {
         OUT.log(Level.SEVERE, "Problem while creating a statement");
         var3.printStackTrace();
      }

      return stmt;
   }

   @Override
   public <T> T unwrap(Class<T> iface) throws SQLException {
      return this.getReadConnection().unwrap(iface);
   }

   @Override
   public boolean isWrapperFor(Class<?> iface) throws SQLException {
      return this.getReadConnection().isWrapperFor(iface);
   }

   @Override
   public PreparedStatement prepareStatement(String sql) throws SQLException {
      PreparedStatement pstmt = new WrappedPreparedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.dbConnections[i].prepareStatement(sql));
               }
            }
         } else {
            ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.getDefaultConnection().prepareStatement(sql));
         }
      } catch (SQLException var4) {
         OUT.log(Level.SEVERE, "Problem while creating a prepared statement");
         var4.printStackTrace();
      }

      return pstmt;
   }

   @Override
   public CallableStatement prepareCall(String sql) throws SQLException {
      return this.getDefaultConnection().prepareCall(sql);
   }

   @Override
   public String nativeSQL(String sql) throws SQLException {
      return this.getReadConnection().nativeSQL(sql);
   }

   @Override
   public void setAutoCommit(boolean autoCommit) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].setAutoCommit(autoCommit);
         }
      }
   }

   @Override
   public boolean getAutoCommit() throws SQLException {
      boolean result = true;

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            result = result && this.dbConnections[i].getAutoCommit();
         }
      }

      return result;
   }

   @Override
   public void commit() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].commit();
         }
      }
   }

   @Override
   public void rollback() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].rollback();
         }
      }
   }

   @Override
   public void close() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].close();
         }
      }
   }

   @Override
   public boolean isClosed() throws SQLException {
      boolean result = true;

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            result = result && this.dbConnections[i].isClosed();
         }
      }

      return result;
   }

   @Override
   public DatabaseMetaData getMetaData() throws SQLException {
      return this.getReadConnection().getMetaData();
   }

   @Override
   public void setReadOnly(boolean readOnly) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].setReadOnly(readOnly);
         }
      }
   }

   @Override
   public boolean isReadOnly() throws SQLException {
      boolean result = true;

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            result = result && this.dbConnections[i].isReadOnly();
         }
      }

      return result;
   }

   @Override
   public void setCatalog(String catalog) throws SQLException {
      this.getDefaultConnection().setCatalog(catalog);
   }

   @Override
   public String getCatalog() throws SQLException {
      return this.getDefaultConnection().getCatalog();
   }

   @Override
   public void setTransactionIsolation(int level) throws SQLException {
      this.getReadConnection().setTransactionIsolation(level);
   }

   @Override
   public int getTransactionIsolation() throws SQLException {
      return this.getReadConnection().getTransactionIsolation();
   }

   @Override
   public SQLWarning getWarnings() throws SQLException {
      return this.getReadConnection().getWarnings();
   }

   @Override
   public void clearWarnings() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].clearWarnings();
         }
      }
   }

   @Override
   public Statement createStatement(int resultSetType, int resultSetConcurrency) throws SQLException {
      Statement stmt = new WrappedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedStatement)stmt).addStatement(this.dbConnections[i].createStatement(resultSetType, resultSetConcurrency));
               }
            }
         } else {
            ((WrappedStatement)stmt).addStatement(this.getDefaultConnection().createStatement(resultSetType, resultSetConcurrency));
         }
      } catch (SQLException var5) {
         OUT.log(Level.SEVERE, "Problem while creating a statement");
         var5.printStackTrace();
      }

      return stmt;
   }

   @Override
   public PreparedStatement prepareStatement(String sql, int resultSetType, int resultSetConcurrency) throws SQLException {
      PreparedStatement pstmt = new WrappedPreparedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.dbConnections[i].prepareStatement(sql, resultSetType, resultSetConcurrency));
               }
            }
         } else {
            ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.getDefaultConnection().prepareStatement(sql, resultSetType, resultSetConcurrency));
         }
      } catch (SQLException var6) {
         OUT.log(Level.SEVERE, "Problem while creating a prepared statement");
         var6.printStackTrace();
      }

      return pstmt;
   }

   @Override
   public CallableStatement prepareCall(String sql, int resultSetType, int resultSetConcurrency) throws SQLException {
      return this.getDefaultConnection().prepareCall(sql, resultSetType, resultSetConcurrency);
   }

   @Override
   public Map<String, Class<?>> getTypeMap() throws SQLException {
      return this.getReadConnection().getTypeMap();
   }

   @Override
   public void setTypeMap(Map<String, Class<?>> map) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].setTypeMap(map);
         }
      }
   }

   @Override
   public void setHoldability(int holdability) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].setHoldability(holdability);
         }
      }
   }

   @Override
   public int getHoldability() throws SQLException {
      return this.getReadConnection().getHoldability();
   }

   @Override
   public Savepoint setSavepoint() throws SQLException {
      Savepoint savepoint = null;

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            savepoint = this.dbConnections[i].setSavepoint();
         }
      }

      return savepoint;
   }

   @Override
   public Savepoint setSavepoint(String name) throws SQLException {
      Savepoint savepoint = null;

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            savepoint = this.dbConnections[i].setSavepoint(name);
         }
      }

      return savepoint;
   }

   @Override
   public void rollback(Savepoint savepoint) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].rollback(savepoint);
         }
      }
   }

   @Override
   public void releaseSavepoint(Savepoint savepoint) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].releaseSavepoint(savepoint);
         }
      }
   }

   @Override
   public Statement createStatement(int resultSetType, int resultSetConcurrency, int resultSetHoldability) throws SQLException {
      Statement stmt = new WrappedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedStatement)stmt).addStatement(this.dbConnections[i].createStatement(resultSetType, resultSetConcurrency, resultSetHoldability));
               }
            }
         } else {
            ((WrappedStatement)stmt).addStatement(this.getDefaultConnection().createStatement(resultSetType, resultSetConcurrency, resultSetHoldability));
         }
      } catch (SQLException var6) {
         OUT.log(Level.SEVERE, "Problem while creating a statement");
         var6.printStackTrace();
      }

      return stmt;
   }

   @Override
   public PreparedStatement prepareStatement(String sql, int resultSetType, int resultSetConcurrency, int resultSetHoldability) throws SQLException {
      PreparedStatement pstmt = new WrappedPreparedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedPreparedStatement)pstmt)
                     .addPreparedStatement(this.dbConnections[i].prepareStatement(sql, resultSetType, resultSetConcurrency, resultSetHoldability));
               }
            }
         } else {
            ((WrappedPreparedStatement)pstmt)
               .addPreparedStatement(this.getDefaultConnection().prepareStatement(sql, resultSetType, resultSetConcurrency, resultSetHoldability));
         }
      } catch (SQLException var7) {
         OUT.log(Level.SEVERE, "Problem while creating a prepared statement");
         var7.printStackTrace();
      }

      return pstmt;
   }

   @Override
   public CallableStatement prepareCall(String sql, int resultSetType, int resultSetConcurrency, int resultSetHoldability) throws SQLException {
      return this.getDefaultConnection().prepareCall(sql, resultSetType, resultSetConcurrency, resultSetHoldability);
   }

   @Override
   public PreparedStatement prepareStatement(String sql, int autoGeneratedKeys) throws SQLException {
      PreparedStatement pstmt = new WrappedPreparedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.dbConnections[i].prepareStatement(sql, autoGeneratedKeys));
               }
            }
         } else {
            ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.getDefaultConnection().prepareStatement(sql, autoGeneratedKeys));
         }
      } catch (SQLException var5) {
         OUT.log(Level.SEVERE, "Problem while creating a prepared statement");
         var5.printStackTrace();
      }

      return pstmt;
   }

   @Override
   public PreparedStatement prepareStatement(String sql, int[] columnIndexes) throws SQLException {
      PreparedStatement pstmt = new WrappedPreparedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.dbConnections[i].prepareStatement(sql, columnIndexes));
               }
            }
         } else {
            ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.getDefaultConnection().prepareStatement(sql, columnIndexes));
         }
      } catch (SQLException var5) {
         OUT.log(Level.SEVERE, "Problem while creating a prepared statement");
         var5.printStackTrace();
      }

      return pstmt;
   }

   @Override
   public PreparedStatement prepareStatement(String sql, String[] columnNames) throws SQLException {
      PreparedStatement pstmt = new WrappedPreparedStatement();

      try {
         if (MultiDSUtil.isMultiDataSourceEnabled()) {
            for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
               if (this.dbConnections[i] != null) {
                  ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.dbConnections[i].prepareStatement(sql, columnNames));
               }
            }
         } else {
            ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.getDefaultConnection().prepareStatement(sql, columnNames));
         }
      } catch (SQLException var5) {
         OUT.log(Level.SEVERE, "Problem while creating a prepared statement");
         var5.printStackTrace();
      }

      return pstmt;
   }

   @Override
   public Clob createClob() throws SQLException {
      return this.getDefaultConnection().createClob();
   }

   @Override
   public Blob createBlob() throws SQLException {
      return this.getDefaultConnection().createBlob();
   }

   @Override
   public NClob createNClob() throws SQLException {
      return this.getDefaultConnection().createNClob();
   }

   @Override
   public SQLXML createSQLXML() throws SQLException {
      return this.getDefaultConnection().createSQLXML();
   }

   @Override
   public boolean isValid(int timeout) throws SQLException {
      return this.getReadConnection().isValid(timeout);
   }

   @Override
   public void setClientInfo(String name, String value) throws SQLClientInfoException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].setClientInfo(name, value);
         }
      }
   }

   @Override
   public void setClientInfo(Properties properties) throws SQLClientInfoException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].setClientInfo(properties);
         }
      }
   }

   @Override
   public String getClientInfo(String name) throws SQLException {
      return this.getReadConnection().getClientInfo(name);
   }

   @Override
   public Properties getClientInfo() throws SQLException {
      return this.getReadConnection().getClientInfo();
   }

   @Override
   public Array createArrayOf(String typeName, Object[] elements) throws SQLException {
      return this.getDefaultConnection().createArrayOf(typeName, elements);
   }

   @Override
   public Struct createStruct(String typeName, Object[] attributes) throws SQLException {
      return this.getDefaultConnection().createStruct(typeName, attributes);
   }

   @Override
   public void setSchema(String schema) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].setSchema(schema);
         }
      }
   }

   @Override
   public String getSchema() throws SQLException {
      return this.getReadConnection().getSchema();
   }

   @Override
   public void abort(Executor executor) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].abort(executor);
         }
      }
   }

   @Override
   public void setNetworkTimeout(Executor executor, int milliseconds) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.dbConnections[i] != null) {
            this.dbConnections[i].setNetworkTimeout(executor, milliseconds);
         }
      }
   }

   @Override
   public int getNetworkTimeout() throws SQLException {
      return this.getReadConnection().getNetworkTimeout();
   }
}
