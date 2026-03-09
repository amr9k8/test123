package com.zoho.waf.core.type.util;

import com.zoho.waf.core.http.HttpRequest;
import com.zoho.waf.core.type.Domain;
import com.zoho.waf.core.type.FormData;
import com.zoho.waf.core.type.GPSCoordinate;
import com.zoho.waf.core.type.GeoIP;
import com.zoho.waf.core.type.Url;
import com.zoho.waf.core.type.Useragent;
import com.zoho.waf.core.type.def.GPSCoordinateDefinition;
import com.zoho.waf.core.type.def.GeoIPDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UrlDefinition;
import com.zoho.waf.core.type.def.UseragentDefinition;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONObject;

public class TypeInstanceUtil {
   private static final String ITEM = "ITEM";
   public static final String TYPE = "TYPE";
   public static final String VALUE = "VALUE";
   public static final String VALUES = "VALUES";

   public static TypeDefinition.TYPE getType(DataFormat dataFormat) {
      String typeAsString = dataFormat.getString("TYPE");
      return typeAsString != null ? TypeDefinition.TYPE.valueOf(StringUtil.toUpperCase(typeAsString)) : null;
   }

   public static Object getInstance(DataFormat inputRO) throws IOException {
      TypeDefinition.TYPE type = getType(inputRO);
      if (type != null) {
         switch (type) {
            case HTTP_REQUEST:
               return newHttpRequest(inputRO);
            case COLLECTION:
               return newCollection(inputRO);
            case GEO_IP:
               return newGeoIp(inputRO);
            case GPS_COORDINATE:
               return newGPSCoordinate(inputRO);
            case USERAGENT:
               return newUserAgent(inputRO);
            case MAP:
               return newMap(inputRO);
            case ARRAY:
               if (inputRO.getString("VALUES") != null) {
                  return inputRO.getString("VALUES").split(",");
               }

               return new String[0];
            case URL:
               return newUrl(inputRO);
            case FORM_DATA:
               return new FormData(inputRO);
            case BLOB:
               return newBlobData(inputRO);
            case STRING:
               return inputRO.getString("VALUE");
            case JSONOBJECT:
               return newJSONObject(inputRO);
            case JSONARRAY:
               return newJSONArray(inputRO);
            case PROPERTIES:
               return newProperties(inputRO);
         }
      }

      return null;
   }

   public static Map newMap(DataFormat inputRO) throws IOException {
      Map keyValues = new HashMap();
      if (inputRO != null) {
         Collection<DataFormat> itemRos = inputRO.getAllChildAsFormat("ITEM");
         if (itemRos != null) {
            for (DataFormat itemRo : itemRos) {
               DataFormat valueData = itemRo.getFirstChildAsFormat("VALUE");
               if (valueData != null) {
                  keyValues.put(itemRo.getString("KEY"), getInstance(valueData));
               } else {
                  keyValues.put(itemRo.getString("KEY"), itemRo.getString("VALUE"));
               }
            }
         }
      }

      return keyValues;
   }

   private static Url newUrl(DataFormat inputRO) throws IOException {
      String scheme = inputRO.getString(UrlDefinition.URL_COMPONENTS.SCHEME.getName());
      String domain = inputRO.getString(UrlDefinition.URL_COMPONENTS.DOMAIN.getName());
      int port = 0;
      if (inputRO.getString(UrlDefinition.URL_COMPONENTS.PORT.getName()) != null) {
         port = Integer.parseInt(inputRO.getString(UrlDefinition.URL_COMPONENTS.PORT.getName()));
      }

      String path = inputRO.getString(UrlDefinition.URL_COMPONENTS.PATH.getName());
      Map<String, String[]> queryString = newMap(inputRO.getFirstChildAsFormat(UrlDefinition.URL_COMPONENTS.QUERY_STRING.getName()));
      String fragment = inputRO.getString(UrlDefinition.URL_COMPONENTS.FRAGMENT.getName());
      return new Url(scheme, new Domain(domain), port, path, queryString, fragment);
   }

   private static Useragent newUserAgent(DataFormat inputRO) {
      String deviceName = inputRO.getString(UseragentDefinition.USERAGENT_COMPONENT.DEVICE_NAME.getName());
      String deviceType = inputRO.getString(UseragentDefinition.USERAGENT_COMPONENT.DEVICE_TYPE.getName());
      String osName = inputRO.getString(UseragentDefinition.USERAGENT_COMPONENT.OS_NAME.getName());
      int osMajorVersion = getVersion(inputRO.getString(UseragentDefinition.USERAGENT_COMPONENT.OS_MAJOR_VERSION.getName()));
      int osMinorVersion = getVersion(inputRO.getString(UseragentDefinition.USERAGENT_COMPONENT.OS_MINOR_VERSION.getName()));
      String browserName = inputRO.getString(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_NAME.getName());
      int browserMajorVersion = getVersion(inputRO.getString(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_MAJOR_VERSION.getName()));
      int browserMinorVersion = getVersion(inputRO.getString(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_MINOR_VERSION.getName()));
      return new Useragent(deviceName, deviceType, osName, osMajorVersion, osMinorVersion, browserName, browserMajorVersion, browserMinorVersion);
   }

   private static int getVersion(String version) {
      return version != null ? Integer.parseInt(version) : 0;
   }

   private static GPSCoordinate newGPSCoordinate(DataFormat inputRO) {
      return new GPSCoordinate(
         getCoordinate(inputRO.getString(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LATITUDE.getName())),
         getCoordinate(inputRO.getString(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LONGITUDE.getName()))
      );
   }

   private static double getCoordinate(String coordinate) {
      return coordinate != null ? Double.parseDouble(coordinate) : 0.0;
   }

   private static GeoIP newGeoIp(DataFormat inputRO) {
      String country = inputRO.getString(GeoIPDefinition.GEO_IP_COMPONENT.COUNTRY.getName());
      String countryCode = inputRO.getString(GeoIPDefinition.GEO_IP_COMPONENT.COUNTRY_CODE.getName());
      String region = inputRO.getString(GeoIPDefinition.GEO_IP_COMPONENT.REGION.getName());
      String city = inputRO.getString(GeoIPDefinition.GEO_IP_COMPONENT.CITY.getName());
      return new GeoIP(
         country,
         countryCode,
         region,
         city,
         getCoordinate(inputRO.getString(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LATITUDE.getName())),
         getCoordinate(inputRO.getString(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LONGITUDE.getName()))
      );
   }

   private static Collection<?> newCollection(DataFormat inputRO) throws IOException {
      String values = inputRO.getString("VALUES");
      if (WAFCommonUtil.isValid(values)) {
         return StringUtil.splitToList(',', values);
      } else {
         Collection<Object> collection = new ArrayList<>();
         Collection<DataFormat> itemROs = inputRO.getAllChildAsFormat("ITEM");
         if (itemROs != null) {
            for (DataFormat itemRO : itemROs) {
               collection.add(getInstance(itemRO));
            }
         }

         return collection;
      }
   }

   private static HttpRequestDefinition newHttpRequest(DataFormat inputRO) throws IOException {
      return new HttpRequest(inputRO);
   }

   public static JSONObject newJSONObject(DataFormat inputRO) throws IOException {
      JSONObject jsonObj = new JSONObject();
      if (inputRO != null) {
         for (DataFormat itemRo : inputRO.getAllChildAsFormat("ITEM")) {
            DataFormat valueData = itemRo.getFirstChildAsFormat("VALUE");
            if (valueData != null) {
               jsonObj.put(itemRo.getString("KEY"), getInstance(valueData));
            } else {
               jsonObj.put(itemRo.getString("KEY"), itemRo.getString("VALUE"));
            }
         }
      }

      return jsonObj;
   }

   private static JSONArray newJSONArray(DataFormat inputRO) throws IOException {
      String values = inputRO.getString("VALUES");
      JSONArray jsonArray = new JSONArray();
      if (WAFCommonUtil.isValid(values)) {
         for (String value : StringUtil.splitToList(',', values)) {
            jsonArray.put(value);
         }

         return jsonArray;
      } else {
         Collection<DataFormat> itemROs = inputRO.getAllChildAsFormat("ITEM");
         if (itemROs != null) {
            for (DataFormat itemRO : itemROs) {
               jsonArray.put(getInstance(itemRO));
            }
         }

         return jsonArray;
      }
   }

   private static Properties newProperties(DataFormat inputRO) throws IOException {
      Properties keyValues = new Properties();
      if (inputRO != null) {
         for (DataFormat itemRo : inputRO.getAllChildAsFormat("ITEM")) {
            DataFormat valueData = itemRo.getFirstChildAsFormat("VALUE");
            if (valueData != null) {
               keyValues.put(itemRo.getString("KEY"), getInstance(valueData));
            } else {
               keyValues.put(itemRo.getString("KEY"), itemRo.getString("VALUE"));
            }
         }
      }

      return keyValues;
   }

   private static InputStream newBlobData(DataFormat inputRO) {
      Object value = inputRO.get("VALUE");
      return value instanceof String ? new ByteArrayInputStream(((String)value).getBytes()) : null;
   }
}
