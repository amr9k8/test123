package com.zoho.waf.util.json;

import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.json.JsonMapper.Builder;
import com.fasterxml.jackson.datatype.jsonorg.JsonOrgModule;
import com.fasterxml.jackson.module.blackbird.BlackbirdModule;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Writer;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class JacksonLibrary implements JSONLibrary {
   private static final Logger LOGGER = Logger.getLogger(JacksonLibrary.class.getName());
   public static boolean initFailed = true;
   public static final ObjectMapper MAPPER;
   private static ObjectReader jsonObjReader;
   public static ObjectWriter jsonObjWriter;
   private static ObjectReader jsonArrReader;
   public static ObjectWriter jsonArrWriter;
   public static final JacksonLibrary INSTANCE = new JacksonLibrary();

   private static <T> T deserialize(Class<T> valueType, ObjectReader reader, String source) throws IOException {
      return (T)reader.readValue(source, valueType);
   }

   private static <T> T deserialize(Class<T> valueType, ObjectReader reader, byte[] source) throws IOException {
      return (T)reader.readValue(source, valueType);
   }

   private static <T> T deserialize(Class<T> valueType, ObjectReader reader, byte[] source, int offset, int length) throws IOException {
      return (T)reader.readValue(source, offset, length, valueType);
   }

   private static <T> T deserialize(Class<T> valueType, ObjectReader reader, InputStream source) throws IOException {
      return (T)reader.readValue(source, valueType);
   }

   private static <T> T deserialize(Class<T> valueType, ObjectReader reader, File source) throws IOException {
      return (T)reader.readValue(source, valueType);
   }

   @Override
   public JSONObject desJSONObject(String jsonObjStr) throws IOException {
      return deserialize(JSONObject.class, jsonObjReader, jsonObjStr);
   }

   @Override
   public JSONObject desJSONObject(byte[] jsonObjBA) throws IOException {
      return deserialize(JSONObject.class, jsonObjReader, jsonObjBA);
   }

   @Override
   public JSONObject desJSONObject(byte[] jsonObjBA, int offset, int length) throws IOException {
      return deserialize(JSONObject.class, jsonObjReader, jsonObjBA, offset, length);
   }

   @Override
   public JSONObject desJSONObject(InputStream src) throws IOException {
      return deserialize(JSONObject.class, jsonObjReader, src);
   }

   @Override
   public JSONObject desJSONObject(File src) throws IOException {
      return deserialize(JSONObject.class, jsonObjReader, src);
   }

   @Override
   public JSONArray desJSONArray(String jsonArrStr) throws IOException {
      return deserialize(JSONArray.class, jsonArrReader, jsonArrStr);
   }

   @Override
   public JSONArray desJSONArray(byte[] jsonArrBA) throws IOException {
      return deserialize(JSONArray.class, jsonArrReader, jsonArrBA);
   }

   @Override
   public JSONArray desJSONArray(byte[] jsonArrBA, int offset, int length) throws IOException {
      return deserialize(JSONArray.class, jsonArrReader, jsonArrBA, offset, length);
   }

   @Override
   public JSONArray desJSONArray(InputStream src) throws IOException {
      return deserialize(JSONArray.class, jsonArrReader, src);
   }

   @Override
   public JSONArray desJSONArray(File src) throws IOException {
      return deserialize(JSONArray.class, jsonArrReader, src);
   }

   @Override
   public String serToString(JSONObject jsonObj) throws IOException {
      return jsonObjWriter.writeValueAsString(jsonObj);
   }

   @Override
   public byte[] serToByteArray(JSONObject jsonObj) throws IOException {
      return jsonObjWriter.writeValueAsBytes(jsonObj);
   }

   @Override
   public void serToWriter(Writer writer, JSONObject jsonObj) throws IOException {
      jsonObjWriter.writeValue(writer, jsonObj);
   }

   @Override
   public String serToString(JSONArray jsonArr) throws IOException {
      return jsonArrWriter.writeValueAsString(jsonArr);
   }

   @Override
   public byte[] serToByteArray(JSONArray jsonArr) throws IOException {
      return jsonArrWriter.writeValueAsBytes(jsonArr);
   }

   @Override
   public void serToWriter(Writer writer, JSONArray jsonArr) throws IOException {
      jsonArrWriter.writeValue(writer, jsonArr);
   }

   public static void initReaderWithProperties(List<JsonReadFeature> properties) {
      if (!initFailed) {
         if (properties != null && !properties.isEmpty()) {
            JsonReadFeature[] jsonReadFeatures = properties.toArray(new JsonReadFeature[0]);
            jsonObjReader = jsonObjReader.withFeatures(jsonReadFeatures);
            jsonArrReader = jsonArrReader.withFeatures(jsonReadFeatures);
         }
      } else {
         LOGGER.log(Level.WARNING, "Jackson Library not initialized. So feature initialization is skipped");
      }
   }

   static {
      ObjectMapper mapper = null;

      try {
         Builder builder = (Builder)JsonMapper.builder()
            .addModules(new Module[]{new JsonOrgModule().addDeserializer(JSONObject.class, new WAFJSONObjectDeserializer()), new BlackbirdModule()});
         builder.configure(SerializationFeature.WRITE_NULL_MAP_VALUES, false);
         builder.disable(new DeserializationFeature[]{DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES});
         mapper = builder.build();
         jsonObjReader = mapper.readerFor(JSONObject.class);
         jsonObjWriter = mapper.writerFor(JSONObject.class);
         jsonArrReader = mapper.readerFor(JSONArray.class);
         jsonArrWriter = mapper.writerFor(JSONArray.class);
         initFailed = false;
      } catch (Throwable var2) {
         LOGGER.log(Level.WARNING, "Error initializing Jackson Library due to ", var2);
      }

      MAPPER = mapper;
   }
}
