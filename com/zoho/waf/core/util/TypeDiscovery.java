package com.zoho.waf.core.util;

import com.zoho.waf.agent.core.type.IP;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class TypeDiscovery {
   private static final Logger LOGGER = Logger.getLogger(TypeDiscovery.class.getName());
   private static final Pattern DOUBLE_PATTERN = Pattern.compile("[\\-\\+]?[0-9]+(\\.[0-9]+)?");
   private static final Pattern LONG_PATTERN = Pattern.compile("[\\-\\+]?[0-9]+");
   private static final Pattern SPACE_PATTERN = Pattern.compile("[\\s]+");
   private static final Pattern BOOLEAN_PATTERN = Pattern.compile("true|false");
   private static final String EMPTY_PATTERN = "";

   public static TypeDefinition.TYPE getType(Object value) {
      Object object = getTypeObject(value);
      return objectToType(object);
   }

   public static Object getTypeObject(Object value) {
      if (value instanceof String) {
         String valueAsString = value.toString();
         if ("".equals(valueAsString)) {
            return valueAsString;
         }

         if (checkPattern(SPACE_PATTERN, valueAsString)) {
            return valueAsString;
         }

         valueAsString = valueAsString.trim();
         if (checkPattern(LONG_PATTERN, valueAsString)) {
            try {
               long longValue = Long.parseLong(valueAsString);
               return getNumericTypeObject(longValue);
            } catch (NumberFormatException var7) {
            }
         } else if (checkPattern(DOUBLE_PATTERN, valueAsString)) {
            try {
               double doubleValue = Double.parseDouble(valueAsString);
               if (doubleValue < Float.MAX_VALUE) {
                  return (float)doubleValue;
               }

               return doubleValue;
            } catch (NumberFormatException var6) {
            }
         } else {
            if (checkPattern(BOOLEAN_PATTERN, valueAsString)) {
               return Boolean.parseBoolean(valueAsString);
            }

            if (WAFCommonUtil.isValidInet4Address(valueAsString)) {
               return new IP(valueAsString);
            }

            valueAsString = valueAsString.trim();
            if (WAFCommonUtil.isJSONObjectFormat(valueAsString)) {
               try {
                  return JSONFactory.library().desJSONObject(valueAsString);
               } catch (IOException var5) {
               }
            } else if (WAFCommonUtil.isJSONArrayFormat(valueAsString)) {
               try {
                  return JSONFactory.library().desJSONArray(valueAsString);
               } catch (IOException var4) {
               }
            }
         }
      } else {
         if (value instanceof Long) {
            return getNumericTypeObject((Long)value);
         }

         if (value instanceof Integer) {
            return getNumericTypeObject((Integer)value);
         }
      }

      return value;
   }

   public static TypeDefinition.TYPE objectToType(Object value) {
      TypeDefinition.TYPE type = TypeDefinition.TYPE.STRING;
      if (value instanceof TypeDefinition) {
         type = ((TypeDefinition)value).getType();
      } else if (value instanceof String) {
         type = TypeDefinition.TYPE.STRING;
      } else if (value instanceof Collection) {
         type = TypeDefinition.TYPE.COLLECTION;
      } else if (value instanceof Map) {
         type = TypeDefinition.TYPE.MAP;
      } else if (value instanceof String[]) {
         type = TypeDefinition.TYPE.ARRAY;
      } else if (value instanceof JSONObject) {
         type = TypeDefinition.TYPE.JSONOBJECT;
      } else if (value instanceof JSONArray) {
         type = TypeDefinition.TYPE.JSONARRAY;
      } else if (value instanceof Short) {
         type = TypeDefinition.TYPE.SHORT;
      } else if (value instanceof Integer) {
         type = TypeDefinition.TYPE.INT;
      } else if (value instanceof Long) {
         type = TypeDefinition.TYPE.LONG;
      } else if (value instanceof Float) {
         type = TypeDefinition.TYPE.FLOAT;
      } else if (value instanceof Double) {
         type = TypeDefinition.TYPE.DOUBLE;
      } else if (value instanceof Boolean) {
         type = TypeDefinition.TYPE.BOOLEAN;
      } else if (value instanceof IP) {
         type = TypeDefinition.TYPE.IP;
      }

      return type;
   }

   public static Object getNumericTypeObject(long longValue) {
      return longValue <= 2147483647L ? getNumericTypeObject((int)longValue) : longValue;
   }

   public static Number getNumericTypeObject(int integerValue) {
      return (Number)(integerValue <= 32767 ? (short)integerValue : integerValue);
   }

   private static boolean checkPattern(Pattern pattern, String input) {
      return pattern.matcher(input).matches();
   }

   public static void main(String[] args) {
      String input = "214748364700";
   }
}
