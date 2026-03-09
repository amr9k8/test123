package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.UUIDDTAdapter;
import java.sql.Connection;
import java.util.logging.Logger;

public class PostgresUuidDTAdapter extends UUIDDTAdapter {
   private static final Logger LOGGER = Logger.getLogger(PostgresUuidDTAdapter.class.getName());

   @Override
   public void validateVersion(Connection conn) {
   }

   @Override
   public byte[] getBytes(Object value) {
      return value.toString().getBytes();
   }

   @Override
   public int getJavaSQLType() {
      return 1111;
   }
}
