package com.manageengine.ads.fw.security;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecurityManager {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static LinkedHashMap<String, String> configuredResponseHeaders;
   private static JSONObject filterParams = new JSONObject();
   public static HashMap<String, String> defaultHeaders = null;
   private static HashMap<String, String> productVsURLs = new HashMap<>();
   private static HashMap<String, String> reverseProxyProductVsURLs = new HashMap<>();
   private static final String ALLOWED_URL_PLACEHOLDER = "{ALLOWED_URLS}";

   public static void init(JSONObject filterParamsObj) {
      try {
         filterParams = filterParamsObj;
         if (FeatureUtil.isFeatureEnabled("RESPONSE_HEADERS")) {
            if (defaultHeaders == null) {
               getDefaultResponseHeaders();
            }

            String confFolder = System.getProperty("server.dir") + File.separator + "conf" + File.separator;
            ArrayList<String> whitelistedPathList = new ArrayList<>();
            whitelistedPathList.add(confFolder);
            String headersFilePath = filterParams.optString("RESPONSE_HEADERS_CONFIG_FILE_PATH", confFolder + "security_params.conf");
            File propFile = new File(headersFilePath);
            if (SecurityFileUtil.isFilePathMatched(propFile, whitelistedPathList)) {
               if (propFile.exists()) {
                  configuredResponseHeaders = getOrderedResponseHeaders(new FileInputStream(propFile));
               } else {
                  propFile.createNewFile();
                  XMLHandler xmlHandler = new XMLHandler("security-safeheaders.xml");
                  configuredResponseHeaders = new LinkedHashMap<>(xmlHandler.getSafeResponseHeaders("secure-headers", "name", "value"));
               }
            } else {
               logger.log(Level.INFO, "The file " + propFile.getName() + " is not located within the conf folder.");
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error while initilaizing response headers.");
      }
   }

   private static void getDefaultResponseHeaders() {
      HashMap<String, String> responseHeaders = new HashMap<>();

      try {
         Iterator itr = DBUtil.getRows("ADSSecurityResponseHeaders", (Criteria)null);

         while (itr != null && itr.hasNext()) {
            Row row = (Row)itr.next();
            if ((Boolean)row.get("IS_DEFAULT_HEADER")) {
               responseHeaders.put((String)row.get("HEADER_NAME"), (String)row.get("DEFAULT_VALUE"));
            }
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while fetching default response headers from DB " + var3.getMessage());
      }

      defaultHeaders = responseHeaders;
   }

   private static LinkedHashMap<String, String> getOrderedResponseHeaders(InputStream iStream) throws IOException {
      final LinkedHashMap<String, String> map = new LinkedHashMap<>();
      map.putAll(defaultHeaders);
      (new Properties() {
         @Override
         public synchronized Object put(Object key, Object value) {
            return map.put((String)key, (String)value);
         }
      }).load(iStream);
      return map;
   }

   public static void setResponseHeader(HttpServletResponse response, String allowedUrls) {
      for (Entry<String, String> entry : configuredResponseHeaders.entrySet()) {
         String headerValue = replacePlaceholder(entry.getValue(), allowedUrls);
         response.setHeader(entry.getKey(), headerValue);
      }
   }

   public static Map<String, String> getResponseHeaders() {
      return configuredResponseHeaders;
   }

   public static boolean addResponseHeader(JSONArray responseHeaders, String allowedUrls) throws IOException {
      String confFolder = System.getProperty("server.dir") + File.separator + "conf" + File.separator;
      ArrayList<String> whitelistedPathList = new ArrayList<>();
      whitelistedPathList.add(confFolder);
      String fileName = filterParams.optString("RESPONSE_HEADERS_CONFIG_FILE_PATH", confFolder + "security_params.conf");
      File propFile = new File(fileName);
      if (!SecurityFileUtil.isFilePathMatched(propFile, whitelistedPathList)) {
         logger.log(Level.INFO, "The file " + propFile.getName() + " is not located within the conf folder.");
         return false;
      } else if (!propFile.exists()) {
         throw new FileNotFoundException("[" + fileName + "] :: File Not Found");
      } else {
         StringBuffer buffer = new StringBuffer();
         BufferedWriter bw = null;

         label130: {
            boolean securedHeaders;
            try {
               for (int i = 0; i < responseHeaders.length(); i++) {
                  JSONObject headerObj = (JSONObject)responseHeaders.get(i);
                  String key = (String)headerObj.get("key");
                  String value = (String)headerObj.get("value");
                  if (StrUtil.isEmpty(value) && defaultHeaders.containsKey(key)) {
                     value = defaultHeaders.get(key);
                  }

                  if (SecurityManager.IFrameOptionsHeaders.isValidIFrameOptionsHeader(key, allowedUrls)) {
                     value = value.replace(allowedUrls, "{ALLOWED_URLS}");
                  }

                  buffer.append(key + "=" + value + "\n");
               }

               bw = new BufferedWriter(new FileWriter(propFile));
               bw.write(buffer.toString());
               break label130;
            } catch (Exception var18) {
               logger.log(Level.INFO, "Error while adding response headers to config file.");
               securedHeaders = false;
            } finally {
               if (bw != null) {
                  bw.close();
               }
            }

            return securedHeaders;
         }

         synchronized (SecurityManager.class) {
            init(filterParams);
         }

         XMLHandler xmlHandler = new XMLHandler("security-safeheaders.xml");
         HashMap<String, String> securedHeaders = xmlHandler.getSafeResponseHeaders("secure-headers", "name", "value");

         for (String header : securedHeaders.keySet()) {
            if (!StrUtil.isEmpty(header) && configuredResponseHeaders.get(header) != securedHeaders.get(header)) {
               xmlHandler.setSafeResponseHeaders("secure-headers", "name", header, "value", configuredResponseHeaders.get(header));
            } else if (defaultHeaders.containsKey(header)) {
               xmlHandler.setSafeResponseHeaders("secure-headers", "name", header, "value", defaultHeaders.get(header));
            }
         }

         xmlHandler.writeToFile();
         return true;
      }
   }

   public static boolean validateResponseHeaders(JSONArray responseHeaders) {
      String headerNamePattern = "^[a-zA-Z0-9\\-\\_]+";

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();

         for (int i = 0; i < responseHeaders.length(); i++) {
            JSONObject headerObj = (JSONObject)responseHeaders.get(i);
            String headerKey = (String)headerObj.get("key");
            if (headerKey == "" || headerKey == null) {
               throw new Exception(rb.getString("ads.admin.product_settings.response_headers.empty"));
            }

            if (headerKey.length() > 250) {
               throw new Exception(rb.getString("ads.admin.product_settings.response_headers.header_name.length_restriction"));
            }

            if (!Pattern.matches(headerNamePattern, headerKey)) {
               throw new Exception(rb.getString("ads.admin.product_settings.response_headers.special_chars"));
            }
         }

         return true;
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error while validating response headers " + var6.getMessage());
         return false;
      }
   }

   public static Boolean updateResponseHeaders(JSONArray responseHeaders, String allowedUrls) {
      boolean bool = false;

      try {
         if (validateResponseHeaders(responseHeaders)) {
            bool = addResponseHeader(responseHeaders, allowedUrls);
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while updating response headers " + var4.getMessage());
      }

      return bool;
   }

   public static String getAllowedDomainsUrlString(String productName, String reverseProxyTag, Boolean reverseProxyResetTag, HttpSession session) {
      try {
         if (productName != null && !productName.isEmpty()) {
            if (productVsURLs.containsKey(productName) && reverseProxyTag == null) {
               return productVsURLs.get(productName);
            }

            if (reverseProxyTag != null) {
               return getReverseProxyUrlString(productName, reverseProxyTag, reverseProxyResetTag, session);
            }

            JSONObject product = JumpToHandler.getProductSettings(productName);
            product = product.getJSONObject((String)product.keys().next());
            String urlString = getClickJackingAllowedURLs(product, productName);
            productVsURLs.put(productName, urlString);
            return urlString;
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "" + var6.getMessage());
      }

      return null;
   }

   private static String getReverseProxyUrlString(String accessProductName, String reverseProxyTag, Boolean reverseProxyResetTag, HttpSession session) {
      String reverseProxyURLString = "";

      try {
         String reverseProxyProductTag = accessProductName + "_" + reverseProxyTag;
         if (reverseProxyResetTag != null && !reverseProxyResetTag && reverseProxyProductVsURLs.containsKey(reverseProxyProductTag)) {
            return reverseProxyProductVsURLs.get(reverseProxyProductTag);
         }

         JSONObject reverseProxyDetails = null;
         String originProductName = CommonUtil.getProductName();
         if (CommonUtil.isParentProduct()) {
            reverseProxyDetails = ReverseProxyHandler.getReverseProxyURLDetails(reverseProxyTag, accessProductName);
            ReverseProxyHandler.setReverseProxyTag(accessProductName, originProductName, reverseProxyTag);
         } else {
            Properties params = new Properties();
            JSONObject paramsObj = new JSONObject();
            paramsObj.put("REVERSE_PROXY_TAG", reverseProxyTag);
            paramsObj.put("ACCESS_PRODUCT_NAME", accessProductName);
            paramsObj.put("ORIGIN_PRODUCT_NAME", originProductName);
            params.put("params", paramsObj);
            RestAPI api = new RestAPI();
            api.execute(CommonUtil.getParentProductId(), "GET_REVERSE_PROXY_DETAILS", params);
            reverseProxyDetails = new JSONObject(api.getResponseText());
            session.removeAttribute("REVERSE_PROXY_RESET_TAG");
         }

         reverseProxyURLString = getClickJackingAllowedURLs(reverseProxyDetails, accessProductName);
         reverseProxyProductVsURLs.put(reverseProxyProductTag, reverseProxyURLString);
      } catch (Exception var11) {
         logger.log(Level.INFO, "" + var11.getMessage());
      }

      return reverseProxyURLString;
   }

   private static String getClickJackingAllowedURLs(JSONObject serverDetails, String appsPaneProductName) {
      StringBuilder URLs = new StringBuilder();
      String urlString = "";
      if (serverDetails.has("HOST") && serverDetails.has("PROTOCOL") && serverDetails.has("PORT")) {
         HashSet<String> hostNameSet = ConnectionUtil.getAllHostName(serverDetails.getString("HOST"));
         hostNameSet.addAll(ProductAccessHostHandler.getAllHosts(CommonUtil.getProductId(appsPaneProductName)));
         if (hostNameSet.isEmpty()) {
            URLs.append(CommonUtil.constructURL(serverDetails.getString("PROTOCOL"), serverDetails.getString("HOST"), serverDetails.getInt("PORT")).toString());
            URLs.append(" ");
         } else {
            Iterator<String> hostIterator = hostNameSet.iterator();

            while (hostIterator.hasNext()) {
               URLs.append(CommonUtil.constructURL(serverDetails.getString("PROTOCOL"), hostIterator.next(), serverDetails.getInt("PORT")).toString());
               URLs.append(" ");
            }
         }

         String customAllowFromFrameUrls = filterParams.optString("CUSTOM_ALLOW_FROM_FRAME_URLS", null);
         if (customAllowFromFrameUrls != null) {
            URLs.append(customAllowFromFrameUrls);
            URLs.append(" ");
         }

         ArrayList<String> localhostURLList = ConnectionUtil.getLocalHostURLList(serverDetails.getString("PROTOCOL"), serverDetails.getInt("PORT"));
         Iterator localhostURLIterator = localhostURLList.iterator();

         while (localhostURLIterator.hasNext()) {
            URLs.append(localhostURLIterator.next());
            URLs.append(" ");
         }

         urlString = URLs.toString();
         urlString = urlString.replaceAll("HTTPS", "https");
         urlString = urlString.replaceAll("HTTP", "http");
      }

      return urlString;
   }

   public static void resetAllowedDomainValues() {
      productVsURLs.clear();
      reverseProxyProductVsURLs.clear();
   }

   public static String replacePlaceholder(String headerValue, String allowedUrls) {
      return allowedUrls != null ? headerValue.replace("{ALLOWED_URLS}", allowedUrls) : headerValue;
   }

   public static enum IFrameOptionsHeaders {
      CSP("Content-Security-Policy"),
      XFO("X-FRAME-OPTIONS");

      private String header;

      private IFrameOptionsHeaders(String header) {
         this.header = header;
      }

      public String getHeaderValue() {
         return this.header;
      }

      public static boolean isValidIFrameOptionsHeader(String headerName, String allowedUrls) {
         for (SecurityManager.IFrameOptionsHeaders header : values()) {
            if (header.getHeaderValue().equals(headerName) && allowedUrls != null && !StrUtil.isEmpty(allowedUrls)) {
               return true;
            }
         }

         return false;
      }
   }
}
