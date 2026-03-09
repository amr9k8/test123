package com.manageengine.ads.fw.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.cache.CacheManager;
import com.adventnet.persistence.cache.CacheRepository;
import com.adventnet.persistence.cache.CacheRepositoryImpl;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterWideChangeHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.startup.util.ServerHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import com.zoho.framework.utils.OSCheckUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.URL;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class CommonUtil extends com.manageengine.ads.fw.common.util.CommonUtil {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static Boolean isDemo = null;
   private static Long productId = null;
   private static String parentAppName = null;
   private static String parentTagName = null;
   private static JSONObject productParams = null;
   private static JSONObject productCentralizedSettings = null;
   private static Boolean isAnyProductIntegrated = false;
   private static Boolean isParentProductIntegrated = false;
   private static String dbName = null;
   private static String dbVersion = null;
   private static JSONObject productInfos = null;
   private static final String LOGINATTRIBUTETABLE = "ADSLoginAttributes";
   private static final String WILDCARD_IP = "0.0.0.0";
   private static HashMap<String, Long> productTagNameVsIDMap = new HashMap<>();
   private static HashMap<String, Long> productSequenceIDVsIDMap = new HashMap<>();

   public static Long getProductId() {
      if (productId == null) {
         productId = getProductId(getProductName());
      }

      return productId;
   }

   public static RelationalAPI getRelationalApi() {
      return DBHandler.getRelationalAPI(new String[0]);
   }

   public static String getProductName() {
      Properties productDetails = getProductDetails();
      return productDetails.getProperty("product.name");
   }

   public static String getBuildNumber() {
      return getBuildNumber(false);
   }

   public static String getBuildNumber(boolean reloadFile) {
      Properties productDetails = getProductDetails(reloadFile);
      return productDetails.getProperty("product.build_number");
   }

   public static String getProductVerion() {
      Properties productDetails = getProductDetails();
      return productDetails.getProperty("product.version");
   }

   public static Boolean isDemo() {
      if (isDemo != null) {
         return isDemo;
      } else {
         try {
            String fileHome = System.getProperty("server.home") + File.separator + "conf";
            Properties installProp = new Properties();
            File installFile = new File(fileHome + File.separator + "demo.conf");
            if (installFile.exists()) {
               installProp.load(new FileInputStream(installFile));
               isDemo = installProp.getProperty("demo.isDemo").equalsIgnoreCase("true");
               return isDemo;
            }
         } catch (Exception var3) {
            out.log(Level.INFO, " ", (Throwable)var3);
         }

         return false;
      }
   }

   public static Long getProductIdByTagName(String tagName) {
      if (productTagNameVsIDMap.containsKey(tagName)) {
         return productTagNameVsIDMap.get(tagName);
      } else {
         Long productId = com.manageengine.ads.fw.common.util.CommonUtil.getProductIdByTagName(tagName);
         productTagNameVsIDMap.put(tagName, productId);
         return productId;
      }
   }

   public static String getProductURL(String colName, Object colVal) throws Exception {
      String url = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", colName), colVal, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         DataObject dO = getPersistence(new boolean[0]).get(tableList, c);
         if (!dO.isEmpty()) {
            Row productRow = dO.getRow("ADSProductDetails");
            String protocol = (String)productRow.get("PROTOCOL");
            String host = (String)productRow.get("HOST");
            String context = (String)productRow.get("CONTEXT");
            int port = (Integer)productRow.get("PORT");
            url = constructURL(protocol, host, port, context).toString();
         }
      } catch (Exception var11) {
         out.log(Level.INFO, " ", (Throwable)var11);
      }

      return url;
   }

   public static String getProductURL(String productName) {
      try {
         return getProductURL("PRODUCT_NAME", productName);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public static String getProductURL(Long productId) {
      try {
         return getProductURL("PRODUCT_ID", productId);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public static String getFQPURL(String apiUrl, HttpServletRequest request) {
      String url = null;

      try {
         URL serverURL = ProxyUtil.getReqURL(request);
         String protocol = serverURL.getProtocol();
         String serverName = serverURL.getHost();
         int port = serverURL.getPort();
         String context = request.getContextPath();
         url = constructURL(protocol, serverName, port, context, apiUrl).toString();
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return url;
   }

   public static StringBuilder constructURL(String protocol, String host, int port) {
      return constructURL(protocol, host, port, null, null);
   }

   public static StringBuilder constructURL(String protocol, String host, int port, String context) {
      return constructURL(protocol, host, port, context, null);
   }

   public static StringBuilder constructURL(String protocol, String host, int port, String context, String apiURL) {
      StringBuilder url = new StringBuilder();
      url.append(protocol);
      url.append("://");
      url.append(host);
      if (port != -1) {
         url.append(":");
         url.append(port);
      }

      if (context != null && !context.equals("")) {
         if (!context.startsWith("/")) {
            url.append("/");
         }

         url.append(context);
      }

      if (apiURL != null) {
         if (!apiURL.startsWith("/")) {
            url.append("/");
         }

         url.append(apiURL);
      }

      return url;
   }

   public static StringBuilder constructURL(JSONObject settings) throws Exception {
      String protocol = settings.optString("PROTOCOL", null);
      String host = settings.optString("HOST", null);
      int port = settings.getInt("PORT");
      String context = settings.optString("CONTEXT", null);
      String apiURL = settings.optString("API_URL", null);
      return constructURL(protocol, host, port, context, apiURL);
   }

   public static boolean isProductIntegrated() {
      return isAnyProductIntegrated;
   }

   public static void updateIsAnyProductIntegrated() {
      try {
         isAnyProductIntegrated();
         updateIsAnyProductIntegratedInCluster();
      } catch (Exception var1) {
         out.log(Level.INFO, " ", (Throwable)var1);
      }
   }

   public static void isAnyProductIntegrated() throws DataAccessException {
      DataObject obj = getPersistence(new boolean[0])
         .get(Arrays.asList("ADSProductDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), getProductName(), 1));
      isAnyProductIntegrated = obj.containsTable("ADSProductDetails") || isAnyOtherProductIntegrated();
   }

   private static boolean isAnyOtherProductIntegrated() {
      try {
         ProductDataProvider productDataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         if (productDataProvider != null) {
            return productDataProvider.isAnyProductIntegrated();
         }
      } catch (Exception var1) {
         out.log(Level.INFO, "Exception occured in CommonUtil.isAnyOtherProductIntegrated(). ", (Throwable)var1);
      }

      return false;
   }

   private static void updateIsAnyProductIntegratedInCluster() throws Exception {
      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
         ClusterWideChangeHandler.updateIsAnyProductIntegratedInCluster();
      }
   }

   public static boolean isProductIntegrated(String colName, Object colVal) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", colName), colVal, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         DataObject dO = getPersistence(new boolean[0]).get(tableList, c);
         return dO.containsTable("ADSProductDetails");
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
         return false;
      }
   }

   public static boolean isProductIntegrated(String productName) {
      try {
         return isProductIntegrated("PRODUCT_NAME", productName);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return false;
      }
   }

   public static boolean isProductIntegrated(Long productId) {
      try {
         return isProductIntegrated("PRODUCT_ID", productId);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return false;
      }
   }

   public static String getJSONString(ArrayList arr) {
      return JSONUtil.getJSONString(arr);
   }

   public static String getJSONString(Properties props) {
      return JSONUtil.getJSONString(props);
   }

   /** @deprecated */
   public static void setResponseJSON(HttpServletResponse response, String text) {
      com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, text);
   }

   public static void setResponseJSON(HttpServletResponse response, JSONObject json) {
      try {
         setResponseJSON(response, json.toString());
      } catch (Exception var3) {
         out.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static Long getLoginId(Long userId, String domainFlatName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainFlatName, 0));
         DataObject obj = getPersistence(new boolean[0]).get("AaaLogin", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("AaaLogin");
            return (Long)r.get("LOGIN_ID");
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public static Long getLoginId(String userName, String domainFlatName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainFlatName, 0));
         DataObject obj = getPersistence(new boolean[0]).get("AaaLogin", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("AaaLogin");
            return (Long)r.get("LOGIN_ID");
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public static Long getLoginId(String userName, String domainDNSName, String domainFlatName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0);
         crit = crit.and(
            new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainFlatName, 0)
               .or(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainDNSName, 0))
         );
         DataObject obj = getPersistence(new boolean[0]).get("AaaLogin", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("AaaLogin");
            return (Long)r.get("LOGIN_ID");
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public static String getProductName(String productId) {
      try {
         return getProductName(Long.valueOf(productId));
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public static String getParentAppName() {
      if (parentAppName == null) {
         parentAppName = getProductName(getParentProductId());
      }

      return parentAppName;
   }

   public static String getParentTagName() {
      if (parentTagName == null) {
         parentTagName = getProductTagName(getParentProductId());
      }

      return parentTagName;
   }

   public static String getParentAppDisplayName() {
      return getProductDisplayName(getParentProductId());
   }

   public static String getParentAppSupportEmail(Locale locale) throws Exception {
      return I18N.getInstance().getBundle(locale).getString("ads.admin.integration_settings.parent_app.support_email." + getParentTagName().toLowerCase());
   }

   public static Long getParentProductId() {
      Long parentProductId = null;

      try {
         if (parentProductId == null) {
            Criteria criteria = new Criteria(Column.getColumn("ADSParentProducts", "IS_PARENT_PRODUCT"), true, 0);
            DataObject dO = getPersistence(new boolean[0]).get("ADSParentProducts", criteria);
            if (!dO.isEmpty()) {
               Row row = dO.getFirstRow("ADSParentProducts");
               parentProductId = (Long)row.get("PARENT_PRODUCT_ID");
            } else {
               String parentAppp = getProductParamValue("PARENT_APP");
               if (parentAppp != null) {
                  parentProductId = getProductId(parentAppp);
               }
            }
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return parentProductId;
   }

   public static void setParentProductId(Long parentProductId) {
      try {
         DataObject dObj = getPersistence(new boolean[0]).get("ADSParentProducts", (Criteria)null);
         if (dObj.isEmpty()) {
            setProductParamValue(getProductId().toString(), "PARENT_APP", getProductName(parentProductId));
         } else {
            Iterator it = dObj.getRows("ADSParentProducts");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long productId = (Long)row.get("PARENT_PRODUCT_ID");
               if (productId.equals(parentProductId)) {
                  row.set("IS_PARENT_PRODUCT", true);
               } else {
                  row.set("IS_PARENT_PRODUCT", false);
               }

               dObj.updateRow(row);
            }

            getPersistence(new boolean[0]).update(dObj);
         }

         parentAppName = null;
         parentTagName = null;
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public static boolean hasParentProductEntry(Long productId) {
      boolean hasParentProduct = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSParentProducts", "PARENT_PRODUCT_ID"), productId, 0);
         DataObject dO = getPersistence(new boolean[0]).get("ADSParentProducts", criteria);
         if (!dO.isEmpty()) {
            hasParentProduct = true;
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return hasParentProduct;
   }

   public static boolean isChildProduct(Long parentProductId, Long childProductId) {
      boolean isChildProduct = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSParentProductsVsChildProducts", "PARENT_PRODUCT_ID"), parentProductId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSParentProductsVsChildProducts", "CHILD_PRODUCT_ID"), childProductId, 0));
         DataObject dO = getPersistence(new boolean[0]).get("ADSParentProductsVsChildProducts", criteria);
         if (!dO.isEmpty()) {
            isChildProduct = true;
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return isChildProduct;
   }

   public static String getProductParamValue(Long productId, String paramName) {
      try {
         JSONObject params = getProductParamValue(productId);
         if (params.has(paramName)) {
            return params.optString(paramName, null);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return null;
   }

   public static String getProductParamValue(String paramName, String defaultValue) {
      String value = getProductParamValue(paramName);
      return value != null ? value : defaultValue;
   }

   public static String getProductParamValue(String paramName) {
      try {
         JSONObject params = getProductParamValue(getProductId());
         if (params.has(paramName)) {
            return params.optString(paramName, null);
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return null;
   }

   public static JSONObject getProductParamValue(Long productId) {
      JSONObject params = new JSONObject();

      try {
         if (productParams != null) {
            return productParams.getJSONObject(String.valueOf(productId));
         }

         params = com.manageengine.ads.fw.common.util.CommonUtil.getProductParamValue(productId);
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return params;
   }

   public static Boolean getProductParamBooleanValue(Long productId, String paramValue) {
      String tableValue = null;

      try {
         tableValue = getProductParamValue(productId, paramValue);
      } catch (Exception var4) {
         out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return tableValue != null && Boolean.parseBoolean(tableValue);
   }

   public static Boolean getProductParamBooleanValue(String paramValue) {
      return getProductParamBooleanValue(getProductId(), paramValue);
   }

   public static void removeProductParam(Long productId, String paramName) {
      String tableName = "ADSProductParams";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "PARAM_NAME"), paramName, 0));
         getPersistence(new boolean[0]).delete(c);
         productParams = null;
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   public static void removeProductParams(Long productId, String[] paramNames) {
      String tableName = "ADSProductParams";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "PARAM_NAME"), paramNames, 8));
         getPersistence(new boolean[0]).delete(c);
         productParams = null;
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   public static String getBuildArchitecture() {
      Properties productDetails = getProductDetails();
      return productDetails.getProperty("product.processor_architecture");
   }

   public static Boolean isSameHost(String hostName) {
      if (!hostName.equalsIgnoreCase("localhost") && !hostName.equalsIgnoreCase("127.0.0.1")) {
         try {
            InetAddress address = InetAddress.getByName(hostName);
            return !address.isAnyLocalAddress() && !address.isLoopbackAddress() ? NetworkInterface.getByInetAddress(address) != null : true;
         } catch (Exception var2) {
            return false;
         }
      } else {
         return true;
      }
   }

   public static String getIPAddress(String hostName) {
      String ip = "";

      try {
         InetAddress address = InetAddress.getByName(hostName);
         if (!address.isAnyLocalAddress() && !address.isLoopbackAddress()) {
            ip = address.getHostAddress();
         } else {
            ip = InetAddress.getLocalHost().getHostAddress();
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Unable to resolve IP Address of {0} - Exception : {1}", new Object[]{hostName, var3.getMessage()});
      }

      return ip;
   }

   public static ArrayList<String> getAllIPAddresses() {
      ArrayList<String> ipAddresses = new ArrayList<>();

      try {
         Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();

         while (interfaces.hasMoreElements()) {
            NetworkInterface networkInterface = interfaces.nextElement();
            Enumeration<InetAddress> addresses = networkInterface.getInetAddresses();

            while (addresses.hasMoreElements()) {
               InetAddress addr = addresses.nextElement();
               if (addr != null && addr.getHostName() != null && addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                  ipAddresses.add(addr.getHostAddress());
               }
            }
         }
      } catch (SocketException var5) {
         out.log(Level.INFO, "Unable to fetch ip details", (Throwable)var5);
      }

      return ipAddresses;
   }

   public static Boolean isSameNetwork(String fromIp, String toIp, String mask) {
      try {
         byte[] a1 = InetAddress.getByName(fromIp).getAddress();
         byte[] a2 = InetAddress.getByName(toIp).getAddress();
         byte[] m = InetAddress.getByName(mask).getAddress();

         for (int i = 0; i < a1.length; i++) {
            if ((a1[i] & m[i]) != (a2[i] & m[i])) {
               return false;
            }
         }

         return true;
      } catch (Exception var7) {
         return false;
      }
   }

   public static Object addJSONToTable(String tableName, String identifierColumn, JSONObject data) {
      try {
         DataObject dataObj = getPersistence(new boolean[0]).constructDataObject();
         Row newRow = new Row(tableName);

         for (String column : newRow.getColumns()) {
            if (data.has(column)) {
               Object value = MetaDataUtil.convert(data.optString(column, null), newRow.getColumnType(column));
               newRow.set(column, value);
            }
         }

         dataObj.addRow(newRow);
         getPersistence(new boolean[0]).add(dataObj);
         return newRow.get(identifierColumn);
      } catch (Exception var9) {
         out.log(Level.INFO, "", (Throwable)var9);
         return null;
      }
   }

   public static boolean updateRow(String tableName, Criteria crit, JSONObject data) {
      try {
         DataObject dataObj = getPersistence(new boolean[0]).get(tableName, crit);
         if (!dataObj.isEmpty()) {
            Row updateRow = dataObj.getRow(tableName);

            for (String column : updateRow.getColumns()) {
               if (data.has(column)) {
                  Object value = MetaDataUtil.convert(data.optString(column, null), updateRow.getColumnType(column));
                  updateRow.set(column, value);
               }
            }

            dataObj.updateRow(updateRow);
            getPersistence(new boolean[0]).update(dataObj);
            return true;
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "", (Throwable)var9);
      }

      return false;
   }

   public static boolean isRowExist(String tableName, String[] primaryColumns, JSONObject data) {
      try {
         int columnLen = primaryColumns.length;
         if (columnLen > 0) {
            Criteria primaryCrit = new Criteria(Column.getColumn(tableName, primaryColumns[0]), data.get(primaryColumns[0]), 0);

            for (int i = 1; i < columnLen; i++) {
               primaryCrit = primaryCrit.and(new Criteria(Column.getColumn(tableName, primaryColumns[i]), data.get(primaryColumns[i]), 0));
            }

            DataObject dataObj = getPersistence(new boolean[0]).get(tableName, primaryCrit);
            if (dataObj.isEmpty()) {
               return false;
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return true;
   }

   public static String getCookie(HttpServletRequest request, String name) {
      String cookieValue = null;
      Cookie[] cookies = request.getCookies();
      if (cookies != null) {
         for (int i = 0; i < cookies.length; i++) {
            if (cookies[i].getName().equals(name)) {
               cookieValue = cookies[i].getValue();
               break;
            }
         }
      }

      return cookieValue;
   }

   public static void removeCookie(HttpServletRequest request, HttpServletResponse response, String name) {
      Cookie cookie = new Cookie(name, "removed");
      cookie.setMaxAge(0);
      cookie.setSecure(request.getScheme().equals("https"));
      cookie.setPath("/");
      response.addCookie(cookie);
   }

   public static boolean isSecureCookieEnabled() {
      return getProductParamValue("IS_SECURE_COOKIE_ENABLE") != null && Boolean.parseBoolean(getProductParamValue("IS_SECURE_COOKIE_ENABLE"));
   }

   public static void setCookie(HttpServletResponse response, String cookieName, String cookieValue) {
      setCookie(response, cookieName, cookieValue, false);
   }

   public static void setCookie(HttpServletResponse response, String cookieName, String cookieValue, boolean isSecure) {
      Cookie cookie = new Cookie(cookieName, cookieValue);
      cookie.setPath("/");
      cookie.setSecure(isSecure);
      response.addCookie(cookie);
   }

   public static boolean isSharedCookie(String cookieName) {
      String cookies = getProductParamValue("SHARED_COOKIES", "");
      String[] cookieArray = cookies.split(",");
      return Arrays.asList(cookieArray).contains(cookieName);
   }

   public static String getCentralizedSettings(String settingsName) {
      String tableName = "ADSCentralizedSettings";

      try {
         if (productCentralizedSettings != null) {
            return productCentralizedSettings.optString(settingsName, null);
         }

         Criteria c = new Criteria(Column.getColumn(tableName, "UNIQUE_ID"), null, 1);
         DataObject dO = getPersistence(new boolean[0]).get(tableName, c);
         if (!dO.isEmpty()) {
            productCentralizedSettings = JSONUtil.getTableFirstRowAsJSON(dO, tableName);
            Row row = dO.getFirstRow(tableName);
            return (String)row.get(settingsName);
         }

         productCentralizedSettings = new JSONObject();
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in CommonUtil: getCentralizedSettings() " + var5.getMessage());
      }

      return null;
   }

   public static boolean setCentralizedSettings(String settingsName, String settingsValue, boolean... flag) {
      try {
         String tableName = "ADSCentralizedSettings";
         boolean isNew = false;
         Criteria c = new Criteria(Column.getColumn(tableName, "UNIQUE_ID"), null, 1);
         DataObject dObj = getPersistence(flag).get(tableName, c);
         Row r;
         if (!dObj.isEmpty()) {
            r = dObj.getFirstRow(tableName);
         } else {
            r = new Row(tableName);
            isNew = true;
         }

         r.set(settingsName, settingsValue);
         if (isNew) {
            dObj.addRow(r);
         } else {
            dObj.updateRow(r);
         }

         getPersistence(flag).update(dObj);
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
            ClusterWideChangeHandler.resetProductCentralizedSettingsInCluster();
         }

         productCentralizedSettings = null;
         return true;
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception in CommonUtil: setCentralizedSettings() " + var8.getMessage());
         return false;
      }
   }

   public static String getBrowserName(HttpServletRequest request) {
      String userAgent = request.getHeader("user-agent");
      String browserName;
      if (userAgent.contains("Edge") || userAgent.contains("Edg")) {
         browserName = "Edge";
      } else if (userAgent.contains("Chrome")) {
         browserName = "Chrome";
      } else if (userAgent.contains("Firefox")) {
         browserName = "Firefox";
      } else if (!userAgent.contains("MSIE") && !userAgent.contains("rv")) {
         browserName = "safari";
      } else {
         browserName = "IE";
      }

      return browserName;
   }

   public static String getProductDisplayName() {
      return getProductDisplayName(getProductId());
   }

   public static String getProductDisplayName(Long productId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
         DataObject dO = getCachedPersistence().get("ADSProducts", c);
         if (!dO.isEmpty()) {
            return (String)dO.getRow("ADSProducts").get("DISPLAY_NAME");
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return null;
   }

   public static String getProductTagName() {
      return getProductTagName(getProductId());
   }

   public static String getProductTagName(Long productId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
         DataObject dO = getCachedPersistence().get("ADSProducts", c);
         if (!dO.isEmpty()) {
            return (String)dO.getRow("ADSProducts").get("TAG_NAME");
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return null;
   }

   public static String getProductIconStyle() {
      return getProductIconStyle(getProductId());
   }

   public static String getProductIconStyle(Long productId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
         return (String)DBUtil.getColumnValue("ADSProducts", "ICON_STYLE", c);
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
         return null;
      }
   }

   public static ArrayList<Long> getIntegratedProductDetailsID(String integratedProductName) {
      ArrayList<Long> productIDs = new ArrayList<>();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductDetails", "INTEGRATED_PRODUCT_NAME"), integratedProductName, 0);
         DataObject dO = getPersistence(new boolean[0]).get("ADSProductDetails", c);
         if (!dO.isEmpty()) {
            Iterator iterator = dO.getRows("ADSProductDetails");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               productIDs.add((Long)row.get("PRODUCT_ID"));
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return productIDs;
   }

   public static void storeProductDetails(Boolean... isStartup) {
      String homeDir = System.getProperty("server.home");

      try {
         updateIsAnyProductIntegrated();
         updateIsParentProductIntegrated();
         clearProductSequenceIDVsIDMap();
         String confFileName = homeDir + File.separator + "conf" + File.separator + "product_detail.conf";
         Properties currentProductProps = StartupUtil.getProperties(confFileName);
         JSONObject jsonProduct = getADSProductDetails(getProductName());
         Properties props = new Properties();
         if (isStartup.length > 0 && isStartup[0]) {
            String webServerfile = File.separator + "conf" + File.separator + "server.xml";
            webServerfile = homeDir + webServerfile.trim();
            String protocol = null;
            int sslPort = ServerHandler.getSSLPort();
            if (sslPort == -1) {
               int webPort = ServerHandler.getWebServerPort(webServerfile);
               props.setProperty("PORT", Integer.toString(webPort));
               props.setProperty("PROTOCOL", "http");
            } else {
               props.setProperty("PORT", Integer.toString(sslPort));
               props.setProperty("PROTOCOL", "https");
            }

            String contextPathName = ServerHandler.getContextPathName(webServerfile);
            if (contextPathName == null) {
               contextPathName = "";
            }

            props.setProperty("CONTEXT", contextPathName);
         }

         props.setProperty("DISPLAY_NAME", jsonProduct.optString("DISPLAY_NAME", null));
         props.setProperty("TAG_NAME", jsonProduct.optString("TAG_NAME", null));
         String host = getProductHostName();
         if (HAHandler.isHAEnabled()) {
            host = HAHandler.getVirtualHostName(getProductName());
         }

         props.setProperty("HOST", host);
         props.setProperty("PRODUCT_STATUS", "STARTED");
         props.setProperty("INTEGRATED_PRODUCTS", JumpToHandler.getProductAttribute(true, "TAG_NAME").toString());
         props.setProperty("INTEGRATED_PRODUCTS_DISPLAY_NAME", JumpToHandler.getProductAttribute(true, "DISPLAY_NAME").toString());
         props.setProperty("IS_HA_ENABLED", Boolean.toString(HAHandler.isHAEnabled()));
         if (currentProductProps.containsKey("PARENT_PRODUCT")) {
            props.setProperty("PARENT_PRODUCT", currentProductProps.getProperty("PARENT_PRODUCT"));
         } else {
            String parentTagName = getParentTagName();
            JSONArray parentProducts = new JSONArray();
            if (parentTagName != null) {
               parentProducts.put(parentTagName);
            }

            props.setProperty("PARENT_PRODUCT", parentProducts.toString());
         }

         StartupUtil.storeProperties(props, confFileName);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static JSONObject getLicenseComponents() {
      JSONObject licenseComponents = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "COMPONENT_NAME"), getProductName(), 1);
         DataObject dO = getCachedPersistence().get("ADSProducts", c);
         if (!dO.isEmpty()) {
            licenseComponents = new JSONObject();
            Iterator iterator = dO.getRows("ADSProducts");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               licenseComponents.put((String)row.get("COMPONENT_NAME"), (String)row.get("PRODUCT_NAME"));
            }

            return licenseComponents;
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "", (Throwable)var5);
      }

      return null;
   }

   public static Properties getProperties(String fileName) {
      Properties prop = new Properties();

      try {
         File file = new File(fileName);
         if (file.exists()) {
            prop.load(new FileInputStream(fileName));
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " Exception - FileName :: " + fileName);
      }

      return prop;
   }

   public static String getProperty(String fileName, String key) {
      String value = null;

      try {
         Properties prop = getProperties(fileName);
         if (key != null && !key.trim().equals("")) {
            value = prop.getProperty(key);
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " Exception - FileName :: " + fileName + " - Key :: " + key, (Throwable)var4);
      }

      return value;
   }

   public static void updateProperties(String fileName, JSONObject updateDetails) {
      File fos = new File(fileName);
      FileInputStream in = null;
      FileOutputStream out = null;
      if (fos.exists() && updateDetails != null && updateDetails.length() > 0) {
         try {
            in = new FileInputStream(fileName);
            Properties props = new Properties();
            props.load(in);
            Iterator it = updateDetails.keys();

            while (it.hasNext()) {
               String key = (String)it.next();
               props.setProperty(key, updateDetails.get(key).toString());
            }

            out = new FileOutputStream(fileName);
            props.store(out, null);
         } catch (Exception var16) {
            var16.printStackTrace();
         } finally {
            try {
               if (in != null) {
                  in.close();
               }

               if (out != null) {
                  out.close();
               }
            } catch (Exception var15) {
               var15.printStackTrace();
            }
         }
      }
   }

   public static boolean processCmd(String[] command) throws Exception {
      String message = null;

      try {
         String line = null;
         List<String> cmds = Arrays.asList(command);
         Process p = new ProcessBuilder(cmds).start();
         BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream()));

         while ((line = in.readLine()) != null) {
            out.log(Level.INFO, line);
         }

         in = new BufferedReader(new InputStreamReader(p.getErrorStream()));

         while ((line = in.readLine()) != null) {
            out.log(Level.INFO, line);
         }

         in.close();
         return true;
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
         return false;
      }
   }

   public static String getContextPath() {
      String contextPath = "";

      try {
         String productName = getProductName();
         JSONObject productDetails = getADSProductDetails(productName);
         String priorityId = productDetails.has("PRIORITY_ID") ? productDetails.getInt("PRIORITY_ID") + "" : "1";
         if (((JSONObject)JumpToHandler.getProductSettings(productName).get(priorityId)).has("CONTEXT")) {
            contextPath = (String)((JSONObject)JumpToHandler.getProductSettings(productName).get(priorityId)).get("CONTEXT");
         } else {
            contextPath = StartupUtil.getProductDetails("CONTEXT", null);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return contextPath;
   }

   public static void killProcess(String pId) {
      String cmd;
      if (isWindows()) {
         cmd = "taskkill /f /t /pid " + pId;
      } else {
         cmd = "kill -9 " + pId;
      }

      try {
         out.log(Level.INFO, "Going to kill task with command: " + cmd);
         Runtime.getRuntime().exec(cmd);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Long getUserId(String userName, String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0);
         Criteria cr = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
         String domainFlatName = "";
         cr = cr.or(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainFlatName, 0));
         crit = crit.and(cr);
         DataObject obj = getPersistence(new boolean[0]).get("AaaLogin", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("AaaLogin");
            return (Long)r.get("USER_ID");
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return null;
   }

   public static Properties getUserDetails(Long loginId) {
      Properties prop = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject obj = getPersistence(new boolean[0]).get("AaaLogin", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("AaaLogin");
            String domainName = (String)r.get("DOMAINNAME");
            String loginName = (String)r.get("NAME");
            Long userId = (Long)r.get("USER_ID");
            prop.setProperty("DOMAINNAME", domainName);
            prop.setProperty("NAME", loginName);
            prop.put("USER_ID", userId);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return prop;
   }

   public static Properties getLoginProperties(Long userId, String colValue) {
      Properties prop = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", colValue), userId, 0);
         DataObject obj = getPersistence(new boolean[0]).get("AaaLogin", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("AaaLogin");
            String domainName = (String)r.get("DOMAINNAME");
            String loginName = (String)r.get("NAME");
            Long loginId = (Long)r.get("LOGIN_ID");
            prop.setProperty("DOMAINNAME", domainName);
            prop.setProperty("NAME", loginName);
            prop.put("LOGIN_ID", loginId);
            prop.put("USER_ID", userId);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return prop;
   }

   public static Object createClassInstance(String className) {
      Class klass = null;
      Object obj = null;

      try {
         Thread currentThread = Thread.currentThread();
         ClassLoader loader = currentThread.getContextClassLoader();
         klass = loader.loadClass(className);
         return klass.newInstance();
      } catch (Exception var5) {
         var5.printStackTrace();
         throw new RuntimeException("Error In Creating Class" + className);
      }
   }

   public static boolean isParentProduct() {
      String parentAppName = getParentAppName();
      return parentAppName != null ? parentAppName.equalsIgnoreCase(getProductName()) : false;
   }

   public static void setCentralizedSettings(JSONObject centralizedSettings, boolean... flags) {
      try {
         DataObject dO = getPersistence(flags).get("ADSCentralizedSettings", (Criteria)null);
         Row row = !dO.isEmpty() ? dO.getFirstRow("ADSCentralizedSettings") : new Row("ADSCentralizedSettings");

         for (String col : row.getColumns()) {
            if (centralizedSettings.has(col) && !centralizedSettings.optString(col).equalsIgnoreCase("null")) {
               row.set(col, MetaDataUtil.convert(centralizedSettings.optString(col, null), row.getColumnType(col)));
            }
         }

         if (dO.isEmpty()) {
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         getPersistence(new boolean[0]).update(dO);
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
            ClusterWideChangeHandler.resetProductCentralizedSettingsInCluster();
         }

         productCentralizedSettings = null;
      } catch (Exception var7) {
         out.log(Level.INFO, "", (Throwable)var7);
      }
   }

   public static JSONObject getServiceCredential(String id) {
      JSONObject obj = new JSONObject();
      if (id != null) {
         try {
            Criteria c = new Criteria(Column.getColumn("ADSCredentials", "CREDENTIAL_ID"), id, 0);
            DataObject dO = getPersistence(new boolean[0]).get("ADSCredentials", c);
            if (!dO.isEmpty()) {
               Row r = dO.getFirstRow("ADSCredentials");
               obj.put("DOMAIN_NAME", (String)r.get("DOMAIN_NAME"));
               obj.put("USER_NAME", (String)r.get("USER_NAME"));
               obj.put("PASSWORD", (String)r.get("PASSWORD"));
               return obj;
            }
         } catch (Exception var5) {
            out.log(Level.INFO, " ", var5.getMessage());
         }
      }

      return null;
   }

   public static boolean isProductUpgraded() {
      return isProductUpgraded(false);
   }

   public static boolean isProductUpgraded(boolean isBuildNoUpdateRequired) {
      try {
         String confBuildNo = getBuildNumber();
         String paramBuildNo = getProductParamValue("PRODUCT_BUILD_NO");
         if (paramBuildNo != null && confBuildNo.equals(paramBuildNo)) {
            return false;
         } else {
            if (isBuildNoUpdateRequired) {
               setProductParamValue(String.valueOf(getProductId()), "PRODUCT_BUILD_NO", confBuildNo);
            }

            return true;
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception while checking for upgrade details", (Throwable)var3);
         return false;
      }
   }

   public static JSONObject getServerDetails() {
      JSONObject serverDetails = new JSONObject();

      try {
         JSONObject connectionDetails = SSLHandler.getConnectionDetails();
         String confFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
         Properties props = StartupUtil.getProperties(confFile);
         String hostName = (String)props.get("HOST");
         String inetAddress = InetAddress.getLocalHost().toString();
         String protocol;
         String port;
         if (connectionDetails.optBoolean("IS_SSL_ENABLED")) {
            port = connectionDetails.optString("HTTPS_PORT");
            protocol = "HTTPS";
         } else {
            port = connectionDetails.optString("HTTP_PORT");
            protocol = "HTTP";
         }

         if (HAHandler.isHAEnabled()) {
            hostName = StartupUtil.getPublicIp();
            inetAddress = hostName;
         } else if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            JSONObject balancer = BalancerHandler.getConfig();
            hostName = balancer.getString("IP");
            port = balancer.get("PORT").toString();
            protocol = balancer.getString("PROTOCOL").toUpperCase();
            inetAddress = hostName;
         }

         String productURL = protocol + "://" + hostName + ":" + port;
         serverDetails.put("PRODUCT_URL", productURL);
         serverDetails.put("PORT", port);
         serverDetails.put("PROTOCOL", protocol);
         serverDetails.put("HOST_NAME", hostName);
         serverDetails.put("IP_ADDRESS", inetAddress);
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception while getting server details", (Throwable)var10);
      }

      return serverDetails;
   }

   public static String getProductHostName() throws Exception {
      String host = ServerHandler.getWebServerAddress(null);
      if (host == null || host == "" || host.equals("0.0.0.0")) {
         host = InetAddress.getLocalHost().getHostName();
      }

      return host;
   }

   public static String getDBServerName() {
      if (dbName == null) {
         try {
            dbName = PersistenceInitializer.getConfigurationValue("DBName");
         } catch (Exception var1) {
            out.log(Level.INFO, "Exception while Getting DBServer Name ", (Throwable)var1);
         }
      }

      return dbName;
   }

   public static void resetProductInfos() {
      productInfos = new JSONObject();
   }

   public static Long getSupportedVersion(Long productId, String featureName) {
      Long buildNumber = 0L;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSFeatureVersions", "FEATURE_NAME"), featureName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSFeatureVersions", "PRODUCT_ID"), productId, 0));
         DataObject dobj = getCachedPersistence().get("ADSFeatureVersions", criteria);
         if (!dobj.isEmpty()) {
            Row r = dobj.getFirstRow("ADSFeatureVersions");
            buildNumber = (Long)r.get("SUPPORTED_BUILD_NO");
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in getSupportedVersion ", (Throwable)var6);
      }

      return buildNumber;
   }

   public static String getDBVersion() {
      if (dbVersion == null) {
         Connection conn = null;

         try {
            conn = RelationalAPI.getInstance().getConnection();
            dbVersion = getDBVersion(conn, getDBServerName());
         } catch (Exception var5) {
            out.log(Level.INFO, "Problem while get DBVersion ", (Throwable)var5);
         } finally {
            closeSilently(new AutoCloseable[]{conn});
         }
      }

      return dbVersion;
   }

   public static String getDBVersion(Connection connection, String dbType) {
      return getDBVersion(connection, dbType, false);
   }

   public static String getDBVersion(Connection connection, String dbType, boolean getFromSystemProperty) {
      String dbVersion = null;
      if (connection != null && !StrUtil.isEmpty(dbType)) {
         String query = null;
         if (dbType.equals("postgres")) {
            query = "SELECT VERSION()";
         } else if (dbType.equals("mssql")) {
            if (getFromSystemProperty) {
               query = "SELECT SERVERPROPERTY ('PRODUCTVERSION') AS VERSION";
            } else {
               query = "SELECT @@VERSION";
            }
         }

         ResultSet resultSet = null;
         Statement stmt = null;

         try {
            stmt = connection.createStatement();
            resultSet = stmt.executeQuery(query);
            ResultSetMetaData rsmd = resultSet.getMetaData();
            int columnsNumber = rsmd.getColumnCount();

            while (resultSet.next()) {
               dbVersion = resultSet.getString(1);
            }
         } catch (Exception var21) {
            out.log(Level.INFO, "Problem while get DBVersion ", (Throwable)var21);
         } finally {
            if (resultSet != null) {
               try {
                  resultSet.close();
               } catch (Exception var20) {
                  out.log(Level.INFO, " ", (Throwable)var20);
               }
            }

            if (stmt != null) {
               try {
                  stmt.close();
               } catch (Exception var19) {
                  out.log(Level.INFO, " ", (Throwable)var19);
               }
            }
         }
      }

      return dbVersion;
   }

   public static Long getUserID() {
      Credential credential = AuthUtil.getUserCredential();
      return credential != null ? credential.getUserId() : null;
   }

   public static boolean isLDAPSEnabled() {
      boolean isSSLEnabled = false;

      try {
         DataObject dataObject = getPersistence(new boolean[0]).get("ADSProductSettings", (Criteria)null);
         Row row = dataObject.getFirstRow("ADSProductSettings");
         isSSLEnabled = (Boolean)row.get("ENABLE_LDAPS");
      } catch (Exception var3) {
         out.log(Level.INFO, "Error Getting LDAPS STATUS" + var3.getMessage());
      }

      return isSSLEnabled;
   }

   public static String getDownloadUrl(String tagName) throws Exception {
      return getDownloadUrl(getProductIdByTagName(tagName));
   }

   public static String getDownloadUrl(Long productId) throws Exception {
      String downloadUrl = getProductInfoDetails(productId, "EXE_LINK_" + getBuildArchitecture() + "BIT");
      if (downloadUrl == null) {
         downloadUrl = getDownloadUrlLink(getProductTagName(productId));
      }

      return downloadUrl;
   }

   public static String getServicePackUrl(Long productId) throws Exception {
      String servicePackUrl = getProductInfoDetails(productId, "PPM_LINK");
      if (servicePackUrl == null) {
         getServicePackUrlLink(getProductTagName(productId));
      }

      return servicePackUrl;
   }

   public static boolean isProductActivated(Long productId) throws Exception {
      return getProductInfo(productId).optBoolean("IS_ACTIVATED", true);
   }

   public static String getProductInfoDetails(Long productId, String columName, String defaultValue) throws Exception {
      return getProductInfo(productId).optString(columName, defaultValue);
   }

   public static String getProductInfoDetails(Long productId, String columName) throws Exception {
      return getProductInfo(productId).optString(columName, null);
   }

   public static JSONObject getProductInfo(Long productId) {
      String tableName = "ADSProductInfos";
      JSONObject infos = new JSONObject();

      try {
         String key = productId.toString();
         productInfos = productInfos == null ? new JSONObject() : productInfos;
         if (productInfos.has(key)) {
            infos = productInfos.getJSONObject(key);
         } else {
            Criteria criteria = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0);
            DataObject dobj = getPersistence(new boolean[0]).get(tableName, criteria);
            if (!dobj.isEmpty()) {
               Row row = dobj.getFirstRow(tableName);

               for (String col : row.getColumns()) {
                  infos.put(col, row.get(col));
               }
            }

            Criteria cri = new Criteria(Column.getColumn("ADSProductLocaleVsInfos", "PRODUCT_ID"), productId, 0);
            cri = cri.and(new Criteria(Column.getColumn("ADSProductLocaleVsInfos", "LOCALE"), I18NUtil.getLocalizedSystemLocale().toString(), 0));
            DataObject dO = getPersistence(new boolean[0]).get("ADSProductLocaleVsInfos", cri);
            if (!dO.isEmpty()) {
               Row row = dO.getFirstRow("ADSProductLocaleVsInfos");

               for (String col : row.getColumns()) {
                  if (row.get(col) != null && !col.equalsIgnoreCase("PRODUCT_ID") && !col.equalsIgnoreCase("LOCALE")) {
                     infos.put(col, row.get(col));
                  }
               }
            }

            productInfos.put(key, infos);
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception in getProductInfo ", (Throwable)var12);
      }

      return infos;
   }

   public static String getDownloadUrlLink(String tagName) throws Exception {
      String downloadUrl = null;
      FileInputStream fis = null;

      try {
         String filePath = System.getProperty("server.dir") + File.separator + "conf" + File.separator + "productURLs.conf";
         String buildArchitecture = getBuildArchitecture();
         Properties dbPro = new Properties();
         fis = new FileInputStream(new File(filePath));
         dbPro.load(fis);
         downloadUrl = dbPro.containsKey(tagName + buildArchitecture)
            ? dbPro.getProperty(tagName + buildArchitecture)
            : dbPro.getProperty(tagName + "_" + buildArchitecture);
      } catch (Exception var9) {
         var9.printStackTrace();
      } finally {
         if (fis != null) {
            fis.close();
         }
      }

      return downloadUrl;
   }

   public static String getServicePackUrlLink(String tagName) throws Exception {
      String downloadUrl = null;
      FileInputStream fis = null;

      try {
         String filePath = System.getProperty("server.dir") + File.separator + "conf" + File.separator + "productURLs.conf";
         Properties dbPro = new Properties();
         fis = new FileInputStream(new File(filePath));
         dbPro.load(fis);
         downloadUrl = dbPro.getProperty(tagName + "_SP");
      } catch (Exception var8) {
         var8.printStackTrace();
      } finally {
         if (fis != null) {
            fis.close();
         }
      }

      return downloadUrl;
   }

   public static String getProductAccessUrl() {
      return getProductAccessUrl(false);
   }

   public static String getProductAccessUrl(boolean excludeReverseProxy) {
      boolean isSSLEnabled = SSLHandler.isSSLEnabled();
      String accessURL = "";
      new JSONObject();
      String hostName = null;

      try {
         if (getProductParamBooleanValue(getProductId(), "PERSIST_ACCESS_URL")) {
            try {
               Row accessURLRow = (Row)DBUtil.getRowFromTable("ADSProductAccessURL", "PRODUCT_ID", productId, 0);
               String protocol = (String)accessURLRow.get("PROTOCOL");
               String port = String.valueOf(accessURLRow.get("PORT"));
               hostName = (String)accessURLRow.get("SERVER_NAME");
               accessURL = protocol + "://" + hostName + ":" + port;
            } catch (Exception var16) {
               out.log(Level.INFO, "no rows found in ADSProductAccessURL");
            }
         }

         if (hostName == null) {
            JSONObject serverDetails = getServerDetails();
            String protocol = serverDetails.optString("PROTOCOL").equals("HTTP") ? "http" : "https";
            String port = serverDetails.optString("PORT", null);
            hostName = serverDetails.optString("HOST_NAME", InetAddress.getLocalHost().getHostName());
            if (HAHandler.isHAEnabled()) {
               hostName = HAHandler.getVirtualHostName(getProductName());
            }

            accessURL = protocol + "://" + hostName + ":" + port;
            if (getProductParamBooleanValue(getProductId(), "PERSIST_ACCESS_URL")) {
               JSONObject row = new JSONObject();
               row.put("PRODUCT_ID", productId);
               row.put("PROTOCOL", protocol);
               row.put("SERVER_NAME", hostName);
               row.put("PORT", port);
               DBUtil.addRow("ADSProductAccessURL", row);
            }
         }

         if (!excludeReverseProxy && ReverseProxyHandler.isReverseProxyConfigured(String.valueOf(productId))) {
            JSONArray portBasedConfig = ReverseProxyHandler.getAllConfig(null, false);

            for (int i = 0; i < portBasedConfig.length(); i++) {
               String reverseProxyPort = portBasedConfig.getJSONObject(i).optString("PORT");
               String reverseProxyProtocol = portBasedConfig.getJSONObject(i).optString("PROTOCOL").equals("HTTP") ? "http" : "https";
               if (portBasedConfig.getJSONObject(i).optBoolean("IS_ENABLED")) {
                  JSONObject productConfig = portBasedConfig.getJSONObject(i).getJSONArray("PRODUCT_CONFIG").getJSONObject(0);
                  if (productConfig.optString("PRODUCT_ID").equals(String.valueOf(getProductId()))) {
                     String reverseProxyHost = productConfig.optString("HOST", null);
                     accessURL = reverseProxyProtocol + "://" + reverseProxyHost + ":" + reverseProxyPort;
                     break;
                  }
               }
            }

            JSONObject contextBasedConfig = ReverseProxyHandler.getContextBasedConfig().getJSONObject("CONFIG");
            String reverseProxyPort = contextBasedConfig.optString("PORT");
            String reverseProxyProtocol = contextBasedConfig.optString("PROTOCOL").equals("HTTP") ? "http" : "https";
            JSONArray productConfig = contextBasedConfig.getJSONArray("PRODUCT_CONFIG");

            for (int j = 0; j < productConfig.length(); j++) {
               JSONObject productDetails = productConfig.getJSONObject(j);
               if (productDetails.optString("PRODUCT_ID").equals(String.valueOf(getProductId())) && productDetails.optBoolean("IS_ENABLED")) {
                  String reverseProxyHost = productDetails.optString("HOST", null);
                  String context = productDetails.optString("CONTEXT", null);
                  if (!reverseProxyPort.equals("80") && !reverseProxyPort.equals("443")) {
                     accessURL = reverseProxyProtocol + "://" + reverseProxyHost + ":" + reverseProxyPort + "/" + context;
                  } else {
                     accessURL = reverseProxyProtocol + "://" + reverseProxyHost + "/" + context;
                  }
                  break;
               }
            }
         }
      } catch (Exception var17) {
         out.log(Level.INFO, "Error in getting AccesURL " + var17.getMessage());
      }

      return accessURL;
   }

   public static boolean updateProductAccessURL(JSONObject urlProps) {
      return DBUtil.updateRow("ADSProductAccessURL", new Criteria(Column.getColumn("ADSProductAccessURL", "PRODUCT_ID"), productId, 0), urlProps);
   }

   public static void deleteProductAccessURL() {
      try {
         DBUtil.deleteRow("ADSProductAccessURL", new Criteria(Column.getColumn("ADSProductAccessURL", "PRODUCT_ID"), productId, 0));
      } catch (Exception var1) {
         out.log(Level.INFO, "", (Throwable)var1);
      }
   }

   public static String escapeSpecialCharacters(String string) {
      String escapedSpecialCharacterString = string.replaceAll("\\\\", "\\\\5c");
      escapedSpecialCharacterString = escapedSpecialCharacterString.replaceAll("\\*", "\\\\2a");
      escapedSpecialCharacterString = escapedSpecialCharacterString.replaceAll("\\(", "\\\\28");
      return escapedSpecialCharacterString.replaceAll("\\)", "\\\\29");
   }

   public static boolean isSameProduct(String productName) {
      return productName.equalsIgnoreCase(getProductTagName())
         || productName.equalsIgnoreCase(getProductName())
         || productName.equalsIgnoreCase(getProductDisplayName());
   }

   public static ArrayList<String> getLoginAttributes() {
      ArrayList<String> loginAttributes = new ArrayList<>();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSLoginAttributes", "IS_ENABLED"), true, 0);
         DataObject dataObject = getPersistence(new boolean[0]).get("ADSLoginAttributes", crit);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSLoginAttributes");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               loginAttributes.add((String)row.get("ATTRIBUTE_NAME"));
            }
         } else {
            loginAttributes.add("sAMAccountName");
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "error in fetching login Attributes  : " + var5.getMessage());
      }

      return loginAttributes;
   }

   public static String getCustomerId() {
      String customerId = null;

      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         customerId = dataProvider.getCustomerID();
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception while getting customer id", (Throwable)var2);
      }

      return customerId;
   }

   public static JSONObject getPaginationDetails(long totalRecords, int currentPage, int pageLimit, JSONObject paginationDetails) {
      int totalPages = (int)Math.ceil((double)totalRecords / pageLimit);
      long startIndex = (currentPage - 1) * pageLimit + 1;
      if (totalRecords < startIndex) {
         startIndex = totalRecords;
      }

      long endIndex = currentPage * pageLimit;
      if (totalRecords < endIndex) {
         endIndex = totalRecords;
      }

      try {
         paginationDetails.put("startIndex", startIndex);
         paginationDetails.put("endIndex", endIndex);
         paginationDetails.put("totalRecords", totalRecords);
         paginationDetails.put("pageLimit", pageLimit);
         paginationDetails.put("currentPage", currentPage);
         paginationDetails.put("totalPages", totalPages);
      } catch (Exception var11) {
         out.log(Level.INFO, "Unable to construct pagination details. ", (Throwable)var11);
      }

      return paginationDetails;
   }

   public static void resetProductParams() {
      productParams = null;
   }

   public static void resetProductCentralizedSettings() {
      productCentralizedSettings = null;
   }

   public static JSONArray convertProductNamestoIDs(JSONArray productNames) {
      try {
         if (productNames != null && productNames.length() > 0) {
            JSONArray productIDs = new JSONArray();

            for (int i = 0; i < productNames.length(); i++) {
               String productName = productNames.optString(i, null);
               productIDs.put(getProductId(productName));
            }

            return productIDs;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return null;
   }

   public static JSONArray convertProductIDstoNames(JSONArray productIDs) {
      try {
         if (productIDs != null) {
            List<Long> list = new ArrayList<>();
            JSONArray productNames = new JSONArray();

            for (int i = 0; i < productIDs.length(); i++) {
               list.add(productIDs.getLong(i));
            }

            Collections.sort(list);

            for (Long productId : list) {
               productNames.put(getProductName(productId));
            }

            return productNames;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public static boolean isWindows() {
      return OSCheckUtil.isWindows(OSCheckUtil.getOS());
   }

   public static boolean denyInternetAccess(Boolean state) {
      boolean status = false;

      try {
         status = setProductParamValue(String.valueOf(getProductId()), "DENY_INTERNET_ACCESS", String.valueOf(state));
         System.setProperty("DENY_INTERNET_ACCESS", String.valueOf(state));
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception while setting Internet Accessibility", (Throwable)var3);
      }

      return status;
   }

   public static boolean isValidLocation(String dir) {
      File f = new File(dir);
      return f.isDirectory() || f.mkdirs();
   }

   public static String encodeHTML(String data) {
      try {
         data = IAMEncoder.encodeHTML(data);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception while encoding HTML data", (Throwable)var2);
      }

      return data;
   }

   public static String encodeHTMLAttribute(String data) {
      try {
         data = IAMEncoder.encodeHTMLAttribute(data);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception while encoding HTML Attribute data", (Throwable)var2);
      }

      return data;
   }

   public static String encodeJavaScript(String data) {
      try {
         data = IAMEncoder.encodeJavaScript(data);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception while encoding Javascript data", (Throwable)var2);
      }

      return data;
   }

   public static void enableDisableScheduler(Long scheduleId, boolean status) throws Exception {
      JSONArray scheduleIds = new JSONArray();
      scheduleIds.put(scheduleId);
      com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil.enableDisableSchedule(scheduleIds, status);
   }

   public static String encodeUrl(String data) {
      try {
         data = IAMEncoder.encodeURL(data);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception while encoding URL", (Throwable)var2);
      }

      return data;
   }

   public static JSONObject getHelpPathDetails() {
      JSONObject helpPathDetails = new JSONObject();

      try {
         Iterator it = DBUtil.getRows("ADSRouteVsHelpDocumentLink", (Criteria)null);

         while (it.hasNext()) {
            Row row = (Row)it.next();
            String key = row.get("ROUTE").toString();
            String value = row.get("HELP_DOC_PATH").toString();
            helpPathDetails.put(key, value);
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in getHelpPathDetails ", (Throwable)var5);
      }

      return helpPathDetails;
   }

   public static void openURLInBrowser(String redirectLink) {
      try {
         com.manageengine.ads.fw.onpremise.util.ProcessUtil.executeAndGetOutput(
            true, "rundll32.exe", " url.dll,FileProtocolHandler " + getProductParamValue(redirectLink, redirectLink)
         );
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }
   }

   public static Long getProductIdBySequenceNo(String sequenceId) {
      try {
         if (sequenceId == null || sequenceId.isEmpty()) {
            return null;
         }

         if (productSequenceIDVsIDMap.containsKey(sequenceId)) {
            return productSequenceIDVsIDMap.get(sequenceId);
         }

         DataObject dO = DBUtil.getDataObject("ADSProductDetails", "SEQUENCE_ID", sequenceId, 0);
         if (!dO.isEmpty()) {
            Long productId = (Long)dO.getRow("ADSProductDetails").get("PRODUCT_ID");
            productSequenceIDVsIDMap.put(sequenceId, productId);
            return productId;
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return null;
   }

   public static void clearProductSequenceIDVsIDMap() {
      productSequenceIDVsIDMap.clear();
   }

   public static void updateIsParentProductIntegrated() {
      isParentProductIntegrated = isProductIntegrated(getParentAppName());
   }

   public static boolean isParentProductIntegrated() {
      return isParentProductIntegrated;
   }

   public static void intializeCacheRepository() {
      CacheRepository cacheRespository = new CacheRepositoryImpl();
      cacheRespository.initialize(-1, true);
      CacheManager.setCacheRepository(cacheRespository);
   }

   public static String getProductType(Long productId) {
      Long productTypeId = (Long)DBUtil.getColumnValue(
         "ADSProductsVsTypes", "PRODUCT_TYPE", new Criteria(Column.getColumn("ADSProductsVsTypes", "PRODUCT_ID"), productId, 0)
      );
      return (String)DBUtil.getColumnValue(
         "ADSProductTypes", "DESCRIPTION", new Criteria(Column.getColumn("ADSProductTypes", "PRODUCT_TYPE"), productTypeId, 0)
      );
   }
}
