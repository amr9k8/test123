package com.manageengine.idmf.fw.directory.db;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.directory.azure.IDMAzureHandler;
import java.sql.Timestamp;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;
import java.util.StringTokenizer;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.joda.time.DateTime;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMDataHandler {
   private static final Logger LOGGER = Logger.getLogger(IDMDataHandler.class.getName());

   public static Object getDBCustomizedValues(Object dataValue, IDMColumnDataType columnDataType, Object obj) {
      Object data = JSONObject.NULL;

      try {
         switch (columnDataType) {
            case DAYS_COUNT:
               if (dataValue != null && dataValue != JSONObject.NULL) {
                  Date date = parseDate((String)dataValue);
                  data = date.getTime();
                  long diff = System.currentTimeMillis() - (Long)data;
                  data = (long)Math.round((float)(diff / 86400000L));
               }
               break;
            case BIGINT:
               if (dataValue != null && dataValue != JSONObject.NULL) {
                  data = dataValue;
               }
               break;
            case CHAR:
            case BLOB:
            case JSONArray_TO_STRING:
            case JSONObject_TO_STRING:
               if (dataValue != null && !String.valueOf(dataValue).equalsIgnoreCase("null") && !String.valueOf(dataValue).equalsIgnoreCase("<null>")) {
                  data = String.valueOf(dataValue);
               }
               break;
            case JSONArray_TO_COMMA_STRING:
               String str = "";
               if (dataValue != null && dataValue instanceof JSONArray) {
                  JSONArray array = (JSONArray)dataValue;

                  for (int l = 0; l < array.length(); l++) {
                     str = str + array.optString(l, null);
                     if (l < array.length() - 1) {
                        str = str + ",";
                     }
                  }
               }

               data = str;
               break;
            case BOOLEAN:
               if (dataValue != null && dataValue != JSONObject.NULL) {
                  data = !(dataValue instanceof Boolean) ? Boolean.parseBoolean((String)dataValue) : dataValue;
               }
               break;
            case DATE_STRING_TO_MILLISECONDS:
               if (dataValue != null && dataValue != JSONObject.NULL) {
                  DateTime date = DateTime.parse((String)dataValue);
                  data = date.toDate().getTime();
               }
               break;
            case GMT_DATE:
               if (dataValue != null && dataValue != JSONObject.NULL) {
                  Date date = parseDate((String)dataValue);
                  data = new Timestamp(date.getTime());
               }
               break;
            case IS_DELETED_BY_ATTR:
               data = true;
               break;
            case IS_DELETED_BY_TIME:
               data = dataValue != null && dataValue != JSONObject.NULL;
               break;
            case AZURE_USER_UPN:
               if (dataValue != null && dataValue != JSONObject.NULL) {
                  String userPrincipalName = String.valueOf(dataValue);
                  data = userPrincipalName.contains("#EXT#")
                     ? userPrincipalName.substring(0, userPrincipalName.indexOf("#EXT#")).replace("_", "@")
                     : userPrincipalName;
               }
               break;
            case IS_AZURE_DOMAIN_VERIFIED:
               data = (Boolean)dataValue ? "idmf.domain.column.domain_status.verified" : "idmf.domain.column.domain_status.unverified";
               break;
            case PWD_NEVER_EXPIRES:
               data = dataValue != null ? dataValue.toString().contains("DisablePasswordExpiration") : false;
               break;
            case STRONG_PWD_REQUIRED:
               data = dataValue != null ? !dataValue.toString().contains("DisableStrongPassword") : true;
               break;
            case PWD_EXPIRY_DATE:
               data = IDMAzureHandler.getAADPasswordExpiryDate(dataValue, (JSONObject)obj);
               break;
            case O365_DOMAIN_ID:
               String domainName = ((String)dataValue).substring(((String)dataValue).indexOf("@") + 1);
               data = ((JSONObject)obj).getJSONObject("DOMAINS").getJSONObject(domainName).get("DOMAIN_ID");
               break;
            default:
               data = dataValue;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      return data;
   }

   private static Date parseDate(String dateString) {
      String[] formats = new String[]{
         "yyyy-MM-dd'T'HH:mm:ss'Z'",
         "yyyy-MM-dd'T'HH:mm:ssZ",
         "yyyy-MM-dd'T'HH:mm:ss",
         "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
         "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
         "yyyy-MM-dd HH:mm:ss",
         "MM/dd/yyyy HH:mm:ss",
         "MM/dd/yyyy'T'HH:mm:ss.SSS'Z'",
         "MM/dd/yyyy'T'HH:mm:ss.SSSZ",
         "MM/dd/yyyy'T'HH:mm:ss.SSS",
         "MM/dd/yyyy'T'HH:mm:ssZ",
         "MM/dd/yyyy'T'HH:mm:ss",
         "yyyy:MM:dd HH:mm:ss",
         "yyyyMMdd"
      };
      if (dateString != null) {
         for (String parse : formats) {
            DateFormat sdf = new SimpleDateFormat(parse, Locale.ENGLISH);
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));

            try {
               return sdf.parse(dateString);
            } catch (ParseException var8) {
            }
         }
      }

      return null;
   }

   public static JSONObject objectToColumnJSONObject(JSONObject data, DataObject columnDataTypeDetails) {
      return objectToColumnJSONObject(data, columnDataTypeDetails, null);
   }

   public static JSONObject objectToColumnJSONObject(JSONObject data, DataObject columnDataTypeDetails, Object obj) {
      JSONObject columnData = new JSONObject();

      try {
         Iterator<Row> rows = columnDataTypeDetails.getRows("IDMFDirectoryColumnsDetails");

         while (rows.hasNext()) {
            Row row = rows.next();
            if (row != null) {
               JSONObject rowObject = DBUtil.getRowAsJSON(row);
               Object attrVal = getData(data, rowObject.getString("DIRECTORY_ATTRIBUTE_NAME"));
               if (attrVal != null) {
                  Object dbValue = getDBCustomizedValues(
                     attrVal, IDMColumnDataType.getColumnDataType(((Long)rowObject.get("DIRECTORY_COLUMN_DATATYPE")).intValue()), obj
                  );
                  rowObject.put("DIRECTORY_COLUMN_VALUE", dbValue);
                  columnData.put((String)rowObject.get("DIRECTORY_COLUMN_NAME"), rowObject);
               }
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      }

      return columnData;
   }

   private static Object getData(JSONObject data, String dataColumnKey) {
      Object attrVal = null;

      try {
         StringTokenizer st = new StringTokenizer(dataColumnKey, ".");
         attrVal = getData(data, st);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return attrVal;
   }

   public static Object getData(Object data, StringTokenizer tokenKey) {
      String key = tokenKey.nextToken();
      Integer index = null;
      if (Pattern.matches("^\\[\\d+\\]$", key)) {
         index = Integer.parseInt(key.substring(1, key.length() - 1));
         if (((JSONArray)data).length() < index) {
            return null;
         }
      } else {
         if (!((JSONObject)data).has(key)) {
            return null;
         }

         if (((JSONObject)data).get(key) == JSONObject.NULL || ((JSONObject)data).get(key).equals("null")) {
            return ((JSONObject)data).get(key);
         }
      }

      if (tokenKey.countTokens() == 0) {
         return index != null ? ((JSONArray)data).get(index) : ((JSONObject)data).get(key);
      } else {
         return index != null ? getData(((JSONArray)data).get(index), tokenKey) : getData(((JSONObject)data).get(key), tokenKey);
      }
   }
}
