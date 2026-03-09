package com.manageengine.ads.fw.common.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.product.ProductAdapter;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.Constructor;
import java.security.Provider;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.xml.parsers.DocumentBuilder;
import org.json.JSONObject;
import ua_parser.Client;
import ua_parser.Parser;

public class CommonUtil {
   private static final Logger LOGGER = Logger.getLogger(CommonUtil.class.getName());
   private static Long productId = null;
   private static Properties productDetails = null;
   private static JSONObject productParams = null;
   private static JSONObject productInfos = null;
   private static ProductAdapter productAdapter = null;
   private static String dataCenter = null;
   public static final String TEMP_FILE_PREFIX = "meonefw_upload_";
   public static final String TEMP_FILE_EXTENSION = ".tmp";
   public static final String TEMP_FILE_REQUEST_ATTRIBUTE = "TEMP_FILES";
   private static Boolean isMSSP = null;
   private static Boolean isFIPSMode = null;

   public static String getDataCenter() {
      if (dataCenter == null) {
         dataCenter = ObjectFactory.getServiceProperty("product.data_center", "");
      }

      return dataCenter;
   }

   public static Long getProductId() {
      productId = getProductId(getProductName());
      return productId;
   }

   public static String getProductName() {
      Properties productDetails = getProductDetails();
      return productDetails.getProperty("product.name");
   }

   public static String getProductName(Long productId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
         DataObject dO = getPersistence().get("ADSProducts", c);
         if (!dO.isEmpty()) {
            return (String)dO.getRow("ADSProducts").get("PRODUCT_NAME");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting product name", (Throwable)var3);
      }

      return null;
   }

   public static String getProductDisplayName(Long productId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
         DataObject dO = getPersistence().get("ADSProducts", c);
         if (!dO.isEmpty()) {
            return (String)dO.getRow("ADSProducts").get("DISPLAY_NAME");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting product display name", (Throwable)var3);
      }

      return null;
   }

   public static String getProductTagName(Long productId) {
      return getProductTagName(productId, false);
   }

   public static String getProductTagName(Long productId, boolean isCachedPersistence) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
         DataObject dO = null;
         if (isCachedPersistence) {
            dO = getCachedPersistence().get("ADSProducts", c);
         } else {
            dO = getPersistence().get("ADSProducts", c);
         }

         if (!dO.isEmpty()) {
            return (String)dO.getRow("ADSProducts").get("TAG_NAME");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while getting product tag name", (Throwable)var4);
      }

      return null;
   }

   public static Properties getProductDetails() {
      return getProductDetails(false);
   }

   public static Properties getProductDetails(boolean reloadFile) {
      if (productDetails == null || reloadFile) {
         synchronized (CommonUtil.class) {
            if (productDetails == null || reloadFile) {
               FileInputStream productConf = null;

               try {
                  String fileHome = System.getProperty("server.home") + File.separator + "conf";
                  File productFile = new File(fileHome + File.separator + "product.conf");
                  if (productFile.exists()) {
                     productConf = new FileInputStream(productFile);
                     productDetails = new Properties();
                     productDetails.load(productConf);
                  }
               } catch (Exception var15) {
                  LOGGER.log(Level.SEVERE, "Exception occurred while getting product details ", (Throwable)var15);
               } finally {
                  if (productConf != null) {
                     try {
                        productConf.close();
                     } catch (Exception var14) {
                        LOGGER.log(Level.SEVERE, "Exception while closing stream object", (Throwable)var14);
                     }
                  }
               }
            }
         }
      }

      return productDetails;
   }

   public static Long getProductId(String productName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         DataObject dO = DBHandler.getPersistenceObject().get("ADSProducts", c);
         if (!dO.isEmpty()) {
            return (Long)dO.getRow("ADSProducts").get("PRODUCT_ID");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting product id", (Throwable)var3);
      }

      return null;
   }

   public static Long getProductIdByTagName(String tagName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "TAG_NAME"), tagName, 0);
         DataObject dO = getCachedPersistence().get("ADSProducts", c);
         if (!dO.isEmpty()) {
            return (Long)dO.getRow("ADSProducts").get("PRODUCT_ID");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting product id by name", (Throwable)var4);
      }

      return null;
   }

   public static String getProductParamValue(Long productId, String paramName) {
      return getProductParamValue(productId, paramName, true);
   }

   public static String getProductParamValue(Long productId, String paramName, boolean useCachedPersistence) {
      try {
         JSONObject params = getProductParamValue(productId, useCachedPersistence);
         if (params.has(paramName)) {
            return params.optString(paramName, null);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting product param values", (Throwable)var4);
      }

      return null;
   }

   public static boolean setProductParamValue(String paramName, String paramValue) {
      return setProductParamValue(String.valueOf(getProductId()), paramName, paramValue);
   }

   public static boolean setProductParamValue(String productId, String paramName, String paramValue) {
      try {
         String tableName = "ADSProductParams";
         boolean isNew = false;
         Criteria c = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0, false);
         c = c.and(new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), paramName, 0));
         DataObject dObj = DBHandler.getPersistenceObject().get("ADSProductParams", c);
         Row r = dObj.getRow(tableName);
         if (r == null) {
            r = new Row(tableName);
            r.set("PRODUCT_ID", productId);
            r.set("PARAM_NAME", paramName);
            isNew = true;
         }

         r.set("PARAM_VALUE", paramValue);
         if (isNew) {
            dObj.addRow(r);
         } else {
            dObj.updateRow(r);
         }

         DBHandler.getPersistenceObject().update(dObj);
         productParams = null;
         return true;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while setting product param values", (Throwable)var8);
         return false;
      }
   }

   public static JSONObject getADSProductDetails(String productName) {
      return getADSProductDetails("PRODUCT_NAME", productName);
   }

   public static JSONObject getADSProductDetails(String colName, String colValue) {
      JSONObject productDetails = new JSONObject();
      new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", colName), colValue, 0);
         DataObject dO = DBHandler.getPersistenceObject().get("ADSProducts", c);
         if (!dO.isEmpty()) {
            Row r = dO.getFirstRow("ADSProducts");

            for (String col : r.getColumns()) {
               if (r.get(col) != null) {
                  productDetails.put(col, r.get(col));
               }
            }
         }

         Long productId = productDetails.getLong("PRODUCT_ID");
         JSONUtil.mergeJSON(getADSProductIntegrationDetails(productId), productDetails, false);
      } catch (Exception var10) {
         LOGGER.log(Level.FINE, "Exception occurred while getting ads product details", (Throwable)var10);
      }

      return productDetails;
   }

   private static JSONObject getADSProductIntegrationDetails(Long productId) {
      JSONObject productDetails = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productId, 0);
         DataObject dataObject = DBHandler.getPersistenceObject().get("ADSProductDetails", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSProductDetails");

            for (String column : row.getColumns()) {
               if (row.get(column) != null && !"PASSWORD".equalsIgnoreCase(column)) {
                  productDetails.put(column, row.get(column));
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.FINE, "Exception occurred while getting product integration details", (Throwable)var8);
      }

      return productDetails;
   }

   public static JSONObject getProductParamValue(Long productId) {
      return getProductParamValue(productId, true);
   }

   public static JSONObject getProductParamValue(Long productId, boolean useCachedPersistence) {
      JSONObject params = new JSONObject();

      try {
         productParams = getProductParamValue(useCachedPersistence);
         params = productParams.getJSONObject(String.valueOf(productId));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting product param value by product id", (Throwable)var4);
      }

      return params;
   }

   public static String getProductParamValue(String paramName) {
      return getProductParamValue(paramName, null);
   }

   public static String getProductParamValue(String paramName, String defaultValue) {
      try {
         JSONObject params = getProductParamValue(getProductId());
         if (params.has(paramName)) {
            return params.optString(paramName, defaultValue);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting product params", (Throwable)var3);
      }

      return defaultValue;
   }

   public static JSONObject getProductParamValue() {
      return getProductParamValue(true);
   }

   public static JSONObject getProductParamValue(boolean useCachedPersistence) {
      JSONObject paramsById = new JSONObject();
      JSONObject params = new JSONObject();
      String tableName = "ADSProductParams";

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
         query.addSelectColumn(Column.getColumn(null, "*"));
         SortColumn sortCol = new SortColumn(Column.getColumn(tableName, "PRODUCT_ID"), true);
         query.addSortColumn(sortCol);
         DataObject dO;
         if (useCachedPersistence) {
            dO = getCachedPersistence().get(query);
         } else {
            dO = getPersistence().get(query);
         }

         if (!dO.isEmpty()) {
            Long compareId = 0L;
            Iterator it = dO.getRows(tableName);

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long productId = (Long)row.get("PRODUCT_ID");
               compareId = compareId != 0L ? compareId : productId;
               if (!productId.equals(compareId)) {
                  params.put(String.valueOf(compareId), paramsById);
                  paramsById = new JSONObject();
                  compareId = productId;
               }

               paramsById.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
            }

            params.put(String.valueOf(compareId), paramsById);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting product param value", (Throwable)var11);
      }

      return params;
   }

   public static void setResponseText(HttpServletResponse response, String text) {
      setResponseText(response, "text/html;charset=UTF-8", text);
   }

   public static void setResponseJSON(HttpServletResponse response, String text) {
      try {
         response.setContentType("application/json;charset=UTF-8");
         PrintWriter out = response.getWriter();
         out.println(text);
         out.close();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while set response json", (Throwable)var3);
      }
   }

   public static void setResponseText(HttpServletResponse response, String type, Object value) {
      response.setContentType(type);
      PrintWriter PW = null;

      try {
         PW = response.getWriter();
         PW.write(value.toString());
         PW.close();
      } catch (IOException var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while set response as text", (Throwable)var8);
      } finally {
         if (PW != null) {
            PW.close();
         }
      }
   }

   public static Persistence getPersistence(boolean... flags) {
      return DBHandler.getPersistenceObject(flags);
   }

   public static ReadOnlyPersistence getCachedPersistence() {
      return DBHandler.getCachedReadPersistence();
   }

   public static Persistence getPersistenceLite() {
      return DBHandler.getPersistenceLiteObject();
   }

   public static ReadOnlyPersistence getCachedPersistence(String... params) {
      return DBHandler.getCachedReadPersistence(params);
   }

   public static Persistence getPersistenceLite(String... params) {
      return DBHandler.getPersistenceLiteObject(params);
   }

   public static String getApplicationDomainName() {
      Properties productDetails = getProductDetails();
      return productDetails.getProperty("product.auth.domain.name");
   }

   public static Boolean isDemo() {
      try {
         if (productAdapter == null) {
            productAdapter = ObjectFactory.getInstance().getProductAdapter();
         }

         return productAdapter.isDemo();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception in isDemo check", (Throwable)var1);
         return false;
      }
   }

   public static boolean isSameProduct(Long productId) {
      return productId.equals(getProductId());
   }

   public static boolean isRequestFromReverseProxy(HttpServletRequest request) {
      return request.getHeader("ReverseProxy") != null;
   }

   public static String millisecondsToDate(long ms, String dateFormat, TimeZone timeZone) {
      Date date = new Date(ms);
      DateFormat formatter = new SimpleDateFormat(dateFormat);
      formatter.setTimeZone(timeZone);
      return formatter.format(date);
   }

   public static boolean isValidDomainName(String domainName) {
      boolean matcher = false;
      if (domainName != null) {
         domainName = domainName.toLowerCase();
         if (domainName.indexOf(" ") == -1) {
            Pattern p = Pattern.compile("^((?!-)[A-Za-z0-9-]{1,63}(?<!-)\\.)+[A-Za-z]{2,6}$");
            Matcher m = p.matcher(domainName);
            matcher = m.matches();
         }
      }

      return matcher;
   }

   public static boolean isValidSubDomainName(String text) {
      Pattern pattern = Pattern.compile("^[a-z0-9-]+[a-z0-9]$");
      Matcher matcher = pattern.matcher(text);
      return matcher.find();
   }

   public static boolean isLoopbackAddress(String ip) {
      return ip != null && (ip.startsWith("127") || ip.equals("::1"));
   }

   public static void closeSilently(AutoCloseable... closeables) {
      if (closeables != null && closeables.length > 0) {
         for (AutoCloseable autoCloseable : closeables) {
            try {
               autoCloseable.close();
            } catch (Exception var6) {
               LOGGER.log(Level.SEVERE, "Exception while closing closeable in CommonUtil.closeSilently --: ", (Throwable)var6);
            }
         }
      }
   }

   public static String getMappedValueFromMappingKey(String key) {
      try {
         Criteria keyCriteria = new Criteria(Column.getColumn("ADSKeyMapper", "UNIQUE_NAME"), key, 0);
         DataObject dataObject = getPersistenceLite().get("ADSKeyMapper", keyCriteria);
         if (!dataObject.isEmpty()) {
            Row mappedKeyRow = dataObject.getFirstRow("ADSKeyMapper");
            String criteriaTable = (String)mappedKeyRow.get("CRITERIA_TABLE");
            String criteriaColumn = (String)mappedKeyRow.get("CRITERIA_COLUMN");
            String criteriaValue = (String)mappedKeyRow.get("CRITERIA_VALUE");
            String requiredColumn = (String)mappedKeyRow.get("REQUIRED_COLUMN");
            Criteria criteria = new Criteria(Column.getColumn(criteriaTable, criteriaColumn), criteriaValue, 0);
            DataObject criteriaDataObject = getPersistenceLite().get(criteriaTable, criteria);
            Row requiredRow = criteriaDataObject.getFirstRow(criteriaTable);
            return String.valueOf(requiredRow.get(requiredColumn));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception while getting value from ADSKeyMapper", (Throwable)var12);
      }

      return null;
   }

   public static JSONObject getClientDetails(HttpServletRequest request) {
      JSONObject clientDetails = new JSONObject();

      try {
         String userAgentStr = request.getHeader("User-Agent");
         clientDetails = getClientDetails(userAgentStr);
         clientDetails.put("CLIENT_IP", getClientIp(request));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting client details", (Throwable)var3);
      }

      return clientDetails;
   }

   public static JSONObject getClientDetails(String userAgentString) {
      JSONObject clientDetails = new JSONObject();

      try {
         Parser parser = new Parser();
         Client clientInfo = parser.parse(userAgentString);
         String clientOs = clientInfo.os.family;
         if (clientInfo.os.major != null && !"".equals(clientInfo.os.major)) {
            clientOs = clientOs + "-" + clientInfo.os.major + (clientInfo.os.minor != null ? "." + clientInfo.os.minor : "");
         }

         String clientBrowser = clientInfo.userAgent.family;
         if (clientInfo.userAgent.major != null && !"".equals(clientInfo.userAgent.major)) {
            clientBrowser = clientBrowser + "-" + clientInfo.userAgent.major + (clientInfo.userAgent.minor != null ? "." + clientInfo.userAgent.minor : "");
         }

         String clientDevice = clientInfo.device.family;
         clientDetails.put("CLIENT_OS", clientOs);
         clientDetails.put("CLIENT_BROWSER", clientBrowser);
         clientDetails.put("CLIENT_DEVICE", clientDevice);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting client details", (Throwable)var7);
      }

      return clientDetails;
   }

   public static String getClientIp(HttpServletRequest request) {
      String xForwardedForHeader = request.getHeader("X-Forwarded-For");
      return xForwardedForHeader == null ? request.getRemoteAddr() : new StringTokenizer(xForwardedForHeader, ",").nextToken().trim();
   }

   public static String getTempDir() {
      String tempDirPath = System.getProperty("java.io.tmpdir");
      File tempFile = new File(tempDirPath);
      if (!tempFile.exists()) {
         tempFile.mkdirs();
      }

      return tempDirPath;
   }

   public static synchronized String getTempFileName() {
      return "meonefw_upload_" + System.currentTimeMillis() + ".tmp";
   }

   public static DocumentBuilder getSecurityDocumentBuilder() {
      DocumentBuilder documentbuilderObj = null;
      Properties xmlSafeProps = new Properties();
      xmlSafeProps.setProperty("http://apache.org/xml/features/disallow-doctype-decl", String.valueOf(true));
      xmlSafeProps.setProperty("http://xml.org/sax/features/external-general-entities", String.valueOf(false));
      xmlSafeProps.setProperty("http://xml.org/sax/features/external-parameter-entities", String.valueOf(false));
      xmlSafeProps.setProperty("http://apache.org/xml/features/nonvalidating/load-external-dtd", String.valueOf(false));
      xmlSafeProps.setProperty("http://apache.org/xml/features/xinclude", String.valueOf(false));
      xmlSafeProps.setProperty("http://apache.org/xml/features/dom/create-entity-ref-nodes", String.valueOf(false));
      xmlSafeProps.setProperty("http://xml.org/sax/features/namespaces", String.valueOf(true));
      xmlSafeProps.setProperty("http://apache.org/xml/features/include-comments", String.valueOf(false));
      return SecurityUtil.getDocumentBuilder(false, false, xmlSafeProps);
   }

   public static String getTitleCaseText(String s, String delimitors) {
      StringBuilder sb = new StringBuilder();
      boolean capNext = true;

      for (char c : s.toCharArray()) {
         c = capNext ? Character.toUpperCase(c) : Character.toLowerCase(c);
         sb.append(c);
         capNext = delimitors.indexOf(c) >= 0;
      }

      return sb.toString();
   }

   public static boolean isMSSP() {
      if (isMSSP == null) {
         Properties productDetails = getProductDetails();
         isMSSP = productDetails.containsKey("product.type") ? productDetails.getProperty("product.type").equalsIgnoreCase("MSSP") : false;
      }

      return isMSSP;
   }

   public static boolean isFIPSModeEnabled() {
      if (isFIPSMode == null) {
         try {
            isFIPSMode = Boolean.parseBoolean(PersistenceInitializer.getConfigurationValue("fips.file.changes.configured"));
         } catch (Exception var1) {
            LOGGER.log(Level.INFO, "Exception while Getting FIPS Mode status", (Throwable)var1);
         }
      }

      return isFIPSMode;
   }

   public static void setFIPSModeStatus(boolean isFIPSModeEnabled) {
      isFIPSMode = isFIPSModeEnabled;
   }

   public static Provider getBouncyCastleProvider(boolean isFIPSMode) {
      try {
         Class<?> caller = null;
         if (isFIPSMode) {
            caller = Class.forName("org.bouncycastle.jcajce.provider.BouncyCastleFipsProvider");
         } else {
            caller = Class.forName("org.bouncycastle.jce.provider.BouncyCastleProvider");
         }

         Constructor constructor = caller.getConstructor();
         return (Provider)constructor.newInstance();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         throw new RuntimeException(var3);
      }
   }
}
