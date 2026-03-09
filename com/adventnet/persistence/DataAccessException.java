package com.adventnet.persistence;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class DataAccessException extends Exception {
   @Deprecated
   public static final int UNDEFINED_ERROR_CODE = -9999;
   private int errorCode = -9999;
   private String tableName = null;
   private String[] columnNames = null;
   private int[] updateCounts = null;
   private ArrayList errRows = null;
   private String errorString = null;

   public DataAccessException() {
   }

   public DataAccessException(String message) {
      super(message);
   }

   public DataAccessException(String message, Throwable cause) {
      super(message, cause);
      this.init(cause);
   }

   public DataAccessException(Throwable cause) {
      super(cause);
      this.init(cause);
   }

   private void init(Throwable cause) {
      if (cause instanceof SQLException) {
         SQLException sqle = (SQLException)cause;
         this.setErrorCode(sqle.getErrorCode());
      }
   }

   public int[] getUpdateCounts() {
      return this.updateCounts;
   }

   public void setUpdateCounts(int[] updateCount) {
      this.updateCounts = updateCount;
   }

   public List getErrRows() {
      return this.errRows;
   }

   public String getErrRowsAsString() {
      StringBuilder buff = new StringBuilder();
      if (this.errRows != null) {
         int size = this.errRows.size();

         for (int j = 0; j < size; j++) {
            Row temp = (Row)this.errRows.get(j);
            buff.append(" ");
            buff.append(temp);
            buff.append("\n");
         }
      }

      return buff.toString();
   }

   public void addErrRow(Row row) {
      if (row != null) {
         if (this.errRows == null) {
            this.errRows = new ArrayList();
         }

         this.errRows.add(row);
      }
   }

   public void setErrRows(Iterator rows) {
      if (rows != null && this.updateCounts != null) {
         for (int i = 0; rows.hasNext() && i < this.updateCounts.length; i++) {
            Row r1 = (Row)rows.next();
            if (this.updateCounts[i] == -3) {
               this.addErrRow(r1);
            }
         }
      }
   }

   @Override
   public Throwable initCause(Throwable cause) {
      this.init(cause);
      return super.initCause(cause);
   }

   void setErrorCode(int errorCode) {
      this.errorCode = errorCode;
      Map<Object, ErrorCodes.AdventNetErrorCode> map = ErrorCodes.getErrorCodeMap("AdventNetErrorCode");
      if (map != null) {
         ErrorCodes.AdventNetErrorCode ec = map.get(this.errorCode);
         if (ec != null) {
            this.errorString = ec.errorString;
         }
      }
   }

   public String getErrorString() {
      return this.errorString;
   }

   public int getErrorCode() {
      return this.errorCode;
   }

   void setTableName(String tableName) {
      this.tableName = tableName;
   }

   public String getTableName() {
      return this.tableName;
   }

   void setColumnNames(String[] columnNames) {
      this.columnNames = columnNames;
   }

   public String[] getColumnNames() {
      return this.columnNames;
   }

   @Override
   public String getMessage() {
      String message = super.getMessage();
      if (this.tableName != null) {
         message = "[" + this.tableName + "] " + message;
      }

      return message;
   }

   @Override
   public void printStackTrace() {
      Throwable cause = this.getCause();
      if (cause != null && cause instanceof SQLException) {
         cause.printStackTrace();
         Throwable var2 = ((SQLException)cause).getNextException();
         if (var2 != null) {
            var2.printStackTrace();
         }
      } else {
         super.printStackTrace();
      }
   }
}
