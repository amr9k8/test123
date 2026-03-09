package com.adventnet.db.adapter;

public class CharDTTransformer implements DTTransformer {
   @Override
   public Object transform(String tableName, String columnName, Object value, String dataType) throws Exception {
      return value;
   }

   @Override
   public Object unTransform(String tableName, String columnName, Object value, String dataType) throws Exception {
      return value;
   }
}
