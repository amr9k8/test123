package com.adventnet.cp;

import com.adventnet.persistence.PersistenceInitializer;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLWarning;
import java.sql.Statement;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WrappedStatement implements Statement {
   static Logger OUT = Logger.getLogger(WrappedStatement.class.getName());
   private int i;
   private Statement[] statements = new Statement[3];

   public WrappedStatement() {
      this.i = 0;

      for (int i = 0; i < 3; i++) {
         this.statements[i] = null;
      }
   }

   public void addStatement(Statement statement) {
      this.statements[this.i++] = statement;
   }

   public Statement getStatement(int i) {
      return this.statements[i];
   }

   private int getIndexOfReadStatement() {
      Integer readDBIndex = ClientFilter.getThreadLocalDB();
      return readDBIndex != null && MultiDSUtil.isMultiDataSourceEnabled() ? readDBIndex : 0;
   }

   private Statement getReadStatement() {
      return this.statements[this.getIndexOfReadStatement()];
   }

   private Statement getDefaultStatement() {
      return this.statements[0];
   }

   private int checkResult(int[] r) {
      for (int i = 1; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null && r[i] != r[0]) {
            OUT.log(Level.INFO, "Default database result is: " + r[0] + " while " + PersistenceInitializer.getDatabases().get(i) + " result is: " + r[i]);
         }
      }

      return r[0];
   }

   private boolean compareBooleanResult(boolean[] r) {
      for (int i = 1; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null && r[i] != r[0]) {
            OUT.log(Level.INFO, "Default database result is: " + r[0] + " while " + PersistenceInitializer.getDatabases().get(i) + " result is: " + r[i]);
         }
      }

      return r[0];
   }

   private int[] checkBatchResult(int[][] r) {
      for (int i = 1; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null && !Arrays.equals(r[i], r[0])) {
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
            return this.getReadStatement().executeUpdate(sql);
         } catch (SQLException var8) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var8.getMessage(),
               var8.getSQLState(),
               var8.getErrorCode(),
               var8
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var8);
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.statements[i] != null) {
               try {
                  result[i] = this.statements[i].executeUpdate(sql);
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
   public <T> T unwrap(Class<T> iface) throws SQLException {
      return this.getReadStatement().unwrap(iface);
   }

   @Override
   public boolean isWrapperFor(Class<?> iface) throws SQLException {
      return this.getReadStatement().isWrapperFor(iface);
   }

   @Override
   public ResultSet executeQuery(String sql) throws SQLException {
      try {
         return this.getReadStatement().executeQuery(sql);
      } catch (SQLException var4) {
         SQLException sqle = new SQLException(
            PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var4.getMessage(), var4.getSQLState(), var4.getErrorCode(), var4
         );
         OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var4);
         throw sqle;
      }
   }

   @Override
   public void close() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].close();
         }
      }
   }

   @Override
   public int getMaxFieldSize() throws SQLException {
      return this.getReadStatement().getMaxFieldSize();
   }

   @Override
   public void setMaxFieldSize(int max) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].setMaxFieldSize(max);
         }
      }
   }

   @Override
   public int getMaxRows() throws SQLException {
      return this.getReadStatement().getMaxRows();
   }

   @Override
   public void setMaxRows(int max) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].setMaxRows(max);
         }
      }
   }

   @Override
   public void setEscapeProcessing(boolean enable) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].setEscapeProcessing(enable);
         }
      }
   }

   @Override
   public int getQueryTimeout() throws SQLException {
      return this.getReadStatement().getQueryTimeout();
   }

   @Override
   public void setQueryTimeout(int seconds) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].setQueryTimeout(seconds);
         }
      }
   }

   @Override
   public void cancel() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].cancel();
         }
      }
   }

   @Override
   public SQLWarning getWarnings() throws SQLException {
      return this.getReadStatement().getWarnings();
   }

   @Override
   public void clearWarnings() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].clearWarnings();
         }
      }
   }

   @Override
   public void setCursorName(String name) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].setCursorName(name);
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
            return this.getReadStatement().execute(sql);
         } catch (SQLException var8) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var8.getMessage(),
               var8.getSQLState(),
               var8.getErrorCode(),
               var8
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var8);
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.statements[i] != null) {
               try {
                  result[i] = this.statements[i].execute(sql);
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
      return this.getReadStatement().getResultSet();
   }

   @Override
   public int getUpdateCount() throws SQLException {
      return this.getReadStatement().getUpdateCount();
   }

   @Override
   public boolean getMoreResults() throws SQLException {
      return this.getReadStatement().getMoreResults();
   }

   @Override
   public void setFetchDirection(int direction) throws SQLException {
      this.getReadStatement().setFetchDirection(direction);
   }

   @Override
   public int getFetchDirection() throws SQLException {
      return this.getReadStatement().getFetchDirection();
   }

   @Override
   public void setFetchSize(int rows) throws SQLException {
      this.getReadStatement().setFetchSize(rows);
   }

   @Override
   public int getFetchSize() throws SQLException {
      return this.getReadStatement().getFetchSize();
   }

   @Override
   public int getResultSetConcurrency() throws SQLException {
      return this.getReadStatement().getResultSetConcurrency();
   }

   @Override
   public int getResultSetType() throws SQLException {
      return this.getReadStatement().getResultSetType();
   }

   @Override
   public void addBatch(String sql) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].addBatch(sql);
         }
      }
   }

   @Override
   public void clearBatch() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].clearBatch();
         }
      }
   }

   @Override
   public int[] executeBatch() throws SQLException {
      int[][] result = new int[3][];

      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            try {
               result[i] = this.statements[i].executeBatch();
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
            if (this.statements[i] != null) {
               ((WrappedConnection)conn).addConnection(this.statements[i].getConnection());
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
      return this.getReadStatement().getMoreResults();
   }

   @Override
   public ResultSet getGeneratedKeys() throws SQLException {
      return this.getReadStatement().getGeneratedKeys();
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
            return this.getReadStatement().executeUpdate(sql, autoGeneratedKeys);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var9);
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.statements[i] != null) {
               try {
                  result[i] = this.statements[i].executeUpdate(sql, autoGeneratedKeys);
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
            return this.getReadStatement().executeUpdate(sql, columnIndexes);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var9);
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.statements[i] != null) {
               try {
                  result[i] = this.statements[i].executeUpdate(sql, columnIndexes);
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
            return this.getReadStatement().executeUpdate(sql, columnNames);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var9);
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.statements[i] != null) {
               try {
                  result[i] = this.statements[i].executeUpdate(sql, columnNames);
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
            return this.getReadStatement().execute(sql, autoGeneratedKeys);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var9);
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.statements[i] != null) {
               try {
                  result[i] = this.statements[i].execute(sql, autoGeneratedKeys);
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
            return this.getReadStatement().execute(sql, columnIndexes);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var9);
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.statements[i] != null) {
               try {
                  result[i] = this.statements[i].execute(sql, columnIndexes);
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
            return this.getReadStatement().execute(sql, columnNames);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadStatement()), (Throwable)var9);
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            if (this.statements[i] != null) {
               try {
                  result[i] = this.statements[i].execute(sql, columnNames);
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
      return this.getReadStatement().getResultSetHoldability();
   }

   @Override
   public boolean isClosed() throws SQLException {
      return this.getReadStatement().isClosed();
   }

   @Override
   public void setPoolable(boolean poolable) throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].setPoolable(poolable);
         }
      }
   }

   @Override
   public boolean isPoolable() throws SQLException {
      return this.getReadStatement().isPoolable();
   }

   @Override
   public void closeOnCompletion() throws SQLException {
      for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
         if (this.statements[i] != null) {
            this.statements[i].closeOnCompletion();
         }
      }
   }

   @Override
   public boolean isCloseOnCompletion() throws SQLException {
      return this.getReadStatement().isCloseOnCompletion();
   }
}
