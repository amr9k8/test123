package com.zoho.waf.util;

import com.fasterxml.jackson.core.JsonEncoding;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.JSONDataFormat;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Function;
import org.json.JSONArray;
import org.json.JSONObject;

public class JSONUtil {
   public static String getString(JSONObject jsonObject, String key) {
      Object value = jsonObject.opt(key);
      return WAFCommonUtil.isValid(value) && value instanceof String ? (String)value : null;
   }

   public static String quote(Object jsonObject) {
      return jsonObject instanceof JSONObject ? quote((JSONObject)jsonObject) : null;
   }

   public static String quote(JSONObject jsonObject) {
      return JSONObject.quote(jsonObject.toString());
   }

   public static DataFormat toDataFormat(JSONObject jsonObject, DataFormat dataFormat) {
      for (String key : jsonObject.keySet()) {
         dataFormat.put(key, jsonObject.get(key));
      }

      return dataFormat;
   }

   public static Collection<DataFormat> toDataFormat(JSONArray array) {
      Collection<DataFormat> datas = new ArrayList<>(array.length());

      for (Object object : array) {
         datas.add(new JSONDataFormat((JSONObject)object));
      }

      return datas;
   }

   public static JSONArray toJSONArray(Collection<DataFormat> agentPackagesData) {
      JSONArray array = new JSONArray();

      for (DataFormat agentPackageData : agentPackagesData) {
         array.put(agentPackageData.getOriginal());
      }

      return array;
   }

   public static boolean isJSONArray(Object object) {
      if (object == null) {
         return false;
      } else if (object instanceof JSONArray) {
         return true;
      } else {
         String contentAsString = object.toString().trim();
         return contentAsString.startsWith("[") && contentAsString.endsWith("]");
      }
   }

   public static void createJsonObjectPair(JSONObject obj, String key) {
      if (!obj.has(key)) {
         JSONObject jsonObj = new JSONObject();
         obj.put(key, jsonObj);
      }
   }

   public static void writeAsJSONArrayToDisk(InputStream inputStream, File file, String arrayKey, Function<String, Boolean> validator) throws NoSuchAlgorithmException, IOException {
      Objects.requireNonNull(inputStream, "Inputstream cannot be null");
      Objects.requireNonNull(file, "File cannot be null");
      JsonGenerator jsonGenerator = new JsonFactory().createGenerator(file, JsonEncoding.UTF8);
      BufferedReader bufferedReader = null;

      try {
         boolean isFirstWrite = true;
         bufferedReader = new BufferedReader(new InputStreamReader(inputStream));

         for (String eachLine = bufferedReader.readLine(); eachLine != null; eachLine = bufferedReader.readLine()) {
            eachLine = eachLine.trim();
            if (validator.apply(eachLine)) {
               if (isFirstWrite) {
                  jsonGenerator.writeStartObject();
                  jsonGenerator.writeFieldName(arrayKey);
                  jsonGenerator.writeStartArray();
                  isFirstWrite = false;
               }

               jsonGenerator.writeString(eachLine);
            }
         }

         if (!isFirstWrite) {
            jsonGenerator.writeEndArray();
            jsonGenerator.writeEndObject();
         }
      } finally {
         IOUtil.closeSilently(bufferedReader);
         jsonGenerator.close();
      }
   }
}
