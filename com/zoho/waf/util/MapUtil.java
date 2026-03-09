package com.zoho.waf.util;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.JSONDataFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Logger;
import org.json.JSONObject;

public class MapUtil {
   private static final Logger LOGGER = Logger.getLogger(MapUtil.class.getName());
   private static final String NAME = "NAME";
   private static final String VALUE = "VALUE";

   public static String getValueAsString(Map<?, ?> map, Object key) {
      return (String)map.get(key);
   }

   public static Boolean getValueAsBoolean(Map<?, ?> map, Object key) {
      return (Boolean)map.get(key);
   }

   public static <T> List<T> getValueAsList(Map<String, ?> map, String key) {
      return (List<T>)map.get(key);
   }

   public static <T> ArrayList<T> getValueAsArrayList(Map<String, ?> map, String key) {
      return (ArrayList<T>)map.get(key);
   }

   public static <E, T> Map<E, T> getValueAsMap(Map<String, ?> map, String key) {
      return (Map<E, T>)map.get(key);
   }

   public static boolean isEmpty(Map<?, ?> map) {
      return map == null || map.isEmpty();
   }

   public static boolean isNotEmpty(Map<?, ?> map) {
      return !isEmpty(map);
   }

   public static Double getValueAsDouble(Map<String, ?> map, String key) {
      Object val = map.get(key);
      return val instanceof Double ? (Double)val : ((Number)val).doubleValue();
   }

   public static Long getValueAsLong(Map<String, ?> map, String key) {
      Object val = map.get(key);
      return val instanceof Long ? (Long)val : ((Number)val).longValue();
   }

   public static Integer getValueAsInt(Map<String, ?> map, String key) {
      Object val = map.get(key);
      return val instanceof Integer ? (Integer)val : ((Number)val).intValue();
   }

   public static void remove(Map<?, ?> map, Collection<?> keys) {
      for (Object key : keys) {
         map.remove(key);
      }
   }

   public static Collection getMapAsDataFormatCollection(Map<String, String[]> map) {
      Collection<DataFormat> collection = new ArrayList<>();

      for (Entry<String, String[]> entry : map.entrySet()) {
         JSONObject jsonObjVal = new JSONObject();
         jsonObjVal.put("NAME", entry.getKey());
         jsonObjVal.put("VALUE", StringUtil.combineStrings(new String(), Arrays.asList(entry.getValue())));
         collection.add(new JSONDataFormat(jsonObjVal));
      }

      return collection;
   }

   public static Map<String, String[]> valueListToArray(Map<String, List<String>> valueListMap) {
      Map<String, String[]> map = new HashMap<>();

      for (Entry<String, List<String>> valueListEntry : valueListMap.entrySet()) {
         map.put(valueListEntry.getKey(), valueListEntry.getValue().toArray(new String[0]));
      }

      return map;
   }

   public static void addToMap(Map<String, String[]> map, String name, String value) {
      if (!map.containsKey(name)) {
         map.put(name, new String[0]);
      }

      String[] values = map.get(name);
      int size = values.length;
      String[] newValueArray = Arrays.copyOf(values, size + 1);
      newValueArray[size] = value;
      map.put(name, newValueArray);
   }

   public static <K, V> K getKeyByValue(Map<K, V> map, V value) {
      for (Entry<K, V> entry : map.entrySet()) {
         if (value.equals(entry.getValue())) {
            return entry.getKey();
         }
      }

      return null;
   }
}
