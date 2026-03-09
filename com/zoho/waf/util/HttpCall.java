package com.zoho.waf.util;

import com.zoho.waf.core.util.MultiPartFormData;
import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.util.json.JSONFactory;
import com.zoho.waf.util.json.JacksonLibrary;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class HttpCall {
   private static final Logger LOGGER = Logger.getLogger(HttpCall.class.getName());
   private String url = null;
   private String method = "GET";
   private Object body = null;
   private Map<String, String[]> headers = null;
   private Map<String, String[]> queryParam = null;
   private Map<String, String[]> bodyParam = null;
   private Charset charset = StandardCharsets.UTF_8;
   private HttpURLConnection connection = null;
   private InputStream responseStream = null;
   private String response = null;
   private int status = -1;
   private Map<String, List<String>> responseHeaders = null;
   private MultiPartFormData multipart;

   public HttpCall(String url, String method) {
      this.url = url;
      this.method = method;

      try {
         this.init();
      } catch (IOException var4) {
         LOGGER.log(Level.SEVERE, "URL Connection object creation failed for URL : {0}, Exception : {1}", new Object[]{url, var4.getMessage()});
      }
   }

   public HttpCall(String url, String method, Object body) {
      this(url, method);
      this.body = body;

      try {
         this.initRequestComponent();
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, "Request component init failed URL : {0}, Exception : {1}", new Object[]{url, var5.getMessage()});
      }
   }

   public HttpCall(String url, String method, Object body, Map<String, String> headers) {
      this(url, method);
      this.body = body;
      this.headers = this.putMap(headers);

      try {
         this.initRequestComponent();
      } catch (IOException var6) {
         LOGGER.log(Level.SEVERE, "Request component init failed URL : {0}, Exception : {1}", new Object[]{url, var6.getMessage()});
      }
   }

   public HttpCall(
      String url,
      String method,
      Object body,
      MultiPartFormData multipart,
      Map<String, String[]> headers,
      Map<String, String[]> queryParam,
      Map<String, String[]> bodyParam
   ) {
      this.url = url;
      this.method = method;
      this.body = body;
      this.headers = headers;
      this.queryParam = queryParam;
      this.bodyParam = bodyParam;
      this.multipart = multipart;

      try {
         this.initRequestComponent();
      } catch (IOException var9) {
         LOGGER.log(Level.SEVERE, "Request component init failed URL : {0}, Exception : {1}", new Object[]{url, var9.getMessage()});
      }
   }

   public HttpCall(String url, String method, Map<String, String> queryParam, Map<String, String> headers) {
      this(url, method);
      if (queryParam != null) {
         this.queryParam = this.putMap(queryParam);
      }

      this.headers = this.putMap(headers);

      try {
         this.initRequestComponent();
      } catch (IOException var6) {
         LOGGER.log(Level.SEVERE, "Request component init failed URL : {0}, Exception : {1}", new Object[]{url, var6.getMessage()});
      }
   }

   public HttpCall(String url, String method, Map<String, String[]> queryParam) {
      this(url, method);
      if (queryParam != null) {
         this.queryParam = queryParam;
      }

      try {
         this.initRequestComponent();
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, "Request component init failed URL : {0}, Exception : {1}", new Object[]{url, var5.getMessage()});
      }
   }

   public Map<String, String[]> getHeaders() {
      return this.headers;
   }

   private Map<String, String[]> putMap(Map<String, String> header) {
      Map<String, String[]> map = new HashMap<>();

      for (Entry<String, String> entry : header.entrySet()) {
         String name = entry.getKey();
         String value = entry.getValue();
         if (!map.containsKey(name)) {
            map.put(name, new String[0]);
         }

         String[] values = map.get(name);
         int size = values.length;
         String[] newValueArray = Arrays.copyOf(values, size + 1);
         newValueArray[size] = value;
         map.put(name, newValueArray);
      }

      return map;
   }

   private void init() throws IOException {
      this.connection = (HttpURLConnection)new URL(this.url).openConnection();
      this.connection.setRequestMethod(StringUtil.toUpperCase(this.method));
      this.connection.setConnectTimeout(30000);
   }

   public void setHeader() {
      Map<String, String[]> headers = this.getHeaders();
      if (headers != null) {
         for (Entry<String, String[]> entry : headers.entrySet()) {
            for (String value : entry.getValue()) {
               this.connection.addRequestProperty(entry.getKey(), value);
            }
         }
      }
   }

   private void initRequestComponent() throws IOException {
      this.url = getActualURL(this.url, HttpUtil.constructParamsFromMap(this.queryParam));
      this.init();
      this.setHeader();
      String var1 = this.method;
      switch (var1) {
         case "POST":
         case "PUT":
            this.connection.setDoOutput(true);
            OutputStream os = this.connection.getOutputStream();
            this.writeBody(os);
         case "GET":
      }
   }

   private void writeBody(OutputStream os) throws IOException {
      if (this.body != null) {
         if (this.body instanceof JSONArray) {
            JacksonLibrary.MAPPER.writeValue(os, this.body);
         } else if (this.body instanceof InputStream) {
            StreamUtil.transferTo((InputStream)this.body, os);
         } else if (this.body instanceof byte[]) {
            os.write((byte[])this.body);
         } else {
            os.write(this.body.toString().getBytes());
         }

         os.flush();
         os.close();
      } else if (this.multipart != null) {
         this.multipart.write(os);
      } else if (this.bodyParam != null) {
         String bodyParamsAsString = HttpUtil.constructParamsFromMap(this.bodyParam);
         os.write(bodyParamsAsString.getBytes());
      }
   }

   public void setConnectionTimeout(int timeout) {
      this.connection.setConnectTimeout(timeout);
   }

   public void setReadTimeout(int timeout) {
      this.connection.setReadTimeout(timeout);
   }

   public void setCharset(Charset charset) {
      this.charset = charset;
   }

   public int getResponseCode() throws IOException {
      if (this.status == -1) {
         this.status = this.connection.getResponseCode();
      }

      return this.status;
   }

   public Map<String, List<String>> getResponseHeaders() {
      if (this.responseHeaders == null) {
         this.responseHeaders = this.connection.getHeaderFields();
      }

      return this.responseHeaders;
   }

   public boolean isSuccess() throws IOException {
      return 200 == this.getResponseCode();
   }

   public InputStream getResponseStream() throws IOException {
      if (this.status == -1) {
         this.getResponseCode();
      }

      if (this.responseHeaders == null) {
         this.getResponseHeaders();
      }

      if (200 == this.status) {
         this.responseStream = this.connection.getInputStream();
      } else if (201 == this.status) {
         this.responseStream = this.connection.getInputStream();
      } else {
         LOGGER.log(Level.SEVERE, "Http URL Connection is not successful. Status Code : {0}", this.status);
         this.responseStream = this.connection.getErrorStream();
      }

      return this.responseStream;
   }

   public String getResponse() throws IOException {
      if (this.status == -1 || this.responseStream == null) {
         this.getResponseStream();
      }

      if (this.responseStream != null) {
         this.response = StreamUtil.convertInputStreamAsString(this.responseStream, this.charset);
      }

      return this.response;
   }

   public JSONArray getResponseAsJSONArray() throws IOException {
      if (this.response == null) {
         this.getResponse();
      }

      return this.response != null ? JSONFactory.library().desJSONArray(this.response) : null;
   }

   public JSONObject getResponseAsJSONObject() throws IOException {
      if (this.response == null) {
         this.getResponse();
      }

      return this.response != null ? JSONFactory.library().desJSONObject(this.response) : null;
   }

   public static String getActualURL(String url, Object queryParam) {
      if (queryParam != null) {
         String queryParamstr = queryParam.toString();
         if (url.endsWith("?") || url.endsWith("&")) {
            url = url + queryParamstr;
         } else if (url.contains("?")) {
            url = url + "&" + queryParamstr;
         } else {
            url = url + "?" + queryParamstr;
         }
      }

      return url;
   }
}
