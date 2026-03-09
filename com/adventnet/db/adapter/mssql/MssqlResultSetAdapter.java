package com.adventnet.db.adapter.mssql;

import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.adapter.TypeTransformer;
import com.adventnet.persistence.PersistenceInitializer;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class MssqlResultSetAdapter extends ResultSetAdapter {
   public MssqlResultSetAdapter(ResultSet rs) throws SQLException {
      this(rs, null);
   }

   public MssqlResultSetAdapter(ResultSet rs, TypeTransformer transformer) throws SQLException {
      super(rs, new MssqlResultSetMetaDataAdapter(rs.getMetaData(), transformer));
      this.dbType = "mssql";
      this.rangeHandled = !Boolean.valueOf(PersistenceInitializer.getConfigurationValue("use_top_for_range"));
   }

   @Override
   public boolean relative(int rows) throws SQLException {
      if (rows < 0) {
         throw new SQLException("Only forward movement of cursor is supported");
      } else {
         boolean result = true;

         for (int i = 0; i < rows; i++) {
            if (!this.getResultSet().next()) {
               result = false;
               break;
            }
         }

         return result;
      }
   }

   @Deprecated
   @Override
   public float getFloat(int columnIndex, int type) throws SQLException {
      Object value = this.rs.getObject(columnIndex);
      return value == null ? 0.0F : new Float(value.toString());
   }

   @Deprecated
   @Override
   public float getFloat(String columnName, int type) throws SQLException {
      Object value = this.rs.getObject(columnName);
      return value == null ? 0.0F : new Float(value.toString());
   }

   @Deprecated
   @Override
   public int getInt(int columnIndex, int type) throws SQLException {
      Object value = this.rs.getObject(columnIndex);
      return value == null ? 0 : new Integer(value.toString());
   }

   @Deprecated
   @Override
   public int getInt(String columnName, int type) throws SQLException {
      Object value = this.rs.getObject(columnName);
      return value == null ? 0 : new Integer(value.toString());
   }

   @Deprecated
   @Override
   public InputStream getBlob(int columnIndex, int type) throws SQLException {
      byte[] temp = this.rs.getBytes(columnIndex);
      return temp != null ? new ByteArrayInputStream(temp) : null;
   }

   @Override
   public InputStream getBlobAsInputStream(int columnIndex) throws SQLException {
      byte[] temp = this.rs.getBytes(columnIndex);
      return temp != null ? new ByteArrayInputStream(temp) : null;
   }

   @Override
   public InputStream getBlobAsInputStream(String columnName) throws SQLException {
      byte[] temp = this.rs.getBytes(columnName);
      return temp != null ? new ByteArrayInputStream(temp) : null;
   }

   /** @deprecated */
   @Override
   public float getFloat(int columnIndex) throws SQLException {
      Object value = this.rs.getObject(columnIndex);
      return value == null ? 0.0F : Float.parseFloat(value.toString());
   }

   /** @deprecated */
   @Override
   public float getFloat(String columnName) throws SQLException {
      Object value = this.rs.getObject(columnName);
      return value == null ? 0.0F : Float.parseFloat(value.toString());
   }

   /** @deprecated */
   @Override
   public int getInt(int columnIndex) throws SQLException {
      Object value = this.rs.getObject(columnIndex);
      return value == null ? 0 : Integer.parseInt(value.toString());
   }

   /** @deprecated */
   @Override
   public int getInt(String columnName) throws SQLException {
      Object value = this.rs.getObject(columnName);
      return value == null ? 0 : Integer.parseInt(value.toString());
   }

   @Override
   public LocalDateTime getLocalDateTime(String columnName) throws SQLException {
      Timestamp value = this.rs.getTimestamp(columnName);
      return value == null ? null : value.toLocalDateTime();
   }

   @Override
   public LocalDateTime getLocalDateTime(int columnIndex) throws SQLException {
      Timestamp value = this.rs.getTimestamp(columnIndex);
      return value == null ? null : value.toLocalDateTime();
   }

   @Override
   public LocalDate getLocalDate(String columnName) throws SQLException {
      Date value = this.rs.getDate(columnName);
      return value == null ? null : value.toLocalDate();
   }

   @Override
   public LocalDate getLocalDate(int columnIndex) throws SQLException {
      Date value = this.rs.getDate(columnIndex);
      return value == null ? null : value.toLocalDate();
   }

   @Override
   public LocalTime getLocalTime(String columnName) throws SQLException {
      Time value = this.rs.getTime(columnName);
      return value == null ? null : value.toLocalTime();
   }

   @Override
   public LocalTime getLocalTime(int columnIndex) throws SQLException {
      Time value = this.rs.getTime(columnIndex);
      return value == null ? null : value.toLocalTime();
   }
}
