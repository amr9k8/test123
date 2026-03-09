package com.zoho.waf.util.json;

import com.zoho.waf.util.WAFCommonUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

public class JsonOrgLibrary implements JSONLibrary {
   public static final JsonOrgLibrary INSTANCE = new JsonOrgLibrary();

   @Override
   public JSONObject desJSONObject(String jsonObjStr) throws IOException {
      return new JSONObject(jsonObjStr);
   }

   @Override
   public JSONObject desJSONObject(byte[] jsonObjBA) throws IOException {
      return this.desJSONObject(new String(jsonObjBA));
   }

   @Override
   public JSONObject desJSONObject(byte[] jsonObjBA, int offset, int length) throws IOException {
      return this.desJSONObject(new String(jsonObjBA, offset, length));
   }

   @Override
   public JSONObject desJSONObject(InputStream src) throws IOException {
      return new JSONObject(new JSONTokener(src));
   }

   @Override
   public JSONObject desJSONObject(File src) throws IOException {
      FileInputStream fis = new FileInputStream(src);

      JSONObject var3;
      try {
         var3 = this.desJSONObject(fis);
      } finally {
         WAFCommonUtil.safeClose(fis);
      }

      return var3;
   }

   @Override
   public JSONArray desJSONArray(String jsonArrStr) throws IOException {
      return new JSONArray(jsonArrStr);
   }

   @Override
   public JSONArray desJSONArray(byte[] jsonArrBA) throws IOException {
      return this.desJSONArray(new String(jsonArrBA));
   }

   @Override
   public JSONArray desJSONArray(byte[] jsonArrBA, int offset, int length) throws IOException {
      return this.desJSONArray(new String(jsonArrBA, offset, length));
   }

   @Override
   public JSONArray desJSONArray(InputStream src) throws IOException {
      return new JSONArray(new JSONTokener(src));
   }

   @Override
   public JSONArray desJSONArray(File src) throws IOException {
      FileInputStream fis = new FileInputStream(src);

      JSONArray var3;
      try {
         var3 = this.desJSONArray(fis);
      } finally {
         WAFCommonUtil.safeClose(fis);
      }

      return var3;
   }

   @Override
   public String serToString(JSONObject jsonObj) throws IOException {
      return jsonObj.toString(0);
   }

   @Override
   public byte[] serToByteArray(JSONObject jsonObj) throws IOException {
      return this.serToString(jsonObj).getBytes(StandardCharsets.UTF_8);
   }

   @Override
   public void serToWriter(Writer writer, JSONObject jsonObj) throws IOException {
      writer.write(this.serToString(jsonObj));
   }

   @Override
   public String serToString(JSONArray jsonArr) throws IOException {
      return jsonArr.toString(0);
   }

   @Override
   public byte[] serToByteArray(JSONArray jsonArr) throws IOException {
      return this.serToString(jsonArr).getBytes(StandardCharsets.UTF_8);
   }

   @Override
   public void serToWriter(Writer writer, JSONArray jsonArr) throws IOException {
      writer.write(this.serToString(jsonArr));
   }
}
