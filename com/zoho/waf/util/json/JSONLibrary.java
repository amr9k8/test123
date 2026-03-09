package com.zoho.waf.util.json;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Writer;
import org.json.JSONArray;
import org.json.JSONObject;

public interface JSONLibrary {
   JSONObject desJSONObject(String var1) throws IOException;

   JSONObject desJSONObject(byte[] var1) throws IOException;

   JSONObject desJSONObject(byte[] var1, int var2, int var3) throws IOException;

   JSONObject desJSONObject(InputStream var1) throws IOException;

   JSONObject desJSONObject(File var1) throws IOException;

   JSONArray desJSONArray(String var1) throws IOException;

   JSONArray desJSONArray(byte[] var1) throws IOException;

   JSONArray desJSONArray(byte[] var1, int var2, int var3) throws IOException;

   JSONArray desJSONArray(InputStream var1) throws IOException;

   JSONArray desJSONArray(File var1) throws IOException;

   String serToString(JSONObject var1) throws IOException;

   byte[] serToByteArray(JSONObject var1) throws IOException;

   void serToWriter(Writer var1, JSONObject var2) throws IOException;

   String serToString(JSONArray var1) throws IOException;

   byte[] serToByteArray(JSONArray var1) throws IOException;

   void serToWriter(Writer var1, JSONArray var2) throws IOException;
}
