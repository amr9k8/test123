package com.manageengine.idmf.fw.directory.db;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

public enum IDMColumnDataType {
   BIGINT(1000),
   INTEGER(1001),
   DAYS_COUNT(1002),
   O365_DOMAIN_ID(1003),
   CHAR(2000),
   JSONArray(2301),
   JSONObject(2302),
   JSONArray_TO_STRING(2303),
   JSONObject_TO_STRING(2304),
   JSONArray_TO_COMMA_STRING(2305),
   BOOLEAN(3000),
   PWD_NEVER_EXPIRES(3001),
   STRONG_PWD_REQUIRED(3002),
   DATE_STRING_TO_MILLISECONDS(4000),
   GMT_DATE(4001),
   PWD_EXPIRY_DATE(4002),
   BLOB(4102),
   IS_DELETED_BY_ATTR(5001),
   IS_DELETED_BY_TIME(5002),
   AZURE_USER_UPN(6000),
   IS_AZURE_DOMAIN_VERIFIED(6001);

   private static final Map<Integer, IDMColumnDataType> LOOKUP = new HashMap<>();
   int type;
   private static volatile HashSet<Integer> enums;

   private IDMColumnDataType(int m) {
      this.type = m;
   }

   public static IDMColumnDataType getColumnDataType(int columnDataType) {
      return LOOKUP.get(columnDataType);
   }

   public static IDMColumnDataType getColumnDataType(Long columnDataType) {
      return LOOKUP.get(columnDataType.intValue());
   }

   public int getColumnDataType() {
      return this.type;
   }

   public static boolean isValidEnum(String type) {
      return isValidEnum(valueOf(type).getColumnDataType());
   }

   public static boolean isValidEnum(Long type) {
      return isValidEnum(type.intValue());
   }

   public static boolean isValidEnum(int enumValue) {
      if (enums == null) {
         synchronized (IDMColumnDataType.class) {
            if (enums == null) {
               enums = new HashSet<>();
               IDMColumnDataType[] vals = values();

               for (IDMColumnDataType val : vals) {
                  enums.add(val.getColumnDataType());
               }
            }
         }
      }

      return enums.contains(enumValue);
   }

   static {
      for (IDMColumnDataType r : values()) {
         LOOKUP.put(r.getColumnDataType(), r);
      }
   }
}
