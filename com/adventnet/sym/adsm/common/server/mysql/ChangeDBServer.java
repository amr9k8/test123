package com.adventnet.sym.adsm.common.server.mysql;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.adssp.server.db.adapter.ADSSPPostgresDBAdapter;
import com.manageengine.adssp.server.util.CommonUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ChangeDBServer {
   private static final String DEFAULT_PGSQL_DATABASE = "template1";

   public static void main(String[] args) throws Exception {
      Starter.LoadJars();
      if (args.length == 1) {
         if (!"--console".equals(args[0].trim())) {
            ChangeDBServerGUI.main(args);
         }
      } else if (args.length == 0) {
         ChangeDBServerGUI.main(args);
      }
   }

   public static String createDB(
      String stype, String server, String port, String dbName, boolean isWinAuthType, String domain, String user, String pword, Boolean sslConnection
   ) throws Exception {
      String conUrl = getConnectionURL(stype, server, port, isWinAuthType, domain, sslConnection);
      if (stype.equalsIgnoreCase("mysql")) {
         return executeQuery(conUrl, user, pword, "create database " + dbName + " DEFAULT CHARACTER SET utf8 DEFAULT COLLATE utf8_general_ci");
      } else {
         return stype.equalsIgnoreCase("mssql")
            ? executeQuery(conUrl, user, pword, "create database [" + dbName + "]")
            : executeQuery(conUrl + "template1", user, pword, "create database " + dbName);
      }
   }

   public static String getActiveDB() throws Exception {
      String stype = "mssql";
      String driverName = getPropertyValue("drivername");
      if (driverName.equals("org.gjt.mm.mysql.Driver")) {
         stype = "mysql";
      } else if (driverName.equals("org.postgresql.Driver")) {
         stype = "postgres";
      }

      return stype;
   }

   public static String getPropertyValue(String key) throws Exception {
      FileInputStream fis = null;
      String dbfile = System.getProperty("SERVER_HOME") + File.separator + "conf" + File.separator + "database_params.conf";
      if (!new File(dbfile).isFile()) {
         throw new Exception("datasource file not found [" + dbfile + "]");
      } else {
         Properties pro = new Properties();

         try {
            fis = new FileInputStream(new File(dbfile));
            pro.load(fis);
         } catch (Exception var8) {
            var8.printStackTrace();
         } finally {
            if (fis != null) {
               fis.close();
            }
         }

         return pro.getProperty(key);
      }
   }

   public static boolean isSameDBConfiguration(
      String serverType, String host, String port, String dbName, String username, String password, boolean isWinAuthType, String domain, Boolean sslConnection
   ) {
      try {
         String oldUserName = getPropertyValue("username");
         if (oldUserName != null && oldUserName.equalsIgnoreCase(username)) {
            String oldpassword = getPropertyValue("password");
            if (oldpassword == null) {
               oldpassword = "";
            }

            if (!oldpassword.equals("")) {
               oldpassword = CryptoUtil.decrypt(oldpassword, 2);
            }

            if (password.equalsIgnoreCase(oldpassword)) {
               String newConnectURL = constructConnectionURL(serverType, host, port, dbName, isWinAuthType, domain, sslConnection);
               String oldConnectURL = getPropertyValue("url");
               if (newConnectURL.equals(oldConnectURL)) {
                  return true;
               }

               if (serverType.equals("postgres") && oldConnectURL.equals(newConnectURL + "?useUnicode=true&characterEncoding=UTF-8")) {
                  return true;
               }
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return false;
   }

   public static boolean isWinAuthType() throws Exception {
      String connectionURL = getPropertyValue("url");
      return connectionURL.indexOf("Domain=") != -1;
   }

   public static boolean isSSLEnabled() throws Exception {
      String connectionURL = getPropertyValue("url");
      return connectionURL.indexOf("encrypt=") != -1;
   }

   public static HashMap<String, String> getDBDetails(String selectedServer) throws Exception {
      HashMap<String, String> hash = new LinkedHashMap<>();
      String activeDB = getActiveDB();
      String connectionURL = getPropertyValue("url");
      String userName = getPropertyValue("username");
      String dbName = "";
      String dbServer = "localhost";
      String port = "";
      if ("mysql".equals(activeDB) && selectedServer.equals("mysql")) {
         dbServer = connectionURL.substring(connectionURL.indexOf("://") + 3, connectionURL.lastIndexOf(":"));
         port = connectionURL.substring(connectionURL.indexOf(dbServer) + dbServer.length() + 1, connectionURL.lastIndexOf("/"));
         dbName = connectionURL.substring(connectionURL.indexOf(port) + port.length() + 1, connectionURL.indexOf("?"));
      } else if ("mssql".equals(activeDB) && selectedServer.equals("mssql")) {
         dbServer = connectionURL.substring(connectionURL.indexOf("://") + 3, connectionURL.lastIndexOf(":"));
         port = connectionURL.substring(connectionURL.indexOf(dbServer) + dbServer.length() + 1, connectionURL.indexOf(";"));
         if (connectionURL.indexOf("Domain=") != -1) {
            dbName = connectionURL.substring(connectionURL.indexOf("DatabaseName=") + 13, connectionURL.indexOf(";Domain="));
            String domainName = connectionURL.substring(
               connectionURL.indexOf("Domain") + 7,
               connectionURL.indexOf(";useNTLMv2=") >= 0 ? connectionURL.indexOf(";useNTLMv2=") : connectionURL.indexOf(";integratedSecurity=")
            );
            hash.put("DOMAINNAME", domainName);
         } else {
            dbName = connectionURL.substring(connectionURL.indexOf("DatabaseName=") + 13, connectionURL.length());
         }

         hash.put("DATABASE", dbName);
      } else if ("postgres".equals(activeDB) && selectedServer.equals("postgres")) {
         dbServer = connectionURL.substring(connectionURL.indexOf("://") + 3, connectionURL.lastIndexOf(":"));
         port = connectionURL.substring(connectionURL.indexOf(dbServer) + dbServer.length() + 1, connectionURL.lastIndexOf("/"));
         dbName = connectionURL.substring(
            connectionURL.indexOf(port) + port.length() + 1, connectionURL.indexOf("?") != -1 ? connectionURL.indexOf("?") : connectionURL.length()
         );
      }

      hash.put("HOST", dbServer);
      hash.put("PORT", port);
      hash.put("DATABASE", dbName);
      hash.put("USERNAME", userName);
      return hash;
   }

   public static String getConnectionURL(String stype, String server, String port, boolean isWinAuthType, String domain, Boolean sslConnection) throws Exception {
      String dbUrl = "";
      if ("mssql".equals(stype)) {
         if (isWinAuthType) {
            dbUrl = "jdbc:sqlserver://" + server + ":" + port + ";Domain=" + domain + ";integratedSecurity=true";
         } else {
            dbUrl = "jdbc:sqlserver://" + server + ":" + port;
         }

         if (sslConnection) {
            dbUrl = dbUrl + ";encrypt=true";
         }

         Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
      } else if ("mysql".equals(stype)) {
         dbUrl = "jdbc:mysql://" + server + ":" + port + "/";
         Class.forName("org.gjt.mm.mysql.Driver");
      } else if ("postgres".equals(stype)) {
         dbUrl = "jdbc:postgresql://" + server + ":" + port + "/";
         Class.forName("org.postgresql.Driver");
      }

      return dbUrl;
   }

   public static String executeQuery(String conUrl, String user, String pword, String query) throws Exception {
      String message = "Successfully Executed !!!";
      Connection conn = null;
      Statement stmt = null;

      try {
         conn = DriverManager.getConnection(conUrl, user, pword);
         stmt = conn.createStatement();
         stmt.executeUpdate(query);
      } catch (Exception var20) {
         message = var20.getMessage();
      } finally {
         if (stmt != null) {
            try {
               stmt.close();
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }

         if (conn != null) {
            try {
               conn.close();
            } catch (Exception var18) {
               var18.printStackTrace();
            }
         }
      }

      return message;
   }

   public static String isDBServerRunning(
      String stype, String server, String port, boolean isWinAuthType, String domain, String user, String pword, Boolean sslConnection
   ) throws Exception {
      String isRunning = "yes";
      String dbUrl = null;
      if ("mssql".equals(stype)) {
         if (isWinAuthType) {
            dbUrl = "jdbc:sqlserver://" + server + ":" + port + ";Domain=" + domain + ";integratedSecurity=true";
         } else {
            dbUrl = "jdbc:sqlserver://" + server + ":" + port;
         }

         if (sslConnection) {
            dbUrl = dbUrl + ";encrypt=true";
         }

         Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
      } else if ("mysql".equals(stype)) {
         dbUrl = "jdbc:mysql://" + server + ":" + port + "/";
         Class.forName("org.gjt.mm.mysql.Driver");
      } else if ("postgres".equals(stype)) {
         dbUrl = "jdbc:postgresql://" + server + ":" + port + "/" + "template1";
         Class.forName("org.postgresql.Driver");
      }

      Connection conn = null;

      try {
         conn = DriverManager.getConnection(dbUrl, user, pword);
      } catch (Exception var15) {
         if (var15.getMessage().indexOf("refused") > 0) {
            if ("mssql".equals(stype)) {
               isRunning = "Unable to connect to the MSSQL server. Please verify the following:\n\n1)  Check whether the MSSQL server is running.\n2)  Check for correct Server Name and Port number.\n3)  Check if a firewall blocks the port "
                  + port
                  + ", on the server. \n4)  MSSQL Server is not configured to use TCP/IP. Enable TCP/IP for Remote Connections. \nNote: To check whether TCP/IP is enabled or the port is blocked, use \"telnet <server_host> <portnumber>\"\n";
            } else if ("mysql".equals(stype)) {
               isRunning = "Unable to connect to the MySQL server. Please verify the following:\n\n1)  Check whether the MySQL server is running.\n2)  Check for correct Server Name and Port number.\n3)  If the MySQL server is running on remote machine, check if a firewall blocks the port "
                  + port
                  + ", on the server.";
            } else {
               isRunning = "Unable to connect to the PgSQL server. Please verify the following:\n\n1)  Check whether the PgSQL server is running.\n2)  Check for correct Server Name and Port number.\n3)  If the PgSQL server is running on remote machine, check if a firewall blocks the port "
                  + port
                  + ", on the server.";
            }
         } else if (var15.getMessage().toLowerCase().indexOf("access denied") > 0) {
            isRunning = "Access denied :-( please check the User name and password";
         } else if (var15.getMessage().toLowerCase().indexOf("port out of range") > 0) {
            isRunning = "Out of range :-( Invalid port number";
         } else if (var15.getMessage().toLowerCase().indexOf("unknownhost") > 0) {
            isRunning = "Unknown Host " + server + " : Please check the server name you have entered";
         } else if (var15.getMessage().toLowerCase().indexOf("unable to find valid certification path") > 0) {
            isRunning = "Please add the MS SQL SSL certificate in ADSelfService Plus' Java KeyStore";
         } else {
            isRunning = var15.getMessage();
         }
      } finally {
         if (conn != null && !conn.isClosed()) {
            conn.close();
         }
      }

      return isRunning;
   }

   public void updateDBConfigFile(
      String server,
      String host,
      String port,
      String dbName,
      boolean isWinAuthType,
      String domain,
      String user,
      String pwd,
      String serverdir,
      Boolean sslConnection
   ) throws Exception {
      Properties updatedDBConfig = new Properties();
      String connectionUrl = null;
      String driverName = null;
      String passWord = null;
      String dbAdapter = null;
      String sqlGenerator = null;
      String exceptionSorter = null;
      String dbParmasFile = System.getProperty("SERVER_HOME") + File.separator + "conf" + File.separator + "database_params.conf";
      String dbPersistenceConfFile = System.getProperty("SERVER_HOME")
         + File.separator
         + "conf"
         + File.separator
         + "Persistence"
         + File.separator
         + "persistence-configurations.xml";
      if (pwd != null && !pwd.equals("")) {
         passWord = CryptoUtil.encrypt(pwd, 2);
      }

      if ("mysql".equals(server)) {
         connectionUrl = "jdbc:mysql://" + host + ":" + port + "/" + dbName + "?useUnicode=true&characterEncoding=UTF-8&jdbcCompliantTruncation=false";
         driverName = "org.gjt.mm.mysql.Driver";
         dbAdapter = "com.adventnet.db.adapter.mysql.MysqlDBAdapter";
         sqlGenerator = "com.adventnet.db.adapter.mysql.MysqlSQLGenerator";
         exceptionSorter = "com.adventnet.db.adapter.mysql.MysqlExceptionSorter";
         if (passWord != null) {
            updatedDBConfig.setProperty("password", passWord);
         }
      } else if ("mssql".equals(server)) {
         connectionUrl = "jdbc:sqlserver://" + host + ":" + port;
         if (sslConnection) {
            connectionUrl = connectionUrl + ";encrypt=true";
         }

         connectionUrl = connectionUrl + ";DatabaseName=" + dbName;
         if (isWinAuthType) {
            connectionUrl = connectionUrl + ";Domain=" + domain + ";integratedSecurity=true";
         }

         driverName = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
         dbAdapter = "com.adventnet.db.adapter.mssql.MssqlDBAdapter";
         sqlGenerator = "com.adventnet.db.adapter.mssql.MssqlSQLGenerator";
         exceptionSorter = "com.adventnet.db.adapter.mssql.MssqlExceptionSorter";
         if (passWord != null) {
            updatedDBConfig.setProperty("password", passWord);
         }
      } else if ("postgres".equals(server)) {
         connectionUrl = "jdbc:postgresql://" + host + ":" + port + "/" + dbName + "?charSet=UTF-8";
         driverName = "org.postgresql.Driver";
         dbAdapter = "com.adventnet.db.adapter.postgres.PostgresDBAdapter";
         sqlGenerator = "com.adventnet.db.adapter.postgres.PostgresSQLGenerator";
         exceptionSorter = "com.adventnet.db.adapter.postgres.PostgresExceptionSorter";
         if (passWord != null) {
            updatedDBConfig.setProperty("password", passWord);
         }
      }

      this.updateXMLFile(server, dbPersistenceConfFile);
      updatedDBConfig.setProperty("minsize", "1");
      updatedDBConfig.setProperty("maxsize", "20");
      updatedDBConfig.setProperty("transaction_isolation", "TRANSACTION_READ_COMMITTED");
      updatedDBConfig.setProperty("url", connectionUrl);
      updatedDBConfig.setProperty("drivername", driverName);
      updatedDBConfig.setProperty("username", user);
      updatedDBConfig.setProperty("dbadapter", dbAdapter);
      updatedDBConfig.setProperty("sqlgenerator", sqlGenerator);
      updatedDBConfig.setProperty("exceptionsorterclassname", exceptionSorter);
      OutputStream out = new FileOutputStream(dbParmasFile);
      Enumeration e = updatedDBConfig.keys();

      while (e.hasMoreElements()) {
         String key = (String)e.nextElement();
         String configLine = key + " = " + updatedDBConfig.getProperty(key) + "\n";
         byte[] buf = configLine.getBytes();
         out.write(buf);
      }

      out.close();
   }

   private void updateXMLFile(String newDBServer, String serverdir) throws Exception {
      String value = "false";
      String dbCrachHandler = "postgres".equals(newDBServer)
         ? "com.adventnet.db.adapter.postgres.PostgresExceptionSorter"
         : "com.adventnet.db.adapter.mysql.MysqlExceptionSorter";
      if ("mssql".equals(newDBServer)) {
         dbCrachHandler = "com.adventnet.db.adapter.mssql.MssqlExceptionSorter";
      }

      String productHome = System.getProperty("SERVER_HOME");
      if (productHome == null) {
         productHome = System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
      }

      String productConfigFile = productHome + File.separator + "conf" + File.separator + "product-config.xml";
      if (new File(productConfigFile).exists()) {
         HashMap<String, String> confNameVsValue = new HashMap<>();
         confNameVsValue.put("DBName", newDBServer);
         confNameVsValue.put("StartDBServer", "false");
         confNameVsValue.put("DSAdapter", newDBServer);
         if (PersistenceInitializer.getConfigurationValue("DBCrashHandler") != null) {
            confNameVsValue.put("DBCrashHandler", dbCrachHandler);
         }

         ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
      } else {
         DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
         Document doc = docBuilder.parse(new FileInputStream(serverdir));
         NodeList attributes = doc.getElementsByTagName("configuration");

         for (int i = 0; i < attributes.getLength(); i++) {
            Element ele = (Element)attributes.item(i);
            String attributeName = ele.getAttribute("name");
            if ("DBName".equals(attributeName)) {
               ele.setAttribute("value", newDBServer);
            }

            if ("StartDBServer".equals(attributeName)) {
               ele.setAttribute("value", value);
            }

            if ("DSAdapter".equals(attributeName)) {
               ele.setAttribute("value", newDBServer);
            }

            if ("DBCrashHandler".equals(attributeName)) {
               ele.setAttribute("value", dbCrachHandler);
            }
         }

         Transformer transformer = TransformerFactory.newInstance().newTransformer();
         transformer.setOutputProperty("indent", "yes");
         StreamResult result = new StreamResult(new File(serverdir));
         DOMSource source = new DOMSource(doc);
         transformer.transform(source, result);
      }
   }

   public static String checkBCPFiles() {
      String bcpError = "BCP OK";
      String mysqlDir = System.getProperty("SERVER_HOME") + File.separator + "bin" + File.separator;
      File bcpexe = new File(mysqlDir + "bcp.exe");
      File bcprll = new File(mysqlDir + "bcp.rll");
      if (bcpexe.exists() && bcprll.exists()) {
         BufferedReader in = null;

         try {
            Process p = new ProcessBuilder("cmd", "/c", "..\\bin\\bcp.exe", "-?").start();
            in = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String bcpOut = in.readLine();
            if (bcpOut == null) {
               bcpError = "SQL Native Client";
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         } finally {
            if (in != null) {
               try {
                  in.close();
               } catch (Exception var14) {
                  var14.printStackTrace();
               }
            }
         }
      } else {
         bcpError = "adssp.system.dbconfig.copy_paste_bcp_files";
      }

      return bcpError;
   }

   private static String executeBCPQuery(String serverName, boolean isWinAuthType, String userName, String pwd, String query) {
      String output = "";
      List<String> commandToExecute = new ArrayList<>(Arrays.asList("cmd", "/c", "..\\bin\\bcp.exe", query, "queryout", "query.out", "-S", serverName, "-c"));
      if (isWinAuthType) {
         commandToExecute.add("-T");
      } else {
         commandToExecute.add("-U");
         commandToExecute.add(userName);
         commandToExecute.add("-P");
         commandToExecute.add(pwd);
      }

      BufferedReader in = null;

      try {
         Process p = new ProcessBuilder(commandToExecute).start();
         in = new BufferedReader(new InputStreamReader(p.getInputStream()));
         String line = "";

         while ((line = in.readLine()) != null) {
            output = output + line;
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      } finally {
         if (in != null) {
            try {
               in.close();
            } catch (Exception var17) {
               var17.printStackTrace();
            }
         }
      }

      return output;
   }

   public static String checkBCPQuery(String serverName, boolean isWinAuthType, String userName, String pwd) {
      String queryOut = executeBCPQuery(serverName, isWinAuthType, userName, pwd, "select * from INFORMATION_SCHEMA.Tables");
      return queryOut.indexOf("Named Pipes") != -1
         ? "Please enable the option Using both TCP/IP and named pipes in Remote Connections.\n For more information click on OK"
         : "BCP OK";
   }

   public static String getLicenseType() {
      String licenseType = new String();

      try {
         String separator = File.separator;
         String license_path = System.getProperty("SERVER_HOME") + separator + "lib" + separator + "AdventNetLicense.xml";
         DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
         Document doc = docBuilder.parse(new FileInputStream(license_path));
         licenseType = ((Element)doc.getElementsByTagName("UserInfo").item(0)).getAttribute("LicenseType");
         if (licenseType.equals("Registered")) {
            licenseType = licenseType + "-" + ((Element)doc.getElementsByTagName("Product").item(0)).getAttribute("Type");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return licenseType;
   }

   private static String constructConnectionURL(
      String serverType, String host, String port, String dbName, boolean isWinAuthType, String domain, Boolean sslConnection
   ) {
      String connectionUrl = null;
      if ("mysql".equals(serverType)) {
         connectionUrl = "jdbc:mysql://" + host + ":" + port + "/" + dbName + "?useUnicode=true&characterEncoding=UTF-8";
      } else if ("mssql".equals(serverType)) {
         connectionUrl = "jdbc:sqlserver://" + host;
         if (port != null && !port.equalsIgnoreCase("")) {
            connectionUrl = connectionUrl + ":" + port;
         }

         if (isWinAuthType && domain != null) {
            connectionUrl = connectionUrl + ";DatabaseName=" + dbName + ";Domain=" + domain + ";integratedSecurity=true";
         } else {
            connectionUrl = connectionUrl + "/" + dbName;
         }

         if (sslConnection) {
            connectionUrl = connectionUrl + ";encrypt=true";
         }
      } else if ("postgres".equals(serverType)) {
         connectionUrl = "jdbc:postgresql://" + host + ":" + port + "/" + dbName;
      }

      return connectionUrl;
   }

   public static Properties getUpdatedDBParams(Hashtable destDBProps) throws Exception {
      String userName = (String)destDBProps.get("USERNAME");
      String passWord = (String)destDBProps.get("PASSWORD");
      String host = (String)destDBProps.get("HOST");
      String port = (String)destDBProps.get("PORT");
      String destDB = (String)destDBProps.get("DESTINATION_DB");
      String dbName = (String)destDBProps.get("DB_NAME");
      Boolean isWinAuthType = (Boolean)destDBProps.get("IS_WIN_AUTH");
      Boolean sslConnection = (Boolean)destDBProps.get("SSL_CONNECTION");
      return getUpdatedDBParams(destDB, host, port, dbName, userName, passWord, isWinAuthType, sslConnection);
   }

   private static Properties getUpdatedDBParams(
      String destDB, String host, String port, String dbName, String userName, String passWord, boolean isWinAuthType, boolean sslConnection
   ) throws Exception {
      Properties updatedDBConfig = new Properties();
      String connectionUrl = null;
      String driverName = null;
      String dbAdapter = null;
      String sqlGenerator = null;
      if ("mysql".equals(destDB)) {
         updatedDBConfig.setProperty("username", userName);
         connectionUrl = "jdbc:mysql://" + host + ":" + port + "/" + dbName + "?useUnicode=true&characterEncoding=UTF-8";
         driverName = "org.gjt.mm.mysql.Driver";
         dbAdapter = "com.adventnet.db.adapter.mysql.MysqlDBAdapter";
         sqlGenerator = "com.adventnet.db.adapter.mysql.MysqlSQLGenerator";
         if (passWord != null && !"".equals(passWord)) {
            updatedDBConfig.setProperty("password", passWord);
         }
      } else if ("mssql".equals(destDB)) {
         connectionUrl = "jdbc:sqlserver://" + host;
         if (port != null && !port.equalsIgnoreCase("")) {
            connectionUrl = connectionUrl + ":" + port;
         }

         connectionUrl = connectionUrl + ";DatabaseName=" + dbName;
         if (isWinAuthType) {
            connectionUrl = connectionUrl + ";integratedSecurity=true";
         }

         if (!isWinAuthType) {
            updatedDBConfig.setProperty("username", userName);
            if (passWord != null && !"".equals(passWord)) {
               updatedDBConfig.setProperty("password", CryptoUtil.encrypt(passWord));
            }
         }

         if (sslConnection) {
            connectionUrl = connectionUrl + ";encrypt=true";
         }

         driverName = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
         dbAdapter = "com.adventnet.db.adapter.mssql.MssqlDBAdapter";
         sqlGenerator = "com.adventnet.db.adapter.mssql.MssqlSQLGenerator";
         updatedDBConfig.setProperty("exceptionsorterclassname", "com.adventnet.db.adapter.mssql.MssqlExceptionSorter");
      } else if ("postgres".equals(destDB)) {
         updatedDBConfig.setProperty("username", userName);
         connectionUrl = "jdbc:postgresql://" + host + ":" + port + "/" + dbName + "?useUnicode=true&characterEncoding=UTF-8";
         driverName = "org.postgresql.Driver";
         dbAdapter = "com.adventnet.db.adapter.postgres.PostgresDBAdapter";
         sqlGenerator = "com.adventnet.db.adapter.postgres.PostgresSQLGenerator";
         if (passWord != null && !"".equals(passWord)) {
            updatedDBConfig.setProperty("password", passWord);
         }

         updatedDBConfig.setProperty("exceptionsorterclassname", "com.adventnet.db.adapter.postgres.PostgresExceptionSorter");
      }

      updatedDBConfig.setProperty("minsize", "1");
      updatedDBConfig.setProperty("maxsize", "20");
      updatedDBConfig.setProperty("transaction_isolation", "TRANSACTION_READ_COMMITTED");
      updatedDBConfig.setProperty("url", connectionUrl);
      updatedDBConfig.setProperty("drivername", driverName);
      updatedDBConfig.setProperty("dbadapter", dbAdapter);
      updatedDBConfig.setProperty("sqlgenerator", sqlGenerator);
      return updatedDBConfig;
   }

   public static boolean validateVersion(
      String serverType, String host, String port, String dbName, String domain, String user, String password, boolean isWinAuthType, boolean sslConnection
   ) {
      Connection conn = null;
      boolean isVersionCompatible = true;

      try {
         String conUrl = getConnectionURL(serverType, host, port, isWinAuthType, domain, sslConnection);
         conn = DriverManager.getConnection(conUrl, user, password);
         Properties dbProps = getUpdatedDBParams(serverType, host, port, dbName, user, password, isWinAuthType, sslConnection);
         DBAdapter dbAdapter = PersistenceInitializer.createDBAdapter(dbProps);
         dbAdapter.initialize(dbProps);
         switch (serverType) {
            case "postgres":
               DatabaseMetaData dbm = conn.getMetaData();
               Float dbVer = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
               if (dbVer >= ADSSPPostgresDBAdapter.MAX_DB_VERSION_EXCLUSIVE) {
                  isVersionCompatible = false;
                  break;
               }
            case "mssql":
            case "mysql":
               isVersionCompatible = dbAdapter.validateVersion(conn);
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         CommonUtil.closeResources(new Object[]{conn});
      }

      return isVersionCompatible;
   }
}
