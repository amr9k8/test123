package com.zoho.waf.old.util;

import com.zoho.waf.old.TYPE;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TypeDiscovery {
   private static final Logger LOGGER = Logger.getLogger(TypeDiscovery.class.getName());
   private static final Pattern DOUBLE_PATTERN = Pattern.compile("[\\-\\+]?[0-9]+(\\.[0-9]+)?");
   private static final Pattern LONG_PATTERN = Pattern.compile("[\\-\\+]?[0-9]+");
   private static final Pattern SPACE_PATTERN = Pattern.compile("[\\s]+");
   private static final Pattern BOOLEAN_PATTERN = Pattern.compile("true|false");
   private static final String EMPTY_PATTERN = "";

   public static TYPE getType(Object value) {
      TYPE type = TYPE.STRING;
      if (value instanceof String) {
         String valueAsString = value.toString();
         if ("".equals(valueAsString)) {
            type = TYPE.STRING;
         } else if (checkPattern(SPACE_PATTERN, valueAsString)) {
            type = TYPE.STRING;
         } else {
            valueAsString = valueAsString.trim();
            if (CommonUtil.isJSONObjectFormat(valueAsString)) {
               try {
                  new JSONObject(valueAsString);
                  type = TYPE.JSONOBJECT;
               } catch (JSONException var12) {
               }
            } else if (CommonUtil.isJSONArrayFormat(valueAsString)) {
               try {
                  new JSONArray(valueAsString);
                  type = TYPE.JSONARRAY;
               } catch (JSONException var11) {
               }
            } else if (checkPattern(LONG_PATTERN, valueAsString)) {
               try {
                  long longValue = Long.parseLong(valueAsString);
                  if (longValue <= 32767L) {
                     type = TYPE.SHORT;
                  } else if (longValue <= 2147483647L) {
                     type = TYPE.INT;
                  } else {
                     type = TYPE.LONG;
                  }
               } catch (NumberFormatException var10) {
               }
            } else if (checkPattern(DOUBLE_PATTERN, valueAsString)) {
               try {
                  double doubleValue = Double.parseDouble(valueAsString);
                  if (doubleValue < 3.4028235E38) {
                     type = TYPE.FLOAT;
                  } else {
                     type = TYPE.DOUBLE;
                  }
               } catch (NumberFormatException var9) {
               }
            } else if (checkPattern(BOOLEAN_PATTERN, valueAsString)) {
               type = TYPE.BOOLEAN;
            } else if (valueAsString.length() < 200 && valueAsString.indexOf(",") != -1) {
               String[] valuesArray = valueAsString.split(",");
               TYPE originalType = type;
               boolean isSameTypeDetected = false;

               for (int i = 0; i < valuesArray.length; i++) {
                  String valueStr = valuesArray[i];
                  TYPE detectedType = getType(valueStr);
                  if (i != 0) {
                     if (originalType != detectedType) {
                        isSameTypeDetected = false;
                        break;
                     }

                     isSameTypeDetected = true;
                  }

                  originalType = detectedType;
               }

               if (isSameTypeDetected && TYPE.isPrimitiveType(originalType)) {
                  type = originalType;
               }
            }
         }
      } else if (value instanceof JSONObject) {
         type = TYPE.JSONOBJECT;
      } else if (value instanceof JSONArray) {
         type = TYPE.JSONARRAY;
      } else if (value instanceof Short) {
         type = TYPE.SHORT;
      } else if (value instanceof Integer) {
         type = TYPE.INT;
      } else if (value instanceof Long) {
         type = TYPE.LONG;
      } else if (value instanceof Float) {
         type = TYPE.FLOAT;
      } else if (value instanceof Double) {
         type = TYPE.DOUBLE;
      } else if (value instanceof Boolean) {
         type = TYPE.BOOLEAN;
      }

      return type;
   }

   private static boolean checkPattern(Pattern pattern, String input) {
      return pattern.matcher(input).matches();
   }

   public static void main(String[] args) {
      String input = "214748364700";
   }
}
