package com.manageengine.ads.fw.common.adsync.querygenerator;

import com.adventnet.persistence.PersistenceInitializer;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.URI;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MSSQLQueryGenerator extends SQLGenerator {
   private String dbName = null;
   private String instanceName = null;
   private String dbPort = null;
   private String dbServer = null;
   private String userName = null;
   private String password = null;
   private String delimiter = "|**|";
   private static final Logger LOGGER = Logger.getLogger(MSSQLQueryGenerator.class.getName());

   public MSSQLQueryGenerator() {
      this.init();
   }

   private void init() {
      Properties dbProp = PersistenceInitializer.getDefaultDBProps();
      String connectionURL = dbProp.getProperty("url");
      connectionURL = connectionURL.replaceAll(" ", "");
      connectionURL = connectionURL.replaceAll("//// ", "");

      try {
         URI uri = new URI(connectionURL.substring(10));
         if (uri.getHost() == null || uri.getPort() == -1) {
            throw new Exception("URI parsing fails.going to parse manually");
         }

         this.dbServer = uri.getHost();
         this.dbPort = Integer.toString(uri.getPort());
         this.dbName = uri.getPath().substring(1);
         if (this.dbName.contains(";")) {
            this.dbName = this.dbName.substring(0, this.dbName.indexOf(";"));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Getting exception while processing  URI :", (Throwable)var7);
         String substring = connectionURL.substring(connectionURL.indexOf("://") + 3);
         if (connectionURL.contains("databaseName")) {
            String[] urlParts = connectionURL.split(";");
            String[] dbParts = urlParts[1].split("=");
            this.dbName = dbParts[1];
            this.dbServer = substring;
            if (this.dbServer.contains(":")) {
               this.dbPort = this.dbServer.substring(this.dbServer.indexOf(":") + 1, this.dbServer.indexOf(";"));
               this.dbServer = this.dbServer.substring(0, this.dbServer.indexOf(":"));
            } else if (this.dbServer.contains("/")) {
               this.dbServer = this.dbServer.substring(0, this.dbServer.indexOf("/"));
            } else if (this.dbServer.contains(";")) {
               this.dbServer = this.dbServer.substring(0, this.dbServer.indexOf(";"));
            }
         } else {
            this.dbServer = substring;
            this.dbName = this.dbServer.substring(this.dbServer.indexOf("/") + 1);
            if (this.dbName.contains(";")) {
               this.dbName = this.dbName.substring(0, this.dbName.indexOf(";"));
            }

            if (this.dbServer.contains(":")) {
               this.dbPort = this.dbServer.substring(this.dbServer.indexOf(":") + 1, this.dbServer.indexOf("/"));
               this.dbServer = this.dbServer.substring(0, this.dbServer.indexOf(":"));
            } else {
               this.dbServer = this.dbServer.substring(0, this.dbServer.indexOf("/"));
            }
         }
      }

      this.userName = dbProp.getProperty("username");
      this.password = dbProp.getProperty("password");
   }

   @Override
   public String loadDataQuery(
      String tableName, String columnOrder, String filePath, String fieldTerminator, String lineTerminator, String encloseChar, String escapeChar
   ) {
      try {
         String command = "cmd /c bcp.exe [" + this.dbName + "].[dbo].[" + tableName + "] in \"" + filePath + "\" -S " + this.dbServer;
         if (this.dbPort != null && !this.dbPort.equals("")) {
            command = command + "," + this.dbPort;
         } else if (this.instanceName != null && !this.instanceName.equals("")) {
            command = command + "\\" + this.instanceName;
         }

         String logDir = ".." + File.separator + "logs" + File.separator + "datainerr_" + System.currentTimeMillis() + ".txt";
         command = command + " -t \"" + this.delimiter + "\" -e " + logDir + " -w";
         if (this.userName == null) {
            command = command + " -T -k";
         } else {
            Properties dbProp = PersistenceInitializer.getDefaultDBProps();
            String connectionURL = dbProp.getProperty("url");
            if (connectionURL.contains("Integrated Security")) {
               command = command + " -T -k";
            } else {
               command = command + " -U " + this.userName + " -P \"" + this.password + "\" -k";
            }
         }

         return command;
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "getting execption while constructing load query :", (Throwable)var12);
         return null;
      }
   }

   @Override
   public String getFieldDelimiter() {
      return this.delimiter;
   }

   @Override
   public String getFileEncoding() {
      return "UTF-16LE";
   }

   @Override
   public String getDBNullValue() {
      return "";
   }

   @Override
   public String getEscapedString(Object value) {
      return value != null ? value.toString() : "-";
   }

   @Override
   public void dumpDatainTable(String command, String filePath) {
      BufferedReader bufferedReader = null;

      try {
         String printCommand = command;
         if (command.contains("-P")) {
            printCommand = command.substring(0, command.indexOf("-P"));
         }

         synchronized (this) {
            LOGGER.log(Level.INFO, "Dumping to table - " + printCommand);
            Process p = Runtime.getRuntime().exec(command);
            bufferedReader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder output = new StringBuilder();

            String line;
            while ((line = bufferedReader.readLine()) != null) {
               output.append(line);
               output.append(System.getProperty("line.separator"));
            }

            LOGGER.log(Level.INFO, output.toString());
            this.deleteEmptyErrFile(command);
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Error while executing query to import sql file into database :", (Throwable)var20);
      } finally {
         if (bufferedReader != null) {
            try {
               bufferedReader.close();
            } catch (Exception var18) {
               LOGGER.log(Level.SEVERE, "Getting exception while closing buffer :", (Throwable)var18);
            }
         }
      }
   }

   public void deleteEmptyErrFile(String cmd) {
      String[] str = cmd.split("-e");
      String[] fileSplit = str[1].split("-w");
      String errFile = fileSplit[0].replace(".." + File.separator, "").replace(" ", "");
      errFile = System.getProperty("user.dir").replace("bin", "") + errFile;
      File file = new File(errFile);
      if (file.length() < 1L) {
         LOGGER.log(Level.INFO, "Deleting the empty error file :" + errFile);
         file.delete();
      }
   }
}
