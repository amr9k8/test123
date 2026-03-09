package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.DTTransformer;
import java.util.UUID;

public class MysqlUuidDTTransformer implements DTTransformer {
   @Override
   public Object transform(String tableName, String columnName, Object value, String dataType) throws Exception {
      String valueStr = null;
      if (value == null) {
         return null;
      } else {
         if (value instanceof UUID) {
            valueStr = ((UUID)value).toString().replace("-", "");
         } else {
            valueStr = String.valueOf(value).replace("-", "");
         }

         return valueStr;
      }
   }

   @Override
   public Object unTransform(String tableName, String columnName, Object value, String dataType) throws Exception {
      if (value == null) {
         return null;
      } else {
         return value instanceof UUID ? value : UUID.fromString(this.formUUIDString(String.valueOf(value)));
      }
   }

   private String formUUIDString(String value) {
      StringBuilder sb = new StringBuilder();
      sb.append(value.substring(0, 8) + "-");
      sb.append(value.substring(8, 12) + "-");
      sb.append(value.substring(12, 16) + "-");
      sb.append(value.substring(16, 20) + "-");
      sb.append(value.substring(20, 32));
      return sb.toString();
   }
}
