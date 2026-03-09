package com.manageengine.ads.fw.db.changedb;

import com.adventnet.db.adapter.mssql.MssqlDBAdapter;
import com.adventnet.db.adapter.postgres.PostgresDBAdapter;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.db.backup.AutoBackupHandler;
import com.manageengine.ads.fw.db.backup.BackUpRestoreHandler;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.db.changedb.password.ChangeDBPasswordProvider;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.onpremise.wrapper.WrapperHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.MickeyLiteUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.startup.util.RegistryUtil;
import com.zoho.net.handshake.HandShakeUtil;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.ConnectException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.PortUnreachableException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Vector;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.SSLHandshakeException;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChangeDBHandler extends ChangeDBConstants {
   private static Logger out = Logger.getLogger(ChangeDBHandler.class.getName());
   private static ADSResourceBundle rb = null;
   static final String HEXES = "0123456789ABCDEF";
   private static JSONObject bundledDBSettings;
   private static boolean isWindows = CommonUtil.isWindows();
   private static ChangeDBImpl changeDBProductHandler = null;
   private static Object standAlonePersObj = null;

   public static JSONArray getChangeDBProducts() {
      JSONArray changeDBProducts = new JSONArray();

      try {
         List tablesList = new ArrayList();
         tablesList.add("ADSChangeDBProducts");
         tablesList.add("ADSProducts");
         DataObject changeDBProductsDO = CommonUtil.getPersistence().get(tablesList, (Criteria)null);
         changeDBProductsDO.sortRows("ADSProducts", new SortColumn[]{new SortColumn(new Column("ADSProducts", "PRIORITY_ID"), true)});
         if (!changeDBProductsDO.isEmpty()) {
            Iterator it = changeDBProductsDO.getRows("ADSChangeDBProducts");
            int arrayPosition = 1;

            while (it.hasNext()) {
               JSONObject currentProduct = new JSONObject();
               Row changeDBRow = (Row)it.next();
               Row productRow = changeDBProductsDO.getRow(
                  "ADSProducts", new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), changeDBRow.get("PRODUCT_ID"), 0)
               );
               currentProduct.put("PRODUCT_ID", (Long)productRow.get("PRODUCT_ID"));
               currentProduct.put("PRODUCT_NAME", (String)productRow.get("PRODUCT_NAME"));
               currentProduct.put("DISPLAY_NAME", (String)productRow.get("DISPLAY_NAME"));
               currentProduct.put("TAG_NAME", (String)productRow.get("TAG_NAME"));
               currentProduct.put("DATABASE_NAME", (String)changeDBRow.get("DATABASE_NAME"));
               currentProduct.put("IS_ENABLED", (Boolean)changeDBRow.get("IS_ENABLED"));
               currentProduct.put("IS_INTEGRATED", false);
               if ((Long)productRow.get("PRODUCT_ID") == CommonUtil.getProductId()) {
                  changeDBProducts.put(0, currentProduct);
               } else {
                  changeDBProducts.put(arrayPosition, currentProduct);
                  arrayPosition++;
               }
            }
         }
      } catch (Exception var8) {
         out.log(Level.SEVERE, " Exception while getting ChangeDBProducts :: " + var8.getMessage());
      }

      return changeDBProducts;
   }

   public static int getProductIndex(JSONArray productList, String productDisplayName) {
      int index = -1;

      try {
         for (int i = 0; i < productList.length(); i++) {
            JSONObject currentProduct = productList.getJSONObject(i);
            String cProductDispName = currentProduct.optString("DISPLAY_NAME", null);
            if (cProductDispName.equalsIgnoreCase(productDisplayName)) {
               index = i;
               break;
            }
         }
      } catch (Exception var6) {
         index = -1;
         out.log(Level.SEVERE, " Exception during find :: " + var6.getMessage());
      }

      return index;
   }

   public static JSONObject getProductDetails(JSONArray productList, String productDisplayName) {
      JSONObject productDetails = null;

      try {
         for (int i = 0; i < productList.length(); i++) {
            JSONObject currentProduct = productList.getJSONObject(i);
            String cProductDisplayName = currentProduct.optString("DISPLAY_NAME", null);
            if (cProductDisplayName.equalsIgnoreCase(productDisplayName)) {
               productDetails = currentProduct;
               break;
            }
         }
      } catch (Exception var6) {
         out.log(Level.SEVERE, " Exception in findProduct :: " + var6.getMessage());
      }

      return productDetails;
   }

   public static String getEncryptedPassword(String password) {
      String encryptedPassword = password;

      try {
         String filePath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "DefaultDBProps.properties";
         Properties defaultDBProps = ChangeDBServer.getProperties(filePath);
         String adsPasswordProviderName = defaultDBProps.getProperty("ads_passwordprovider");
         adsPasswordProviderName = adsPasswordProviderName != null && !adsPasswordProviderName.trim().equals("")
            ? adsPasswordProviderName
            : "com.manageengine.ads.fw.db.changedb.password.ADSChangeDBPasswordProvider";
         if (adsPasswordProviderName != null) {
            Class classToInvoke = Class.forName(adsPasswordProviderName);
            ChangeDBPasswordProvider adsPasswordProvider = (ChangeDBPasswordProvider)classToInvoke.newInstance();
            encryptedPassword = adsPasswordProvider.getEncryptedPassword(password);
         }
      } catch (Exception var7) {
         out.log(Level.SEVERE, " Exception in getEncryptedPassword :: ", (Throwable)var7);
      }

      return encryptedPassword;
   }

   public static String getDecryptedPassword(String password) {
      String decryptedPassword = password;

      try {
         String filePath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "DefaultDBProps.properties";
         Properties defaultDBProps = ChangeDBServer.getProperties(filePath);
         String adsPasswordProviderName = defaultDBProps.getProperty("ads_passwordprovider");
         adsPasswordProviderName = adsPasswordProviderName != null && !adsPasswordProviderName.trim().equals("")
            ? adsPasswordProviderName
            : "com.manageengine.ads.fw.db.changedb.password.ADSChangeDBPasswordProvider";
         if (adsPasswordProviderName != null) {
            Class classToInvoke = Class.forName(adsPasswordProviderName);
            ChangeDBPasswordProvider adsPasswordProvider = (ChangeDBPasswordProvider)classToInvoke.newInstance();
            decryptedPassword = adsPasswordProvider.getDecryptedPassword(password);
         }
      } catch (Exception var7) {
         out.log(Level.SEVERE, " Exception in getDecryptedPassword :: ", (Throwable)var7);
      }

      return decryptedPassword;
   }

   public static boolean isProductIntegrated(Long productId, String dbName) {
      boolean isIntegrated = false;

      try {
         isIntegrated = CommonUtil.isProductIntegrated(productId);
         if (isIntegrated) {
            JSONObject prodProp = getProductProperties(productId, dbName);
            prodProp.put("API_URL", "/RestAPI/ChangeDBAPI");
            out.info("prodProp : " + prodProp);
            isIntegrated = checkChangeDBAPI(prodProp);
         }
      } catch (Exception var4) {
         if (var4.getMessage().contains("API NOT FOUND")) {
            isIntegrated = false;
         }

         out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return isIntegrated;
   }

   public static JSONObject getProductProperties(Long productId, String dbName) {
      JSONObject returnObj = new JSONObject();

      try {
         returnObj = JumpToHandler.getProductSettings(CommonUtil.getProductName(productId.toString()));
         if (returnObj.length() != 0) {
            return returnObj.getJSONObject((String)returnObj.keys().next());
         }

         XMLHandler xml = new XMLHandler("server.xml");
         JSONObject json = xml.getConnectionSettings();
         if (((String)json.get("SSL")).equalsIgnoreCase("FALSE")) {
            returnObj.put("PROTOCOL", "HTTP");
            returnObj.put("PORT", json.get("HTTP"));
         } else {
            returnObj.put("PROTOCOL", "HTTPS");
            returnObj.put("PORT", json.get("HTTPS"));
         }

         returnObj.put("HOST", "localhost");
         String context = CommonUtil.getContextPath();
         if (context != null && !context.equals("")) {
            returnObj.put("CONTEXT", context);
         }
      } catch (Exception var6) {
         out.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return returnObj;
   }

   public static boolean checkChangeDBAPI(JSONObject productProp) throws Exception {
      StringBuilder url = null;
      InputStream ins = null;
      BufferedReader br = null;

      try {
         Properties param = new Properties();
         param.put("operation", "changeDB");
         url = CommonUtil.constructURL(productProp);
         out.info("test connection url : " + url.toString());
         RestAPI restAPI = new RestAPI();
         new Properties();
         restAPI.execute((Long)productProp.get("PRODUCT_ID"), "CHANGE_DB", param);
         out.log(Level.INFO, "response text : " + restAPI.getResponseText());
      } catch (SSLHandshakeException var19) {
         throw new Exception("Communication Failure. Failed to establish SSL handshake with the component's server.");
      } catch (MalformedURLException var20) {
         throw new Exception("The given details is not parseable.");
      } catch (FileNotFoundException var21) {
         throw new Exception("Error in context entry.");
      } catch (ConnectException var22) {
         throw new Exception("Component is down. Make sure the component is up and running.");
      } catch (UnknownHostException var23) {
         throw new Exception("Failed to connect to component. Please check the component configuration in AD360.");
      } catch (Exception var24) {
         if (var24.getMessage() != null && var24.getMessage().contains("HTTPS hostname wrong")) {
            out.log(Level.SEVERE, var24.getMessage(), (Throwable)var24);
            throw new Exception("Communication Failure. Failed to establish SSL handshake with the component's server.");
         }

         if (var24.getMessage() == null || !var24.getMessage().contains("00000006") && !var24.getMessage().contains("400")) {
            throw var24;
         }

         throw new Exception("API NOT FOUND");
      } finally {
         try {
            if (ins != null) {
               ins.close();
            }

            if (br != null) {
               br.close();
            }
         } catch (Exception var18) {
            out.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
         }
      }

      return true;
   }

   public static boolean isNamedInstance(String serverName, boolean isWinAuthType, String instanceName, String userName, String password) {
      boolean isNamedInstance = false;
      String dbUrl = null;
      Connection conn = null;
      Statement stmt = null;
      ResultSet resultSet = null;

      try {
         HashMap<String, Object> dbSettings = new HashMap<>();
         dbSettings.put("serverName", serverName);
         dbSettings.put("instanceName", instanceName);
         dbSettings.put("isWinAuth", isWinAuthType);
         dbUrl = ChangeDBServer.getMssqlConnectionUrl(dbSettings);
         String sqlDriver = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
         if (MickeyLiteUtil.getAvailableClass(Arrays.asList("com.microsoft.sqlserver.jdbc.SQLServerDriver")) != null) {
            Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
         } else {
            out.log(Level.INFO, "com.microsoft.sqlserver.jdbc.SQLServerDriver not found hence using net.sourceforge.jtds.jdbc.Driver");
            Class.forName("net.sourceforge.jtds.jdbc.Driver");
         }

         String instanceQuery = "SELECT @@SERVERNAME AS INSTANCE";
         if (isWinAuthType) {
            conn = DriverManager.getConnection(dbUrl);
         } else {
            conn = DriverManager.getConnection(dbUrl, userName, password);
         }

         stmt = conn.createStatement();
         resultSet = stmt.executeQuery(instanceQuery);
         String name = "";
         if (resultSet.next()) {
            name = resultSet.getString(1);
         }

         if (!serverName.equalsIgnoreCase(name)) {
            isNamedInstance = true;
         }
      } catch (Exception var30) {
         out.log(Level.SEVERE, var30.getMessage(), (Throwable)var30);
      } finally {
         try {
            if (resultSet != null) {
               resultSet.close();
            }
         } catch (Exception var29) {
            out.log(Level.SEVERE, var29.getMessage(), (Throwable)var29);
         }

         try {
            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var28) {
            out.log(Level.SEVERE, var28.getMessage(), (Throwable)var28);
         }

         try {
            if (conn != null && !conn.isClosed()) {
               conn.close();
            }
         } catch (Exception var27) {
            out.log(Level.SEVERE, var27.getMessage(), (Throwable)var27);
         }
      }

      return isNamedInstance;
   }

   public static String getInstanceName(String instanceDetails) {
      String instanceName = "";

      try {
         if (instanceDetails != null) {
            String[] instanceDetailsArray = instanceDetails.split("\\;");
            if (instanceDetailsArray.length > 1) {
               instanceName = instanceDetailsArray[1];
            }
         }
      } catch (Exception var3) {
         out.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return instanceName;
   }

   public static String getHex(byte[] raw) {
      if (raw == null) {
         return null;
      } else {
         StringBuilder hex = new StringBuilder(2 * raw.length);

         for (byte b : raw) {
            hex.append("0123456789ABCDEF".charAt((b & 240) >> 4)).append("0123456789ABCDEF".charAt(b & 15));
         }

         return hex.toString();
      }
   }

   public static String readBinaryFile(String path) {
      File binaryFile = null;
      String fileContent = null;
      DataInputStream dataIs = null;

      try {
         binaryFile = new File(path);
         byte[] b = new byte[(int)binaryFile.length()];
         dataIs = new DataInputStream(new FileInputStream(binaryFile));
         dataIs.readFully(b);
         fileContent = getHex(b);
         fileContent = URLEncoder.encode(fileContent, "UTF-8");
      } catch (Exception var13) {
         out.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
      } finally {
         try {
            if (dataIs != null) {
               dataIs.close();
            }
         } catch (Exception var12) {
            out.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
         }
      }

      return fileContent;
   }

   public static void writeBinaryFile(String fileName, String fileContent, String relativePath) {
      FileOutputStream outStream = null;
      ByteArrayInputStream binaryStream = null;
      BufferedInputStream bufferStream = null;
      String productHome = null;

      try {
         productHome = System.getProperty("SERVER_HOME");
         if (productHome == null) {
            productHome = System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
         }

         fileContent = fileContent.replaceAll("\\+", "%2B");
         fileContent = fileContent.replaceAll("%(?![0-9a-fA-F]{2})", "%25");
         fileContent = URLDecoder.decode(fileContent, "UTF-8");
         byte[] b = hexStringToByteArray(fileContent);
         binaryStream = new ByteArrayInputStream(b);
         bufferStream = new BufferedInputStream(binaryStream);
         File file = new File(productHome + File.separator + relativePath + File.separator + fileName);
         if (file.exists()) {
            file.delete();
            file.createNewFile();
         }

         outStream = new FileOutputStream(file);
         int c = 0;

         while ((c = bufferStream.read()) != -1) {
            outStream.write(c);
         }
      } catch (Exception var18) {
         out.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
      } finally {
         try {
            if (binaryStream != null && outStream != null && bufferStream != null) {
               binaryStream.close();
               outStream.close();
               bufferStream.close();
            }
         } catch (Exception var17) {
            out.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
         }
      }
   }

   public static String constructClassPath(String productHome, List<String> referencedFiles) {
      StringBuilder result = new StringBuilder();

      for (String file : referencedFiles) {
         result.append(productHome);
         if (isWindows) {
            result.append(file);
            result.append(";");
         } else {
            result.append(file.replaceAll("\\\\", File.separator));
            result.append(":");
         }
      }

      return result.toString();
   }

   public static byte[] hexStringToByteArray(String s) {
      int len = s.length();
      byte[] data = new byte[len / 2];

      for (int i = 0; i < len; i += 2) {
         data[i / 2] = (byte)((Character.digit(s.charAt(i), 16) << 4) + Character.digit(s.charAt(i + 1), 16));
      }

      return data;
   }

   public static Properties checkBCPFiles(JSONArray idList) {
      Properties result = new Properties();

      try {
         long productID = 0L;
         String status = "";
         result.put("STATUS", true);
         result.put("STATUS_MESSAGE", status);

         for (int i = 0; i < idList.length(); i++) {
            productID = idList.getLong(i);
            RestAPI restAPI = new RestAPI();
            Properties prop = new Properties();
            prop.put("operation", "checkBCP");
            if (CommonUtil.getProductId() != productID) {
               try {
                  restAPI.execute(productID, "CHECK_BCP", prop);
                  status = restAPI.getResponseText();
               } catch (ConnectException var9) {
                  result = checkBCPOffline(productID);
                  continue;
               }
            } else {
               status = checkBCPFiles();
            }

            if (!status.toLowerCase().contains("bcp ok")) {
               result.put("STATUS", false);
               result.put("STATUS_MESSAGE", status);
            }
         }
      } catch (Exception var10) {
         out.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      return result;
   }

   public static JSONObject getDBSettings() {
      JSONObject dbSettings = new JSONObject();

      try {
         dbSettings.put("INTEGRATED_PRODUCTS", getIntegratedProducts());
         dbSettings.put("PRODUCT_TAG_NAME", CommonUtil.getProductTagName());
         JSONObject activeDB = getActiveDB();
         if (((String)activeDB.get("SERVER")).equalsIgnoreCase("mssql")) {
            activeDB.put("INSTANCES", getServerInstances((String)activeDB.get("HOST")));
         }

         dbSettings.put("ACTIVEDB", activeDB);
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }

      return dbSettings;
   }

   public static JSONObject getServerInstances(String hostName) throws Exception {
      JSONObject output = new JSONObject();
      byte[] bytBuffer = new byte[1024];
      DatagramSocket ds = new DatagramSocket();

      label137: {
         JSONObject len;
         try {
            rb = I18N.getInstance().getBundle();
            ds.setSoTimeout(6000);
            InetAddress iadd = InetAddress.getByName(hostName);
            ds.connect(iadd, 1434);
            byte[] msg = new byte[]{2};
            DatagramPacket dp = new DatagramPacket(msg, msg.length);
            ds.send(dp);
            DatagramPacket dpr = new DatagramPacket(bytBuffer, bytBuffer.length);
            ds.receive(dpr);
            break label137;
         } catch (PortUnreachableException var18) {
            String msgx = rb.getString("ads.admin.dbmigration.sql_port_exception_causes") + "\n";
            output.put("eSTATUS", msgx);
            out.log(Level.SEVERE, "Exception in DBMigrationhandler.getServerInstances:" + var18);
            return output;
         } catch (UnknownHostException var19) {
            String msgxx = rb.getString("ads.admin.dbmigration.sql_host_exception");
            out.info(var19.getMessage());
            out.log(Level.SEVERE, "Exception in DBMigrationhandler.getServerInstances:" + var19);
            output.put("eSTATUS", msgxx);
            return output;
         } catch (SocketTimeoutException var20) {
            String msgxxx = rb.getString("ads.admin.dbmigration.sql_timeout_exception") + hostName + ".";
            out.info(var20.getMessage());
            out.log(Level.SEVERE, "Exception in DBMigrationhandler.getServerInstances:" + var20);
            output.put("eSTATUS", msgxxx);
            return output;
         } catch (Exception var21) {
            String msgxxxx = rb.getString("ads.admin.dbmigration.sql_timeout_exception");
            out.log(Level.SEVERE, "Exception in DBMigrationhandler.getServerInstances:" + var21);
            output.put("eSTATUS", msgxxxx);
            len = output;
         } finally {
            if (ds != null) {
               ds.close();
            }
         }

         return len;
      }

      String instances = new String(bytBuffer);
      String[] instance = instances.split(";;");
      int len = instance.length;
      Vector v = new Vector();

      for (int i = 0; i < len; i++) {
         if (!instance[i].trim().equals("")) {
            String[] temp = instance[i].split(";");
            int l = temp.length;
            String val = "";

            for (int j = 0; j < l; j += 2) {
               if (temp[j].indexOf("ServerName") >= 0) {
                  val = val + temp[j + 1].trim();
               } else if (temp[j].indexOf("InstanceName") >= 0) {
                  val = val + ";" + temp[j + 1].trim();
               } else if (temp[j].indexOf("tcp") >= 0) {
                  val = val + ";" + temp[j + 1].trim();
               }
            }

            v.add(val);
         }
      }

      output.put("sSTATUS", new JSONArray(v));
      output.putOpt("vectorObject", v);
      return output;
   }

   public static JSONArray getIntegratedProducts() {
      JSONArray integProducts = new JSONArray();

      try {
         JSONArray changeDBProducts = getChangeDBProducts();

         for (int i = 0; i < changeDBProducts.length(); i++) {
            JSONObject currentProduct = changeDBProducts.getJSONObject(i);
            String productName = currentProduct.optString("PRODUCT_NAME", null);
            if (CommonUtil.getProductName().equalsIgnoreCase(productName)) {
               JSONObject parentProduct = new JSONObject();
               parentProduct.put("NAME", currentProduct.optString("DISPLAY_NAME", null));
               parentProduct.put("ID", currentProduct.getLong("PRODUCT_ID"));
               parentProduct.put("IS_ENABLED", currentProduct.getBoolean("IS_ENABLED"));
               parentProduct.put("DB", currentProduct.optString("DATABASE_NAME", null));
               parentProduct.put("IS_PARENT_PRODUCT", CommonUtil.isParentProduct());
               integProducts.put(parentProduct);
            }
         }

         if (CommonUtil.isParentProduct()) {
            JSONObject feature = FeatureUtil.getFeatures("CENTRALIZED_DB_MIGRATION");

            for (int ix = 0; ix < changeDBProducts.length(); ix++) {
               JSONObject currentProduct = changeDBProducts.getJSONObject(ix);
               String productName = currentProduct.optString("PRODUCT_NAME", null);
               Long productID = currentProduct.getLong("PRODUCT_ID");
               String dbName = currentProduct.optString("DATABASE_NAME", null);
               if (!productName.equalsIgnoreCase(CommonUtil.getProductName()) && feature.has(productID.toString()) && isProductIntegrated(productID, dbName)) {
                  JSONObject product = new JSONObject();
                  product.put("NAME", currentProduct.optString("DISPLAY_NAME", null));
                  product.put("ID", productID);
                  product.put("IS_ENABLED", currentProduct.getBoolean("IS_ENABLED"));
                  product.put("DB", dbName);
                  product.put("IS_PARENT_PRODUCT", false);
                  integProducts.put(product);
               }
            }
         }
      } catch (Exception var9) {
         out.log(Level.SEVERE, " Exception :: ", (Throwable)var9);
      }

      return integProducts;
   }

   public static JSONObject getActiveDB() throws Exception {
      JSONObject output = new JSONObject();

      try {
         HashMap hash = ChangeDBServer.getDBDetails(ChangeDBServer.getActiveDB());
         output.put("SERVER", ChangeDBServer.getActiveDB());

         for (Entry mentry : hash.entrySet()) {
            output.put((String)mentry.getKey(), (String)mentry.getValue());
         }
      } catch (Exception var5) {
         out.log(Level.SEVERE, "Exception in DBMigrationHandler.getActiveDB:" + var5);
      }

      return output;
   }

   public static JSONObject checkBCP(JSONArray products) {
      JSONObject output = new JSONObject();
      String err = "BCP OK";

      try {
         rb = I18N.getInstance().getBundle();
         int flag = 0;
         if (products.length() <= 1) {
            err = checkBCPFiles();
         } else {
            Properties result = checkBCPFiles(products);
            if (!(Boolean)result.get("STATUS")) {
               if (((String)result.get("STATUS_MESSAGE")).toLowerCase().contains("bcp")) {
                  err = "ads.admin.dbmigration.bcp_alert";
               } else {
                  err = "ads.admin.dbmigration.sql_alert";
               }
            }
         }

         if (!"BCP OK".equals(err)) {
            if (err.contains("SQL Server 2005")) {
               err = "ads.admin.dbmigration.sql_alert";
            } else {
               err = "ads.admin.dbmigration.bcp_alert";
            }

            output.put("eSTATUS", err);
         } else {
            output.put("sSTATUS", err);
         }

         return output;
      } catch (Exception var5) {
         out.log(Level.SEVERE, "Exception in DBMigrationHandler.checkBCP:" + var5);
         return null;
      }
   }

   public static boolean versionCheck(String serverType, String host, String port, boolean isWinAuthType, String user, String password) throws Exception {
      String conUrl = ChangeDBServer.getConnectionURL(serverType, host, port, isWinAuthType, null, null);
      Connection conn = null;
      boolean isVersionCompatible = true;

      boolean mssqlDBAdapter;
      try {
         conn = DriverManager.getConnection(conUrl, user, password);
         if (serverType.equals("postgres")) {
            String version = CommonUtil.getDBVersion(conn, serverType);
            version = version.substring(version.indexOf(32) + 1, version.indexOf(32, version.indexOf(32) + 1));
            if (version.indexOf(44) != -1) {
               version = version.substring(0, version.length() - 1);
            }

            out.log(Level.INFO, "Validation PGSQL Version :::: " + version);
            if (BackupDBUtil.compareVersion(version, ObjectFactory.getServiceProperty("ads.changedb.pgsql_max_version", "10.16")) <= 0) {
               PostgresDBAdapter postgresDBAdapter = new PostgresDBAdapter();
               Properties props = PersistenceInitializer.getConfigurationProps("postgres");
               props.put("DSName", "RelationalAPI");
               props.put("SQLGeneratorName", props.getProperty("sqlgenerator", "com.zoho.mickey.db.postgres.PostgresSQLModifier"));
               props.put("url", conUrl);
               props.put("username", user);
               props.put("password", password);
               postgresDBAdapter.initialize(props);
               isVersionCompatible = postgresDBAdapter.validateVersion(conn);
               return isVersionCompatible;
            }

            return false;
         }

         String versionx = CommonUtil.getDBVersion(conn, serverType, true);
         int trimmedVersion = Integer.parseInt(versionx.split("\\.")[0]);
         if (!CommonUtil.isFIPSModeEnabled()
            || trimmedVersion >= Integer.parseInt(ObjectFactory.getServiceProperty("ads.changedb.fips_mssql_min_version", "13"))) {
            MssqlDBAdapter mssqlDBAdapterx = new MssqlDBAdapter();
            Properties props = PersistenceInitializer.getConfigurationProps("mssql");
            props.put("DSName", "RelationalAPI");
            props.put("SQLGeneratorName", props.getProperty("sqlgenerator", "com.adventnet.db.adapter.mssql.MssqlSQLGenerator"));
            mssqlDBAdapterx.initialize(props);
            isVersionCompatible = mssqlDBAdapterx.validateVersion(conn);
            return isVersionCompatible;
         }

         mssqlDBAdapter = false;
      } catch (Exception var16) {
         out.log(Level.SEVERE, "Exception in DBMigrationHandler.versionCheck:" + var16);
         return isVersionCompatible;
      } finally {
         if (conn != null) {
            conn.close();
         }
      }

      return mssqlDBAdapter;
   }

   public static JSONObject testConnection(
      String host, String serverType, String port, boolean isWinAuthType, String user, String password, String instanceDetails, String domainName
   ) throws Exception {
      String instanceName = null;
      JSONObject output = new JSONObject();
      rb = I18N.getInstance().getBundle();

      try {
         if (serverType.equalsIgnoreCase("mssql")) {
            instanceName = getInstanceName(instanceDetails);
         }

         if (!Pattern.matches("^([a-zA-Z-0-9\\.]+)(:[0-9]{2,5})?$", host)) {
            output.put("eSTATUS", rb.getString("ads.admin.dbmigration.sql_host_exception"));
            return output;
         } else {
            String running = ChangeDBServer.isDBServerRunning(serverType, host, port, isWinAuthType, domainName, user, password, instanceName);
            if ("yes".equals(running)) {
               JSONObject sqlValidation = sqlServerValidation(host, user, password, isWinAuthType, instanceName);
               if (sqlValidation.has("eSTATUS")) {
                  return sqlValidation;
               } else {
                  output.put("sSTATUS", rb.getString("ads.admin.dbmigration.db_connection_success"));
                  boolean isCompatible = versionCheck(serverType, host, port, isWinAuthType, user, password);
                  if (!isCompatible) {
                     output.put("eSTATUS", MessageFormat.format(rb.getString("ads.admin.dbmigration.psql_version_exception"), serverType.toUpperCase()));
                     return output;
                  } else {
                     return output;
                  }
               }
            } else {
               output.put("eSTATUS", running);
               return output;
            }
         }
      } catch (Exception var12) {
         out.log(Level.SEVERE, "Exception in DBMigrationAction.testConnection:" + var12);
         output.put("eSTATUS", var12.getMessage());
         return output;
      }
   }

   public static JSONObject preValidate() throws Exception {
      ChangeDBInterface dbMigrationAPI = ADSObjectBuilder.getInstance().getChangeDBImpl();
      return dbMigrationAPI.preValidate();
   }

   public static JSONObject postValidate() throws Exception {
      ChangeDBInterface dbMigrationAPI = ADSObjectBuilder.getInstance().getChangeDBImpl();
      return dbMigrationAPI.postValidate();
   }

   public static JSONObject configurePreCheck(JSONObject settings) throws Exception {
      JSONObject output = new JSONObject();

      try {
         if (settings.has("isEmber") && ((String)settings.get("isEmber")).equalsIgnoreCase("true")) {
            rb = I18N.getInstance().getBundle();
            ChangeDBServer.setADSResourceBundle(rb);
         } else {
            rb = I18N.getSystemInstance().getSystemBundle();
         }

         String host = (String)settings.get("HOST");
         if (!Pattern.matches("^([a-zA-Z-0-9\\.]+)(:[0-9]{2,5})?$", host)) {
            output.put("eSTATUS", rb.getString("ads.admin.dbmigration.sql_host_exception"));
            return output;
         } else {
            String serverType = (String)settings.get("SERVER");
            String port = (String)settings.get("PORT");
            boolean isWinAuthType = Boolean.parseBoolean((String)settings.get("AUTHENTICATION_TYPE"));
            boolean migrateData = Boolean.parseBoolean((String)settings.get("IS_MIGRATION_ENABLED"));
            JSONArray products = new JSONArray((String)settings.get("PRODUCT_DETAILS"));
            String user = (String)settings.get("USERNAME");
            String password = (String)settings.get("PASSWORD");
            String domainName = "";
            String sqlInstance = "";
            JSONObject bcp_exe = null;
            JSONObject bcp_rll = null;
            if (settings.has("DOMAIN")) {
               domainName = (String)settings.get("DOMAIN");
            }

            if (settings.has("SERVER_INSTANCES")) {
               sqlInstance = (String)settings.get("SERVER_INSTANCES");
            }

            JSONObject param = new JSONObject();
            new ArrayList();
            int i = 0;
            int count = 0;
            JSONArray productIds = new JSONArray();
            RestAPI restAPI = new RestAPI();

            for (int ii = 0; ii < products.length(); ii++) {
               JSONObject product = products.getJSONObject(ii);
               if (product.getBoolean("IS_ENABLED")) {
                  productIds.put(product.getLong("ID"));
                  new JSONObject();
                  JSONObject dbDetMap;
                  if (CommonUtil.getProductId() == productIds.getLong(ii)) {
                     dbDetMap = preValidate();
                  } else {
                     Properties prop = new Properties();
                     prop.put("operation", "preValidate");
                     restAPI.execute(productIds.getLong(ii), "PRE_VALIDATE", prop);
                     dbDetMap = restAPI.getResponseJSON();
                  }

                  if (dbDetMap.has("eSTATUS")) {
                     return dbDetMap;
                  }
               }
            }

            String running = "";
            boolean valid = true;
            HashMap dbDetMapx = null;
            dbDetMapx = ChangeDBServer.getDBDetails(ChangeDBServer.getActiveDB());
            String oldPort = (String)dbDetMapx.get("PORT");
            if (PersistenceInitializer.getConfigurationValue("StartDBServer").equalsIgnoreCase("true")
               && oldPort.equalsIgnoreCase(port)
               && host.equalsIgnoreCase("localhost")) {
               output.put("eSTATUS", rb.getString("ads.admin.dbmigration.migration_restriction"));
               return output;
            } else {
               boolean isError = false;
               String instanceName = "";
               if (serverType.equalsIgnoreCase("mssql")) {
                  instanceName = getInstanceName(sqlInstance);
               }

               running = ChangeDBServer.isDBServerRunning(serverType, host, port, isWinAuthType, domainName, user, password, instanceName);
               if ("yes".equals(running)) {
                  boolean isCompatible = versionCheck(serverType, host, port, isWinAuthType, user, password);
                  if (!isCompatible) {
                     output.put("eSTATUS", MessageFormat.format(rb.getString("ads.admin.dbmigration.psql_version_exception"), serverType.toUpperCase()));
                     return output;
                  } else {
                     JSONObject dbNameValidate = validateDBName(products);
                     if (dbNameValidate.has("eSTATUS")) {
                        return dbNameValidate;
                     } else {
                        JSONObject duplicateValidation = validateDuplicateDBName(products);
                        if (duplicateValidation.has("eSTATUS")) {
                           return duplicateValidation;
                        } else {
                           JSONObject dbExistence = isDBExists(products, serverType, host, port, isWinAuthType, domainName, user, password, instanceName);
                           if (dbExistence.has("eSTATUS")) {
                              return dbExistence;
                           } else {
                              if (serverType.equalsIgnoreCase("mssql")) {
                                 param.put("IDList", productIds);
                                 JSONObject bcpCheck = checkBCP(productIds);
                                 if (bcpCheck.has("eSTATUS")) {
                                    return bcpCheck;
                                 }
                              }

                              if (migrateData) {
                                 output = configureDB(
                                    products, serverType, host, port, sqlInstance, isWinAuthType, domainName, user, password, migrateData, false
                                 );
                              }

                              return output;
                           }
                        }
                     }
                  }
               } else {
                  output.put("eSTATUS", running);
                  return output;
               }
            }
         }
      } catch (Exception var30) {
         out.log(Level.SEVERE, "Exception in DBMigrationAction.Configure Pre Check:", (Throwable)var30);
         output.put("eSTATUS", var30.getMessage());
         return output;
      }
   }

   public static JSONObject validateDBName(JSONArray products) {
      JSONObject output = new JSONObject();

      try {
         Pattern p = Pattern.compile("\\W");
         String splChMsg = "";

         for (int i = 0; i < products.length(); i++) {
            JSONObject product = products.getJSONObject(i);
            if ((Boolean)product.get("IS_ENABLED")) {
               String dbname = String.valueOf(product.get("DB"));
               Matcher m = p.matcher(dbname);
               if (m.find() || dbname.matches("^[0-9].*$")) {
                  splChMsg = splChMsg + product.get("NAME") + " : Invalid Database Name.\n";
               }
            }
         }

         if (splChMsg != "") {
            splChMsg = splChMsg + rb.getString("ads.admin.dbmigration.dbname_exception");
            output.put("eSTATUS", splChMsg);
         }

         return output;
      } catch (Exception var8) {
         out.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
         return output;
      }
   }

   public static JSONObject validateDuplicateDBName(JSONArray products) {
      JSONObject output = new JSONObject();

      try {
         ArrayList aList = new ArrayList();

         for (int i = 0; i < products.length(); i++) {
            JSONObject product = products.getJSONObject(i);
            if ((Boolean)product.get("IS_ENABLED")) {
               String db = (String)product.get("DB");
               if (aList.indexOf(db) != -1) {
                  output.put("eSTATUS", rb.getString("ads.admin.dbmigration.alert_db_duplicate"));
                  return output;
               }

               aList.add(db);
            }
         }

         return output;
      } catch (Exception var6) {
         out.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
         return output;
      }
   }

   public static JSONObject isDBExists(
      JSONArray products,
      String serverType,
      String host,
      String port,
      boolean isWinAuthType,
      String domainName,
      String user,
      String password,
      String instanceName
   ) {
      JSONObject output = new JSONObject();

      try {
         ArrayList productId = new ArrayList();

         for (int i = 0; i < products.length(); i++) {
            JSONObject product = products.getJSONObject(i);
            if ((Boolean)product.get("IS_ENABLED")) {
               String db = (String)product.get("DB");
               String alert = ChangeDBServer.isDBExists(serverType, host, port, db, isWinAuthType, domainName, user, password, instanceName);
               if ("true".equalsIgnoreCase(alert)) {
                  productId.add(product.get("ID"));
               }
            }
         }

         if (productId.size() > 0) {
            output.put("ID", productId.toString());
            output.put("eSTATUS", rb.getString("ads.admin.dbmigration.alert_db_exist"));
         }

         return output;
      } catch (Exception var15) {
         out.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
         return output;
      }
   }

   public static JSONObject configureDB(
      JSONArray products,
      String serverType,
      String host,
      String port,
      String sqlInstance,
      boolean isWinAuthType,
      String domainName,
      String user,
      String password,
      boolean migrateData,
      boolean isRestartRequired
   ) throws Exception {
      ExecutorService executor = Executors.newFixedThreadPool(products.length());
      String instanceName = "";
      String errorMessage = "";
      String successMsg = "";
      String alert = "";
      boolean isError = false;
      JSONObject output = new JSONObject();

      try {
         RestAPI restAPI = new RestAPI();

         for (int ii = 0; ii < products.length(); ii++) {
            JSONObject product = products.getJSONObject(ii);
            if (product.getBoolean("IS_ENABLED")) {
               new JSONObject();
               JSONObject productName;
               if (CommonUtil.getProductId() == product.getLong("ID")) {
                  productName = postValidate();
               } else {
                  Properties prop = new Properties();
                  prop.put("operation", "postValidate");
                  restAPI.execute(product.getLong("ID"), "POST_VALIDATE", prop);
                  productName = restAPI.getResponseJSON();
               }

               if (productName.has("eSTATUS")) {
                  return productName;
               }
            }
         }

         rb = I18N.getInstance().getBundle();
         if (serverType.equalsIgnoreCase("mssql")) {
            instanceName = getInstanceName(sqlInstance);
         }

         for (int i = products.length() - 1; i >= 0; i--) {
            JSONObject product = products.getJSONObject(i);
            if ((Boolean)product.get("IS_ENABLED")) {
               String productNamex = (String)product.get("NAME");
               String dbname = (String)product.get("DB");
               alert = ChangeDBServer.createDB(serverType, host, port, dbname, isWinAuthType, domainName, user, password, instanceName);
               if (alert.toLowerCase().indexOf("database") != -1 && alert.indexOf("already exist") != -1) {
                  isError = true;
                  errorMessage = errorMessage + productNamex + " : database " + dbname + rb.getString("ads.admin.dbmigration.alert_db_exist");
                  output.put("eSTATUS", errorMessage);
                  return output;
               }

               if (alert.indexOf("Successfully Executed") != -1) {
                  if ("mssql".equalsIgnoreCase(serverType) && !isNamedInstance(host, isWinAuthType, instanceName, user, password)) {
                     instanceName = "";
                  }

                  JSONObject params = new JSONObject();
                  params.put("SERVER", serverType);
                  params.put("SERVER_NAME", host);
                  params.put("SERVER_PORT", port);
                  params.put("DB", dbname);
                  params.put("IS_WIN_AUTH", isWinAuthType);
                  params.put("DOMAIN", domainName);
                  params.put("UNAME", user);
                  params.put("PASSWORD", password);
                  params.put("INSTANCE_NAME", instanceName);
                  params.put("MIGRATE", migrateData);
                  params.put("RESTART", isRestartRequired);
                  new JSONObject();
                  if (CommonUtil.getProductId() != Long.parseLong(product.get("ID").toString())) {
                     JSONObject productdetails = CommonUtil.getADSProductDetails("PRODUCT_ID", product.get("ID").toString());
                     String productname = (String)productdetails.get("PRODUCT_NAME");
                     JSONObject status = JumpToHandler.getProductStatus(productname);
                     if (((String)status.get("SEVERITY")).contains("severe")) {
                        migrateOffline(product.getLong("ID"), params);
                     } else {
                        JSONObject prodProp = getProductProperties(Long.parseLong(product.get("ID").toString()), dbname);
                        prodProp.put("API_URL", "/RestAPI/ChangeDBAPI");
                        Runnable worker = new ChangeDBHandler.ChangeDB(prodProp, params);
                        executor.execute(worker);
                     }
                  } else {
                     addMETrackEntry(product.getLong("ID"), migrateData, serverType);
                     backupDB();
                     backupFiles();

                     try {
                        Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("stopDB");
                        method.invoke(standAlonePersObj);
                     } catch (Exception var29) {
                        out.log(Level.SEVERE, var29.getMessage(), (Throwable)var29);
                     }

                     changeDataBase(params);
                  }

                  errorMessage = errorMessage + productNamex + " : Success\n";
               } else if (alert.toLowerCase().indexOf("syntax") == -1 && alert.indexOf("\"\"") == -1) {
                  isError = true;
                  errorMessage = errorMessage + productNamex + " : " + alert;
               } else {
                  isError = true;
                  errorMessage = errorMessage + productNamex + " : " + rb.getString("ads.admin.dbmigration.dbname_exception");
               }
            }
         }

         executor.shutdown();

         while (!executor.isTerminated()) {
            out.info("waiting.....");
            Thread.sleep(2000L);
         }

         if (isError) {
            output.put("eSTATUS", errorMessage);
            return output;
         } else {
            successMsg = serverType.toUpperCase() + "  " + rb.getString("ads.admin.dbmigration.alert_config_success");
            if (!migrateData && !isRestartRequired) {
               successMsg = successMsg + rb.getString("ads.admin.dbmigration.restart_message");
            } else if (migrateData) {
               successMsg = successMsg + rb.getString("ads.admin.dbmigration.migrate_message") + rb.getString("ads.admin.dbmigration.restart_wait_message");
            } else {
               successMsg = successMsg + rb.getString("ads.admin.dbmigration.restart_wait_message");
            }

            output.put("sSTATUS", successMsg);
            return output;
         }
      } catch (Exception var30) {
         out.log(Level.SEVERE, "Exception in DBMigrationHandler.configureDB:" + var30);
         output.put("eSTATUS", var30.getMessage());
         return output;
      }
   }

   public static void backupFiles() {
      String dbfile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "database_params.conf";
      String customerConfigFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "customer-config.xml";

      try {
         copyFile(dbfile, System.getProperty("server.home") + File.separator + "conf" + File.separator + "database_params_backup.conf");
         copyFile(customerConfigFile, System.getProperty("server.home") + File.separator + "conf" + File.separator + "customer-config-backup.xml");
      } catch (Exception var3) {
         out.log(Level.SEVERE, "Exception in DBMigrationHandler.backupFiles:" + var3);
      }
   }

   public static void copyFile(String source, String destination) throws Exception {
      InputStream is = null;
      OutputStream os = null;

      try {
         is = new FileInputStream(source);
         os = new FileOutputStream(destination);
         byte[] buffer = new byte[1024];

         int length;
         while ((length = is.read(buffer)) > 0) {
            os.write(buffer, 0, length);
         }
      } catch (Exception var9) {
         out.log(Level.SEVERE, "Exception in DBMigrationHandler.copyFile:" + var9);
      } finally {
         is.close();
         os.close();
      }
   }

   public static String readBinaryFile(File binaryFile) {
      String fileContent = null;
      DataInputStream dataIs = null;

      try {
         byte[] b = new byte[(int)binaryFile.length()];
         dataIs = new DataInputStream(new FileInputStream(binaryFile));
         dataIs.readFully(b);
         fileContent = getHex(b);
         fileContent = URLEncoder.encode(fileContent, "UTF-8");
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         try {
            if (dataIs != null) {
               dataIs.close();
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }

      return fileContent;
   }

   public static JSONObject sqlServerValidation(String sname, String uname, String password, boolean isWinAuthType, String instanceName) {
      JSONObject output = new JSONObject();
      String bcpMsg = ChangeDBServer.checkBCPQuery(sname, isWinAuthType, uname, password, instanceName);
      if (!"BCP OK".equals(bcpMsg)) {
         output.put("eSTATUS", bcpMsg);
      }

      return output;
   }

   public static void changeDataBase(JSONObject params) throws Exception {
      FileOutputStream fos = null;
      String javaAdditionalProps = null;

      try {
         String dbfile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "database_params.conf";
         if (!ChangeDBMigrationAlert.getMigrationProperties("Migration").equalsIgnoreCase("Started")) {
            ChangeDBMigrationAlert.setMigrationProperties("Migration", "Started");
         }

         if (params != null) {
            Properties destDBProps = getDBProperties(params);
            ChangeDBServletAPI.productHome = System.getProperty("SERVER_HOME");
            String productName = (String)destDBProps.get("PRODUCT_NAME");
            if (ChangeDBServletAPI.productHome == null) {
               ChangeDBServletAPI.productHome = System.getProperty("server.home") != null
                  ? System.getProperty("server.home")
                  : System.getProperty("product.home");
            }

            if (params.getBoolean("MIGRATE")) {
               if (ChangeDBServletAPI.defaultDataBaseParams.getProperty("drivername") != null) {
                  fos = new FileOutputStream(dbfile);
                  ChangeDBServletAPI.defaultDataBaseParams.store(fos, null);
               }

               String props = JSONUtil.getJSONString(destDBProps);
               String classpath = getClassPath();
               System.setProperty("skipDownTimeAlarm", "true");
               System.setProperty("skipSingleShutdown", "true");
               if (!Objects.equals(System.getProperty("java.additional.properties", ""), "")) {
                  javaAdditionalProps = System.getProperty("java.additional.properties");
               }

               String shutdown = System.getProperty("server.home") + File.separator + "bin" + File.separator + "shutdown";
               ProcessBuilder processBuilder = new ProcessBuilder();
               if (isWindows) {
                  List<String> commandList = new ArrayList<>();
                  commandList.add("java");
                  commandList.add("-cp");
                  commandList.add(classpath);
                  commandList.add("-Djava.library.path=" + ChangeDBServletAPI.productHome + File.separator + "lib" + File.separator + "native");
                  commandList.add("-Djava.util.logging.manager=\"org.apache.juli.ClassLoaderLogManager\"");
                  commandList.add("-Duser.language=\"en\"");
                  commandList.add("-Dfile.encoding=\"utf8\"");
                  commandList.add("-Dproduct.name=" + productName);
                  commandList.add("-DisMSSQLSSLConnection=" + System.getProperty("isMSSQLSSLConnection"));
                  commandList.add("-Djava.i18n.resource.system_baseName=" + System.getProperty("java.i18n.resource.system_baseName"));
                  if (javaAdditionalProps != null && !javaAdditionalProps.isEmpty()) {
                     commandList.add(javaAdditionalProps);
                  }

                  commandList.add("com.manageengine.ads.fw.db.changedb.ChangeDBServer");
                  commandList.add("\"" + ChangeDBServletAPI.productHome + "\" \"" + props.replace("\\\"", "\\\\\"").replace("\"", "\\\"") + "\"");
                  processBuilder.command(commandList);
                  shutdown = shutdown + ".bat";
               } else {
                  String[] cmd = new String[]{
                     "java",
                     "-Djava.library.path=" + ChangeDBServletAPI.productHome + File.separator + "lib" + File.separator + "native",
                     "-Djava.util.logging.manager=org.apache.juli.ClassLoaderLogManager",
                     "-Duser.language=en",
                     "-Dproduct.name=" + productName,
                     "-Djava.i18n.resource.system_baseName=" + System.getProperty("java.i18n.resource.system_baseName"),
                     "-cp",
                     classpath,
                     "com.manageengine.ads.fw.db.changedb.ChangeDBServer",
                     ChangeDBServletAPI.productHome,
                     props
                  };
                  processBuilder.command(cmd);
                  shutdown = shutdown + ".sh";
               }

               Process process = processBuilder.start();
               if (HandShakeUtil.isServerListening()) {
                  CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "SKIP_DOWNTIME_ALARM", "true");
               }

               out.info("Shutting down product");
               Process shutdownProcess = Runtime.getRuntime().exec(shutdown);
               out.info("product shut down");
            } else {
               boolean restart = false;
               if (params.has("RESTART")) {
                  restart = params.getBoolean("RESTART");
               }

               FileInputStream fis = null;

               try {
                  fis = new FileInputStream(new File(dbfile));
                  ChangeDBServletAPI.defaultDataBaseParams.load(fis);
               } catch (Exception var22) {
                  out.log(Level.SEVERE, var22.getMessage(), (Throwable)var22);
               } finally {
                  if (fis != null) {
                     fis.close();
                  }
               }

               ChangeDBServer.updateDBConfigFile(destDBProps);
               ChangeDBServer.createReInitializeFile();
               if (params.getBoolean("IS_BUNDLED")) {
                  executeBundledDBScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), true);
               }

               ChangeDBMigrationAlert.setMigrationProperties("Migration", "Success");
               if (restart) {
                  WrapperHandler.skipNotificationAndRestart();
               }
            }
         }
      } catch (Exception var24) {
         ChangeDBMigrationAlert.setMigrationProperties("Migration", "Failed");
         if (params.getBoolean("IS_BUNDLED")) {
            executeBundledDBScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), true);
         }

         out.log(Level.SEVERE, var24.getMessage(), (Throwable)var24);
         stopDBMigration("DBMigrationLoadingGUIPID");
      } finally {
         if (fos != null) {
            fos.close();
         }
      }
   }

   protected static String getClassPath() {
      ChangeDBServletAPI.classpathList = new XMLHandler("ChangeDBInfo.xml").getChangeDBClasspath();
      return constructClassPath(System.getProperty("server.home"), ChangeDBServletAPI.classpathList);
   }

   public static String checkBCPFiles() {
      try {
         rb = I18N.getSystemInstance().getSystemBundle();
      } catch (Exception var17) {
         out.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
      }

      String bcpError = "BCP OK";
      String binDir = System.getProperty("server.home") + File.separator + "bin" + File.separator;
      File bcpexe = new File(binDir + "bcp.exe");
      File bcprll = new File(binDir + "bcp.rll");
      if (bcpexe.exists() && bcprll.exists()) {
         BufferedReader in = null;

         try {
            Process p = Runtime.getRuntime().exec("cmd /c \"" + binDir + File.separator + "bcp.exe\" -?");
            in = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String bcpOut = in.readLine();
            if (bcpOut == null) {
               bcpError = rb.getString("ads.system.changedb.alert_sql_version_error");
            }
         } catch (Exception var16) {
            out.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
         } finally {
            if (in != null) {
               try {
                  in.close();
               } catch (Exception var15) {
                  out.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
               }
            }
         }
      } else {
         String productName = CommonUtil.getProductDisplayName();
         if (StringUtil.isNullOrEmpty(productName)) {
            productName = CommonUtil.getProductName();
         }

         bcpError = MessageFormat.format(rb.getString("ads.system.changedb.alert_bcp_not_found_error"), productName);
      }

      return bcpError;
   }

   public static void backupDB() {
      try {
         String bundledDBName = PersistenceInitializer.getConfigurationValue("DBName");
         if (bundledDBName.equalsIgnoreCase("postgres") || bundledDBName.equalsIgnoreCase("mssql")) {
            String backupDir = AutoBackupHandler.getSchedulerSettings().optString("LOCATION", null);
            int backUpStatus = BackUpRestoreHandler.fullBackupDB(backupDir, null);
            out.log(Level.INFO, "BACKUPSTATUS : " + backUpStatus);
         }
      } catch (Exception var3) {
         out.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }
   }

   public static Properties getDBProperties(JSONObject params) {
      Properties destDBProps = new Properties();

      try {
         if (params != null) {
            validateConnectionParams(params.optString("SERVER_NAME"), params.optString("SERVER_PORT"), params.optString("DOMAIN"));
            String passWord = params.optString("PASSWORD", null);
            String db = params.optString("DB", null);
            String server = params.optString("SERVER", null);
            destDBProps.put("HOST", params.optString("SERVER_NAME", null));
            destDBProps.put("PORT", params.optString("SERVER_PORT", null));
            if (params.has("MIGRATE")) {
               params.get("MIGRATE");
            } else {
               boolean var10000 = false;
            }

            if (server.equalsIgnoreCase("postgres")) {
               db = db.toLowerCase();
            }

            destDBProps.put("DB_NAME", db);
            destDBProps.put("IS_WIN_AUTH", params.has("IS_WIN_AUTH") ? ((Boolean)params.get("IS_WIN_AUTH")).toString() : "false");
            destDBProps.put("USERNAME", params.optString("UNAME", null));
            destDBProps.put("DOMAIN", params.optString("DOMAIN", null));
            if (passWord == null) {
               passWord = "";
            }

            destDBProps.put("PASSWORD", passWord);
            destDBProps.put("DESTINATION_DB", server);
            destDBProps.put("INSTANCE_NAME", params.optString("INSTANCE_NAME", null));
            destDBProps.put("MIGRATE_DATA", params.optString("MIGRATE", "false"));
            destDBProps.put("PRODUCT_NAME", params.optString("PRODUCT_NAME", null));
            destDBProps.put("IS_SUPERPASS_REQUIRED", params.optString("IS_SUPERPASS_REQUIRED", "false"));
            destDBProps.put("IS_BUNDLED", params.optString("IS_BUNDLED", "false"));
            String superUserPass = params.optString("SUPERUSER_PASS", null);
            if (superUserPass == null) {
               superUserPass = "";
            }

            destDBProps.put("SUPERUSER_PASS", superUserPass);
         }
      } catch (Exception var7) {
         out.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      return destDBProps;
   }

   public static void migrateOffline(Long productId, JSONObject params) throws Exception {
      try {
         String executionLocation = "bin";
         String installationPath = RegistryUtil.getInstalledLocation(CommonUtil.getProductInfoDetails(productId, "GUID"));
         String executionCommand = "adsf" + File.separator + "ADSOfflineDBMigration.bat";
         if (installationPath != null) {
            String targetLocation = installationPath.trim() + File.separator + executionLocation;
            Properties destDBProps = getDBProperties(params);
            String dbProps = JSONUtil.getJSONString(destDBProps).replace("\"", "\\\"");
            boolean value = (Boolean)params.get("MIGRATE");
            List<String> commandList = new ArrayList<>();
            commandList.add(targetLocation + File.separator + executionCommand);
            commandList.add(targetLocation);
            commandList.add(String.valueOf(value));
            commandList.add(dbProps);
            ProcessBuilder processBuilder = new ProcessBuilder();
            processBuilder.command(commandList);
            processBuilder.start();
            return;
         }
      } catch (Exception var11) {
         out.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }
   }

   public static Properties checkBCPOffline(Long productID) throws Exception {
      Properties result = new Properties();
      String productGUID = CommonUtil.getProductInfoDetails(productID, "GUID");
      String binDir = RegistryUtil.getInstalledLocation(productGUID).trim() + File.separator + "bin" + File.separator;
      File bcpexe = new File(binDir + "bcp.exe");
      File bcprll = new File(binDir + "bcp.rll");
      if (bcpexe.exists() && bcprll.exists()) {
         result.put("STATUS", true);
         result.put("STATUS_MESSAGE", "BCP OK");
      } else {
         result.put("STATUS", false);
         result.put("STATUS_MESSAGE", MessageFormat.format(rb.getString("ads.system.changedb.alert_bcp_not_found_error"), CommonUtil.getProductDisplayName()));
      }

      return result;
   }

   public static void writeFileOffline(Long productID, String fileContent, String fileName) {
      FileOutputStream outStream = null;
      ByteArrayInputStream binaryStream = null;
      BufferedInputStream bufferStream = null;

      try {
         String productGUID = CommonUtil.getProductInfoDetails(productID, "GUID");
         String binDir = RegistryUtil.getInstalledLocation(productGUID).trim() + File.separator + "bin";
         fileContent = URLDecoder.decode(fileContent, "UTF-8");
         byte[] b = hexStringToByteArray(fileContent);
         binaryStream = new ByteArrayInputStream(b);
         bufferStream = new BufferedInputStream(binaryStream);
         File file = new File(binDir + File.separator + fileName);
         if (file.exists()) {
            file.delete();
            file.createNewFile();
         }

         outStream = new FileOutputStream(file);
         int c = 0;

         while ((c = bufferStream.read()) != -1) {
            outStream.write(c);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      } finally {
         try {
            if (binaryStream != null) {
               binaryStream.close();
               outStream.close();
               bufferStream.close();
            }
         } catch (Exception var18) {
            var18.printStackTrace();
         }
      }
   }

   protected static boolean isValidBundledDBVersion(String pgVersion, String dbHome) {
      try {
         String dbVersion = getBundledDBVersion(dbHome);
         out.log(Level.INFO, "Expected Postgres Version : " + pgVersion);
         out.log(Level.INFO, "Obtained Postgres Version : " + dbVersion);
         int result = BackupDBUtil.compareVersion(dbVersion, pgVersion);
         if (result == 0) {
            return true;
         }
      } catch (Exception var4) {
         out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return false;
   }

   protected static String getBundledDBVersion(String dbHome) {
      String version = null;

      try {
         String cmd = dbHome + File.separator + "bin" + File.separator + "psql" + (isWindows ? ".exe" : "");
         ArrayList<String> output = ProcessUtil.executeAndGetOutput(false, cmd, "--version");
         version = output.toString();
         version = version.replaceAll("[a-zA-Z()\\[\\]\\s]", "");
      } catch (Exception var4) {
         out.log(Level.INFO, var4.getMessage(), (Throwable)var4);
      }

      out.log(Level.INFO, "Bundled DB version : " + version);
      return version;
   }

   public static JSONObject getBundledDBProperties() {
      if (bundledDBSettings == null) {
         try {
            if (ObjectFactory.getInstance().getProductAdapter().isDBServerRunning()) {
               ChangeDBImpl dbSettings = ADSObjectBuilder.getInstance().getChangeDBImpl();
               bundledDBSettings = dbSettings.getBundledDBSettings();
            } else {
               if (changeDBProductHandler == null) {
                  String changeDBClass = ObjectFactory.getServiceProperty("ads.migration.impl.class", "com.manageengine.ads.fw.db.changedb.ChangeDBImpl");
                  changeDBProductHandler = (ChangeDBImpl)new WhitelistedReflectionHandler().forName(changeDBClass, ChangeDBImpl.class.getName()).newInstance();
               }

               bundledDBSettings = changeDBProductHandler.getBundledDBSettings();
            }
         } catch (Exception var1) {
            out.log(Level.SEVERE, var1.getMessage(), (Throwable)var1);
         }
      }

      return bundledDBSettings;
   }

   protected static JSONObject updateBundledDBSettings(String param, String value) {
      if (bundledDBSettings != null) {
         bundledDBSettings.put(param, value);
      }

      return bundledDBSettings;
   }

   static void addMETrackEntry(Long productId, boolean isMigrateEnabled, String dbServer) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSChangeDBAudit");
         row.set("PRODUCT_ID", productId);
         row.set("DATA_MIGRATION_ENABLED", isMigrateEnabled);
         row.set("MIGRATED_DB_SERVER", dbServer);
         row.set("MIGRATED_TIME", System.currentTimeMillis());
         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var5) {
         out.log(Level.SEVERE, "Exception in DBMigrationHandler.addMETrackEntry:" + var5);
      }
   }

   static void validateConnectionParams(String server, String port, String domain) throws Exception {
      try {
         if (server != null && !server.trim().equals("") && !Pattern.matches("^[a-zA-Z0-9._-]+$", server)) {
            throw new Exception("ads.system.changedb.alert_invalid_host");
         } else if (port != null && !port.trim().equals("") && !Pattern.matches("^[0-9]*$", port)) {
            throw new Exception("ads.system.changedb.alert_invalid_port");
         } else if (domain != null && !domain.trim().equals("") && !Pattern.matches("^[a-zA-Z0-9._-]+$", domain)) {
            throw new Exception("ads.system.changedb.alert_invalid_domain_name");
         }
      } catch (Exception var4) {
         out.log(Level.SEVERE, "Exception in validating the DB connection params: " + var4.getMessage());
         throw var4;
      }
   }

   protected static void stopDBMigration(String pidName) {
      CommonUtil.killProcess(ChangeDBMigrationAlert.getMigrationProperties(pidName));
   }

   protected static URI getDBUrlProperties(String param) throws Exception {
      String connectionURL = ChangeDBServer.getPropertyValue(param);
      String uriString = connectionURL.substring(5);
      return URI.create(uriString);
   }

   protected static void executeBundledDBScriptFile(String cmd, boolean getExitCode) {
      String port = "";
      JSONObject prop = getBundledDBProperties();
      if (prop != null) {
         port = prop.optString("port", "");
      }

      ProcessUtil.executeAdsfScriptFile(cmd, port, getExitCode);
   }

   protected static boolean configureDBRelatedFIPSChanges(Properties props) {
      try {
         String dbFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "database_params.conf";
         if (CommonUtil.isFIPSModeEnabled()) {
            String userName = props.getProperty("USERNAME");
            String userPassword = props.getProperty("PASSWORD");
            String superUserName = "postgres";
            String superUserPassword = props.getProperty("SUPERUSER_PASS");
            String conUrl = ChangeDBServer.getConnectionURL("postgres", props.getProperty("HOST"), props.getProperty("PORT"), false, null, null);
            if (userPassword.length() < 16) {
               String updatedUserPass = PersistenceUtil.generateRandomPassword();
               ChangeDBServer.changePostgresUserPassword(conUrl, superUserName, superUserPassword, userName, updatedUserPass);
               CommonUtil.updateProperties(dbFile, new JSONObject().put("password", getEncryptedPassword(updatedUserPass)));
               userPassword = updatedUserPass;
            }

            if (superUserPassword.length() < 16) {
               String updatedSuperUserPass = PersistenceUtil.generateRandomPassword();
               ChangeDBServer.changePostgresUserPassword(conUrl, superUserName, superUserPassword, superUserName, updatedSuperUserPass);
               CommonUtil.updateProperties(dbFile, new JSONObject().put("superuser_pass", getEncryptedPassword(updatedSuperUserPass)));
               superUserPassword = updatedSuperUserPass;
            }

            String[] commandProps = new String[]{
               "updatePostgresAlgorithm.bat",
               "-sU",
               superUserName,
               "-sp",
               superUserPassword,
               "-a",
               "scram-sha-256",
               superUserName,
               superUserPassword,
               userName,
               userPassword
            };
            HashMap resultMap = ProcessUtil.executeAndGetOutputAndExitCode(commandProps);
            Integer exitCode = (Integer)resultMap.get("exitCode");
            if (exitCode == 0) {
               out.log(Level.INFO, "Updated postgres algorithm for FIPS");
            } else {
               out.log(Level.INFO, "Failed to updated postgres algorithm for FIPS.");
            }

            return true;
         }

         out.log(Level.INFO, "Skipping configuration, since FIPS not enabled");
      } catch (Exception var10) {
         out.log(Level.SEVERE, "Exception occurred during DB related FIPS configuration", (Throwable)var10);
      }

      return false;
   }

   static {
      try {
         standAlonePersObj = Class.forName("com.adventnet.persistence.StandAlonePersistence").newInstance();
      } catch (Exception var1) {
         out.log(Level.SEVERE, var1.getMessage(), (Throwable)var1);
      }
   }

   public static class ChangeDB implements Runnable {
      private final JSONObject prodProp;
      private JSONObject params;

      ChangeDB(JSONObject prodProp, JSONObject params) {
         this.prodProp = prodProp;
         this.params = params;
      }

      @Override
      public void run() {
         try {
            RestAPI restAPI = new RestAPI();
            Properties param = new Properties();
            param.put("params", this.params);
            restAPI.execute((Long)this.prodProp.get("PRODUCT_ID"), "CHANGE_DB", param);
         } catch (Exception var3) {
            ChangeDBHandler.out.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         }
      }
   }
}
