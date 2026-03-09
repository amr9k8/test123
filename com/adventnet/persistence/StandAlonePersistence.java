package com.adventnet.persistence;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.conf.Configuration;
import java.io.File;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLDecoder;
import java.net.UnknownHostException;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StandAlonePersistence implements StandAlone {
   private static final Logger LOGGER = Logger.getLogger(StandAlonePersistence.class.getName());
   public static String serverHome = null;
   private static String server_home = AppResources.SERVER_HOME;

   @Override
   public void startDB() throws Exception {
      PersistenceInitializer.initialize(Configuration.getString("server.conf"));
   }

   public DataObject getModuleDO() throws Exception {
      if (PersistenceInitializer.isColdStart()) {
         DataAccess.add(
            Xml2DoConverter.transform(new URL(URLDecoder.decode(new File(serverHome + "/conf/module.xml").toURI().toURL().toExternalForm(), "UTF-8")))
         );
      }

      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("Module"));
      selectQuery.addSelectColumn(Column.getColumn("Module", "*"));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("Module", "MODULEORDER"), true));
      DataObject dataObject = DataAccess.get(selectQuery);
      System.out.println("dataObject " + dataObject);
      return dataObject;
   }

   @Override
   public void loadModule(String moduleName) throws Exception {
      if (PersistenceInitializer.isColdStart()) {
         PersistenceInitializer.addModule(moduleName);
         print(moduleName, "POPULATED");
      } else {
         PersistenceInitializer.loadModule(moduleName);
         print(moduleName, "LOADED");
      }
   }

   @Override
   public void populateServerStatus() throws Exception {
      String serverName;
      try {
         serverName = InetAddress.getLocalHost().getHostName();
      } catch (UnknownHostException var6) {
         serverName = "localhost";
      }

      DataObject serverStatusDO = DataAccess.get("ServerStatus", (Criteria)null);
      if (serverStatusDO.getRow("ServerStatus") == null) {
         this.insertHostName(serverName);
      } else {
         boolean hostFound = false;
         Iterator<?> iterator = serverStatusDO.getRows("ServerStatus");

         while (iterator.hasNext()) {
            Row serverStatusRow = (Row)iterator.next();
            if (!hostFound && this.isHostSame((String)serverStatusRow.get("SERVERNAME"), serverName)) {
               hostFound = true;
            }
         }

         if (!hostFound) {
            this.insertHostName(serverName);
         }
      }
   }

   private boolean isHostSame(String serverNamePresent, String serverName) {
      if (serverNamePresent.equalsIgnoreCase(serverName)) {
         return true;
      } else if (serverNamePresent.contains(".") && !serverName.contains(".")) {
         return serverNamePresent.startsWith(serverName + ".");
      } else {
         return !serverNamePresent.contains(".") && serverName.contains(".") ? serverName.startsWith(serverNamePresent + ".") : false;
      }
   }

   private void insertHostName(String serverName) throws DataAccessException {
      DataObject serverStatusDO = DataAccess.constructDataObject();
      Row serverStatusRow = new Row("ServerStatus");
      serverStatusRow.set("SERVERID", new Long(1L));
      serverStatusRow.set("SERVERNAME", serverName);
      serverStatusRow.set("STATUS", new Integer(3));
      serverStatusDO.addRow(serverStatusRow);
      DataAccess.add(serverStatusDO);
   }

   @Override
   public void stopDB() throws Exception {
      PersistenceInitializer.stopDB();
   }

   @Override
   public void startServer() throws Exception {
      try {
         Starter.loadSystemProperties();
         serverHome = server_home;
         System.setProperty("server.dir", serverHome);
         System.setProperty("server.conf", serverHome + "/conf");
         ConsoleOut.println("Started StandAlonePersistence...");
         if (ConcurrentStartupUtil.isConcurrentTableCreationEnabled()) {
            LOGGER.log(Level.WARNING, "Concurrent table creation is not supported for runStandAlone. Hence, Populating modules in default mode");
            ConsoleOut.println("Concurrent table creation is not supported for runStandAlone. Hence, Populating modules in default mode");
         }

         this.startDB();
         this.prePopulation();
         DataObject dataObject = this.getModuleDO();
         Iterator iterator = dataObject.getRows("Module");
         Row row = null;
         String modName = null;

         while (iterator.hasNext()) {
            row = (Row)iterator.next();
            modName = row.get("MODULENAME").toString();
            ConsoleOut.print(modName);
            this.loadModule(modName);
         }

         this.populateServerStatus();
         ConsoleOut.println("Completed StandAlonePersistence...");
      } catch (Exception var5) {
         var5.printStackTrace();
         throw var5;
      }
   }

   private static void print(String moduleName, String status) {
      for (int i = moduleName.length(); i < 50; i++) {
         ConsoleOut.print(" ");
      }

      ConsoleOut.println("[" + status + "]");
   }

   @Override
   public void runStandAlone(String... args) {
      try {
         try {
            this.startServer();
            this.postPopulation();
         } catch (Exception var7) {
            var7.printStackTrace();
            throw var7;
         } finally {
            this.stopDB();
         }

         System.exit(0);
      } catch (Exception var9) {
         ConsoleOut.println("Exception occurred while populating: " + var9.getMessage());
         var9.printStackTrace();
         System.exit(1);
      }
   }

   @Override
   public void postPopulation() throws Exception {
   }

   @Override
   public void prePopulation() throws Exception {
   }

   public static void main(String[] args) throws Exception {
      String serverHome = Configuration.getString("app.home");
      System.setProperty("server.dir", serverHome);
      System.setProperty("server.conf", serverHome + "/conf");
      System.setProperty("tier-type", "BE");

      try {
         PersistenceInitializer.initialize(serverHome + "./conf");
         DataAccess.add(Xml2DoConverter.transform(new File(serverHome + "/conf/module.xml").toURL()));
         DataObject dataObject = DataAccess.get("Module", (Criteria)null);
         Iterator iterator = dataObject.getRows("Module", (Criteria)null);
         Row row = null;

         while (iterator.hasNext()) {
            row = (Row)iterator.next();
            PersistenceInitializer.loadModule(row.get("MODULENAME").toString());
         }

         DataObject serverStatusDO = DataAccess.get("ServerStatus", (Criteria)null);
         if (serverStatusDO.getRow("ServerStatus") == null) {
            serverStatusDO = DataAccess.constructDataObject();
            Row serverStatusRow = new Row("ServerStatus");
            serverStatusRow.set("SERVERID", new Long(1L));
            serverStatusRow.set("SERVERNAME", "localhost");
            serverStatusRow.set("STATUS", new Integer(3));
            serverStatusDO.addRow(serverStatusRow);
            DataAccess.add(serverStatusDO);
         }
      } finally {
         PersistenceInitializer.stopDB();
         System.exit(0);
      }
   }
}
