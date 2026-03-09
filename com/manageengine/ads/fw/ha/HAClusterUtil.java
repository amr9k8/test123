package com.manageengine.ads.fw.ha;

import com.adventnet.db.adapter.postgres.PostgresConfUtil;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.db.adapter.postgres.ADSPostgresConfUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class HAClusterUtil extends HAConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static ArrayList<String> msSqlDrivers = new ArrayList<>(
      Arrays.asList("net.sourceforge.jtds.jdbc.Driver", "com.microsoft.sqlserver.jdbc.SQLServerDriver")
   );
   public static ArrayList<String> mySqlDrivers = new ArrayList<>(Arrays.asList("org.gjt.mm.mysql.Driver", "com.mysql.jdbc.Driver"));
   public static ArrayList<String> pgsqlDrivers = new ArrayList<>(Arrays.asList("org.postgresql.Driver"));

   public static String encodeBase64Param(String param) {
      byte[] paramBytes = param.getBytes();
      return Base64.encodeBase64URLSafeString(paramBytes);
   }

   public static String decodeBase64Param(String base64Param) {
      byte[] paramBytes = Base64.decodeBase64(base64Param);
      return new String(paramBytes);
   }

   public static int runAsAdmin(String cmd, String params) throws Exception {
      String runAsExe = getFilePath(HA_RUN_AS_ADMIN);
      ProcessBuilder pb = new ProcessBuilder(runAsExe, cmd, params, "replace");
      Process process = pb.start();
      return process.waitFor();
   }

   public static JSONObject createCluster(String server, JSONObject clusterSettings) throws JSONException {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         String publicIp = clusterSettings.optString("PUBLIC_IP", null);
         JSONObject localIp = clusterSettings.getJSONObject(server + "_LOCAL_IP");
         editPublicIpInWrapper(true, publicIp);
         editFOSConf(server, clusterSettings);
         if (server.equalsIgnoreCase("MASTER")) {
            String dbType = PersistenceInitializer.getConfigurationValue("DBName");
            File postgresConfFile = new File(getFilePath(HA_POSTGRES_CONF));
            File postgresHBAFile = new File(getFilePath(HA_POSTGRES_HBA));
            String authMode = ADSPostgresConfUtil.getAuthMode();
            if (dbType.equalsIgnoreCase("Postgres") && postgresConfFile.exists() && postgresHBAFile.exists()) {
               try {
                  String slaveIp = CommonUtil.getIPAddress((String)clusterSettings.get("SLAVE_SERVER_NAME"));
                  String masterIp = CommonUtil.getIPAddress((String)clusterSettings.get("MASTER_SERVER_NAME"));
                  PostgresConfUtil.grantAccessForHost(slaveIp + "/32", "all", "all", authMode, "host", true);
                  PostgresConfUtil.grantAccessForHost(masterIp + "/32", "all", "all", authMode, "host", true);
                  PostgresConfUtil.grantAccessForHost(publicIp + "/32", "all", "all", authMode, "host", true);
                  updateLineInFile(getFilePath(HA_POSTGRES_CONF), "#listen_addresses = 'localhost'", "listen_addresses = '*'");
               } catch (Exception var11) {
                  logger.log(Level.SEVERE, "Exception while updating HA_POSTGRES_HBA & HA_POSTGRES_CONF file" + var11.getMessage());
               }
            }

            status.put("DB_CONF", getDBConf(localIp.optString("LOCAL_IP", null)));
         } else {
            JSONObject dbConf = clusterSettings.getJSONObject("DB_CONF");
            setDBConf(dbConf);
            if (clusterSettings.has("WRAPPER_PROPS")) {
               updateWrapperProperties(clusterSettings.getJSONObject("WRAPPER_PROPS"));
            }
         }

         File mssp = new File(getFilePath(HA_MSSP));
         File msspBackup = new File(getFilePath(HA_MSSP_BACKUP));
         FileUtils.copyFile(msspBackup, mssp);
         status.put("STATUS", "success");
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in HAClusterUtil.createCluster(" + server + ",clusterSettings) -> " + var12.getMessage());
         status.put("STATUS", "error");
      }

      return status;
   }

   public static JSONObject deleteCluster(String server, JSONObject clusterSettings) throws Exception {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         File msspFile = new File(getFilePath(HA_MSSP));
         if (msspFile.exists()) {
            DocumentBuilderFactory docBF = DocumentBuilderFactory.newInstance();
            DocumentBuilder docB = docBF.newDocumentBuilder();
            Document doc = docB.parse(msspFile);
            NodeList nodeList = doc.getElementsByTagName("ModuleStartStopProcessor");

            for (int i = 0; i < nodeList.getLength(); i++) {
               Node processNode = nodeList.item(i).getAttributes().getNamedItem("PROCESSOR_NAME");
               Node fosNode = nodeList.item(i);
               if (processNode != null && processNode.getNodeValue().equalsIgnoreCase("FOS")) {
                  FileWriter writer = null;

                  try {
                     fosNode.getParentNode().removeChild(fosNode);
                     TransformerFactory factory = TransformerFactory.newInstance();
                     Transformer transformer = factory.newTransformer();
                     transformer.setOutputProperty("indent", "yes");
                     DOMSource domSource = new DOMSource(doc.getDocumentElement());
                     writer = new FileWriter(msspFile);
                     StreamResult streamResult = new StreamResult(writer);
                     transformer.transform(domSource, streamResult);
                     if (writer != null) {
                        writer.flush();
                     }
                  } catch (Exception var22) {
                     logger.log(Level.INFO, "Exception while writing file ", (Throwable)var22);
                  } finally {
                     CommonUtil.closeSilently(writer);
                  }
               }
            }
         }

         String publicIp = null;
         if (clusterSettings.has("PUBLIC_IP")) {
            publicIp = clusterSettings.optString("PUBLIC_IP", null);
         } else {
            publicIp = getPublicIpFromWrapper();
         }

         editPublicIpInWrapper(false, publicIp);
         File dbParamsBackup = new File(getFilePath(HA_DB_PARAMS) + ".old");
         File dbPersistConfBackup = new File(getFilePath(getPersistanceConfigurationFile()) + ".old");
         if (server.equalsIgnoreCase("SLAVE") && dbParamsBackup.exists()) {
            File dbParamsFile = new File(getFilePath(HA_DB_PARAMS));
            FileUtils.copyFile(dbParamsBackup, dbParamsFile);
            dbParamsBackup.delete();
         }

         File dbPersistConf = new File(getFilePath(getPersistanceConfigurationFile()));
         if (server.equalsIgnoreCase("SLAVE") && dbPersistConfBackup.exists()) {
            FileUtils.copyFile(dbPersistConfBackup, dbPersistConf);
            dbPersistConfBackup.delete();
         } else if (server.equalsIgnoreCase("SLAVE")) {
            dbPersistConf.renameTo(new File(getFilePath(getPersistanceConfigurationFile()) + ".bak"));
         }

         status.put("STATUS", "success");
         if (server.equalsIgnoreCase("MASTER")) {
            String secondaryServerName = CommonUtil.getProductParamValue("HA_SLAVE_SERVER_NAME");

            try {
               String dbType = PersistenceInitializer.getConfigurationValue("DBName");
               File postgresConfFile = new File(getFilePath(HA_POSTGRES_CONF));
               File postgresHBAFile = new File(getFilePath(HA_POSTGRES_HBA));
               if (dbType.equalsIgnoreCase("Postgres") && postgresConfFile.exists() && postgresHBAFile.exists()) {
                  String slaveIp = CommonUtil.getIPAddress(secondaryServerName);
                  PostgresConfUtil.revokeAccessForHost(slaveIp + "/32", "all", true);
                  PostgresConfUtil.revokeAccessForHost(publicIp + "/32", "all", true);
               }
            } catch (Exception var21) {
               logger.log(Level.INFO, "Exception in revokeAccessForHost " + var21.getMessage());
            }

            String shareName = CommonUtil.getProductName().replace(" ", "");
            disableFileSharing(shareName);
            CommonUtil.removeProductParam(CommonUtil.getProductId(), "HA_SLAVE_SERVER_NAME");
            disableRemoteFileSharing(secondaryServerName, shareName);
         } else {
            CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "HA_SLAVE_SERVER_NAME", clusterSettings.optString("SLAVE_SERVER_NAME", null));
         }
      } catch (Exception var24) {
         logger.log(Level.SEVERE, "Exception in HAClusterUtil.deleteCluster(" + server + ",clusterSettings) -> " + var24.getMessage());
         status.put("STATUS", "error");
      }

      return status;
   }

   public static void editFOSConf(String server, JSONObject clusterSettings) throws Exception {
      String publicIp = clusterSettings.optString("PUBLIC_IP", null);
      JSONObject localIp = clusterSettings.getJSONObject(server + "_LOCAL_IP");
      JSONObject masterDomainDetails = null;
      JSONObject slaveDomainDetails = null;
      masterDomainDetails = clusterSettings.getJSONObject("MASTER_DOMAIN_DETAILS");
      slaveDomainDetails = clusterSettings.getJSONObject("SLAVE_DOMAIN_DETAILS");
      if (server.equalsIgnoreCase("SLAVE")) {
         try {
            StartupUtil.setProductDetails("IS_HA_ENABLED", "true");
            if (clusterSettings.has("VIRTUAL_HOST_NAME")) {
               StartupUtil.setProductDetails("HOST", clusterSettings.optString("VIRTUAL_HOST_NAME", null));
            } else {
               StartupUtil.setProductDetails("HOST", clusterSettings.optString("PUBLIC_IP", null));
            }
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }

      String path = new File(new File("").getAbsolutePath()).getParent();
      String shareName = CommonUtil.getProductName().replace(" ", "");
      disableFileSharing(shareName);
      enableFileSharing(shareName, path, masterDomainDetails, slaveDomainDetails);
      ArrayList<String> fosConf = new ArrayList<>();
      fosConf.add("ha.server = " + server);
      fosConf.add("http.poll.enabled = true");
      fosConf.add("http.poll.URI = /fos/statuscheck");
      fosConf.add("http.poll.interval = 20");
      fosConf.add("http.poll.retrycount = 2");
      fosConf.add("http.poll.protocol = " + clusterSettings.optString("MASTER_SERVER_PROTOCOL", null));
      fosConf.add("http.poll.connectorport = " + clusterSettings.get("MASTER_SERVER_PORT"));
      fosConf.add("http.poll.hostnameverifierclass = com.manageengine.ads.fw.ssl.HostVerifier");
      fosConf.add("publicIP.enabled = true");
      fosConf.add("publicIP.ipaddr = " + publicIp);
      fosConf.add("publicIP.Ifname = " + localIp.optString("LOCAL_IP_ADAPTER_NAME", null));
      fosConf.add("publicIP.netmask = " + localIp.optString("LOCAL_IP_MASK", null));
      FileUtils.writeLines(new File(getFilePath(HA_FOS)), "UTF-8", fosConf);
      setReplicationsettings(HAHandler.getFileReplicationSettings());
   }

   public static void setReplicationsettings(JSONObject fileRep) throws Exception {
      String shareName = CommonUtil.getProductName().replace(" ", "");
      Properties replicationProp = new Properties();
      replicationProp.load(new FileInputStream(new File(getFilePath(HA_FOS))));
      double vistaAbove = Double.parseDouble("6.0");
      String os = System.getProperty("os.name").toLowerCase();
      double osVersion = Double.parseDouble(System.getProperty("os.version"));
      boolean haRepEnabled = fileRep.getBoolean("IS_REPLICATION_ENABLED");
      createFolders(fileRep.optString("MIRROR_DIR_LIST").split(","));
      createFolders(fileRep.optString("COPY_DIR_LIST").split(","));
      if (os.indexOf("win") >= 0 && osVersion >= vistaAbove && haRepEnabled) {
         if (ObjectFactory.getServiceProperty("ha.custom_file_repl_handler") != null) {
            replicationProp.setProperty("repl.handler", ObjectFactory.getServiceProperty("ha.custom_file_repl_handler"));
         }

         replicationProp.setProperty("repl.enabled", String.valueOf(haRepEnabled));
         replicationProp.setProperty("repl.remoteinstallationDir", shareName);
         replicationProp.setProperty("repl.scheduledelay", fileRep.optString("REPLICATION_SCHEDULE", null));
         replicationProp.setProperty("repl.mirrorlist", fileRep.optString("MIRROR_DIR_LIST", null));
         replicationProp.setProperty("repl.copylist", fileRep.optString("COPY_DIR_LIST", null));
         replicationProp.setProperty("repl.copy.excludedir", fileRep.optString("COPY_EXCLUDE_DIR_LIST", null));
         replicationProp.setProperty("repl.copy.excludefile", fileRep.optString("COPY_EXCLUDE_FILES_LIST", null));
         replicationProp.store(new FileOutputStream(new File(getFilePath(HA_FOS))), null);
      }
   }

   private static void createFolders(String[] list) {
      for (String dir : list) {
         File file = new File(getFilePath(dir.split(":")[1]));
         if (!file.exists()) {
            file.mkdir();
         }
      }
   }

   public static void setDBConf(JSONObject dbConf) throws Exception {
      FileUtils.copyFile(new File(getFilePath(HA_DB_PARAMS)), new File(getFilePath(HA_DB_PARAMS) + ".old"));
      backUpPersistanceConfiguration();
      JSONObject dbParams = dbConf.getJSONObject("DB_PARAMS");
      ArrayList<String> linesToAdd = constructDBprop(dbParams);
      FileUtils.writeLines(new File(getFilePath(HA_DB_PARAMS)), "UTF-8", linesToAdd);
      JSONObject confValueJson = dbConf.getJSONObject("DB_PERSISTANCE_CONF");
      JSONObject propValueJson = dbConf.getJSONObject("DB_PERSISTANCE_PROP");
      HashMap<String, String> confVsValue = JSONUtil.convertJSONToMap(confValueJson);
      HashMap<String, Properties> propVsValue = new HashMap<>();

      for (String key : propValueJson.keySet()) {
         JSONObject jsonValue = propValueJson.optJSONObject(key);
         Properties props = new Properties();

         for (String propKey : jsonValue.keySet()) {
            props.setProperty(propKey, jsonValue.optString(propKey));
         }

         propVsValue.put(key, props);
      }

      ConfigurationParser.writeExtendedPersistenceConfFile(confVsValue, propVsValue, null, null);
      updatePersistanceConfiguration("StartDBServer", "false");
   }

   public static JSONObject getDBConf(String localIp) throws Exception {
      new File(getFilePath(getPersistanceConfigurationFile()));
      File dbParamsFile = new File(getFilePath(HA_DB_PARAMS));
      JSONObject dbConf = new JSONObject();
      dbConf.put("DB_TYPE", "other");
      Properties prop = FileUtil.readPropertyFile(dbParamsFile);
      JSONObject dbParams = JSONUtil.getJSONObject(prop);
      String url = dbParams.optString("url");
      url = url.replaceFirst("localhost", localIp);
      dbParams.put("url", url);
      splitDBUrl(dbParams);
      boolean isBundledDB = PersistenceInitializer.getConfigurationValue("StartDBServer").equalsIgnoreCase("true");
      if (isBundledDB && pgsqlDrivers.contains(dbParams.optString("drivername"))) {
         dbConf.put("DB_TYPE", "Postgres");
         JSONObject urlParams = dbParams.getJSONObject("url");
         String port = urlParams.optString("port", null);
         String serviceName = CommonUtil.getProductName().replace(" ", "") + "Postgres";
         installPostgresService(serviceName, port);
         backUpPersistanceConfiguration();
         updatePersistanceConfiguration("StartDBServer", "false");
      }

      dbConf.put("DB_PARAMS", dbParams);
      String customerConfig = System.getProperty("server.home") + File.separator + "conf" + File.separator + "customer-config.xml";
      ConfigurationParser parser = new ConfigurationParser(customerConfig);
      HashMap<String, String> confVsValue = new HashMap<>();
      confVsValue.putAll(parser.getConfigurationValues());
      new HashMap();
      HashMap<String, Properties> confVsProps = parser.getConfigurationProps();
      JSONObject confJson = new JSONObject(confVsValue);
      JSONObject propJson = new JSONObject(confVsProps);
      dbConf.put("DB_PERSISTANCE_CONF", confJson);
      dbConf.put("DB_PERSISTANCE_PROP", propJson);
      return dbConf;
   }

   public static void backUpPersistanceConfiguration() throws Exception {
      FileUtils.copyFile(new File(getFilePath(getPersistanceConfigurationFile())), new File(getFilePath(getPersistanceConfigurationFile()) + ".old"));
   }

   public static void updatePersistanceConfiguration(String configName, String configValue) throws Exception {
      if (new File(getFilePath(HA_PERSIST_PRODUCT_CONF)).exists()) {
         HashMap<String, String> confNameVsValue = new HashMap<>();
         confNameVsValue.put(configName, configValue);
         ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
      } else if (configName.equalsIgnoreCase("StartDBServer")) {
         if (configValue.equalsIgnoreCase("false")) {
            updateLineInFile(
               getFilePath(HA_PERSIST_CONF),
               "<configuration name=\"StartDBServer\" value=\"true\"/>",
               "<configuration name=\"StartDBServer\" value=\"false\"/>"
            );
         } else {
            updateLineInFile(
               getFilePath(HA_PERSIST_CONF),
               "<configuration name=\"StartDBServer\" value=\"false\"/>",
               "<configuration name=\"StartDBServer\" value=\"true\"/>"
            );
         }
      }
   }

   public static void installPostgresService(String serviceName, String port) throws Exception {
      String haPGStartupHeader = "# HA Postgres service startup";
      removePreLaunchEntriesInWrapper();
      if (!findLineInFile(getFilePath(HA_WRAPPER), haPGStartupHeader)) {
         removePostgresService(serviceName);
         logger.log(Level.INFO, "HAClusterUtil.installPostgresService(port) -> serviceName : " + serviceName);
         String path = new File(new File("").getAbsolutePath()).getParent();
         logger.log(Level.INFO, "HAClusterUtil.installPostgresService(port) -> path : " + path);
         String pgServiceCmd = ".." + File.separator + "pgsql" + File.separator + "bin" + File.separator + "pg_ctl.exe";
         String pgServiceCmdParams = "register -N "
            + serviceName
            + " -D '"
            + path
            + ""
            + File.separator
            + "pgsql"
            + File.separator
            + "data' -o '-p"
            + port
            + "'";
         int errorCode = runAsAdmin(pgServiceCmd, pgServiceCmdParams);
         if (errorCode != 0) {
            logger.log(Level.SEVERE, "HAClusterUtil.installPostgresService(port) -> errorCode : " + errorCode);
         }

         if (CommonUtil.getProductParamBooleanValue(CommonUtil.getProductId(), "SKIP_PGSERVICE_STARTUP_IN_WRAPPER")) {
            logger.log(Level.INFO, "Skipped postgres service startup in wrapper");
         } else {
            ArrayList<String> wrapperCommands = new ArrayList<>();
            wrapperCommands.add("\n" + haPGStartupHeader);
            wrapperCommands.add("#properties.on_overwrite.loglevel=DEBUG");
            wrapperCommands.add("wrapper.event.jvm_prelaunch.command.argv.1=.." + File.separator + "bin" + File.separator + "RunAsAdmin.exe");
            wrapperCommands.add("wrapper.event.jvm_prelaunch.command.argv.2=\"net\"");
            wrapperCommands.add("wrapper.event.jvm_prelaunch.command.argv.3=\"start " + serviceName + "\"");
            wrapperCommands.add("wrapper.event.jvm_prelaunch.command.block=TRUE");
            wrapperCommands.add("wrapper.event.jvm_prelaunch.command.on_exit.0=CONTINUE");
            wrapperCommands.add("wrapper.event.jvm_prelaunch.command.on_exit.default=CONTINUE");
            FileUtils.writeLines(new File(getFilePath(HA_WRAPPER)), "UTF-8", wrapperCommands, true);
         }
      }
   }

   public static void removePreLaunchEntriesInWrapper() throws Exception {
      String changeJREHeader = "# For jre upgradation";
      if (findLineInFile(getFilePath(HA_WRAPPER), changeJREHeader)) {
         ArrayList<String> wrapperCommands = new ArrayList<>();
         wrapperCommands.add(changeJREHeader);
         wrapperCommands.add("wrapper.event.jvm_prelaunch.command.argv.1=..\\bin\\adsf\\ADSChangeJRE.bat");
         wrapperCommands.add("wrapper.event.jvm_prelaunch.command.block=TRUE");
         wrapperCommands.add("wrapper.event.jvm_prelaunch.command.block.timeout=20");
         wrapperCommands.add("wrapper.event.jvm_prelaunch.command.on_exit.0=CONTINUE");
         wrapperCommands.add("wrapper.event.jvm_prelaunch.command.on_exit.default=CONTINUE");
         removeLinesFromFile(getFilePath(HA_WRAPPER), wrapperCommands);
      }
   }

   public static void editPublicIpInWrapper(boolean enable, String publicIp) throws Exception {
      ArrayList<String> wrapperCommands = new ArrayList<>();
      wrapperCommands.add("# HA remove public staticIP binding");
      wrapperCommands.add("wrapper.event.wrapper_stop.command.argv.1=.." + File.separator + "bin" + File.separator + "ipdel.exe");
      wrapperCommands.add("wrapper.event.wrapper_stop.command.argv.2=\"" + publicIp + "\"");
      wrapperCommands.add("wrapper.event.wrapper_stop.command.block=TRUE");
      wrapperCommands.add("wrapper.event.wrapper_stop.command.on_exit.0=CONTINUE");
      wrapperCommands.add("wrapper.event.wrapper_stop.command.on_exit.default=CONTINUE");
      if (enable) {
         wrapperCommands.add(0, "\n");
         FileUtils.writeLines(new File(getFilePath(HA_WRAPPER)), "UTF-8", wrapperCommands, true);
      } else {
         removeLinesFromFile(getFilePath(HA_WRAPPER), wrapperCommands);
      }
   }

   public static String getPublicIpFromWrapper() throws Exception {
      String publicIpLine = findStringInFile(getFilePath(HA_WRAPPER), "wrapper.event.wrapper_stop.command.argv.2=");
      if (publicIpLine != null) {
         String publicIp = publicIpLine.replace("wrapper.event.wrapper_stop.command.argv.2=", "");
         return publicIp.replace("\"", "");
      } else {
         return null;
      }
   }

   public static String getWrapperProperty(String propertyKey) throws Exception {
      String property = findStringInFile(getFilePath(HA_WRAPPER), propertyKey + "=");
      if (property != null) {
         String propertyVal = property.replace(propertyKey + "=", "");
         return propertyVal.replace("\"", "");
      } else {
         return null;
      }
   }

   public static JSONObject getValidLocalIp(JSONObject settings) {
      JSONObject localIp = new JSONObject();
      Properties nicDetails = ADSNativeHandler.GetNicDetails();

      try {
         String publicIp = settings.optString("PUBLIC_IP", null);
         JSONArray usedPublicIps = settings.getJSONArray("USED_PUBLIC_IPS");
         Enumeration ipList = nicDetails.keys();

         label44:
         while (ipList.hasMoreElements()) {
            String ip = (String)ipList.nextElement();
            InetAddress ipAddress = InetAddress.getByName(ip);
            if (!ipAddress.isAnyLocalAddress() && !ipAddress.isLoopbackAddress()) {
               for (int i = 0; i < usedPublicIps.length(); i++) {
                  if (ip.equalsIgnoreCase(usedPublicIps.optString(i, null))) {
                     continue label44;
                  }
               }

               Properties nicCard = (Properties)nicDetails.get(ip);
               if (CommonUtil.isSameNetwork(ip, publicIp, nicCard.getProperty("IP_MASK"))) {
                  localIp.put("LOCAL_IP", ip);
                  localIp.put("LOCAL_IP_MASK", nicCard.getProperty("IP_MASK"));
                  localIp.put("LOCAL_IP_ADAPTER_NAME", nicCard.getProperty("ADAPTER_NAME"));
                  break;
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "HAClusterUtil.getValidLocalIp(publicIp) -> Exception : " + var9);
      }

      return localIp;
   }

   public static void enableFileSharing(String shareName, String path, JSONObject masterDomainDetails, JSONObject slaveDomainDetails) throws Exception {
      boolean shareExists = false;

      try {
         String netShareCmd = "net";
         String netShareCmdParams = "share "
            + shareName
            + "='"
            + path
            + "' /grant:'"
            + masterDomainDetails.optString("DOMAIN_NAME", null)
            + "\\"
            + ADSNativeHandler.getDomainAdminsName()
            + "',FULL /grant:"
            + masterDomainDetails.optString("DOMAIN_NAME", null)
            + "\\"
            + masterDomainDetails.optString("MACHINE_NAME", null)
            + "$,FULL /grant:"
            + slaveDomainDetails.optString("DOMAIN_NAME", null)
            + "\\"
            + slaveDomainDetails.optString("MACHINE_NAME", null)
            + "$,FULL";
         logger.log(Level.INFO, "HAClusterUtil.enableFileSharing(" + shareName + ") -> netShareCmd : net " + netShareCmdParams);
         int errorCode = runAsAdmin(netShareCmd, netShareCmdParams);
         if (errorCode != 0) {
            logger.log(Level.SEVERE, "HAClusterUtil.enableFileSharing(" + shareName + ") -> errorCode : " + errorCode);
         } else {
            try {
               String sleepTime = CommonUtil.getProductParamValue("HA_SHARE_CREATION_WAIT_TIME");
               if (sleepTime != null) {
                  Thread.sleep(Integer.parseInt(sleepTime));
               } else {
                  Thread.sleep(5000L);
               }

               ProcessBuilder pb = new ProcessBuilder("cmd.exe", "/c net share " + shareName);
               if (pb.directory() == null) {
                  pb.directory(new File(System.getenv("WINDIR") + "\\system32"));
               }

               Process process = pb.start();
               process.waitFor();
               BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
               String line = reader.readLine();
               if (line != null && line.contains(shareName)) {
                  shareExists = true;
               }

               reader.close();
               process.destroy();
            } catch (Exception var13) {
               logger.log(Level.SEVERE, "HAClusterUtil -> Check Shared Folder -> Exception : " + var13.getMessage());
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "HAClusterUtil.enableFileSharing() -> exception : " + var14);
      }

      if (!shareExists) {
         throw new Exception("Share folder not created");
      }
   }

   public static void disableFileSharing(String shareName) {
      try {
         int errorCode = runAsAdmin("net", " share /delete /Y " + shareName);
         if (errorCode != 0) {
            logger.log(Level.SEVERE, "HAClusterUtil.removeFileSharing() -> errorCode : " + errorCode);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "HAClusterUtil.removeFileSharing() -> exception : " + var2);
      }
   }

   public static void disableRemoteFileSharing(String serverName, String shareName) {
      try {
         int errorCode = runAsAdmin("net", " share " + shareName + " \\\\" + serverName + " /delete /Y");
         if (errorCode != 0) {
            logger.log(Level.SEVERE, "HAClusterUtil.removeRemoteFileSharing() - > errorCode : " + errorCode);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "HAClusterUtil.removeRemoteFileSharing() - > exception : " + var3);
      }
   }

   public static void removePostgresService(String serviceName) {
      try {
         runAsAdmin("net", " stop " + serviceName);
         int errorCode = runAsAdmin("sc", " delete " + serviceName);
         if (errorCode != 0) {
            logger.log(Level.SEVERE, "HAClusterUtil.removePostgresService() -> errorCode : " + errorCode);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "HAClusterUtil.removePostgresService() -> exception : " + var2);
      }
   }

   public static Boolean findLineInFile(String fileName, String lineToFind) {
      try {
         File file = new File(fileName);

         for (String line : FileUtils.readLines(file, "UTF-8")) {
            if (line.trim().equalsIgnoreCase(lineToFind)) {
               return true;
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in HAClusterUtil.findLineInFile(" + fileName + "," + lineToFind + ") -> " + var6.getMessage());
      }

      return false;
   }

   public static void updateLineInFile(String fileName, String from, String to) throws Exception {
      File file = new File(fileName);
      String content = FileUtils.readFileToString(new File(fileName), "UTF-8");
      content = content.replaceAll(from, to);
      FileUtils.write(file, content, "UTF-8");
   }

   public static void removeLinesFromFile(String fileName, ArrayList<String> linesToRemove) throws Exception {
      File file = new File(fileName);
      List<String> lines = FileUtils.readLines(file, "UTF-8");
      List<String> updatesLines = new ArrayList<>();

      for (String line : lines) {
         if (!linesToRemove.contains(line.trim())) {
            updatesLines.add(line);
         }
      }

      FileUtils.writeLines(file, "UTF-8", updatesLines);
   }

   public static String findStringInFile(String fileName, String stringToFind) {
      try {
         File file = new File(fileName);

         for (String line : FileUtils.readLines(file, "UTF-8")) {
            line = line.trim();
            if (line.contains(stringToFind)) {
               return line;
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in HAClusterUtil.findStringInFile(" + fileName + "," + stringToFind + ") -> " + var6.getMessage());
      }

      return null;
   }

   public static void startPostgresService() {
      Properties props = StartupUtil.getProperties(HAHandler.getFilePath(HAConstants.HA_PRODUCT_CONF));
      String serviceName = props.getProperty("product.name").replace(" ", "") + "Postgres";
      startPostgresService(serviceName);
   }

   public static void startPostgresService(String serviceName) {
      try {
         runAsAdmin("net", "start " + serviceName);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static boolean isDBTypePostgres() {
      Properties props = StartupUtil.getProperties(HAHandler.getFilePath(HAConstants.HA_DB_PARAMS));
      String dbDriver = props.getProperty("drivername");
      return "org.postgresql.Driver".equalsIgnoreCase(dbDriver);
   }

   public static boolean isMSSQLNativeClientInstalled() {
      File bcpExe = new File(getFilePath(HA_BCP_EXE));
      File bcpRll = new File(getFilePath(HA_BCP_RLL));
      if (bcpExe.exists() && bcpRll.exists()) {
         BufferedReader in = null;

         boolean var5;
         try {
            Process p = Runtime.getRuntime().exec("cmd /c bcp.exe -?");
            in = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String bcpOut = in.readLine();
            if (bcpOut != null) {
               return true;
            }

            var5 = false;
         } catch (Exception var16) {
            var16.printStackTrace();
            return true;
         } finally {
            if (in != null) {
               try {
                  in.close();
               } catch (Exception var15) {
                  var15.printStackTrace();
               }
            }
         }

         return var5;
      } else {
         return false;
      }
   }

   public static void setHandshakeKey(String key) {
      Long productId = CommonUtil.getProductId();
      CommonUtil.setProductParamValue(productId.toString(), "HA_RESTART_HANDSHAKE_KEY", key);
   }

   public static String getHandshakeKey(boolean returnAndDelete) {
      String hsKey = CommonUtil.getProductParamValue("HA_RESTART_HANDSHAKE_KEY");
      if (returnAndDelete) {
         CommonUtil.removeProductParam(HAHandler.getProductId(), "HA_RESTART_HANDSHAKE_KEY");
      }

      return hsKey;
   }

   public static String getPersistanceConfigurationFile() throws Exception {
      if (new File(getFilePath(HA_PERSIST_CUSTOMER_CONF)).exists()) {
         return HA_PERSIST_CUSTOMER_CONF;
      } else if (new File(getFilePath(HA_PERSIST_PRODUCT_CONF)).exists()) {
         HashMap<String, String> confNameVsValue = new HashMap<>();
         confNameVsValue.put("StartDBServer", PersistenceInitializer.getConfigurationValue("StartDBServer"));
         confNameVsValue.put("DSAdapter", PersistenceInitializer.getConfigurationValue("DSAdapter"));
         confNameVsValue.put("DBName", PersistenceInitializer.getConfigurationValue("DBName"));
         ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
         return HA_PERSIST_CUSTOMER_CONF;
      } else {
         return HA_PERSIST_CONF;
      }
   }

   public static void updateWrapperProperties(JSONObject wrapperDetails) {
      try {
         Iterator it = wrapperDetails.keys();

         while (it.hasNext()) {
            String propName = (String)it.next();
            String fromPropLine = findStringInFile(HAHandler.getFilePath(HAConstants.HA_WRAPPER), propName);
            if (fromPropLine != null) {
               String toPropLine = propName + "=" + wrapperDetails.optString(propName, null);
               updateLineInFile(HAHandler.getFilePath(HAConstants.HA_WRAPPER), fromPropLine, toPropLine);
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static JSONObject splitDBUrl(JSONObject dbProp) {
      new JSONObject();

      try {
         String dbURL = dbProp.optString("url").replace("\\", "");
         dbURL = dbURL.replace("\\", "");
         String driver = dbProp.optString("drivername");
         String uriDelimiter = msSqlDrivers.contains(driver) ? ";" : "?";
         String paramDelimiter = msSqlDrivers.contains(driver) ? ";" : "&";
         String queryString = dbURL.contains(uriDelimiter) ? dbURL.substring(dbURL.indexOf(uriDelimiter) + 1) : dbURL;
         String Uri = dbURL.contains(uriDelimiter) ? dbURL.substring(0, dbURL.indexOf(uriDelimiter)) : dbURL;
         JSONObject jsonObject = parseDBurl(Uri);
         if (!queryString.equals(dbURL)) {
            JSONObject queryParams = new JSONObject();
            String[] params = queryString.split(paramDelimiter);

            for (String param : params) {
               queryParams.put(param.substring(0, param.indexOf("=")), param.substring(param.indexOf("=") + 1));
            }

            jsonObject.put("queryParams", queryParams);
         }

         dbProp.put("url", jsonObject);
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in the getDBUrlProp ", (Throwable)var14);
      }

      return dbProp;
   }

   private static JSONObject parseDBurl(String uriString) {
      JSONObject dbProps = new JSONObject();
      String protocol = uriString.substring(0, uriString.indexOf("://"));
      uriString = uriString.replace(protocol, "http");
      URI uri = URI.create(uriString);
      dbProps.put("host", uri.getHost());
      dbProps.put("port", uri.getPort());
      dbProps.put("databaseName", uri.getPath());
      return dbProps;
   }

   public static String contructDBurl(JSONObject dbUrl, String driver) {
      String protocol;
      if (msSqlDrivers.contains(driver)) {
         boolean isSqlDriver = driver.equals("com.microsoft.sqlserver.jdbc.SQLServerDriver");
         protocol = isSqlDriver ? "jdbc:sqlserver" : "jdbc:jtds:sqlserver";
      } else if (mySqlDrivers.contains(driver)) {
         protocol = "jdbc:mysql";
      } else {
         protocol = "jdbc:postgresql";
      }

      String uriDelimiter = msSqlDrivers.contains(driver) ? ";" : "?";
      String paramDelimiter = msSqlDrivers.contains(driver) ? ";" : "&";
      StringBuilder url = new StringBuilder();
      url.append(protocol);
      url.append("://");
      url.append(dbUrl.optString("host"));
      url.append(":");
      url.append(dbUrl.optString("port"));
      url.append(dbUrl.optString("databaseName"));
      url.append(uriDelimiter);
      JSONObject queryParams = dbUrl.has("queryParams") ? dbUrl.getJSONObject("queryParams") : null;
      if (queryParams != null) {
         Iterator<String> keys = queryParams.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            url.append(key);
            url.append("=");
            url.append(queryParams.get(key));
            url.append(paramDelimiter);
         }
      }

      url.deleteCharAt(url.length() - 1);
      return url.toString();
   }

   private static ArrayList<String> constructDBprop(JSONObject dbProp) {
      ArrayList<String> linesToAdd = new ArrayList<>();
      String url = contructDBurl(dbProp.optJSONObject("url"), dbProp.optString("drivername"));
      dbProp.put("url", url);
      Iterator<String> keys = dbProp.keys();

      while (keys.hasNext()) {
         String key = keys.next();
         linesToAdd.add(key + "=" + dbProp.get(key));
      }

      return linesToAdd;
   }
}
