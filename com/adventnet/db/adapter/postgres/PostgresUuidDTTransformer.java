package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.DTTransformer;
import java.util.UUID;

public class PostgresUuidDTTransformer implements DTTransformer {
   @Override
   public Object transform(String tableName, String columnName, Object value, String dataType) throws Exception {
      if (value == null) {
         return null;
      } else {
         return value instanceof UUID ? ((UUID)value).toString() : String.valueOf(value);
      }
   }

   @Override
   public Object unTransform(String tableName, String columnName, Object value, String dataType) throws Exception {
      return value == null ? null : UUID.fromString(String.valueOf(value));
   }
}
