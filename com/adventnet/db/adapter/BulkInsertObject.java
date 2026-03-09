package com.adventnet.db.adapter;

import java.sql.Blob;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BulkInsertObject {
   private Object bulkObject;
   private String sql = "";
   private List<String> colNames;
   private List<String> colTypeNames;
   private List<Integer> colTypes;
   private AtomicBoolean isReadyToWrite = new AtomicBoolean(Boolean.FALSE);
   private Exception exceptionObj = null;
   public AtomicBoolean exceptionCaused = new AtomicBoolean(Boolean.FALSE);
   private static final Logger OUT = Logger.getLogger(BulkInsertObject.class.getName());

   public BulkInsertObject() {
   }

   public BulkInsertObject(Object bulkObject) {
      this.bulkObject = bulkObject;
   }

   public void setBulkObject(Object bulkObject) {
      this.bulkObject = bulkObject;
   }

   public Object getBulkObject() {
      return this.bulkObject;
   }

   public void setIsReadyToWrite(boolean isReadyToWrite) {
      this.isReadyToWrite.set(isReadyToWrite);
   }

   public boolean isReadyToWrite() {
      return this.isReadyToWrite.get();
   }

   public void setColNames(List<String> colNames) {
      this.colNames = colNames;
   }

   public void setColTypeNames(List<String> colTypeNames) {
      this.colTypeNames = colTypeNames;
   }

   public void setColTypes(List<Integer> colTypes) {
      this.colTypes = colTypes;
   }

   public void setSQL(String sql) {
      this.sql = sql;
   }

   public String getSQL() {
      return this.sql;
   }

   public List<String> getColNames() {
      return this.colNames;
   }

   public List<String> getColTypeNames() {
      return this.colTypeNames;
   }

   public List<Integer> getColTypes() {
      return this.colTypes;
   }

   public void checkDataType(int columnPosition, Object value) throws Exception {
      try {
         Blob blobVal = null;
         byte[] byteVal = null;
         Object validateInput = null;
         if (value instanceof Blob) {
            blobVal = (Blob)value;
         } else if (value instanceof byte[]) {
            byteVal = (byte[])value;
         }

         switch (this.colTypes.get(columnPosition - 1)) {
            case -5:
               validateInput = value instanceof Blob
                  ? this.parseLong(new String(blobVal.getBytes(1L, (int)blobVal.length())))
                  : (
                     value instanceof byte[]
                        ? this.parseLong(new String(byteVal))
                        : (value instanceof String ? this.parseLong(String.valueOf(value)) : ((Number)value).longValue())
                  );
               break;
            case 4:
               validateInput = value instanceof Blob
                  ? this.parseInt(new String(blobVal.getBytes(1L, (int)blobVal.length())))
                  : (
                     value instanceof byte[]
                        ? this.parseInt(new String(byteVal))
                        : (value instanceof String ? this.parseInt(String.valueOf(value)) : ((Number)value).intValue())
                  );
               break;
            case 6:
               validateInput = value instanceof Blob
                  ? this.parseFloat(new String(blobVal.getBytes(1L, (int)blobVal.length())))
                  : (
                     value instanceof byte[]
                        ? this.parseFloat(new String(byteVal))
                        : (value instanceof String ? this.parseFloat(String.valueOf(value)) : ((Number)value).floatValue())
                  );
               break;
            case 8:
               validateInput = value instanceof Blob
                  ? this.parseDouble(new String(blobVal.getBytes(1L, (int)blobVal.length())))
                  : (
                     value instanceof byte[]
                        ? this.parseDouble(new String(byteVal))
                        : (value instanceof String ? this.parseDouble(String.valueOf(value)) : ((Number)value).doubleValue())
                  );
         }
      } catch (Exception var6) {
         OUT.log(Level.INFO, "Invalid data set in the column :: [{0}]", columnPosition);
         this.exceptionCaused.getAndSet(true);
         throw var6;
      }
   }

   private int parseInt(String str) throws NumberFormatException {
      return Integer.parseInt(String.valueOf(str));
   }

   private long parseLong(String str) throws NumberFormatException {
      return Long.parseLong(str);
   }

   private float parseFloat(String str) throws NumberFormatException {
      return Float.parseFloat(String.valueOf(str));
   }

   private double parseDouble(String str) throws NumberFormatException {
      return Double.parseDouble(String.valueOf(str));
   }

   public Exception getError() {
      return this.exceptionObj;
   }

   public synchronized void setError(Exception exceptionObj) {
      if (null == this.exceptionObj) {
         this.exceptionObj = exceptionObj;
      }
   }

   public void addColName(String columnName) {
      if (this.colNames != null) {
         this.colNames.add(columnName);
      } else {
         throw new IllegalArgumentException("ColumnNames List not initialized. Call setColNames API first.");
      }
   }

   public void addColTypeName(String dataType) {
      if (this.colTypeNames != null) {
         this.colTypeNames.add(dataType);
      } else {
         throw new IllegalArgumentException("ColumnTypeNames List not initialized. Call setColTypeNames API first.");
      }
   }

   public void addColType(int sqlType) {
      if (this.colTypes != null) {
         this.colTypes.add(sqlType);
      } else {
         throw new IllegalArgumentException("ColumnTypes List not initialized Call setColTypes API first.");
      }
   }
}
