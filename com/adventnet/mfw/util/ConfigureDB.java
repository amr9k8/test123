package com.adventnet.mfw.util;

import com.zoho.conf.Configuration;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ConfigureDB {
   private static String dbName;
   private static String url;
   private static String driver;
   private static String usrName;
   private static String pswd;
   private static String host;
   private static String newDB;
   private static int port;
   private static String addURL = "";
   private static boolean executeQuery = false;
   private static String createDBQuery;
   private static String charSet = "utf8";
   private static final int SUCCESS = 1;
   private static final int FAILED = 2;
   private static final int DB_ALREADY_EXISTS = 3;
   private static final int UNKNOWN_HOST = 4;
   private static final int UNKNOWN_PORT = 5;
   private static final int WRONG_USERNAME = 6;
   private static final int CON_ERROR = 7;
   private static final int CREATEDB_FAILURE = 8;
   private static final int IO_ERROR = 9;
   private static final Logger LOG = Logger.getLogger(ConfigureDB.class.getName());
   private static Connection connection = null;
   private static ResultSet rs = null;
   private static Statement stmt = null;
   private static Properties props = new Properties();

   public static void main(String[] args) {
      try {
         initialize(args);
         Class.forName(driver);
         connection = DriverManager.getConnection(url, usrName, pswd);
         stmt = connection.createStatement();
         boolean checkStatus = validate(connection);
         if (!checkStatus) {
            System.exit(2);
         }

         createDB();
         if (executeQuery) {
            executeQuery();
         }

         try {
            writeDatabaseParams();
            writePersistenceConfiguration();
         } catch (Exception var17) {
            LOG.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
            System.exit(9);
         }

         System.exit(1);
      } catch (SQLException var18) {
         LOG.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
         String err = var18.getMessage();
         String errCause = null;
         if (var18.getCause() != null) {
            errCause = var18.getCause().toString();
         }

         int errCode = var18.getErrorCode();
         String chkErrorMsg = "java.net.UnknownHostException:";
         if (err != null && err.indexOf(chkErrorMsg) >= 0 || errCause != null && errCause.indexOf(chkErrorMsg) >= 0) {
            System.exit(4);
         }

         chkErrorMsg = "java.net.ConnectException:";
         if (err != null && err.indexOf(chkErrorMsg) >= 0 || errCause != null && errCause.indexOf(chkErrorMsg) >= 0) {
            System.exit(5);
         }

         if (errCode == 1045 || errCode == 18456) {
            System.exit(6);
         }

         if (dbName.equalsIgnoreCase("postgres")) {
            chkErrorMsg = "user \"" + usrName + "\" does not exist";
            if (err != null && err.indexOf(chkErrorMsg) >= 0) {
               System.exit(6);
            }

            chkErrorMsg = "password authentication failed for user \"" + usrName + "\"";
            if (err != null && err.indexOf(chkErrorMsg) >= 0) {
               System.exit(6);
            }
         }

         System.exit(7);
      } catch (Exception var19) {
         LOG.log(Level.SEVERE, var19.getMessage(), (Throwable)var19);
      } finally {
         try {
            if (rs != null) {
               rs.close();
            }

            if (stmt != null) {
               stmt.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (Exception var16) {
            LOG.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
         }
      }
   }

   private static void initialize(String[] args) {
      dbName = args[0];
      host = args[1];
      usrName = args[2];
      pswd = args[3];
      port = Integer.valueOf(args[4]);
      newDB = args[5];
      if (pswd.equals("null")) {
         pswd = "";
      }

      if (Configuration.getString("app.home") != null) {
         String fileURL = Configuration.getString("app.home") + "/conf/configureDB.conf";
         File file = new File(fileURL);
         if (file.exists()) {
            FileInputStream fis = null;

            try {
               fis = new FileInputStream(file);
               props.load(fis);
               addURL = props.getProperty(dbName + ".addurl", "");
               charSet = props.getProperty("charset", "utf8");
               executeQuery = true;
            } catch (Exception var13) {
               LOG.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
            } finally {
               if (fis != null) {
                  try {
                     fis.close();
                  } catch (Exception var12) {
                     LOG.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
                  }
               }
            }
         }
      }

      String db = null;
      if (dbName.equalsIgnoreCase("mysql")) {
         driver = "org.gjt.mm.mysql.Driver";
         db = "mysql";
         createDBQuery = "CREATE DATABASE " + newDB + " CHARACTER SET " + charSet;
      } else if (dbName.equalsIgnoreCase("postgres")) {
         driver = "org.postgresql.Driver";
         db = "template1";
         createDBQuery = "create database \"" + newDB + "\" with encoding '" + charSet + "'";
      } else if (dbName.equalsIgnoreCase("mssql")) {
         driver = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
         db = "msdb";
         createDBQuery = "create database " + newDB;
      } else {
         LOG.fine("Unsupported DB:: " + dbName);
      }

      createURL(db);
   }

   private static boolean validate(Connection con) {
      if (dbName.equalsIgnoreCase("mysql")) {
         return validateMysql(con);
      } else {
         return dbName.equalsIgnoreCase("postgres") ? validatePgsql(con) : validateMssql(con);
      }
   }

   private static boolean validateMysql(Connection con) {
      boolean versionChk = false;

      try {
         DatabaseMetaData dbm = con.getMetaData();
         if (dbm.getDatabaseMajorVersion() == 4) {
            StringTokenizer versionTok = new StringTokenizer(dbm.getDatabaseProductVersion(), ".");
            versionTok.nextToken();
            String secondTok = versionTok.nextToken();
            if (new Integer(secondTok) > 1) {
               versionChk = true;
            } else if (new Integer(secondTok) == 1) {
               String thirdTok = versionTok.nextToken();
               thirdTok = thirdTok.substring(0, 2);
               if (new Integer(thirdTok) >= 11) {
                  versionChk = true;
               }
            }
         }

         if (!versionChk) {
            LOG.fine(
               "Trying to connect to a incompatible MYSQL "
                  + dbm.getDatabaseProductVersion()
                  + ". Only MYSQL with major version 4 and from 4.1.11  are supported"
            );
         }
      } catch (SQLException var6) {
         LOG.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return versionChk;
   }

   private static boolean validatePgsql(Connection con) {
      boolean versionChk = false;

      try {
         DatabaseMetaData dbm = con.getMetaData();
         if (dbm.getDatabaseMajorVersion() > 8) {
            versionChk = true;
         } else if (dbm.getDatabaseMajorVersion() == 8) {
            StringTokenizer versionTok = new StringTokenizer(dbm.getDatabaseProductVersion(), ".");
            versionTok.nextToken();
            String secondTok = versionTok.nextToken();
            if (new Integer(secondTok) > 0) {
               versionChk = true;
            } else {
               String thirdTok = versionTok.nextToken();
               if (new Integer(thirdTok) >= 3) {
                  versionChk = true;
               }
            }
         }

         if (!versionChk) {
            LOG.fine(
               "Trying to connect to a incompatible PostgreSQL " + dbm.getDatabaseProductVersion() + ". Only PostgreSQL version 8.0.3 and above are supported"
            );
         }
      } catch (SQLException var6) {
         LOG.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return versionChk;
   }

   private static boolean validateMssql(Connection con) {
      boolean versionChk = false;

      try {
         DatabaseMetaData dbm = con.getMetaData();
         if (dbm.getDatabaseMajorVersion() != 8 && dbm.getDatabaseMajorVersion() != 9) {
            LOG.fine("Trying to connect to a incompatible Mssql " + dbm.getDatabaseProductVersion() + ". Only Mssql-2000 and Mssql-2005 are supported");
         } else {
            versionChk = true;
         }
      } catch (SQLException var3) {
         LOG.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return versionChk;
   }

   private static void createDB() {
      try {
         stmt.execute(createDBQuery);
      } catch (SQLException var3) {
         LOG.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         if (var3.getErrorCode() == 1801 || var3.getErrorCode() == 1007) {
            LOG.fine("Database Already Exists");
            System.exit(3);
         }

         if (dbName.equalsIgnoreCase("postgres")) {
            String err = var3.getMessage();
            String chkErrorMsg = "database \"" + newDB + "\" already exists";
            if (err != null && err.indexOf(chkErrorMsg) >= 0) {
               LOG.fine("Database Already Exists");
               System.exit(3);
            }
         }

         System.exit(8);
      }
   }

   private static void writeDatabaseParams() throws Exception {
      if (Configuration.getString("app.home") == null) {
         throw new Exception("Property \"app.home\" not configured");
      } else {
         String fileURL = Configuration.getString("app.home") + "/conf/database_params.conf";
         File file = new File(fileURL);
         StringBuffer buffer = new StringBuffer();
         BufferedWriter bw = null;

         try {
            if (!file.exists()) {
               throw new FileNotFoundException("File: " + fileURL + "doesnt exists");
            }

            new Properties();
            Properties e = getProperties(fileURL);
            createURL(newDB);
            buffer.append("#database_params.conf\n");
            buffer.append("# driver name\n");
            buffer.append("drivername=" + driver + "\n\n");
            buffer.append("# login username for database if any\n");
            buffer.append("username=" + usrName + "\n\n");
            buffer.append("# password for the db can be specified here\n");
            buffer.append("password=" + pswd + "\n\n");
            buffer.append("# url is of the form jdbc:subprotocol:DataSourceName for eg.jdbc:odbc:WebNmsDB\n");
            buffer.append("url=" + url + "\n\n");
            buffer.append("# Minumum Connection pool size\n");
            buffer.append("minsize=" + e.getProperty("minsize") + "\n\n");
            buffer.append("# Maximum Connection pool size\n");
            buffer.append("maxsize=" + e.getProperty("maxsize") + "\n\n");
            buffer.append("# transaction Isolation level\n");
            buffer.append(
               "#values are Constanst defined in java.sql.connection type supported TRANSACTION_NONE    0#values are Constanst defined in java.sql.connection type supported TRANSACTION_NONE    0\n"
            );
            buffer.append(
               "#Allowed values are TRANSACTION_READ_COMMITTED , TRANSACTION_READ_UNCOMMITTED ,TRANSACTION_REPEATABLE_READ , TRANSACTION_SERIALIZABLE\n"
            );
            buffer.append("transaction_isolation=").append(e.getProperty("transaction_isolation"));
            bw = new BufferedWriter(new FileWriter(file));
            bw.write(buffer.toString());
         } finally {
            if (bw != null) {
               try {
                  bw.close();
               } catch (Exception var10) {
                  LOG.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
               }
            }
         }
      }
   }

   private static void writePersistenceConfiguration() throws Exception {
      String fileURL = Configuration.getString("app.home") + "/conf/Persistence/persistence-configurations.xml";
      File file = new File(fileURL);
      if (!file.exists()) {
         throw new FileNotFoundException("File: " + fileURL + "doesnt exists");
      } else {
         DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();
         Document doc = docBuilder.parse(file);
         Element root = doc.getDocumentElement();
         NodeList connList = root.getElementsByTagName("configuration");
         int length = connList.getLength();

         for (int i = 0; i < length; i++) {
            Element connectorEl = (Element)connList.item(i);
            String name = connectorEl.getAttribute("name");
            if (name != null && name.equals("DBName")) {
               connectorEl.setAttribute("value", dbName);
            }

            if (name != null && name.equals("StartDBServer")) {
               connectorEl.setAttribute("value", "false");
            }

            if (name != null && name.equals("DSAdapter")) {
               connectorEl.setAttribute("value", dbName);
            }
         }

         writeToXML(file, root);
      }
   }

   private static Properties getProperties(String path) throws Exception {
      FileInputStream fis = null;
      Properties props = new Properties();

      try {
         fis = new FileInputStream(path);
         props.load(fis);
      } finally {
         if (fis != null) {
            try {
               fis.close();
            } catch (Exception var9) {
               LOG.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
            }
         }
      }

      return props;
   }

   private static void writeToXML(File file, Element root) throws Exception {
      BufferedWriter writer = new BufferedWriter(new FileWriter(file));
      String encoding = "ISO-8859-1";
      Transformer transformer = TransformerFactory.newInstance().newTransformer();
      DOMSource source = new DOMSource(root);
      StreamResult result = new StreamResult(writer);
      Properties prop = new Properties();
      prop.put("indent", "yes");
      prop.put("encoding", encoding);
      prop.put("method", "xml");
      transformer.setOutputProperties(prop);
      transformer.transform(source, result);
   }

   private static void executeQuery() {
      for (int i = 1; i <= props.size(); i++) {
         if (props.getProperty(dbName + i) != null) {
            String query = getQuery(props.getProperty(dbName + i));

            try {
               stmt.execute(query);
            } catch (SQLException var3) {
               LOG.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
               System.exit(8);
            }
         }
      }
   }

   private static void createURL(String name) {
      if (dbName.equalsIgnoreCase("mysql")) {
         url = "jdbc:mysql://" + host + ":" + port + "/" + name + addURL;
      } else if (dbName.equalsIgnoreCase("postgres")) {
         url = "jdbc:postgresql://" + host + ":" + port + "/" + name + addURL;
      } else if (dbName.equalsIgnoreCase("mssql")) {
         url = "jdbc:sqlserver://" + host + ":" + port + ";databaseName=" + name + addURL;
      }
   }

   private static String getQuery(String query) {
      return query.indexOf("${db.name}") >= 0 ? query.replaceAll("\\$\\{db.name\\}", newDB) : query;
   }
}
