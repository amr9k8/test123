package com.manageengine.ads.fw.common.api;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLHandshakeException;
import org.json.JSONObject;

public class RestAPIUtil {
   private static final Logger LOGGER = Logger.getLogger(RestAPIUtil.class.getName());
   public static final String PARAM_METHOD = "method";
   public static final String PARAM_HEADER = "header";
   public static final String PARAM_RAW_PAY_LOAD = "rawPayLoad";
   public static final String PARAM_GET = "get";
   private static final String ADSPRODUCTAPIS = "ADSProductAPIs";
   private static final String SERVLET_CLASS_NAME = "SERVLET_CLASS_NAME";
   private static final String API_URL = "API_URL";
   private static final String MTCALL_VALUE = "MTCALL_VALUE";
   private static final String MTCALL_NAME = "MTCALL_NAME";
   private static final String ADSPRODUCTAPI_VS_ALLOWED_HTTPMETHOD = "ADSProductAPIsVsAllowedHTTPMethod";
   private static final String HTTP_METHOD = "HTTP_METHOD";
   private static final String API_ID = "API_ID";

   public static String getConnectionResult(String urlForConn, Properties params, Boolean isParamEncoded, Boolean ignoreProxy) throws Exception {
      OutputStreamWriter wr = null;
      BufferedReader rd = null;
      boolean isPost = !params.getProperty("method", "get").equalsIgnoreCase("get");

      String var17;
      try {
         HttpURLConnection conn = null;
         StringBuilder paramsStr = new StringBuilder();
         String postData = "";
         Properties requestHeaders = new Properties();
         boolean isFirstParam = true;
         Enumeration e = params.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            if (key.equalsIgnoreCase("header")) {
               requestHeaders = (Properties)params.get(key);
            } else if (key.equalsIgnoreCase("rawPayLoad")) {
               postData = (String)params.get(key);
            } else if (!key.matches("(?i)|url|method")) {
               if (isFirstParam) {
                  paramsStr.append(key + "=" + params.get(key));
                  isFirstParam = false;
               } else {
                  paramsStr.append("&" + key + "=" + params.get(key));
               }
            }
         }

         if (isPost) {
            LOGGER.log(Level.INFO, "Calling Post Method");

            try {
               if (ignoreProxy) {
                  conn = ADSURLConnection.openADSURLConnectionWithoutProxy(new URL(urlForConn));
               } else {
                  conn = ADSURLConnection.openADSURLConnection(urlForConn);
               }
            } catch (Exception var34) {
               throw new Exception("00000002");
            }
         } else {
            LOGGER.log(Level.INFO, "Calling Get Method");
            URL url;
            if (isParamEncoded) {
               urlForConn = urlForConn + "?" + paramsStr.toString();
               url = new URL(urlForConn);
            } else {
               URI uri = new URI(
                  urlForConn.substring(0, urlForConn.indexOf(58)),
                  urlForConn.substring(urlForConn.indexOf(58) + 1, urlForConn.length()) + "?" + paramsStr.toString(),
                  null
               );
               url = uri.toURL();
            }

            try {
               if (ignoreProxy) {
                  conn = ADSURLConnection.openADSURLGetConnectionWithoutProxy(url);
               } else {
                  conn = ADSURLConnection.openADSURLGetConnection(url);
               }
            } catch (Exception var33) {
               throw new Exception("00000002");
            }
         }

         e = requestHeaders.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            conn.setRequestProperty(key, requestHeaders.getProperty(key));
         }

         if (isPost) {
            wr = new OutputStreamWriter(conn.getOutputStream());
            if (!"".equals(postData)) {
               wr.write(postData);
            } else {
               wr.write(paramsStr.toString());
            }

            wr.flush();
         }

         int responseCode = conn.getResponseCode();
         LOGGER.log(Level.INFO, "The Response Code  after Submittings the URL : " + responseCode);
         InputStream isr = responseCode >= 200 && responseCode < 300 ? conn.getInputStream() : conn.getErrorStream();
         rd = new BufferedReader(new InputStreamReader(isr));
         StringBuilder result = new StringBuilder("");

         String line;
         while ((line = rd.readLine()) != null) {
            result.append(line);
         }

         String response = result.toString();
         LOGGER.log(Level.INFO, "The Response after Submittings the URL : " + response);
         var17 = response;
      } catch (SSLHandshakeException var35) {
         LOGGER.log(Level.FINE, "SSLHandshakeException occurred", (Throwable)var35);
         throw new Exception("00000012");
      } catch (IOException var36) {
         LOGGER.log(Level.SEVERE, "IOException occured", (Throwable)var36);
         throw var36;
      } catch (Exception var37) {
         LOGGER.log(Level.FINE, "Exception occurred due to time out", (Throwable)var37);
         throw new Exception("00000011");
      } finally {
         if (wr != null) {
            try {
               wr.close();
            } catch (Exception var32) {
               LOGGER.log(Level.FINE, "Exception occurred while closing OutputStreamWriter", (Throwable)var32);
            }
         }

         if (rd != null) {
            try {
               rd.close();
            } catch (Exception var31) {
               LOGGER.log(Level.FINE, "Exception occurred while closing OutputStreamWriter", (Throwable)var31);
            }
         }
      }

      return var17;
   }

   public static JSONObject getServletAPIClass() throws Exception {
      RestAPIAdapter restAPIAdapter = ObjectFactory.getInstance().getRestAPIAdapterImpl();
      return restAPIAdapter.getServletAPIClass();
   }

   public static SelectQuery getADSProductAPIQuery() {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProductAPIs");
         tableList.add("ADSProductAPIsVsAllowedHTTPMethod");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria cri = new Criteria(Column.getColumn("ADSProductAPIs", "SERVLET_CLASS_NAME"), null, 1);
         return QueryConstructor.get(tableList, isLeftJoins, cri);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "RestAPIUtil :: getADSProductAPIQuery : exception - ", (Throwable)var4);
         return null;
      }
   }

   public static JSONObject initializeAPIsFromDO(DataObject productApiDO) {
      JSONObject apiMapping = new JSONObject();

      try {
         Iterator<Row> it = productApiDO.getRows("ADSProductAPIs");

         while (it.hasNext()) {
            Row row = it.next();
            String urlPath = (String)row.get("API_URL");
            String className = (String)row.get("SERVLET_CLASS_NAME");
            String methodName = (String)row.get("MTCALL_VALUE");
            String mTCallName = (String)row.get("MTCALL_NAME");
            JSONObject mappingInfo = new JSONObject();
            mappingInfo.put("SERVLET_CLASS_NAME", className);
            mappingInfo.put("MTCALL_VALUE", methodName);
            if (mTCallName != null) {
               mappingInfo.put("MTCALL_NAME", mTCallName);
            }

            JSONObject urlPathMapping = new JSONObject();
            Iterator<Row> httpMethodIt = productApiDO.getRows(
               "ADSProductAPIsVsAllowedHTTPMethod", new Criteria(Column.getColumn("ADSProductAPIs", "API_ID"), row.get("API_ID"), 0)
            );
            if (httpMethodIt.hasNext()) {
               while (httpMethodIt.hasNext()) {
                  Row httpMethodRow = httpMethodIt.next();
                  String httpMethodName = RestAPI.HTTPMethod.toString(((Long)httpMethodRow.get("HTTP_METHOD")).intValue());
                  urlPathMapping.put(httpMethodName.toUpperCase(), mappingInfo);
               }
            } else {
               urlPathMapping = mappingInfo;
            }

            apiMapping.accumulate(urlPath, urlPathMapping);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "RestAPIUtil :: initializeAPIsFromDO : exception - ", (Throwable)var13);
      }

      return apiMapping;
   }
}
