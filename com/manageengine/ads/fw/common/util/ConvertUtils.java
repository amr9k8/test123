package com.manageengine.ads.fw.common.util;

import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.exception.ADSInternalError;
import java.lang.reflect.Array;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ConvertUtils {
   public static Object stringToDataType(String string, Class<?> dataType) {
      if (string == null) {
         return null;
      } else if (dataType.isArray()) {
         String[] array = string.split(",");
         return convert(array, dataType);
      } else {
         return convert(string, dataType);
      }
   }

   public static Object jsonToBean(Object json, Class<?> bean) {
      if (json == null) {
         return null;
      } else if (bean.equals(JSONArray.class)) {
         if (!(json instanceof JSONArray)) {
            throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION, "Unsupported data type conversion to: JSON Array");
         } else {
            return json;
         }
      } else if (bean.equals(JSONObject.class)) {
         if (!(json instanceof JSONObject)) {
            throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION, "Unsupported data type conversion to: JSON Object");
         } else {
            return json;
         }
      } else if (bean.isArray()) {
         if (!(json instanceof JSONArray)) {
            throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION, "Unsupported data type conversion to: JSON Array");
         } else {
            return json;
         }
      } else {
         return json;
      }
   }

   private static Object convert(String[] array, Class<?> dataType) {
      if (array != null && dataType.isArray()) {
         Class<?> componentType = dataType.getComponentType();
         Object resultArray = Array.newInstance(componentType, array.length);

         for (int i = 0; i < array.length; i++) {
            Array.set(resultArray, i, convert(array[i], componentType));
         }

         return resultArray;
      } else {
         return null;
      }
   }

   private static Object convert(String convertValue, Class<?> dataType) {
      if (convertValue == null) {
         return null;
      } else if (dataType.equals(String.class)) {
         return convertValue;
      } else if (dataType.equals(Long.class)) {
         return getLong(convertValue);
      } else if (dataType.equals(Integer.class)) {
         return getInteger(convertValue);
      } else if (dataType.equals(Float.class)) {
         return getFloat(convertValue);
      } else if (dataType.equals(Double.class)) {
         return getDouble(convertValue);
      } else if (dataType.equals(Boolean.class)) {
         return getBoolean(convertValue);
      } else if (dataType.equals(JSONObject.class)) {
         return getJSONObject(convertValue);
      } else if (dataType.equals(JSONArray.class)) {
         return getJSONArray(convertValue);
      } else {
         throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION, "Unsupported data type conversion to: " + dataType.getName());
      }
   }

   public static JSONArray getJSONArray(String convertValue) {
      try {
         return new JSONArray(convertValue);
      } catch (JSONException var2) {
         return new JSONArray();
      }
   }

   public static JSONObject getJSONObject(String convertValue) {
      try {
         return new JSONObject(convertValue);
      } catch (JSONException var2) {
         return new JSONObject();
      }
   }

   public static Boolean getBoolean(String convertValue) {
      try {
         return Boolean.parseBoolean(convertValue);
      } catch (JSONException var2) {
         return Boolean.FALSE;
      }
   }

   public static Double getDouble(String convertValue) {
      try {
         return Double.parseDouble(convertValue);
      } catch (NumberFormatException var2) {
         return 0.0;
      }
   }

   public static Float getFloat(String convertValue) {
      try {
         return Float.parseFloat(convertValue);
      } catch (NumberFormatException var2) {
         return 0.0F;
      }
   }

   public static Integer getInteger(String convertValue) {
      try {
         return Integer.parseInt(convertValue);
      } catch (NumberFormatException var2) {
         return 0;
      }
   }

   public static Long getLong(String convertValue) {
      try {
         return Long.parseLong(convertValue);
      } catch (NumberFormatException var2) {
         return 0L;
      }
   }

   public static String convertBytesToReadableSize(long bytes) {
      if (bytes < CommonConstants.BYTES_PER_KB) {
         return bytes + " Bytes";
      } else if (bytes < CommonConstants.BYTES_PER_MB) {
         return String.format("%.2f KB", (double)bytes / CommonConstants.BYTES_PER_KB.longValue());
      } else {
         return bytes < CommonConstants.BYTES_PER_GB
            ? String.format("%.2f MB", (double)bytes / CommonConstants.BYTES_PER_MB.longValue())
            : String.format("%.2f GB", (double)bytes / CommonConstants.BYTES_PER_GB.longValue());
      }
   }
}
