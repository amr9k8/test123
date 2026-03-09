package com.zoho.waf.core.http;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.util.TypeInstanceUtil;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.MapUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import com.zoho.waf.util.format.JSONDataFormat;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class HttpResponse implements HttpResponseDefinition {
   private static final Logger LOGGER = Logger.getLogger(HttpResponse.class.getName());
   public static final String HEADER_NAME = "NAME";
   public static final String HEADER_VALUE = "VALUE";
   public static final String BODY_CONVERSION_FAILED = "BODY_CONVERSION_FAILED";
   private Map<Component, ParsedObject> parsedObjects = new HashMap<>();
   private int status = -1;
   private Object body;
   private Map<String, String[]> headers = new HashMap<>();
   private String characterEncoding;
   private String contentType;
   private boolean commit;

   public HttpResponse() {
   }

   public HttpResponse(DataFormat inputRO) throws IOException {
      this.headers = this.parseMapDataFormat(inputRO);
      Object statusObj = inputRO.get(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.STATUS.getName());
      if (statusObj != null) {
         if (statusObj instanceof Integer) {
            this.status = (Integer)statusObj;
         } else {
            this.status = WAFCommonUtil.toInt(statusObj.toString());
         }
      }

      DataFormat bodyDataFormat = inputRO.getFirstChildAsFormat(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.BODY.getName());
      if (bodyDataFormat != null) {
         Object bodyObject = TypeInstanceUtil.getInstance(bodyDataFormat);
         this.body = bodyObject;
      } else {
         String s = inputRO.getString(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.BODY.getName());
         if (s != null) {
            JSONObject obj = JSONFactory.library().desJSONObject(s);
            DataFormat var7 = new JSONDataFormat(obj);
            Object bodyObject = TypeInstanceUtil.getInstance(var7);
            this.body = bodyObject;
         }
      }
   }

   private Map<String, String[]> parseMapDataFormat(DataFormat ro) {
      if (ro != null) {
         Map<String, String[]> map = new HashMap<>();
         Collection<DataFormat> itemRos = ro.getAllChildAsFormat("HEADER");
         if (itemRos != null) {
            for (DataFormat item : itemRos) {
               String value = item.getString("VALUE");
               map.put(item.getString("NAME"), value.split(","));
            }

            return map;
         }
      }

      return null;
   }

   @Override
   public int getStatus() {
      return this.status;
   }

   @Override
   public Object getBody() throws IOException {
      return this.body;
   }

   @Override
   public void setBody(Object body) {
      this.body = body;
   }

   @Override
   public Map<String, String[]> getHeaders() {
      return this.headers;
   }

   @Override
   public void setHeader(String name, String value) {
      if (this.headers == null) {
         this.headers = new HashMap<>();
      }

      this.headers.put(name, new String[]{value});
   }

   public void addHeader(String name, String[] value) {
      if (this.headers == null) {
         this.headers = new HashMap<>();
      }

      this.headers.put(name, value);
   }

   @Override
   public void addHeader(String name, String value) {
      if (this.headers == null) {
         this.headers = new HashMap<>();
      }

      if (!this.headers.containsKey(name)) {
         this.headers.put(name, new String[0]);
      }

      String[] values = this.headers.get(name);
      values = Arrays.copyOf(values, values.length + 1);
      values[values.length - 1] = value;
      this.headers.put(name, values);
   }

   @Override
   public void setCommitted(boolean commit) {
      this.commit = commit;
   }

   @Override
   public boolean isCommitted() {
      return this.commit;
   }

   @Override
   public String getCharacterEncoding() {
      return this.characterEncoding;
   }

   @Override
   public String getContentType() {
      return this.contentType;
   }

   @Override
   public long getContentLength() {
      return -1L;
   }

   @Override
   public void setContentType(String responseType) {
   }

   @Override
   public void setStatus(int status) {
      this.status = status;
   }

   @Override
   public PrintWriter getWriter() throws IOException {
      return null;
   }

   @Override
   public OutputStream getOutputStream() throws IOException {
      return null;
   }

   @Override
   public Object getValue() {
      return null;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         this.parsedObjects.put(component, componentValue);
      }
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         HttpResponseDefinition.HTTP_RESPONSE_COMPONENT responseComponent = (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT)component;
         ParsedObject parsedObject = this.parsedObjects.get(responseComponent);
         if (parsedObject == null) {
            Object value = null;
            switch (responseComponent) {
               case STATUS:
                  value = this.getStatus();
                  break;
               case HEADER:
                  value = this.getHeaders();
                  break;
               case BODY:
                  try {
                     value = this.getBody();
                  } catch (IOException var6) {
                  }
            }

            parsedObject = new ParsedObject(value);
            this.parsedObjects.put(responseComponent, parsedObject);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == null) {
         return false;
      } else if (!this.isHeaderEqual(((HttpResponse)obj).getHeaders())) {
         return false;
      } else if (this.getStatus() != ((HttpResponse)obj).getStatus()) {
         return false;
      } else {
         String s = "";

         try {
            if (this.getBody() != null && this.getBody() != s) {
               if (StringUtil.toUpperCase(this.getBody().getClass().getSimpleName()).equals(TypeDefinition.TYPE.JSONOBJECT.toString())) {
                  JSONObject jsonObj = new JSONObject(((HttpResponse)obj).getBody().toString());
                  return jsonsEqual(this.getBody(), jsonObj);
               }

               if (StringUtil.toUpperCase(this.getBody().getClass().getSimpleName()).equals(TypeDefinition.TYPE.JSONARRAY.toString())) {
                  JSONArray jsonArr = new JSONArray(((HttpResponse)obj).getBody().toString());
                  return jsonsEqual(this.getBody(), jsonArr);
               }

               if (!obj.equals(this.getBody())) {
                  return false;
               }
            }

            return true;
         } catch (IOException var4) {
            LOGGER.log(Level.SEVERE, "Unable to handle the Body of HTTP Response. Exception:{0}", var4.getMessage());
            return false;
         }
      }
   }

   public boolean isHeaderEqual(Map<String, String[]> actualheadersreceived) {
      boolean result = true;
      Map<String, String[]> testResponseHeaderMap = this.getHeaders();

      for (String headerName : testResponseHeaderMap.keySet()) {
         String[] headerValuesConfigured = testResponseHeaderMap.get(headerName);
         String[] actualValues = actualheadersreceived.get(headerName);
         if (actualValues != null) {
            if (headerValuesConfigured[0].equalsIgnoreCase("none")) {
               result = false;
            } else if (!this.isListEqualsIgnoringcase(actualValues, headerValuesConfigured)) {
               result = false;
            }
         } else if (!headerValuesConfigured[0].equalsIgnoreCase("none")) {
            result = false;
         }
      }

      return result;
   }

   boolean isListEqualsIgnoringcase(String[] a, String[] b) {
      if (a.length != b.length) {
         return false;
      } else {
         String[] a1 = new String[a.length];
         String[] b1 = new String[b.length];

         for (int cnt = 0; cnt < a.length; cnt++) {
            a1[cnt] = a[cnt];
         }

         for (int cnt = 0; cnt < b.length; cnt++) {
            b1[cnt] = b[cnt];
         }

         return Arrays.equals((Object[])a1, (Object[])b1);
      }
   }

   public static boolean jsonsEqual(Object obj1, Object obj2) throws JSONException {
      if (obj1 instanceof JSONObject) {
         JSONObject jsonObj1 = (JSONObject)obj1;
         JSONObject jsonObj2 = (JSONObject)obj2;
         JSONArray names = jsonObj1.names();
         JSONArray names2 = jsonObj2.names();
         if (names != null && names2 != null) {
            if (names.length() != names2.length()) {
               return false;
            }

            for (int i = 0; i < names.length(); i++) {
               String fieldName = names.getString(i);
               Object obj1FieldValue = jsonObj1.get(fieldName);
               Object obj2FieldValue = jsonObj2.get(fieldName);
               if (!jsonsEqual(obj1FieldValue, obj2FieldValue)) {
                  return false;
               }
            }
         }
      } else if (obj1 instanceof JSONArray) {
         JSONArray obj1Array = (JSONArray)obj1;
         JSONArray obj2Array = (JSONArray)obj2;
         if (obj1Array.length() != obj2Array.length()) {
            return false;
         }

         for (int ix = 0; ix < obj1Array.length(); ix++) {
            boolean matchFound = false;
            int matched = -1;

            for (int j = 0; j < obj2Array.length(); j++) {
               if (jsonsEqual(obj1Array.get(ix), obj2Array.opt(j))) {
                  matchFound = true;
                  matched = j;
                  break;
               }
            }

            if (!matchFound) {
               return false;
            }

            obj2Array.remove(matched);
         }
      } else if (!obj1.equals(obj2)) {
         return false;
      }

      return true;
   }

   @Override
   public int hashCode() {
      return super.hashCode();
   }

   @Override
   public DataFormat getData(FormatFactory formatter) throws JSONException {
      DataFormat dataformat = formatter.newInstance();
      dataformat.put("TYPE", TypeDefinition.TYPE.HTTP_RESPONSE);
      dataformat.put(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.STATUS.getName(), this.getStatus());
      if (this.getHeaders() != null) {
         dataformat.putChildViaFormat(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.HEADER.getName(), MapUtil.getMapAsDataFormatCollection(this.getHeaders()));
      }

      try {
         dataformat.put(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.BODY.getName(), this.getBody());
      } catch (IOException | JSONException var4) {
         LOGGER.log(Level.SEVERE, "Unable to handle the Body of HTTP Response. Exception:{0}", var4.getMessage());
      }

      return dataformat;
   }
}
