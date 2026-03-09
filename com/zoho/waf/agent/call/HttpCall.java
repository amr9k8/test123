package com.zoho.waf.agent.call;

import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.util.HttpMethod;
import com.zoho.waf.util.HttpUtil;
import com.zoho.waf.util.constant.CommonConstant;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.json.JSONFactory;
import com.zoho.waf.util.json.JacksonLibrary;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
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
   private Charset charset = CommonConstant.STD_CHARSET;
   private String url;
   protected HttpMethod method;
   protected Map<String, String> queryParams;
   protected Map<String, String> bodyParams;
   protected Map<String, String> headers;
   protected Object body;
   protected OutputStream os;
   private HttpURLConnection connection = null;
   private int status = -1;
   private Map<String, List<String>> responseHeaders = null;
   private InputStream responseStream = null;
   private String response = null;

   protected HttpCall(String url, HttpMethod method) {
      this.url = url;
      this.method = method;
   }

   public String getURL() {
      return this.url;
   }

   private StringBuilder getQueryString() throws GeneralException {
      StringBuilder query = new StringBuilder();
      Map<String, String> queryParams = this.getQueryParams();
      if (queryParams != null) {
         queryParams.forEach((name, value) -> {
            this.appendQueryParam(query, name, value);
         });
      }

      return query;
   }

   private final void appendQueryParam(StringBuilder query, String paramName, Object paramValue) {
      query.append('&');
      query.append(paramName);
      query.append('=');
      query.append(paramValue);
   }

   public Map<String, String> getQueryParams() {
      return this.queryParams;
   }

   public void addQueryParam(String name, String value) {
      if (this.queryParams == null) {
         this.queryParams = new HashMap<>();
      }

      this.queryParams.put(name, value);
   }

   public void addHeader(String name, String value) {
      if (this.headers == null) {
         this.headers = new HashMap<>();
      }

      this.headers.put(name, value);
   }

   public Map<String, String> getHeaders() {
      return this.headers;
   }

   public void addBodyParam(String name, String value) {
      if (this.bodyParams == null) {
         this.bodyParams = new HashMap<>();
      }

      this.bodyParams.put(name, value);
   }

   public void setBodyParams(Map<String, String> bodyParams) {
      this.bodyParams = bodyParams;
   }

   public void setBody(Object body) {
      this.body = body;
   }

   protected void call() throws IOException, GeneralException {
      String connectionURL = this.getConnectionURL();
      this.connection = (HttpURLConnection)new URL(connectionURL).openConnection();
      this.connection.setRequestMethod(this.method.name());
      this.setReadTimeout(30000);
      this.connection.setConnectTimeout(30000);
      this.initHeaders();
      switch (this.method) {
         case POST:
         case PUT:
            this.connection.setDoOutput(true);
            this.os = this.connection.getOutputStream();
            this.writeBody();
      }
   }

   private String getConnectionURL() throws GeneralException {
      StringBuilder urlBuilder = new StringBuilder();
      urlBuilder.append(this.url);
      urlBuilder.append('?');
      urlBuilder.append((CharSequence)this.getQueryString());
      return urlBuilder.toString();
   }

   private void initHeaders() {
      Map<String, String> headers = this.getHeaders();
      if (headers != null) {
         for (Entry<String, String> entry : headers.entrySet()) {
            this.connection.addRequestProperty(entry.getKey(), entry.getValue());
         }
      }
   }

   private void writeBody() throws IOException, GeneralException {
      try {
         this.writeBody(this.os);
      } finally {
         this.os.close();
      }
   }

   protected void writeBody(OutputStream os) throws IOException, GeneralException {
      if (this.body != null) {
         if (this.body instanceof JSONArray) {
            JacksonLibrary.MAPPER.writeValue(os, this.body);
            os.flush();
         } else {
            os.write(this.body.toString().getBytes());
            os.flush();
         }
      } else if (this.bodyParams != null) {
         String bodyParamsAsString = HttpUtil.constructParams(this.bodyParams);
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
}
