package com.adventnet.cp;

import com.adventnet.persistence.PersistenceInitializer;
import java.io.InputStream;
import java.io.Reader;
import java.math.BigDecimal;
import java.net.URL;
import java.sql.Array;
import java.sql.Blob;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.Date;
import java.sql.NClob;
import java.sql.ParameterMetaData;
import java.sql.PreparedStatement;
import java.sql.Ref;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.RowId;
import java.sql.SQLException;
import java.sql.SQLWarning;
import java.sql.SQLXML;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.Calendar;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WrappedPreparedStatement implements PreparedStatement {
   static Logger OUT = Logger.getLogger(WrappedPreparedStatement.class.getName());
   private int i;
   private PreparedStatement[] preparedStatements = new PreparedStatement[3];

   public WrappedPreparedStatement() {
      this.i = 0;

      for (int i = 0; i < 3; i++) {
         this.preparedStatements[i] = null;
      }
   }

   public void addPreparedStatement(PreparedStatement pstmt) {
      this.preparedStatements[this.i++] = pstmt;
   }

   public PreparedStatement getPreparedStatement(int i) {
      return this.preparedStatements[i];
   }

   private int getIndexOfReadPreparedStatement() {
      Integer readDBIndex = ClientFilter.getThreadLocalDB();
      return readDBIndex != null && MultiDSUtil.isMultiDataSourceEnabled() ? readDBIndex : 0;
   }

   private PreparedStatement getReadPreparedStatement() {
      return this.preparedStatements[this.getIndexOfReadPreparedStatement()];
   }

   private PreparedStatement getDefaultPreparedStatement() {
      return this.preparedStatements[0];
   }

   private int checkResult(int[] r) {
      for (int i = 1; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null && r[i] != r[0]) {
            OUT.log(Level.INFO, "Default database result is: " + r[0] + " while " + PersistenceInitializer.getDatabases().get(i) + " result is: " + r[i]);
         }
      }

      return r[0];
   }

   private boolean compareBooleanResult(boolean[] r) {
      for (int i = 1; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null && r[i] != r[0]) {
            OUT.log(Level.INFO, "Default database result is: " + r[0] + " while " + PersistenceInitializer.getDatabases().get(i) + " result is: " + r[i]);
         }
      }

      return r[0];
   }

   private int[] checkBatchResult(int[][] r) {
      for (int i = 1; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null && !Arrays.equals(r[i], r[0])) {
            OUT.log(
               Level.INFO,
               "Default database result is: "
                  + Arrays.toString(r[0])
                  + " while "
                  + PersistenceInitializer.getDatabases().get(i)
                  + " result is: "
                  + Arrays.toString(r[i])
            );
         }
      }

      return r[0];
   }

   @Override
   public int executeUpdate(String sql) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equalsIgnoreCase("insert")
         && !first_word.equalsIgnoreCase("update")
         && !first_word.equalsIgnoreCase("delete")
         && !first_word.equalsIgnoreCase("create")
         && !first_word.equalsIgnoreCase("drop")
         && !first_word.equalsIgnoreCase("alter")) {
         try {
            return this.getReadPreparedStatement().executeUpdate(sql);
         } catch (SQLException var8) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var8.getMessage(),
               var8.getSQLState(),
               var8.getErrorCode(),
               var8
            );
            OUT.log(
               Level.SEVERE,
               "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()),
               (Throwable)var8
            );
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               try {
                  result[i] = this.preparedStatements[i].executeUpdate(sql);
               } catch (SQLException var9) {
                  SQLException sqle = new SQLException(
                     PersistenceInitializer.getDatabases().get(i) + " " + var9.getMessage(), var9.getSQLState(), var9.getErrorCode(), var9
                  );
                  OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var9);
                  throw sqle;
               }
            }
         }

         return this.checkResult(result);
      }
   }

   @Override
   public ResultSet executeQuery(String sql) throws SQLException {
      try {
         return this.getReadPreparedStatement().executeQuery(sql);
      } catch (SQLException var4) {
         SQLException sqle = new SQLException(
            PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var4.getMessage(),
            var4.getSQLState(),
            var4.getErrorCode(),
            var4
         );
         OUT.log(
            Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()), (Throwable)var4
         );
         throw sqle;
      }
   }

   @Override
   public void close() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].close();
         }
      }
   }

   @Override
   public int getMaxFieldSize() throws SQLException {
      return this.getReadPreparedStatement().getMaxFieldSize();
   }

   @Override
   public void setMaxFieldSize(int max) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setMaxFieldSize(max);
         }
      }
   }

   @Override
   public int getMaxRows() throws SQLException {
      return this.getReadPreparedStatement().getMaxRows();
   }

   @Override
   public void setMaxRows(int max) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setMaxRows(max);
         }
      }
   }

   @Override
   public void setEscapeProcessing(boolean enable) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setEscapeProcessing(enable);
         }
      }
   }

   @Override
   public int getQueryTimeout() throws SQLException {
      return this.getReadPreparedStatement().getQueryTimeout();
   }

   @Override
   public void setQueryTimeout(int seconds) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setQueryTimeout(seconds);
         }
      }
   }

   @Override
   public void cancel() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].cancel();
         }
      }
   }

   @Override
   public SQLWarning getWarnings() throws SQLException {
      return this.getReadPreparedStatement().getWarnings();
   }

   @Override
   public void clearWarnings() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].clearWarnings();
         }
      }
   }

   @Override
   public void setCursorName(String name) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setCursorName(name);
         }
      }
   }

   @Override
   public boolean execute(String sql) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equalsIgnoreCase("insert")
         && !first_word.equalsIgnoreCase("update")
         && !first_word.equalsIgnoreCase("delete")
         && !first_word.equalsIgnoreCase("create")
         && !first_word.equalsIgnoreCase("drop")
         && !first_word.equalsIgnoreCase("alter")) {
         try {
            return this.getReadPreparedStatement().execute(sql);
         } catch (SQLException var8) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var8.getMessage(),
               var8.getSQLState(),
               var8.getErrorCode(),
               var8
            );
            OUT.log(
               Level.SEVERE,
               "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()),
               (Throwable)var8
            );
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               try {
                  result[i] = this.preparedStatements[i].execute(sql);
               } catch (SQLException var9) {
                  SQLException sqle = new SQLException(
                     PersistenceInitializer.getDatabases().get(i) + " " + var9.getMessage(), var9.getSQLState(), var9.getErrorCode(), var9
                  );
                  OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var9);
                  throw sqle;
               }
            }
         }

         return this.compareBooleanResult(result);
      }
   }

   @Override
   public ResultSet getResultSet() throws SQLException {
      return this.getReadPreparedStatement().getResultSet();
   }

   @Override
   public int getUpdateCount() throws SQLException {
      return this.getReadPreparedStatement().getUpdateCount();
   }

   @Override
   public boolean getMoreResults() throws SQLException {
      return this.getReadPreparedStatement().getMoreResults();
   }

   @Override
   public void setFetchDirection(int direction) throws SQLException {
      this.getReadPreparedStatement().setFetchDirection(direction);
   }

   @Override
   public int getFetchDirection() throws SQLException {
      return this.getReadPreparedStatement().getFetchDirection();
   }

   @Override
   public void setFetchSize(int rows) throws SQLException {
      this.getReadPreparedStatement().setFetchSize(rows);
   }

   @Override
   public int getFetchSize() throws SQLException {
      return this.getReadPreparedStatement().getFetchSize();
   }

   @Override
   public int getResultSetConcurrency() throws SQLException {
      return this.getReadPreparedStatement().getResultSetConcurrency();
   }

   @Override
   public int getResultSetType() throws SQLException {
      return this.getReadPreparedStatement().getResultSetType();
   }

   @Override
   public void addBatch(String sql) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].addBatch(sql);
         }
      }
   }

   @Override
   public void clearBatch() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].clearBatch();
         }
      }
   }

   @Override
   public int[] executeBatch() throws SQLException {
      int[][] result = new int[3][];

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            try {
               result[i] = this.preparedStatements[i].executeBatch();
            } catch (SQLException var5) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var5.getMessage(), var5.getSQLState(), var5.getErrorCode(), var5
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var5);
               throw sqle;
            }
         }
      }

      return this.checkBatchResult(result);
   }

   @Override
   public Connection getConnection() throws SQLException {
      Connection conn = new WrappedConnection();

      try {
         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               ((WrappedConnection)conn).addConnection(this.preparedStatements[i].getConnection());
            }
         }

         return conn;
      } catch (SQLException var4) {
         SQLException sqle = new SQLException("Connection couldn't be established " + var4.getMessage(), var4.getSQLState(), var4.getErrorCode(), var4);
         OUT.log(Level.SEVERE, "Connection couldn't be established", (Throwable)var4);
         throw sqle;
      }
   }

   @Override
   public boolean getMoreResults(int current) throws SQLException {
      return this.getReadPreparedStatement().getMoreResults(current);
   }

   @Override
   public ResultSet getGeneratedKeys() throws SQLException {
      return this.getReadPreparedStatement().getGeneratedKeys();
   }

   @Override
   public int executeUpdate(String sql, int autoGeneratedKeys) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equalsIgnoreCase("insert")
         && !first_word.equalsIgnoreCase("update")
         && !first_word.equalsIgnoreCase("delete")
         && !first_word.equalsIgnoreCase("create")
         && !first_word.equalsIgnoreCase("drop")
         && !first_word.equalsIgnoreCase("alter")) {
         try {
            return this.getReadPreparedStatement().executeUpdate(sql, autoGeneratedKeys);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(
               Level.SEVERE,
               "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()),
               (Throwable)var9
            );
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               try {
                  result[i] = this.preparedStatements[i].executeUpdate(sql, autoGeneratedKeys);
               } catch (SQLException var10) {
                  SQLException sqle = new SQLException(
                     PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
                  );
                  OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
                  throw sqle;
               }
            }
         }

         return this.checkResult(result);
      }
   }

   @Override
   public int executeUpdate(String sql, int[] columnIndexes) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equalsIgnoreCase("insert")
         && !first_word.equalsIgnoreCase("update")
         && !first_word.equalsIgnoreCase("delete")
         && !first_word.equalsIgnoreCase("create")
         && !first_word.equalsIgnoreCase("drop")
         && !first_word.equalsIgnoreCase("alter")) {
         try {
            return this.getReadPreparedStatement().executeUpdate(sql, columnIndexes);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(
               Level.SEVERE,
               "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()),
               (Throwable)var9
            );
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               try {
                  result[i] = this.preparedStatements[i].executeUpdate(sql, columnIndexes);
               } catch (SQLException var10) {
                  SQLException sqle = new SQLException(
                     PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
                  );
                  OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
                  throw sqle;
               }
            }
         }

         return this.checkResult(result);
      }
   }

   @Override
   public int executeUpdate(String sql, String[] columnNames) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equalsIgnoreCase("insert")
         && !first_word.equalsIgnoreCase("update")
         && !first_word.equalsIgnoreCase("delete")
         && !first_word.equalsIgnoreCase("create")
         && !first_word.equalsIgnoreCase("drop")
         && !first_word.equalsIgnoreCase("alter")) {
         try {
            return this.getReadPreparedStatement().executeUpdate(sql, columnNames);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(
               Level.SEVERE,
               "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()),
               (Throwable)var9
            );
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               try {
                  result[i] = this.preparedStatements[i].executeUpdate(sql, columnNames);
               } catch (SQLException var10) {
                  SQLException sqle = new SQLException(
                     PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
                  );
                  OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
                  throw sqle;
               }
            }
         }

         return this.checkResult(result);
      }
   }

   @Override
   public boolean execute(String sql, int autoGeneratedKeys) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equalsIgnoreCase("insert")
         && !first_word.equalsIgnoreCase("update")
         && !first_word.equalsIgnoreCase("delete")
         && !first_word.equalsIgnoreCase("create")
         && !first_word.equalsIgnoreCase("drop")
         && !first_word.equalsIgnoreCase("alter")) {
         try {
            return this.getReadPreparedStatement().execute(sql, autoGeneratedKeys);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(
               Level.SEVERE,
               "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()),
               (Throwable)var9
            );
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               try {
                  result[i] = this.preparedStatements[i].execute(sql, autoGeneratedKeys);
               } catch (SQLException var10) {
                  SQLException sqle = new SQLException(
                     PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
                  );
                  OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
                  throw sqle;
               }
            }
         }

         return this.compareBooleanResult(result);
      }
   }

   @Override
   public boolean execute(String sql, int[] columnIndexes) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equalsIgnoreCase("insert")
         && !first_word.equalsIgnoreCase("update")
         && !first_word.equalsIgnoreCase("delete")
         && !first_word.equalsIgnoreCase("create")
         && !first_word.equalsIgnoreCase("drop")
         && !first_word.equalsIgnoreCase("alter")) {
         try {
            return this.getReadPreparedStatement().execute(sql, columnIndexes);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(
               Level.SEVERE,
               "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()),
               (Throwable)var9
            );
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               try {
                  result[i] = this.preparedStatements[i].execute(sql, columnIndexes);
               } catch (SQLException var10) {
                  SQLException sqle = new SQLException(
                     PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
                  );
                  OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
                  throw sqle;
               }
            }
         }

         return this.compareBooleanResult(result);
      }
   }

   @Override
   public boolean execute(String sql, String[] columnNames) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equalsIgnoreCase("insert")
         && !first_word.equalsIgnoreCase("update")
         && !first_word.equalsIgnoreCase("delete")
         && !first_word.equalsIgnoreCase("create")
         && !first_word.equalsIgnoreCase("drop")
         && !first_word.equalsIgnoreCase("alter")) {
         try {
            return this.getReadPreparedStatement().execute(sql, columnNames);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(
               Level.SEVERE,
               "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()),
               (Throwable)var9
            );
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.preparedStatements[i] != null) {
               try {
                  result[i] = this.preparedStatements[i].execute(sql, columnNames);
               } catch (SQLException var10) {
                  SQLException sqle = new SQLException(
                     PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
                  );
                  OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
                  throw sqle;
               }
            }
         }

         return this.compareBooleanResult(result);
      }
   }

   @Override
   public int getResultSetHoldability() throws SQLException {
      return this.getReadPreparedStatement().getResultSetHoldability();
   }

   @Override
   public boolean isClosed() throws SQLException {
      return this.getReadPreparedStatement().isClosed();
   }

   @Override
   public void setPoolable(boolean poolable) throws SQLException {
      this.getReadPreparedStatement().setPoolable(poolable);
   }

   @Override
   public boolean isPoolable() throws SQLException {
      return this.getReadPreparedStatement().isPoolable();
   }

   @Override
   public void closeOnCompletion() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].closeOnCompletion();
         }
      }
   }

   @Override
   public boolean isCloseOnCompletion() throws SQLException {
      return this.getReadPreparedStatement().isCloseOnCompletion();
   }

   @Override
   public <T> T unwrap(Class<T> iface) throws SQLException {
      return this.getReadPreparedStatement().unwrap(iface);
   }

   @Override
   public boolean isWrapperFor(Class<?> iface) throws SQLException {
      return this.getReadPreparedStatement().isWrapperFor(iface);
   }

   @Override
   public ResultSet executeQuery() throws SQLException {
      try {
         return this.getReadPreparedStatement().executeQuery();
      } catch (SQLException var3) {
         SQLException sqle = new SQLException(
            PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()) + " " + var3.getMessage(),
            var3.getSQLState(),
            var3.getErrorCode(),
            var3
         );
         OUT.log(
            Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadPreparedStatement()), (Throwable)var3
         );
         throw sqle;
      }
   }

   @Override
   public int executeUpdate() throws SQLException {
      int[] result = new int[3];

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            try {
               result[i] = this.preparedStatements[i].executeUpdate();
            } catch (SQLException var5) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var5.getMessage(), var5.getSQLState(), var5.getErrorCode(), var5
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var5);
               throw sqle;
            }
         }
      }

      return this.checkResult(result);
   }

   @Override
   public void setNull(int parameterIndex, int sqlType) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setNull(parameterIndex, sqlType);
         }
      }
   }

   @Override
   public void setBoolean(int parameterIndex, boolean x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBoolean(parameterIndex, x);
         }
      }
   }

   @Override
   public void setByte(int parameterIndex, byte x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setByte(parameterIndex, x);
         }
      }
   }

   @Override
   public void setShort(int parameterIndex, short x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setShort(parameterIndex, x);
         }
      }
   }

   @Override
   public void setInt(int parameterIndex, int x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setInt(parameterIndex, x);
         }
      }
   }

   @Override
   public void setLong(int parameterIndex, long x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setLong(parameterIndex, x);
         }
      }
   }

   @Override
   public void setFloat(int parameterIndex, float x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setFloat(parameterIndex, x);
         }
      }
   }

   @Override
   public void setDouble(int parameterIndex, double x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setDouble(parameterIndex, x);
         }
      }
   }

   @Override
   public void setBigDecimal(int parameterIndex, BigDecimal x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBigDecimal(parameterIndex, x);
         }
      }
   }

   @Override
   public void setString(int parameterIndex, String x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setString(parameterIndex, x);
         }
      }
   }

   @Override
   public void setBytes(int parameterIndex, byte[] x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBytes(parameterIndex, x);
         }
      }
   }

   @Override
   public void setDate(int parameterIndex, Date x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setDate(parameterIndex, x);
         }
      }
   }

   @Override
   public void setTime(int parameterIndex, Time x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setTime(parameterIndex, x);
         }
      }
   }

   @Override
   public void setTimestamp(int parameterIndex, Timestamp x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setTimestamp(parameterIndex, x);
         }
      }
   }

   @Override
   public void setAsciiStream(int parameterIndex, InputStream x, int length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setAsciiStream(parameterIndex, x, length);
         }
      }
   }

   @Override
   public void setUnicodeStream(int parameterIndex, InputStream x, int length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setUnicodeStream(parameterIndex, x, length);
         }
      }
   }

   @Override
   public void setBinaryStream(int parameterIndex, InputStream x, int length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBinaryStream(parameterIndex, x, length);
         }
      }
   }

   @Override
   public void clearParameters() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].clearParameters();
         }
      }
   }

   @Override
   public void setObject(int parameterIndex, Object x, int targetSqlType) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setObject(parameterIndex, x, targetSqlType);
         }
      }
   }

   @Override
   public void setObject(int parameterIndex, Object x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setObject(parameterIndex, x);
         }
      }
   }

   @Override
   public boolean execute() throws SQLException {
      boolean[] result = new boolean[3];

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            try {
               result[i] = this.preparedStatements[i].execute();
            } catch (SQLException var5) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var5.getMessage(), var5.getSQLState(), var5.getErrorCode(), var5
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var5);
               throw sqle;
            }
         }
      }

      return this.compareBooleanResult(result);
   }

   @Override
   public void addBatch() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].addBatch();
         }
      }
   }

   @Override
   public void setCharacterStream(int parameterIndex, Reader reader, int length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setCharacterStream(parameterIndex, reader, length);
         }
      }
   }

   @Override
   public void setRef(int parameterIndex, Ref x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setRef(parameterIndex, x);
         }
      }
   }

   @Override
   public void setBlob(int parameterIndex, Blob x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBlob(parameterIndex, x);
         }
      }
   }

   @Override
   public void setClob(int parameterIndex, Clob x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setClob(parameterIndex, x);
         }
      }
   }

   @Override
   public void setArray(int parameterIndex, Array x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setArray(parameterIndex, x);
         }
      }
   }

   @Override
   public ResultSetMetaData getMetaData() throws SQLException {
      return this.getReadPreparedStatement().getMetaData();
   }

   @Override
   public void setDate(int parameterIndex, Date x, Calendar cal) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setDate(parameterIndex, x, cal);
         }
      }
   }

   @Override
   public void setTime(int parameterIndex, Time x, Calendar cal) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setTime(parameterIndex, x, cal);
         }
      }
   }

   @Override
   public void setTimestamp(int parameterIndex, Timestamp x, Calendar cal) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setTimestamp(parameterIndex, x, cal);
         }
      }
   }

   @Override
   public void setNull(int parameterIndex, int sqlType, String typeName) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setNull(parameterIndex, sqlType, typeName);
         }
      }
   }

   @Override
   public void setURL(int parameterIndex, URL x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setURL(parameterIndex, x);
         }
      }
   }

   @Override
   public ParameterMetaData getParameterMetaData() throws SQLException {
      return this.getReadPreparedStatement().getParameterMetaData();
   }

   @Override
   public void setRowId(int parameterIndex, RowId x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setRowId(parameterIndex, x);
         }
      }
   }

   @Override
   public void setNString(int parameterIndex, String value) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setNString(parameterIndex, value);
         }
      }
   }

   @Override
   public void setNCharacterStream(int parameterIndex, Reader value, long length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setNCharacterStream(parameterIndex, value, length);
         }
      }
   }

   @Override
   public void setNClob(int parameterIndex, NClob value) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setNClob(parameterIndex, value);
         }
      }
   }

   @Override
   public void setClob(int parameterIndex, Reader reader, long length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setClob(parameterIndex, reader, length);
         }
      }
   }

   @Override
   public void setBlob(int parameterIndex, InputStream inputStream, long length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBlob(parameterIndex, inputStream, length);
         }
      }
   }

   @Override
   public void setNClob(int parameterIndex, Reader reader, long length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setNClob(parameterIndex, reader, length);
         }
      }
   }

   @Override
   public void setSQLXML(int parameterIndex, SQLXML xmlObject) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setSQLXML(parameterIndex, xmlObject);
         }
      }
   }

   @Override
   public void setObject(int parameterIndex, Object x, int targetSqlType, int scaleOrLength) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setObject(parameterIndex, x, targetSqlType, scaleOrLength);
         }
      }
   }

   @Override
   public void setAsciiStream(int parameterIndex, InputStream x, long length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setAsciiStream(parameterIndex, x, length);
         }
      }
   }

   @Override
   public void setBinaryStream(int parameterIndex, InputStream x, long length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBinaryStream(parameterIndex, x, length);
         }
      }
   }

   @Override
   public void setCharacterStream(int parameterIndex, Reader reader, long length) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setCharacterStream(parameterIndex, reader, length);
         }
      }
   }

   @Override
   public void setAsciiStream(int parameterIndex, InputStream x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setAsciiStream(parameterIndex, x);
         }
      }
   }

   @Override
   public void setBinaryStream(int parameterIndex, InputStream x) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBinaryStream(parameterIndex, x);
         }
      }
   }

   @Override
   public void setCharacterStream(int parameterIndex, Reader reader) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setCharacterStream(parameterIndex, reader);
         }
      }
   }

   @Override
   public void setNCharacterStream(int parameterIndex, Reader value) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setNCharacterStream(parameterIndex, value);
         }
      }
   }

   @Override
   public void setClob(int parameterIndex, Reader reader) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setClob(parameterIndex, reader);
         }
      }
   }

   @Override
   public void setBlob(int parameterIndex, InputStream inputStream) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setBlob(parameterIndex, inputStream);
         }
      }
   }

   @Override
   public void setNClob(int parameterIndex, Reader reader) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.preparedStatements[i] != null) {
            this.preparedStatements[i].setNClob(parameterIndex, reader);
         }
      }
   }
}
