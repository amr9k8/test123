package com.manageengine.ads.fw.util.jumpto;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.appspane.AppsPaneHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.integration.IntegrationHandler;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.IntegrationUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.version.VersionManager;
import com.manageengine.ads.startup.util.RegistryUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.MalformedURLException;
import java.net.Socket;
import java.net.SocketException;
import java.net.URL;
import java.net.URLConnection;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class JumpToHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static boolean statusChanged = false;
   private static JSONObject statusObj = new JSONObject();
   private static JSONObject urlObj = new JSONObject();
   private static ScheduledExecutorService scheduleThread = Executors.newSingleThreadScheduledExecutor();
   private static ExecutorService executor = Executors.newFixedThreadPool(5);
   private static ExecutorCompletionService<JSONObject> connectionResult = new ExecutorCompletionService<>(executor);
   public static final String FEATURED_PRODUCTS = "FEATURED_PRODUCTS";
   public static final String ALL_PRODUCTS = "ALL_PRODUCTS";
   public static final String RELATED_PRODUCTS = "RELATED_PRODUCTS";
   public static final String BOTTOM_PANE_PROMOTIONAL_PRODUCTS = "BOTTOM_PANE_PROMOTIONAL_PRODUCTS";
   public static final String SERVER_RUNNING = "00000000";
   public static final String CONNECT_EXCEPTION = "00000001";
   public static final String UNKNOWN_HOST_EXCEPTION = "00000002";
   public static final String FILE_NOT_FOUND_EXCEPTION = "00000003";
   public static final String MALFORMED_URL_EXCEPTION = "00000004";
   public static final String SSL_HANDSHAKE_EXCEPTION = "00000005";
   public static final String SOCKET_EXCEPTION = "00000006";
   public static final String NOT_INTEGRATED = "00000007";

   public static JSONObject getProductSettingsWOP() {
      return getProductSettings(null, null, false, true, true);
   }

   public static JSONObject getProductSettingsWOP(HttpServletRequest request) {
      return getProductSettings(null, request, false, true, true);
   }

   public static JSONObject getProductSettingsWOP(HttpServletRequest request, boolean onlyActivatedProducts) {
      return getProductSettings(null, request, false, true, onlyActivatedProducts);
   }

   public static JSONObject getProductSettingsWOPC() {
      return getProductSettings(null, null, false, false, true);
   }

   public static JSONObject getProductSettingsWOC(HttpServletRequest request) {
      return getProductSettings(null, request, true, false, true);
   }

   public static JSONObject getProductSettingsWPC(HttpServletRequest request) {
      return getProductSettings(null, request, true, true, true);
   }

   public static JSONObject getProductSettingsWPC(HttpServletRequest request, boolean onlyActivatedProducts) {
      return getProductSettings(null, request, true, true, onlyActivatedProducts);
   }

   public static JSONObject getProductSettings(String productName) {
      return getProductSettings(productName, null, false, false, true);
   }

   public static JSONObject getProductSettings(String productName, HttpServletRequest request, boolean isParentProductNeeded, boolean isCustomAppNeeded) {
      return getProductSettings(productName, request, isParentProductNeeded, isCustomAppNeeded, true, false);
   }

   public static JSONObject getProductSettings(
      String productName, HttpServletRequest request, boolean isParentProductNeeded, boolean isCustomAppNeeded, boolean onlyActivatedProducts
   ) {
      return getProductSettings(productName, request, isParentProductNeeded, isCustomAppNeeded, true, onlyActivatedProducts);
   }

   public static JSONObject getProductSettings(
      String productName,
      HttpServletRequest request,
      boolean isParentProductNeeded,
      boolean isCustomAppNeeded,
      boolean onlyChildProducts,
      boolean onlyActivatedProducts
   ) {
      JSONObject integrationSettings = new JSONObject();
      JSONObject productDetails = new JSONObject();

      try {
         Criteria cri = null;
         if (productName == null) {
            if (!isParentProductNeeded) {
               cri = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 1);
            }

            if (!isCustomAppNeeded) {
               Criteria c = new Criteria(Column.getColumn("ADSProducts", "IS_CUSTOM_APP"), false, 0);
               cri = cri != null ? cri.and(c) : c;
            }
         } else {
            cri = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         }

         DataObject obj = CommonUtil.getPersistence(new boolean[0])
            .get(Arrays.asList("ADSProducts", "ADSProductDetails"), Arrays.asList("ADSProductDetails"), cri);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSProducts");

            while (it.hasNext()) {
               JSONObject settings = new JSONObject();
               Row row = (Row)it.next();

               for (String col : row.getColumns()) {
                  if (col.equalsIgnoreCase("ICON_STYLE")) {
                     settings.put(col, row.get(col) != null ? row.get(col) : ((String)row.get("TAG_NAME")).toLowerCase());
                  } else if (row.get(col) != null) {
                     settings.put(col, row.get(col));
                  }
               }

               Long productId = (Long)row.get("PRODUCT_ID");
               if (!Boolean.parseBoolean(CommonUtil.getProductInfoDetails(productId, "LOAD_ON_IFRAME", String.valueOf(true)))) {
                  settings.put("ON_CLICK_ACTION", "OPEN_URL");
               }

               Criteria c = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productId, 0);
               c = c.and(new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), CommonUtil.getProductId(), 1));
               Row r = obj.getRow("ADSProductDetails", c);
               if (r != null) {
                  for (String colx : r.getColumns()) {
                     if (r.get(colx) != null && !"PASSWORD".equalsIgnoreCase(colx)) {
                        settings.put(colx, r.get(colx));
                     }
                  }

                  settings.put("IS_INTEGRATED", true);
               }

               settings.put("URL", getProductJumpToURL(settings, request));
               if (CommonUtil.getProductInfo(productId).optBoolean("IS_SECURE_PROTOCOL", false)) {
                  settings.put("PROTOCOL", "HTTPS");
                  settings.put("IS_SECURE_PROTOCOL", true);
               }

               Long key = (Long)row.get("PRIORITY_ID");
               Boolean showSplashScreen = CommonUtil.getProductInfo(productId).optBoolean("SHOW_SPLASHSCREEN", true);
               settings.put("SHOW_SPLASHSCREEN", showSplashScreen);
               Boolean isActivatedProduct = CommonUtil.getProductInfo(productId).optBoolean("IS_ACTIVATED", true);
               Boolean isVisible = CommonUtil.getProductInfo(productId).optBoolean("IS_VISIBLE", true);
               Boolean isIntegrated = settings.optBoolean("IS_INTEGRATED", false);
               settings.put("IS_PRODUCT_ACTIVATED", isActivatedProduct);
               settings.put("CURRENT_PRODUCT_URL", StartupUtil.getProductURL(CommonUtil.getProductTagName(), new Boolean[0]));
               Boolean includeProductDetails = onlyActivatedProducts ? isActivatedProduct && (isVisible || isIntegrated) : isVisible || isIntegrated;
               if (includeProductDetails) {
                  integrationSettings.put(key.toString(), settings);
                  productDetails.put(productId.toString(), settings);
               } else if (!isActivatedProduct && isIntegrated) {
                  setActivationProductSettings(settings, request);
                  productDetails.put(productId.toString(), settings);
               }
            }
         }

         JSONObject childProductDetails = onlyChildProducts ? getProductSettings(productDetails) : new JSONObject();
         if (childProductDetails.length() != 0) {
            integrationSettings = childProductDetails;
         }
      } catch (Exception var23) {
         out.log(Level.INFO, " ", (Throwable)var23);
      }

      return integrationSettings;
   }

   private static void setActivationProductSettings(JSONObject settings, HttpServletRequest request) {
      settings.put("IS_INTEGRATED", false);
      settings.put("URL", getProductJumpToURL(settings, request));
   }

   public static JSONObject getProductSettings(JSONObject productDetails) {
      JSONObject integrationSettings = new JSONObject();

      try {
         String parentApp = CommonUtil.getProductParamValue("PARENT_APP");
         if (parentApp != null) {
            Criteria criteria = new Criteria(Column.getColumn("ADSParentProducts", "PARENT_PRODUCT_ID"), CommonUtil.getProductId(parentApp), 0);
            DataObject object = CommonUtil.getPersistence(new boolean[0]).get("ADSParentProducts", criteria);
            if (!object.isEmpty()) {
               Row row = object.getRow("ADSParentProducts");
               row.set("IS_PARENT_PRODUCT", true);
               object.updateRow(row);
               CommonUtil.getPersistence(new boolean[0]).update(object);
               Criteria paramCriteria = new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), "PARENT_APP", 0);
               CommonUtil.getPersistence(new boolean[0]).delete(paramCriteria);
            }
         }

         Long parentProductId = CommonUtil.getParentProductId();
         Criteria productsCriteria = new Criteria(Column.getColumn("ADSParentProductsVsChildProducts", "PARENT_PRODUCT_ID"), parentProductId, 0);
         DataObject childProducts = DBUtilHandler.sortRows(
            Arrays.asList("ADSParentProductsVsChildProducts"), productsCriteria, "ADSParentProductsVsChildProducts", "PRIORITY_ID", true
         );
         if (!childProducts.isEmpty()) {
            Iterator iterator = childProducts.getRows("ADSParentProductsVsChildProducts");

            while (iterator.hasNext()) {
               Row childRow = (Row)iterator.next();
               Long childProductId = (Long)childRow.get("CHILD_PRODUCT_ID");
               Long childPriorityId = (Long)childRow.get("PRIORITY_ID");
               integrationSettings.put(
                  childPriorityId.toString(), productDetails.has(childProductId.toString()) ? productDetails.get(childProductId.toString()) : null
               );
            }

            String parentProductPriority = CommonUtil.getProductParamValue(parentProductId, "APPSPANE_PRODUCT_PRIORITY");
            if (parentProductPriority == null || integrationSettings.has(parentProductPriority)) {
               parentProductPriority = String.valueOf(DBUtilHandler.getMaximumValue("ADSParentProductsVsChildProducts", "PRIORITY_ID", productsCriteria) + 1L);
            }

            JSONObject parentSettings = productDetails.optJSONObject(parentProductId.toString());
            if (parentSettings != null) {
               parentSettings.put("IS_PARENT_PRODUCT", true);
               integrationSettings.put(parentProductPriority, parentSettings);
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }

      return integrationSettings;
   }

   public static boolean testConnection(String urlString) {
      try {
         HttpURLConnection connection = ADSURLConnection.openADSURLConnection(urlString);
         connection.connect();

         try {
            if (connection.getResponseCode() == 503) {
               return false;
            }
         } catch (Exception var3) {
            out.log(Level.INFO, "Exception in testConnection:" + var3.getMessage());
         }

         return true;
      } catch (Exception var4) {
         return var4.getMessage().contains("Server redirected too many") || var4.getMessage().contains("Authentication failure");
      }
   }

   public static boolean testConnection(String urlString, int milliSeconds) {
      try {
         URLConnection connection = ADSURLConnection.openADSURLConnection(urlString);
         connection.setConnectTimeout(milliSeconds);
         connection.connect();
         return true;
      } catch (Exception var3) {
         return false;
      }
   }

   public static boolean quickTestConnection(String host, int port, int timeout) {
      try {
         Socket socket = new Socket();
         socket.connect(new InetSocketAddress(host, port), timeout);
         return true;
      } catch (Exception var4) {
         return false;
      }
   }

   public static boolean testConnection(JSONObject settings, boolean isVersionCompatibleCheck) throws Exception {
      return testConnection(settings, isVersionCompatibleCheck, false);
   }

   public static boolean testConnection(JSONObject settings, boolean isVersionCompatibleCheck, boolean formatDomainUserName) throws Exception {
      try {
         String url = CommonUtil.constructURL(settings).toString();
         HttpURLConnection connection = ADSURLConnection.openADSURLConnection(url);
         connection.connect();
         int responseCode = 200;

         try {
            responseCode = connection.getResponseCode();
         } catch (Exception var7) {
            out.log(Level.INFO, var7.getMessage());
         }

         if (responseCode == 301 || responseCode == 302 || responseCode == 400) {
            throw new Exception(getErrorObject("00000006").toString());
         } else if (isVersionCompatibleCheck) {
            Properties props = new Properties();
            props.put("USERNAME", settings.optString("USERNAME"));
            props.put("PASSWORD", settings.optString("PASSWORD"));
            return VersionManager.isVersionCompatible(settings.getLong("PRODUCT_ID"), new StringBuilder(url), props, formatDomainUserName);
         } else {
            return true;
         }
      } catch (SSLHandshakeException var8) {
         out.log(Level.INFO, "SSL Exception Occurs: " + var8);
         throw new Exception(getErrorObject("00000005").toString());
      } catch (MalformedURLException var9) {
         throw new Exception(getErrorObject("00000004").toString());
      } catch (FileNotFoundException var10) {
         throw new Exception(getErrorObject("00000003").toString());
      } catch (ConnectException var11) {
         throw new Exception(getErrorObject("00000001").toString());
      } catch (UnknownHostException var12) {
         throw new Exception(getErrorObject("00000002").toString());
      } catch (SocketException var13) {
         throw new Exception(getErrorObject("00000006").toString());
      } catch (IOException var14) {
         if (var14.getMessage() != null && var14.getMessage().contains("HTTPS hostname wrong")) {
            out.log(Level.INFO, var14.getMessage());
            throw new Exception(getErrorObject("00000005").toString());
         } else if (var14 instanceof SSLException) {
            throw new Exception(getErrorObject("00000006").toString());
         } else {
            out.log(Level.INFO, var14.getMessage());
            throw new Exception(getErrorObject("00000002").toString());
         }
      } catch (Exception var15) {
         out.log(Level.INFO, var15.getMessage());
         throw new Exception(var15.getMessage());
      }
   }

   public static JSONObject getConnectionStatus(JSONObject settings, boolean isVersionCompatibleCheck) {
      JSONObject response = new JSONObject();

      try {
         response.put("STATUS", testConnection(settings, isVersionCompatibleCheck));
      } catch (Exception var6) {
         Exception e = var6;
         response.put("STATUS", false);

         try {
            response.put("ERROR_MESSAGE", new JSONObject(e.getMessage()).optString("STATUS_MESSAGE"));
         } catch (Exception var5) {
            response.put("ERROR_MESSAGE", var6.getMessage());
         }
      }

      return response;
   }

   public static String getProductJumpToURL(JSONObject settings) {
      return getProductJumpToURL(settings, null);
   }

   public static String getProductJumpToURL(JSONObject settings, HttpServletRequest request) {
      StringBuilder url = new StringBuilder();

      try {
         String productName = CommonUtil.getProductName();
         String protocol = null;
         String host = null;
         String context = null;
         String proURL = null;
         String target = "_blank";
         String parentAppName = null;
         String isCustomApp = null;
         int port = 0;
         if (settings.has("IS_INTEGRATED") && (Boolean)settings.get("IS_INTEGRATED")) {
            protocol = settings.optString("PROTOCOL", null);
            host = settings.optString("HOST", null);
            port = settings.getInt("PORT");
            context = settings.optString("CONTEXT", null);
            if (request != null) {
               JSONObject reverseProxyDetails = ReverseProxyHandler.getReverseProxyDetails(settings.optString("PRODUCT_ID", null), request.getScheme());
               if (ReverseProxyHandler.isRequestFromReverseProxy(request)) {
                  proURL = "?ignoreReferer=true";
               }

               if (reverseProxyDetails != null && reverseProxyDetails.has("PORT") && !ReverseProxyHandler.isRequestFromReverseProxy(request)) {
                  protocol = reverseProxyDetails.optString("PROTOCOL", null);
                  host = request.getServerName();
                  port = reverseProxyDetails.getInt("PORT");
                  context = reverseProxyDetails.optString("CONTEXT", context);
                  proURL = "?ignoreReferer=true";
               }
            }
         } else if (request != null) {
            isCustomApp = settings.optString("IS_CUSTOM_APP", null);
            parentAppName = AppsPaneHandler.getParentApp();
            JSONObject productSettings = getProductSettings(parentAppName);
            boolean isInsideAppspane = Boolean.parseBoolean(request.getParameter("IS_INSIDE_APPSPANE"));
            ADSResourceBundle rb = I18N.getInstance().getBundle(request);
            if (!CommonUtil.isParentProduct()
               && CommonUtil.isProductIntegrated(parentAppName)
               && (AppsPaneHandler.isSingleConsoleEnabled() || isInsideAppspane)
               && isCustomApp.equals("false")
               && !productName.equals(settings.optString("PRODUCT_NAME", null))) {
               Long parentProductId = CommonUtil.getProductId(parentAppName);
               if (CommonUtil.hasParentProductEntry(parentProductId) && !CommonUtil.isChildProduct(parentProductId, settings.optLong("PRODUCT_ID"))) {
                  url.append(rb.getString(getJumpToPromotionalParam(settings.getLong("PRODUCT_ID"), "PROMOTIONAL_LEARN_MORE_LINK")));
                  settings.put("ON_CLICK_ACTION", "OPEN_URL");
               } else {
                  for (Iterator it = productSettings.keys(); it.hasNext(); target = "") {
                     String key = (String)it.next();
                     JSONObject parentSettings = productSettings.getJSONObject(key);
                     protocol = (String)parentSettings.get("PROTOCOL");
                     host = (String)parentSettings.get("HOST");
                     port = parentSettings.getInt("PORT");
                     if (settings.has("IS_PRODUCT_ACTIVATED") && !settings.getBoolean("IS_PRODUCT_ACTIVATED")) {
                        proURL = CommonUtil.getProductParamValue("PARENT_ACTIVATION_URL");
                        proURL = proURL + settings.getString("PRODUCT_NAME");
                     } else {
                        proURL = CommonUtil.getProductParamValue("PARENT_JUMPTO_URL");
                        proURL = proURL + settings.optString("DISPLAY_NAME", null);
                     }

                     if (ReverseProxyHandler.isRequestFromReverseProxy(request)) {
                        String[] splitURL = proURL.split("#");
                        String urlPart = splitURL[0];
                        String hashPart = splitURL.length == 2 ? "#" + splitURL[1] : "";
                        urlPart = urlPart + (urlPart.contains("?") ? "&" : "?") + "ignoreReferer=true";
                        proURL = urlPart + hashPart;
                     }
                  }
               }
            } else {
               String jumptoPromotionURL = getJumpToPromotionalParam(settings.getLong("PRODUCT_ID"), "PROMOTIONAL_LEARN_MORE_LINK");
               if (CommonUtil.isParentProduct() || jumptoPromotionURL == null) {
                  proURL = CommonUtil.getProductParamValue(settings.optLong("PRODUCT_ID"), "JUMPTO_URL");
               }

               if (proURL == null && !productName.equals(settings.optString("PRODUCT_NAME", null))) {
                  url.append(rb.getString(jumptoPromotionURL));
                  settings.put("ON_CLICK_ACTION", "OPEN_URL");
               } else {
                  URL reqURL = ProxyUtil.getReqURL(request);
                  if (protocol == null) {
                     protocol = reqURL.getProtocol();
                  }

                  host = reqURL.getHost();
                  port = reqURL.getPort();
                  if (CommonUtil.isRequestFromReverseProxy(request)) {
                     context = request.getHeader("ProductContext");
                  } else {
                     context = request.getContextPath();
                  }

                  settings.put("PROTOCOL", protocol);
                  settings.put("HOST", host);
                  settings.put("PORT", port);
                  if (productName.equals(settings.optString("PRODUCT_NAME", null))) {
                     target = "_self";
                     settings.put("IS_INTEGRATED", true);
                  }
               }
            }
         }

         settings.put("TARGET", target);
         if (protocol != null) {
            url = CommonUtil.constructURL(protocol, host, port, context, proURL);
         }
      } catch (Exception var22) {
         out.log(Level.INFO, var22.getMessage());
      }

      return url.toString();
   }

   public static void addSettings(JSONObject productSettings) {
      try {
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Long productId = null;
         if (productSettings.has("PRODUCT_ID")) {
            productId = productSettings.getLong("PRODUCT_ID");
         } else {
            Row proRow = new Row("ADSProducts");

            for (String col : proRow.getColumns()) {
               if (productSettings.has(col)) {
                  proRow.set(col, MetaDataUtil.convert(productSettings.optString(col, null), proRow.getColumnType(col)));
               }
            }

            dO.addRow(proRow);
            productId = (Long)proRow.get("PRODUCT_ID");
         }

         Row detRow = new Row("ADSProductDetails");
         detRow.set("PRODUCT_ID", productId);

         for (String colx : detRow.getColumns()) {
            if (productSettings.has(colx)) {
               detRow.set(colx, MetaDataUtil.convert(productSettings.optString(colx, null), detRow.getColumnType(colx)));
            }
         }

         dO.addRow(detRow);
         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }
   }

   public static void updateSettings(JSONObject productSettings) {
      try {
         Long productId = productSettings.getLong("PRODUCT_ID");
         Criteria c = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSProductDetails", c);
         Row row = dO.isEmpty() ? new Row("ADSProductDetails") : dO.getRow("ADSProductDetails");

         for (String col : row.getColumns()) {
            if (productSettings.has(col)) {
               row.set(col, MetaDataUtil.convert(productSettings.optString(col, null), row.getColumnType(col)));
            }
         }

         if (dO.isEmpty()) {
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }
   }

   public static JSONObject updateCustomProducts(JSONObject productSettings) throws Exception {
      try {
         DataObject dO = null;
         Long productId = productSettings.has("PRODUCT_ID") ? productSettings.getLong("PRODUCT_ID") : null;
         if (productId == null) {
            dO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         } else {
            Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
            c = c.and(new Criteria(Column.getColumn("ADSProducts", "IS_CUSTOM_APP"), true, 0));
            dO = CommonUtil.getPersistence(new boolean[0]).get("ADSProducts", c);
            if (productSettings.optString("ICON_STYLE", "myapp").equalsIgnoreCase("myapp")) {
               productSettings.put("ICON_STYLE", "");
            }
         }

         Row row = dO.isEmpty() ? new Row("ADSProducts") : dO.getRow("ADSProducts");
         List<String> columns = row.getColumns();
         String oldImage = "";

         for (String col : columns) {
            if (productSettings.has(col) && !StrUtil.isEmpty(productSettings.optString(col))) {
               if (col.equalsIgnoreCase("ICON_STYLE")) {
                  oldImage = row.get("ICON_STYLE") != null ? (String)row.get("ICON_STYLE") : "";
               }

               row.set(col, MetaDataUtil.convert(productSettings.optString(col), row.getColumnType(col)));
            }
         }

         if (dO.isEmpty()) {
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dO);
         productSettings.put("PRODUCT_ID", (Long)row.get("PRODUCT_ID"));
         IntegrationHandler.removeCustomLogo(oldImage);
         return productSettings;
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
         throw new Exception("ads.admin.integration_settings.custom_integ_unexpected");
      }
   }

   public static void removeSettings(String productName) {
      removeSettings(CommonUtil.getProductId(productName));
   }

   public static void removeSettings(Long productId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSFeatures", "PRODUCT_ID"), productId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(crit);
         Criteria c = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public static JSONObject getProductStatus(String productName) {
      return getProductStatus(productName, false);
   }

   public static JSONObject getProductStatus(String productName, boolean doVersionCheck) {
      JSONObject productStatus = null;

      try {
         JSONObject temp = getProductSettings(productName);
         JSONObject settings = temp.getJSONObject(temp.names().optString(0, null));
         if (settings.has("IS_INTEGRATED") && settings.getBoolean("IS_INTEGRATED")) {
            try {
               boolean isServerAvailable = testConnection(settings, doVersionCheck);
               return getErrorObject("00000000");
            } catch (Exception var6) {
               out.log(Level.INFO, "Error in Get Product Status testConnection:" + var6.getMessage());
               return new JSONObject(var6.getMessage());
            }
         } else {
            return getErrorObject("00000007");
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Error in Get Product Status:" + var7.getMessage());
         return productStatus;
      }
   }

   public static JSONObject getErrorObject(String errorCode) {
      try {
         if (errorCode.equals("00000000")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.success", "ads.admin.integration_settings.message.server_up_running", errorCode);
         }

         if (errorCode.equals("00000007")) {
            return getFormattedStatus(
               "ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.product_not_integrated", errorCode
            );
         }

         if (errorCode.equals("00000001")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.connect_refused", errorCode);
         }

         if (errorCode.equals("00000002")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.unknown_host", errorCode);
         }

         if (errorCode.equals("00000003")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.context", errorCode);
         }

         if (errorCode.equals("00000004")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.url_error", errorCode);
         }

         if (errorCode.equals("00000005")) {
            return getFormattedStatus(
               "ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.unsupported_protocol", errorCode
            );
         }

         if (errorCode.equals("00000006")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.socket_exception", errorCode);
         }
      } catch (Exception var2) {
         out.log(Level.FINE, " ", var2.getMessage());
      }

      return null;
   }

   private static JSONObject getFormattedStatus(String severity, String statusMsg, String errorCode) {
      JSONObject props = new JSONObject();

      try {
         props.put("SEVERITY", severity);
         props.put("STATUS_MESSAGE", statusMsg);
         props.put("ERROR_CODE", errorCode);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return props;
   }

   public static JSONArray getProductInfos(JSONArray integratedProducts) {
      try {
         for (int i = 0; i < integratedProducts.length(); i++) {
            JSONObject settings = integratedProducts.getJSONObject(i);
            Long productId = settings.getLong("PRODUCT_ID");
            JSONObject productInfoObject = CommonUtil.getProductInfo(productId);
            Iterator iterator = productInfoObject.keys();

            while (iterator.hasNext()) {
               String key = iterator.next().toString();
               if (!settings.has(key)) {
                  settings.put(key, productInfoObject.optJSONObject(key));
               }
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in getProductInfos" + var7.getMessage());
      }

      return integratedProducts;
   }

   public static JSONArray getProductAttribute(boolean onlyIntegrated, String attribute, boolean skipClusterEnabled) {
      JSONArray retArr = new JSONArray();

      try {
         JSONArray prodList = getProductAttribute(onlyIntegrated, attribute);
         if (skipClusterEnabled) {
            for (int i = 0; i < prodList.length(); i++) {
               String tagName = prodList.optString(i);
               if (!StrUtil.isEmpty(tagName)) {
                  String guid = CommonUtil.getProductInfoDetails(CommonUtil.getProductId(tagName), "GUID");
                  String installLocation = RegistryUtil.getInstalledLocation(guid);
                  String isClusterEnabled = StartupUtil.getProductDetails(
                     "IS_CLUSTER_ENABLED", installLocation + File.separator + "conf" + File.separator + "product_detail.conf"
                  );
                  if (!"true".equalsIgnoreCase(isClusterEnabled)) {
                     retArr.put(tagName);
                  }
               }
            }
         } else {
            retArr = prodList;
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "", (Throwable)var10);
      }

      return retArr;
   }

   public static JSONArray getProductAttribute(boolean onlyIntegrated, String attribute) {
      return getProductAttribute(onlyIntegrated, true, attribute);
   }

   public static JSONArray getProductAttribute(boolean onlyIntegrated, boolean onlySameHost, String attribute) {
      JSONArray productList = new JSONArray();

      try {
         JSONArray integratedProducts = JSONUtil.sortJSONArray(getProductSettingsWOP());
         integratedProducts = getProductInfos(integratedProducts);

         for (int i = 0; i < integratedProducts.length(); i++) {
            JSONObject settings = integratedProducts.getJSONObject(i);
            if ((!onlySameHost || !settings.optString("IS_REMOTELY_HOSTED").equalsIgnoreCase("true")) && settings.has(attribute)) {
               if (onlyIntegrated) {
                  if (settings.has("IS_INTEGRATED") && settings.getBoolean("IS_INTEGRATED")) {
                     productList.put(settings.optString(attribute, null));
                  }
               } else {
                  productList.put(settings.optString(attribute, null));
               }
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in getIntegratedProductsAttribute" + var7.getMessage());
      }

      return productList;
   }

   public static JSONArray getProductAttributes(boolean onlyIntegrated, List<String> attributes) {
      return getProductAttributes(onlyIntegrated, true, attributes);
   }

   public static JSONArray getProductAttributes(boolean onlyIntegrated, boolean onlySameHost, List<String> attributes) {
      JSONArray productList = new JSONArray();

      try {
         JSONArray integratedProducts = JSONUtil.sortJSONArray(getProductSettingsWOP());
         integratedProducts = getProductInfos(integratedProducts);

         for (int i = 0; i < integratedProducts.length(); i++) {
            JSONObject settings = integratedProducts.getJSONObject(i);
            if ((!onlySameHost || !settings.optString("IS_REMOTELY_HOSTED").equalsIgnoreCase("true"))
               && (!settings.has("IS_ACTIVATED") || settings.optBoolean("IS_ACTIVATED", false))) {
               JSONObject currentProduct = new JSONObject();

               for (String attribute : attributes) {
                  if (settings.has(attribute)) {
                     if (onlyIntegrated) {
                        if (settings.has("IS_INTEGRATED") && settings.getBoolean("IS_INTEGRATED")) {
                           currentProduct.put(attribute, settings.optString(attribute, null));
                        }
                     } else {
                        currentProduct.put(attribute, settings.optString(attribute, null));
                     }
                  }
               }

               if (currentProduct.length() > 0) {
                  productList.put(currentProduct);
               }
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception in getIntegratedProductDetails :: ", (Throwable)var10);
      }

      return productList;
   }

   public static JSONArray getProductsGUID(JSONArray productList) {
      JSONArray productDetailsList = new JSONArray();
      if (productList != null && productList.length() > 0) {
         try {
            for (int index = 0; index < productList.length(); index++) {
               JSONObject productdetails = new JSONObject();
               Object currentObj = productList.get(index);
               if (currentObj instanceof JSONObject) {
                  String productTagName = ((JSONObject)productList.get(index)).optString("TAG_NAME", null);
                  ((JSONObject)productList.get(index)).put("GUID", CommonUtil.getProductInfoDetails(CommonUtil.getProductIdByTagName(productTagName), "GUID"));
                  productDetailsList = productList;
               } else {
                  productdetails.put("TAG_NAME", productList.optString(index));
                  productdetails.put("GUID", CommonUtil.getProductInfoDetails(CommonUtil.getProductIdByTagName(productList.optString(index)), "GUID"));
                  productDetailsList.put(productdetails);
               }
            }
         } catch (Exception var6) {
            out.log(Level.INFO, "Exception in getProductsGUID  : " + var6);
         }
      }

      return productDetailsList;
   }

   public static void initProductStatusListener() {
      startScheduleThread();
      Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
         @Override
         public void run() {
            JumpToHandler.out.log(Level.INFO, "Shutting down test connection threads.");
            JumpToHandler.executor.shutdown();
            JumpToHandler.scheduleThread.shutdown();

            try {
               if (!JumpToHandler.executor.awaitTermination(5L, TimeUnit.SECONDS)) {
                  JumpToHandler.out.log(Level.INFO, "Server Status Scheduler Thread did not terminate in expected time");
                  JumpToHandler.executor.shutdownNow();
                  JumpToHandler.scheduleThread.shutdownNow();
               }
            } catch (InterruptedException var5) {
               JumpToHandler.out.log(Level.INFO, "Scheduler Termination interrupted.");
            } finally {
               JumpToHandler.executor.shutdownNow();
               JumpToHandler.scheduleThread.shutdownNow();
            }

            JumpToHandler.out.log(Level.INFO, "Shutdown Completed");
         }
      }));
   }

   public static JSONObject getTestConnectionData() throws JSONException {
      return statusObj.put(CommonUtil.getProductTagName(), "true");
   }

   public static boolean isProductRunning(Long productId) throws JSONException {
      String productTagName = CommonUtil.getProductTagName(productId);
      JSONObject statusObject = getTestConnectionData();
      return !statusObject.isEmpty() && statusObject.has(productTagName)
         ? statusObject.getBoolean(CommonUtil.getProductTagName(productId))
         : testConnection(CommonUtil.getProductURL(productId));
   }

   public static boolean hasStatusChanged(JSONObject clientStatus) throws JSONException {
      boolean hasChanged = false;
      JSONObject serverStatus = getTestConnectionData();
      if (clientStatus.length() != serverStatus.length()) {
         hasChanged = true;
      } else {
         Iterator it = clientStatus.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            if (serverStatus.has(key) && !serverStatus.optString(key).equalsIgnoreCase(clientStatus.optString(key, null))) {
               hasChanged = true;
               break;
            }
         }
      }

      return hasChanged;
   }

   public static void createProductURLs() {
      urlObj = IntegrationUtil.getIntergatedProductsURL();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSHAConfiguration", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSHAConfiguration");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long productId = (Long)row.get("PRODUCT_ID");
               String productName = CommonUtil.getProductName(productId.toString());
               String tagName = CommonUtil.getProductTagName(productId);
               JSONObject settings = getProductSettings(productName).getJSONObject(productId.toString());
               String protocol;
               int port;
               if (productId.intValue() == CommonUtil.getProductId().intValue()) {
                  String confFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
                  Properties props = StartupUtil.getProperties(confFile);
                  protocol = props.getProperty("PROTOCOL");
                  port = Integer.parseInt(props.getProperty("PORT"));
               } else {
                  protocol = settings.optString("PROTOCOL", null);
                  port = settings.getInt("PORT");
               }

               String masterURL = CommonUtil.constructURL(protocol, (String)row.get("MASTER_SERVER_NAME"), port).toString();
               String slaveURL = CommonUtil.constructURL(protocol, (String)row.get("SLAVE_SERVER_NAME"), port).toString();
               urlObj.put(tagName + "_MASTER_URL", masterURL);
               urlObj.put(tagName + "_SLAVE_URL", slaveURL);
            }
         }
      } catch (Exception var11) {
         out.log(Level.INFO, "Exception occured while creating Products URL " + var11.getMessage());
      }
   }

   private static void startScheduleThread() {
      scheduleThread.scheduleAtFixedRate(new Runnable() {
         @Override
         public void run() {
            JumpToHandler.createProductURLs();
            Iterator<?> keys = JumpToHandler.urlObj.keys();

            while (keys.hasNext()) {
               try {
                  final String key = (String)keys.next();
                  final String url = JumpToHandler.urlObj.optString(key);
                  if (url != null) {
                     JumpToHandler.connectionResult.submit(new Callable<JSONObject>() {
                        public JSONObject call() throws JSONException {
                           JSONObject connectionStatus = new JSONObject();
                           return connectionStatus.put(key, JumpToHandler.testConnection(url, 500));
                        }

                        // $VF: synthetic method
                        // $VF: bridge method
                        @Override
                        public Object call() throws Exception {
                           return this.call();
                        }
                     });
                  }
               } catch (Exception var9) {
                  JumpToHandler.out.log(Level.INFO, "Exception occured while fetching sevrer URL : " + var9.getMessage());
               }
            }

            JSONObject temp = new JSONObject();

            for (int i = 0; i < JumpToHandler.urlObj.length(); i++) {
               try {
                  Future<JSONObject> future = JumpToHandler.connectionResult.take();
                  JSONObject result = future.get();
                  String key = (String)result.keys().next();
                  temp.put(key, result.optString(key, null));
               } catch (Exception var8) {
                  JumpToHandler.out.log(Level.INFO, "Exception occured during result Execution: " + var8.getMessage());
               }
            }

            JumpToHandler.statusObj = temp;
         }
      }, 0L, 5L, TimeUnit.SECONDS);
   }

   public static ArrayList<String> getCertificateHostNames(JSONObject certDetails) {
      ArrayList<String> hostNames = new ArrayList<>();

      try {
         Collection sans = (Collection)certDetails.opt("SAN");
         if (sans != null && !sans.isEmpty()) {
            for (List list : sans) {
               Integer val = (Integer)list.get(0);
               if (val == 2) {
                  String sanDnsName = (String)list.get(1);
                  hostNames.add(sanDnsName);
               }
            }
         }

         hostNames.add(certDetails.optString("CN", null));
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in getCertificateHostNames : " + var7.getMessage());
      }

      return hostNames;
   }

   public static boolean isProductActivated(Long pId) {
      boolean status = true;
      Criteria cri = new Criteria(Column.getColumn("ADSProductInfos", "PRODUCT_ID"), pId, 0);

      try {
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSProductInfos", cri);
         status = (Boolean)dO.getFirstValue("ADSProductInfos", "IS_ACTIVATED");
      } catch (DataAccessException var4) {
         out.log(Level.INFO, "Exception in isProductActivated" + var4.getMessage());
      }

      return status;
   }

   public static boolean checkHostName(ArrayList<String> certHostNames, String hostName) {
      boolean flag = false;

      for (String s : certHostNames) {
         if (s.equalsIgnoreCase(hostName)) {
            flag = true;
         }
      }

      return flag;
   }

   public static boolean isRemotelyHostedProduct(String productName) {
      boolean status = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), CommonUtil.getProductId(productName), 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSProductDetails", "IS_REMOTELY_HOSTED"), true, 0));
         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get("ADSProductDetails", criteria);
         if (!dataobject.isEmpty()) {
            status = true;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return status;
   }

   public static JSONArray getIntegratedProductsStatus(JSONArray integratedProductsArray) {
      try {
         String arrowClass = null;

         for (int i = 0; i < integratedProductsArray.length(); i++) {
            JSONObject json = integratedProductsArray.getJSONObject(i);
            if (json.has("IS_INTEGRATED")) {
               try {
                  testConnection(json, false);
                  arrowClass = "up";
               } catch (Exception var5) {
                  arrowClass = "down";
               }

               json.put("SERVER_STATUS", arrowClass);
               json.put("TARGET", json.optString("TARGET", ""));
               integratedProductsArray.put(i, json);
            }
         }
      } catch (Exception var6) {
         out.log(Level.FINE, " ", var6.getMessage());
      }

      return integratedProductsArray;
   }

   public static JSONArray getPromotionalProducts() {
      return getPromotionalProducts(null);
   }

   public static JSONArray getPromotionalProducts(HttpServletRequest request) {
      JSONArray products = new JSONArray();

      try {
         ADSResourceBundle rb;
         if (request != null) {
            rb = I18N.getInstance().getBundle(request);
         } else {
            rb = I18N.getInstance().getBundle();
         }

         DataObject dO = DBUtilHandler.sortRows(
            Arrays.asList("ADSJumpToPromotion", "ADSJumpToPromotionCategories"), null, "ADSJumpToPromotion", "PROMOTIONAL_PRIORITY_ID", true
         );
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSJumpToPromotion");

            while (it.hasNext()) {
               new JSONObject();
               Row row = (Row)it.next();
               JSONObject productDetails = new JSONObject();
               List<String> columns = row.getColumns();
               if (!row.get("IS_CHILD_PRODUCT").equals(true)) {
                  for (String col : columns) {
                     if (col.equals("CHILD_PRODUCT_ID") && row.get(col) != null) {
                        Long childProductId = (Long)row.get(col);
                        Criteria childProductCriteria = new Criteria(Column.getColumn("ADSJumpToPromotion", "IS_CHILD_PRODUCT"), true, 0);
                        childProductCriteria = childProductCriteria.and(
                           new Criteria(Column.getColumn("ADSJumpToPromotion", "PROMOTIONAL_PRODUCT_ID"), childProductId, 0)
                        );
                        Row childRow = DBHandler.getPersistenceObject(new boolean[0])
                           .get("ADSJumpToPromotion", childProductCriteria)
                           .getRow("ADSJumpToPromotion");
                        if (childRow != null) {
                           productDetails.put("CHILD_PRODUCT_DISPLAY_NAME", childRow.get("PROMOTIONAL_DISPLAY_NAME"));
                           productDetails.put("CHILD_PRODUT_LEARN_MORE_LINK", rb.getString((String)childRow.get("PROMOTIONAL_LEARN_MORE_LINK")));
                        }
                     }

                     if (col.equals("PROMOTIONAL_LEARN_MORE_LINK")) {
                        productDetails.put(col, rb.getString((String)row.get(col)));
                     } else {
                        productDetails.put(col, row.get(col));
                     }
                  }

                  Long categoryId = (Long)row.get("PROMOTIONAL_CATEGORY_ID");
                  Criteria c = new Criteria(Column.getColumn("ADSJumpToPromotionCategories", "PROMOTIONAL_CATEGORY_ID"), categoryId, 0);
                  Row r = dO.getRow("ADSJumpToPromotionCategories", c);
                  String categoryName = (String)r.get("PROMOTIONAL_CATEGORY_NAME");
                  productDetails.put("PROMOTIONAL_CATEGORY_NAME", categoryName);
                  products.put(productDetails);
               }
            }
         }
      } catch (Exception var14) {
         out.log(Level.INFO, "Exception in getting JumpTOPromoProducts" + var14.getMessage());
      }

      return products;
   }

   public static JSONObject categorizeJumpToProducts(JSONArray integratedProductArray) {
      JSONObject integratedProducts = new JSONObject();
      JSONObject primaryProducts = new JSONObject();

      try {
         for (int i = 0; i < integratedProductArray.length(); i++) {
            JSONObject json = integratedProductArray.getJSONObject(i);
            if (json.optBoolean("IS_CUSTOM_APP", false)) {
               if (integratedProducts.has("CUSTOM_PRODUCTS")) {
                  integratedProducts.accumulate("CUSTOM_PRODUCTS", json);
               } else {
                  integratedProducts.put("CUSTOM_PRODUCTS", new JSONArray().put(json));
               }
            } else {
               primaryProducts.put(json.optString("PRODUCT_NAME"), json);
            }
         }

         if (!integratedProducts.has("CUSTOM_PRODUCTS")) {
            integratedProducts.put("CUSTOM_PRODUCTS", new JSONArray());
         }

         integratedProducts.put("PRIMARY_PRODUCTS", primaryProducts);
      } catch (Exception var5) {
         out.log(Level.FINE, " ", var5.getMessage());
      }

      return integratedProducts;
   }

   public static JSONObject setJumpToCategory(JSONObject integratedProductsArray, HttpServletRequest request) throws Exception {
      JSONObject jumpToProducts = new JSONObject();
      JSONObject jumpToAllProducts = new JSONObject();
      ADSResourceBundle rb = null;

      try {
         rb = I18N.getInstance().getBundle(request);
         jumpToProducts.put("FEATURED_PRODUCTS", new JSONArray());
         jumpToProducts.put("RELATED_PRODUCTS", new JSONArray());
         jumpToProducts.put("ALL_PRODUCTS", new JSONArray());
         Long userId = UserHandler.getUserId();
         JSONArray jumpToPromoProducts = getPromotionalProducts(request);

         for (int i = 0; i < jumpToPromoProducts.length(); i++) {
            JSONObject json = jumpToPromoProducts.getJSONObject(i);
            String productName = json.optString("PROMOTIONAL_PRODUCT_NAME");
            if (!json.optString("PROMOTIONAL_CATEGORY_NAME").equalsIgnoreCase("BOTTOM_PANE_PROMOTIONAL_PRODUCTS")) {
               if (integratedProductsArray.has(productName)) {
                  JSONObject product = integratedProductsArray.getJSONObject(productName);
                  json.put("PROMOTIONAL_DETAILS", IntegrationHandler.getProductsPromotionalDetails(rb, product.getLong("PRODUCT_ID")));
                  json = JSONUtil.mergeJSON(product, json, true);
               }

               if (!json.optString("PROMOTIONAL_CATEGORY_NAME").equalsIgnoreCase("FEATURED_PRODUCTS")
                  && !json.optString("PROMOTIONAL_CATEGORY_NAME").equalsIgnoreCase("RELATED_PRODUCTS")) {
                  if (jumpToAllProducts.has(json.optString("PROMOTIONAL_CATEGORY_NAME"))) {
                     jumpToAllProducts.accumulate(json.optString("PROMOTIONAL_CATEGORY_NAME"), json);
                  } else {
                     jumpToAllProducts.put(json.optString("PROMOTIONAL_CATEGORY_NAME"), new JSONArray().put(json));
                  }
               } else if (TechnicianUtil.isProductDelegated(userId, json.optLong("PRODUCT_ID"))) {
                  jumpToProducts.accumulate(json.optString("PROMOTIONAL_CATEGORY_NAME"), json);
               }
            }
         }

         jumpToProducts.put("ALL_PRODUCTS", jumpToAllProducts);
      } catch (Exception var11) {
         out.log(Level.FINE, " ", var11.getMessage());
      }

      return jumpToProducts;
   }

   public static JSONObject getJumpToBottomPanePromotions() {
      JSONObject products = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSJumpToPromotionCategories", "PROMOTIONAL_CATEGORY_NAME"), "BOTTOM_PANE_PROMOTIONAL_PRODUCTS", 0);
         DataObject dO = DBUtilHandler.sortRows(
            Arrays.asList("ADSJumpToPromotion", "ADSJumpToPromotionCategories"), criteria, "ADSJumpToPromotion", "PROMOTIONAL_PRIORITY_ID", true
         );
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSJumpToPromotion");

            while (it.hasNext()) {
               new JSONObject();
               Row row = (Row)it.next();
               JSONObject productDetails = new JSONObject();

               for (String col : row.getColumns()) {
                  productDetails.put(col, row.get(col));
               }

               products.put(productDetails.getString("PROMOTIONAL_PRODUCT_NAME"), productDetails);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return products;
   }

   public static void setJumpToBottomPanePromotions(JSONArray bottomPaneProducts) {
      setJumpToBottomPanePromotions(bottomPaneProducts, null);
   }

   public static void setJumpToBottomPanePromotions(JSONArray bottomPaneProducts, HttpServletRequest request) {
      try {
         JSONObject jumpToBottomPaneProducts = getJumpToBottomPanePromotions();
         ADSResourceBundle rb;
         if (request != null) {
            rb = I18N.getInstance().getBundle(request);
         } else {
            rb = I18N.getInstance().getBundle();
         }

         if (bottomPaneProducts.length() < 1) {
            Iterator<String> it = jumpToBottomPaneProducts.keys();

            while (it.hasNext()) {
               String productName = it.next();
               JSONObject json = jumpToBottomPaneProducts.getJSONObject(productName);
               json.put("IS_CUSTOM_APP", "true");
               json.put("ON_CLICK_ACTION", "OPEN_URL");
               json.put("DISPLAY_NAME", rb.getString(json.optString("PROMOTIONAL_DISPLAY_NAME")));
               json.put("ICON_STYLE", json.optString("PROMOTIONAL_ICON_STYLE"));
               json.put("URL", rb.getString(json.optString("PROMOTIONAL_LEARN_MORE_LINK")));
               bottomPaneProducts.put(json);
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", var7.getMessage());
      }
   }

   public static void getJumpToKeys(JSONObject integratedProducts, HttpServletRequest request) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject jumpToKeys = new JSONObject();
         jumpToKeys.put("ads.jumpto.try_now", rb.getString("ads.jumpto.try_now"));
         JSONArray featuredProducts = integratedProducts.getJSONArray("FEATURED_PRODUCTS");

         for (int i = 0; i < featuredProducts.length(); i++) {
            JSONObject product = featuredProducts.getJSONObject(i);
            jumpToKeys.put(product.getString("PROMOTIONAL_DESCRIPTION"), rb.getString(product.getString("PROMOTIONAL_DESCRIPTION")));
         }

         integratedProducts.put("JUMPTO_I18N_KEYS", jumpToKeys);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static JSONObject getJumpToProducts(HttpServletRequest request) {
      return getJumpToProducts(request, JSONUtil.sortJSONArray(getProductSettingsWPC(request)));
   }

   public static JSONObject getJumpToProducts(HttpServletRequest request, JSONArray integratedProductsArray) {
      JSONObject integratedProducts = new JSONObject();

      try {
         integratedProducts = categorizeJumpToProducts(integratedProductsArray);
         JSONArray customProducts = integratedProducts.getJSONArray("CUSTOM_PRODUCTS");
         JSONObject primaryProducts = integratedProducts.getJSONObject("PRIMARY_PRODUCTS");
         integratedProducts = setJumpToCategory(primaryProducts, request);
         getJumpToKeys(integratedProducts, request);
         integratedProducts.put("CUSTOM_PRODUCTS", CommonUtil.isParentProduct() ? customProducts : new JSONArray());
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return integratedProducts;
   }

   public static String getJumpToPromotionalParam(Long productId, String paramName) {
      String productName = CommonUtil.getProductName(productId);
      return getJumpToPromotionalParam(productName, paramName);
   }

   public static String getJumpToPromotionalParam(String productName, String paramName) {
      String paramValue = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSJumpToPromotion", "PROMOTIONAL_PRODUCT_NAME"), productName, 0);
         paramValue = (String)DBUtil.getColumnValue("ADSJumpToPromotion", paramName, criteria);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return paramValue;
   }

   public static boolean isWildCardCertificate(ArrayList<String> certHostNames) {
      boolean isWildCardCertificate = false;

      for (String s : certHostNames) {
         if (s.startsWith("*.")) {
            isWildCardCertificate = true;
            break;
         }
      }

      return isWildCardCertificate;
   }

   public static String getWebAuthnAPIAllowedProductOrigins(HttpServletRequest request) {
      String origins = "";
      String SEPARATOR = " ";
      List<Long> webauthnAPIAllowedProducts = new ArrayList<>();

      try {
         JSONObject featuredProducts = FeatureUtil.getFeatures("ALLOW_WEBAUTHN_API_ON_APPS_IFRAME");
         Iterator<String> iterator = featuredProducts.keys();

         while (iterator.hasNext()) {
            String key = iterator.next();
            JSONObject product = featuredProducts.getJSONObject(key);
            if (product.optBoolean("IS_ENABLED", true)) {
               webauthnAPIAllowedProducts.add(product.optLong("PRODUCT_ID"));
            }
         }

         if (!webauthnAPIAllowedProducts.isEmpty()) {
            JSONObject productDetails = getProductSettingsWPC(request, false);
            iterator = productDetails.keys();

            while (iterator.hasNext()) {
               String key = iterator.next();
               JSONObject product = productDetails.getJSONObject(key);
               if (webauthnAPIAllowedProducts.contains(product.optLong("PRODUCT_ID")) && product.has("URL")) {
                  origins = origins + SEPARATOR + product.getString("URL").toLowerCase();
               }
            }
         }
      } catch (Exception var9) {
         out.log(Level.INFO, " ", (Throwable)var9);
      }

      return origins.isEmpty() ? "none" : origins.substring(1);
   }
}
