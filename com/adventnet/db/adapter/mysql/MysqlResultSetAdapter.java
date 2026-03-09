package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.adapter.TypeTransformer;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class MysqlResultSetAdapter extends ResultSetAdapter {
   public MysqlResultSetAdapter(ResultSet rs) throws SQLException {
      this(rs, null);
   }

   public MysqlResultSetAdapter(ResultSet rs, TypeTransformer transformer) throws SQLException {
      super(rs, new MysqlResultSetMetaDataAdapter(rs.getMetaData(), transformer));
      this.dbType = "mysql";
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
