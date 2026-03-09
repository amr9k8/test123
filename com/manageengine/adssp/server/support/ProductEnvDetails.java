package com.manageengine.adssp.server.support;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.StandAlonePersistence;
import com.adventnet.start.StartupUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.ads.fw.ha.HAClusterServlet;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.support.logsupload.LogsUploadHandler;
import com.manageengine.adssp.server.support.utils.LogsUploadUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.sun.management.OperatingSystemMXBean;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.DatabaseMetaData;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ProductEnvDetails {
   private static Logger logger = Logger.getLogger(ProductEnvDetails.class.getName());
   static String FILE_NAME;
   static String ENV_PROPERTY_PATH;
   public static File propFile;
   public static Float db_version;
   static String originBuild;
   static String PPM_PATH = LogsUploadHandler.SERVER_HOME + File.separator + "Patch" + File.separator + "specs.xml";
   static String PRODUCT_DETAILS = LogsUploadHandler.CONF_DIR + File.separator + "product_detail.conf";
   static String FOS_CONFIG_FILE = LogsUploadHandler.CONF_DIR + File.separator + "fos.conf";
   private static final String ADSMDOMAINCONFIGURATION_TABLE = "ADSMDOMAINCONFIGURATION";
   private static final String ADSMGROUPGENERALDETAILS_TABLE = "ADSMGROUPGENERALDETAILS";
   private static final String ADSMOUDETAILS_TABLE = "ADSMOUDETAILS";
   private static final String DATABASE_INFO = "#Database info";
   private static final String PRODUCT_INFO = "#Product info";
   private static final String SERVER_INFO = "#Server info";
   private static final String BUILD_INFO = "#Build info";
   private static final String LICENSE_INFO = "#License info";
   private static final String AD_OBJ_INFO = "#AD Object info";
   private static final String DATABASE = "DATABASE";
   private static final String IS_INBUILT_DB = "IS_INBUILT_DB";
   private static final String IS_HA_ENABLED = "IS_HA_ENABLED";
   private static final String HA_SERVER_CONFIG = "HA_SERVER";
   private static final String TRIAL_EDITION = "TRIAL_EDITION";
   private static final String FREE_EDITION = "FREE_EDITION";
   private static final String PROFESSIONAL_EDITION = "PROFESSIONAL_EDITION";
   private static final String STANDARD_EDITION = "STANDARD_EDITION";
   private static final String WRAPPER_MAXMEMORY_SIZE = "WRAPPER_MAXMEMORY_SIZE(in_MB)";
   private static final String IS_LAUNCHED_AS_SERVICE = "IS_RUNNING_AS_SERVICE";
   private static final String SERVICE_START_NAME = "SERVICE_START_NAME";
   private static final String RAM_SIZE = "RAM_SIZE(in_GB)";
   private static final String OS_NAME = "OS_NAME";
   private static final String MACHINE_PROCESSOR_ARCH = "MACHINE_PROCESSOR_ARCHITECTURE";
   private static final String PRODUCT_PROCESSOR_ARCH = "PRODUCT_ARCHITECTURE";
   private static final String DOMAINS_COUNT = "NO_OF_DOMAINS";
   private static final String USERS_COUNT = "NO_OF_USERS";
   private static final String GROUPS_COUNT = "NO_OF_GROUPS";
   private static final String OU_COUNT = "NO_OF_OU";
   private static final String LICENSE_TYPE = "LICENSE_TYPE";
   private static final String BUILD_NUMBER = "BUILD_NUMBER";
   private static final String ORIGIN_BUILD = "ORIGIN_BUILD";
   private static final String PPM_PATH_FROM_FILE = "PPM_PATH";
   private static final String DB_VERSION = "DB_VERSION";
   private static final String TABLE_DETAILS = "TABLEDETAILS";
   private static final String LICENSE_PRODUCT_VERSION = "LICENSE_PRODUCT_VERSION";
   private static final String NOT_ADDED = "NA";
   private static String logOnUser = null;

   public static void exportEnvDetails() {
      FILE_NAME = "ProductEnvDetails_" + CommonUtil.getCurrentDateTime() + ".properties";
      ENV_PROPERTY_PATH = LogsUploadHandler.LOG_DIR + File.separator + "env_details" + File.separator + FILE_NAME;
      propFile = new File(ENV_PROPERTY_PATH);
      File parentDir = propFile.getParentFile();
      if (!parentDir.exists()) {
         parentDir.mkdirs();
      }

      try {
         propFile.createNewFile();
         writePropsIntoFile(getProductEnvDetails());
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in exportProductEnvDetails :" + var2.getMessage(), (Throwable)var2);
      }
   }

   public static String productEnvInfo(JSONObject auditJsonObject, boolean isOnlineMode) {
      try {
         FILE_NAME = "ProductEnvDetails_" + CommonUtil.getCurrentDateTime() + ".properties";
         ENV_PROPERTY_PATH = LogsUploadHandler.LOG_DIR + File.separator + FILE_NAME;
         propFile = new File(ENV_PROPERTY_PATH);
         auditJsonObject.put("IS_ONLINE_MODE", isOnlineMode);
         writePropsIntoFile(getProductEnvDetails(auditJsonObject, true));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in productEnvInfo : " + var3.getMessage(), (Throwable)var3);
         LogsUploadHandler.writeToLogger("eSTATUS:adssp.support.error_writing_file\n\terror while writing product environment file\n" + var3);
         return null;
      }

      return FILE_NAME;
   }

   public static JSONObject getProductEnvDetails() {
      JSONObject defaultJsonObject = new JSONObject();
      defaultJsonObject.put("USER_CONSENT", true);
      return getProductEnvDetails(defaultJsonObject, false);
   }

   public static JSONObject getProductEnvDetails(JSONObject auditJsonObject, boolean isAuditNeeded) {
      JSONObject properties = getBasicDetails();
      properties.put("#AD Object info", getADDetails(auditJsonObject, isAuditNeeded));
      properties.put("#Build info", getBuildInfo());
      ((JSONObject)properties.get("#Database info")).put("DB_VERSION", db_version > new Float("0.0") ? db_version : "NA");
      return properties;
   }

   private static void writePropsIntoFile(JSONObject properties) throws IOException {
      BufferedWriter bufferedWriter = new BufferedWriter(
         new OutputStreamWriter(Files.newOutputStream(Paths.get(ENV_PROPERTY_PATH)), StandardCharsets.ISO_8859_1)
      );
      bufferedWriter.write("#" + new Date());
      bufferedWriter.write("\n\n");
      bufferedWriter.write("#Build info");
      writeInfo(properties.has("#Build info") ? (JSONObject)properties.get("#Build info") : null, bufferedWriter);
      bufferedWriter.write("#Database info");
      writeInfo(properties.has("#Database info") ? (JSONObject)properties.get("#Database info") : null, bufferedWriter);
      bufferedWriter.write("#Product info");
      writeInfo(properties.has("#Product info") ? (JSONObject)properties.get("#Product info") : null, bufferedWriter);
      if (properties.has("#License info")) {
         bufferedWriter.write("#License info");
         writeInfo((JSONObject)properties.get("#License info"), bufferedWriter);
      }

      bufferedWriter.write("#Server info");
      writeInfo(properties.has("#Server info") ? (JSONObject)properties.get("#Server info") : null, bufferedWriter);
      if (properties.has("#AD Object info")) {
         bufferedWriter.write("#AD Object info");
         writeInfo((JSONObject)properties.get("#AD Object info"), bufferedWriter);
      }

      bufferedWriter.close();
   }

   private static void writeInfo(JSONObject obj, BufferedWriter bufferedWriter) throws IOException {
      if (obj == null) {
         bufferedWriter.write("\n\n");
      } else {
         for (String key : obj.keySet()) {
            bufferedWriter.newLine();
            bufferedWriter.write(key + "=" + obj.get(key));
         }

         bufferedWriter.write("\n\n");
      }
   }

   private static JSONObject getBasicDetails() {
      JSONObject properties = new JSONObject();
      properties.put("#Database info", getDatabaseInfo());
      properties.put("#Product info", getProductInfo());
      properties.put("#License info", getLicenseInfo());
      properties.put("#Server info", getAllSystemDetails());
      return properties;
   }

   public static JSONObject getLicenseInfo() {
      JSONObject productInfo = new JSONObject();
      Wield.getInstance().validateInvoke("License Manager", LogsUploadHandler.SERVER_HOME, false, "lib", true);
      productInfo.put("LICENSE_TYPE", getLicenseType());
      productInfo.put("LICENSE_PRODUCT_VERSION", LicenseManager.getInstance() != null ? LicenseManager.getInstance().getLicenseProductVersion(null) : "NA");
      return productInfo;
   }

   public static JSONObject getAllSystemDetails() {
      JSONObject systemInfo = new JSONObject();

      try {
         String machineArchExecLine = CommonUtil.executeCommand("wmic computersystem get systemtype");
         if (machineArchExecLine == null || machineArchExecLine == "" || machineArchExecLine.contains("ERROR")) {
            logger.log(Level.SEVERE, "Problem while Executing the WMI command : " + machineArchExecLine);
         } else if (machineArchExecLine.contains("64")) {
            systemInfo.put("MACHINE_PROCESSOR_ARCHITECTURE", "x64");
         } else if (machineArchExecLine.contains("32") || machineArchExecLine.contains("86")) {
            systemInfo.put("MACHINE_PROCESSOR_ARCHITECTURE", "x86");
         }

         String osNameExecLine = CommonUtil.executeCommand("wmic os get caption | more +1");
         if (!StringUtil.isEmpty(osNameExecLine) && !osNameExecLine.contains("ERROR")) {
            systemInfo.put("OS_NAME", osNameExecLine.split("\n")[0]);
         } else {
            logger.log(Level.SEVERE, "Problem while Executing the WMI command : " + osNameExecLine);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getSystemDetails : " + var3.getMessage(), (Throwable)var3);
      }

      systemInfo.put("PRODUCT_ARCHITECTURE", System.getProperty("os.arch"));
      systemInfo.put(
         "RAM_SIZE(in_GB)",
         String.valueOf((float)((OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean()).getTotalPhysicalMemorySize() / 1.0737418E9F)
      );
      return systemInfo;
   }

   private static JSONObject getDatabaseInfo() {
      JSONObject databaseInfo = new JSONObject();
      databaseInfo.put("DATABASE", PersistenceInitializer.getConfigurationValue("DBName"));
      databaseInfo.put("IS_INBUILT_DB", PersistenceInitializer.getConfigurationValue("StartDBServer"));
      return databaseInfo;
   }

   private static JSONObject getProductInfo() {
      try {
         Properties refPropertyFile = StartupUtil.getProperties(PRODUCT_DETAILS);
         String isHAEnabled = (String)refPropertyFile.get("IS_HA_ENABLED");
         String isClusterEnabled = String.valueOf(false);
         if (refPropertyFile.get("IS_CLUSTER_ENABLED") != null) {
            isClusterEnabled = (String)refPropertyFile.get("IS_CLUSTER_ENABLED");
         }

         refPropertyFile.clear();
         JSONObject productInfo = new JSONObject();
         JSONObject json = HAClusterServlet.getWrapperProperties();
         productInfo.put("WRAPPER_MAXMEMORY_SIZE(in_MB)", json.has("wrapper.java.maxmemory") ? json.get("wrapper.java.maxmemory") : "");
         productInfo.put("IS_HA_ENABLED", isHAEnabled);
         productInfo.put("IS_CLUSTER_ENABLED", isClusterEnabled);
         if (isHAEnabled.equalsIgnoreCase(String.valueOf(true))) {
            productInfo.put("HA_SERVER", getCurrServerHAConfig());
         }

         productInfo.put("IS_RUNNING_AS_SERVICE", isInstalledAsService());
         productInfo.put("SERVICE_START_NAME", logOnUser != null ? logOnUser : "NA");
         return productInfo;
      } catch (Exception var5) {
         LogsUploadHandler.writeToLogger("eSTATUS:" + var5);
         return null;
      }
   }

   private static String isInstalledAsService() {
      Properties productProperties = LicenseUtil.getProductDetails();
      String serviceName = productProperties.getProperty("product.rebranding_name", "ADSelfServicePlus");
      List<String> WHITE_LISTED_SERVICES_NAME = Arrays.asList("ADSelfServicePlus", "ZMONIT ADSP");
      String installedStatus = "NA";

      try {
         String result = WHITE_LISTED_SERVICES_NAME.contains(serviceName) ? CommonUtil.executeCommand("sc qc " + serviceName) : null;
         Matcher matcher = getMatchedStringUsingRegex(result, "BINARY_PATH_NAME\\s+:\\s+(.+)");
         if (matcher != null) {
            String path = matcher.group(1);
            if (!path.contains("ERROR") && path.contains(new File(LogsUploadHandler.BIN_DIR + File.separator + "wrapper.exe").getCanonicalPath())) {
               installedStatus = "Yes";
            } else {
               installedStatus = "No";
            }
         }

         matcher = getMatchedStringUsingRegex(result, "SERVICE_START_NAME\\s+:\\s+(.+)");
         if (matcher != null) {
            logOnUser = matcher.group(1);
         }

         if (installedStatus.equals("Yes")) {
            result = CommonUtil.executeCommand("sc query " + serviceName);
            matcher = getMatchedStringUsingRegex(result, "STATE\\s+:\\s+(\\d+)\\s+([A-Z_]+)");
            if (matcher != null) {
               installedStatus = installedStatus + " (" + matcher.group(2) + ")";
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in isInstalledAsService : " + var7.getMessage(), (Throwable)var7);
      }

      return installedStatus;
   }

   private static Matcher getMatchedStringUsingRegex(String input, String regexPattern) {
      if (!StringUtil.isEmpty(input)) {
         Pattern pattern = Pattern.compile(regexPattern);
         Matcher matcher = pattern.matcher(input);
         return matcher.find() ? matcher : null;
      } else {
         return null;
      }
   }

   private static String getCurrServerHAConfig() {
      Properties prop = StartupUtil.getProperties(FOS_CONFIG_FILE);
      return !prop.isEmpty() ? prop.getProperty("ha.server") : "NA";
   }

   private static JSONObject getBuildInfo() {
      JSONObject buildInfoObject = new JSONObject();

      try {
         buildInfoObject.put("BUILD_NUMBER", LogsUploadUtil.cBUILD_NUMBER);
         File ppmFile = new File(PPM_PATH);
         StringBuilder path = new StringBuilder();
         if (originBuild != null) {
            path.append(originBuild);
            buildInfoObject.put("ORIGIN_BUILD", !originBuild.equals("0") ? originBuild : "NA");
         } else {
            path.append("ORIGIN_BUILD");
         }

         if (ppmFile.exists()) {
            try {
               DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
               DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
               Document document = documentBuilder.parse(ppmFile);
               document.getDocumentElement().normalize();
               NodeList nodeList = document.getElementsByTagName("VERSION");

               for (int itr = 0; itr < nodeList.getLength(); itr++) {
                  Node node = nodeList.item(itr);
                  if (node.getNodeType() == 1) {
                     path.append(" -> ").append(node.getAttributes().getNamedItem("DisplayName").getTextContent().split("_")[2]);
                  }
               }
            } catch (Exception var9) {
               logger.log(Level.SEVERE, "Exception occurred while getting ppm path " + var9.getMessage(), (Throwable)var9);
            }

            buildInfoObject.put("PPM_PATH", path.toString());
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception while calling getBuildInfo method " + var10.getMessage(), (Throwable)var10);
      }

      return buildInfoObject;
   }

   private static JSONObject getADDetails(JSONObject auditJsonObject, boolean isAuditNeeded) {
      boolean isDBAccessed = false;
      JSONObject adObjects = null;

      try {
         StandAlonePersistence standAlonePersistence = null;
         if (!DBUtil.isDBConnectionAlive()) {
            standAlonePersistence = new StandAlonePersistence();
         }

         if (standAlonePersistence != null) {
            try {
               standAlonePersistence.startServer();
            } catch (Exception var8) {
               logger.log(Level.SEVERE, "Could not start the StandAlonePersistence " + var8.getMessage(), (Throwable)var8);
            }
         }

         if (DBUtil.isDBConnectionAlive()) {
            isDBAccessed = true;
            if (auditJsonObject.getBoolean("USER_CONSENT")) {
               originBuild = getOriginBuildNumber();
               adObjects = getADObjectsCount();
               DatabaseMetaData metaData = RelationalAPI.getInstance().getConnection().getMetaData();
               db_version = Float.valueOf(metaData.getDatabaseMajorVersion() + "." + metaData.getDatabaseMinorVersion());
            }

            if (isAuditNeeded) {
               try {
                  LogsUploadUtil.dbBonitasUrl = com.manageengine.ads.fw.util.CommonUtil.getProductParamValue("BONITAS_UPLOAD_URL");
                  LogsUploadUtil.dbSupportMail = com.manageengine.ads.fw.util.CommonUtil.getProductParamValue("CUSTOMER_SUPPORT_MAIL_ID");
                  String status = ADSMPersUtil.getSyMParameter("REMOVE_SUPPORT_FILE");
                  LogsUploadUtil.removeSupportFile = status == null || Boolean.parseBoolean(status);
               } catch (Exception var9) {
                  logger.log(Level.SEVERE, "Exception in getADDetails:while getting DB details : " + var9.getMessage(), (Throwable)var9);
               }

               try {
                  LogsUploadHandler.addAudit(auditJsonObject);
               } catch (Exception var7) {
                  LogsUploadHandler.writeToLogger("unable to audit the user consent while uploading log... Reason : " + var7.getMessage());
               }
            }
         }

         if (standAlonePersistence != null) {
            try {
               standAlonePersistence.stopDB();
            } catch (Exception var6) {
               logger.log(Level.SEVERE, "Could not start the StandAlonePersistence " + var6.getMessage(), (Throwable)var6);
            }
         }
      } catch (Exception var10) {
         isDBAccessed = false;
         if (isAuditNeeded) {
            LogsUploadHandler.writeToLogger(var10.getMessage());
         }

         logger.log(Level.SEVERE, "Exception in getADDetails : " + var10.getMessage(), (Throwable)var10);
      }

      if (!isDBAccessed && isAuditNeeded) {
         LogsUploadHandler.writeToLogger("unable to read schema data... DB crashed");
      }

      return adObjects;
   }

   private static JSONObject getADObjectsCount() {
      JSONObject adObjects = new JSONObject();

      try {
         int count = 0;
         String query = "SELECT COUNT(*) FROM ";
         Criteria criteria = new Criteria(Column.getColumn("TABLEDETAILS", "TABLE_NAME"), "_users", 12);
         JSONArray usersTable = DBUtil.getTableData("TABLEDETAILS", criteria, Arrays.asList("TABLE_NAME"));
         if (usersTable != null) {
            for (int i = 0; i < usersTable.length(); i++) {
               JSONObject tableDetails = usersTable.getJSONObject(i);
               String tableName = tableDetails.getString("TABLE_NAME");
               int usersCount = QueryUtil.getRowsCount(query + tableName);
               count += usersCount;
            }
         }

         if (count != -1) {
            adObjects.put("NO_OF_USERS", String.valueOf(count));
         }

         count = QueryUtil.getRowsCount(query + "ADSMDOMAINCONFIGURATION");
         if (count != -1) {
            adObjects.put("NO_OF_DOMAINS", String.valueOf(count));
         }

         count = QueryUtil.getRowsCount(query + "ADSMGROUPGENERALDETAILS");
         if (count != -1) {
            adObjects.put("NO_OF_GROUPS", String.valueOf(count));
         }

         count = QueryUtil.getRowsCount(query + "ADSMOUDETAILS");
         if (count != -1) {
            adObjects.put("NO_OF_OU", String.valueOf(count));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while calling getADObjectsCount method " + var9.getMessage(), (Throwable)var9);
      }

      return adObjects;
   }

   public static String getLicenseType() {
      try {
         LicenseManager licenseManager = LicenseManager.getInstance();
         return licenseManager == null
            ? "NA"
            : (
               licenseManager.isTrial()
                  ? "TRIAL_EDITION"
                  : (
                     licenseManager.isStandard()
                        ? "STANDARD_EDITION"
                        : (licenseManager.isProfessional() && !licenseManager.isFree() ? "PROFESSIONAL_EDITION" : "FREE_EDITION")
                  )
            );
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception in getLicenseType : " + var1.getMessage(), (Throwable)var1);
         return "NA";
      }
   }

   public static String getOriginBuildNumber() {
      String originBuild = null;

      try {
         originBuild = ADSSPPersUtil.getSyMParameter("ORIGIN_BUILD_NUMBER");
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in getOriginBuildNumber : " + var2.getMessage(), (Throwable)var2);
      }

      return originBuild != null ? originBuild : "NA";
   }
}
