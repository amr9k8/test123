package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.adapter.TypeTransformer;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.Reader;
import java.sql.Blob;
import java.sql.ResultSet;
import java.sql.SQLException;

public class PostgresResultSetAdapter extends ResultSetAdapter {
   public PostgresResultSetAdapter(ResultSet rs) throws SQLException {
      this(rs, null);
   }

   public PostgresResultSetAdapter(ResultSet rs, TypeTransformer transformer) throws SQLException {
      super(rs, new PostgresResultSetMetaDataAdapter(rs.getMetaData(), transformer));
      this.dbType = "postgres";
   }

   @Deprecated
   @Override
   public InputStream getBlob(int columnIndex, int type) throws SQLException {
      byte[] temp = this.rs.getBytes(columnIndex);
      return temp != null ? new ByteArrayInputStream(temp) : null;
   }

   @Deprecated
   @Override
   public InputStream getBlob(String columnName, int type) throws SQLException {
      Blob blob = this.rs.getBlob(columnName);
      return blob != null ? blob.getBinaryStream() : null;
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

   @Override
   public Reader getNCharacterStream(int columnIndex) throws SQLException {
      return this.getCharacterStream(columnIndex);
   }

   @Override
   public Reader getNCharacterStream(String columnLabel) throws SQLException {
      return this.getCharacterStream(columnLabel);
   }
}
