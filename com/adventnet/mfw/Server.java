package com.adventnet.mfw;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.service.ServiceStarter;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.conf.Configuration;
import com.zoho.sas.container.ThreadInformation;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.JFrame;

public class Server implements ServerInterface {
   private static final Logger OUT = Logger.getLogger(Server.class.getName());
   private boolean cold = false;
   private String serverPath = Configuration.getString("app.home");
   private String confPath = this.serverPath + File.separator + "conf" + File.separator;
   int port = 33306;
   String mysqlstr = "NA";
   private DataObject serverStatusDO = null;
   private static final int STARTING = 1;
   private static final int STARTED = 2;
   private static final int DOWN = 3;
   private static final int COLD_START_EXCEPTION = 4;
   private static final int COLD_START_ABRUPTLY_STOPED = 5;
   private static final String EXCEPTION = "Exception : ";
   private DataObject module = null;
   private static String cur_module = null;

   public Server() {
      OUT.log(Level.INFO, "Creating new Server instance");
   }

   public void setSplashMessage(String message, int progress) {
      if (this.checkForSplashScreen()) {
         try {
            Properties props = new Properties();
            props.setProperty("TopicName", "splashNotification");
            props.setProperty("message", message);
            props.setProperty("progress", Integer.toString(progress));
            Messenger.publish("splashNotification", props);
         } catch (Exception var4) {
            OUT.log(Level.SEVERE, "Exception : ", (Throwable)var4);
         }
      }
   }

   public void startServer(Properties startupNotifyProps) throws Throwable {
      try {
         if (this.checkForSplashScreen()) {
            (new Thread() {
               @Override
               public void run() {
                  Server.SplashScreenThread ss = Server.this.new SplashScreenThread();
                  ss.run();
               }
            }).start();
         }

         this.setSplashMessage("Initializing the Database ...", 0);
         ConsoleOut.println("Loading Build : MICKEYLITE_" + this.getVersion() + "\n");
         int serverStatus = -1;

         try {
            PersistenceInitializer.initialize(this.confPath);
            this.serverStatusDO = this.getDO("ServerStatus", null);
            this.cold = PersistenceInitializer.isColdStart();
            this.module = Xml2DoConverter.transform(
               new URL(URLDecoder.decode(new File(this.confPath + "module.xml").toURI().toURL().toExternalForm(), "UTF-8"))
            );
            if (this.cold) {
               try {
                  OUT.log(Level.INFO, "Server startup mode is COLD");
                  DataAccess.getTransactionManager().begin();
                  DataAccess.add(this.module);
                  DataAccess.getTransactionManager().commit();
               } catch (Exception var4) {
                  DataAccess.getTransactionManager().rollback();
                  throw var4;
               }

               ConsoleOut.println("Loading Modules\n");
               this.updateStatus(1, true);
            } else {
               OUT.log(Level.INFO, "Server startup mode is WARM");
               int starting = (Integer)this.serverStatusDO.getFirstValue("ServerStatus", "STATUS");
               if (starting == 5) {
                  ConsoleOut.println("Previous start failed. Please, Reinitialize DB and restart server");
                  throw new Exception("Previous start failed. Please, Reinitialize DB and restart server");
               }

               if (starting == 4) {
                  ConsoleOut.println("Previous start failed. Please, Reinitialize DB and restart server");
                  throw new Exception("Previous start failed. Please, Reinitialize DB and restart server");
               }

               OUT.log(Level.INFO, "Server startup mode is WARM");
               this.updateStatus(1, false);
               ConsoleOut.println("Modules already Populated\n");
            }

            this.populateModules(this.module);
         } catch (Throwable var5) {
            OUT.log(Level.SEVERE, "Exception : ", var5);
            if (this.cold) {
               this.updateStatus(4, false);
            }

            throw var5;
         }

         ServiceStarter.initServices();
         this.updateStatus(2, false);
         this.setSplashMessage("Server Started.", 100);
         startupNotifyProps.setProperty("start.type", this.cold ? "cold" : "warm");
      } catch (Throwable var6) {
         ConsoleOut.println("");
         ThreadInformation.takeThreadDump();
         OUT.log(Level.SEVERE, "STACK TRACE", var6);
         this.shutDown(false);
         throw var6;
      }
   }

   private void populateModules(DataObject module) throws Exception {
      Iterator it = module.getRows("Module");
      int size = module.size("Module");
      int progressRate = 60 / size;

      for (int progress = 0; it.hasNext(); progress += progressRate) {
         Row modRow = (Row)it.next();
         String modName = (String)modRow.get("MODULENAME");
         ConsoleOut.print(modName);
         this.setSplashMessage("Initializing the " + modName + " Module ...", progress);
         long timeTaken = System.currentTimeMillis();
         PersistenceInitializer.loadModule(modName);
         print(modName, this.cold ? "POPULATED" : " LOADED ");
         if (PersistenceInitializer.onSAS()) {
            PersistenceInitializer.loadBeans(this.confPath + modName);
            PersistenceInitializer.loadServices(this.confPath + modName);
         }

         timeTaken = System.currentTimeMillis() - timeTaken;
         Messenger.setModuleVsTimeTaken(modName, timeTaken);
      }
   }

   private DataObject getDO(String tableName, String colName) throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      sq.addSelectColumn(Column.getColumn(tableName, "*"));
      if (colName != null) {
         sq.addSortColumn(new SortColumn(Column.getColumn(tableName, colName), true));
      }

      return DataAccess.get(sq);
   }

   private void removeModule(Row row) {
      try {
         if (new Integer(row.get(3).toString()) == 4) {
            if (Configuration.getBoolean("development.mode", "false")) {
               row.set(3, new Integer(5));
               return;
            }

            if (cur_module != null) {
               DataObject dataObject = DataAccess.get(
                  "PersonalityConfiguration", new Criteria(Column.getColumn("PersonalityConfiguration", "MODULENAME"), cur_module, 0)
               );
               if (!dataObject.isEmpty()) {
                  PersonalityConfigurationUtil.removePersonalityConfiguration(cur_module);
               }

               if (MetaDataUtil.getDataDictionary(cur_module) != null) {
                  DataAccess.dropTables(cur_module);
               }

               DataAccess.delete(new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), cur_module, 0));
               Row modRow = this.module.getRow("Module", new Criteria(Column.getColumn("Module", "MODULENAME"), cur_module, 0));
               if (modRow != null) {
                  modRow.set("ISPOPULATED", Boolean.FALSE);
                  this.module.updateRow(modRow);
               }

               DataAccess.update(this.module);
            }
         }
      } catch (Exception var4) {
         OUT.log(Level.INFO, "Exception while removing the module " + cur_module, var4.getCause());
         OUT.log(Level.SEVERE, "Exception while removing the module " + cur_module, (Throwable)var4);
         row.set(3, new Integer(5));
      }
   }

   private void updateStatus(int status, boolean add) throws Exception {
      String readOnly = PersistenceInitializer.getConfigurationValue("ReadOnly");
      if (readOnly == null || !readOnly.equalsIgnoreCase("true")) {
         if (this.serverStatusDO != null) {
            try {
               String serverName = null;
               if (add) {
                  this.serverStatusDO = new WritableDataObject();
                  Row state = new Row("ServerStatus");

                  try {
                     serverName = InetAddress.getLocalHost().getHostName();
                     System.setProperty("server.name", serverName);
                  } catch (Exception var8) {
                     serverName = "localhost";
                     OUT.log(Level.WARNING, "Cannot get InetAddress localhost name");
                     if (Configuration.getBoolean("resolve.servername", "false")) {
                        ConsoleOut.println("");
                        ConsoleOut.println("Cannot get InetAddress for localhost.");
                        ConsoleOut.println("");
                        throw var8;
                     }
                  }

                  state.set(2, serverName);
                  state.set(3, new Integer(status));
                  this.serverStatusDO.addRow(state);
               } else {
                  Row row = this.serverStatusDO.getFirstRow("ServerStatus");
                  if (PersistenceInitializer.isColdStart() && status == 3 && new Integer(row.get(3).toString()) == 1) {
                     row.set(3, new Integer(4));
                  } else {
                     row.set(3, new Integer(status));
                  }

                  this.serverStatusDO.updateRow(row);
               }

               try {
                  DataAccess.getTransactionManager().begin();
                  DataAccess.update(this.serverStatusDO);
                  DataAccess.getTransactionManager().commit();
               } catch (Exception var7) {
                  DataAccess.getTransactionManager().rollback();
                  throw var7;
               }
            } catch (Exception var9) {
               OUT.log(Level.WARNING, "Exception while updating ServerStatus table");
               OUT.log(Level.FINE, "Exception while updating ServerStatus table", var9.getCause());
               throw var9;
            }
         }
      }
   }

   private static void print(String moduleName, String status) {
      for (int i = moduleName.length(); i < 50; i++) {
         ConsoleOut.print(" ");
      }

      ConsoleOut.println("[" + status + "]");
   }

   public void shutDown(boolean normal) {
      boolean serviceStopped = true;

      try {
         if (normal) {
            ConsoleOut.println("Shutting down the JVM now!");
            this.updateStatus(3, false);
         }

         serviceStopped = ServiceStarter.destroyServices();
         if (!serviceStopped) {
            ConsoleOut.println("Exception thrown while stopping/destroying the services. Please check the logs/serverout0.txt");
         }

         PersistenceInitializer.stopDB();
         File lock = new File(".lock");
         if (lock.exists()) {
            lock.delete();
         }
      } catch (Exception var7) {
         OUT.log(Level.WARNING, "EXCEPTION DURING SHUTDOWN");
         OUT.log(Level.SEVERE, "EXCEPTION DURING SHUTDOWN", (Throwable)var7);
      } finally {
         Starter.extshutdown = true;
         (new Thread() {
            @Override
            public void run() {
               Runtime.getRuntime().exit(0);
            }
         }).start();
      }
   }

   public String getVersion() throws Exception {
      String version = "";
      new ArrayList();
      Path filePath = Paths.get(Configuration.getString("app.home") + "//blog//", "mickeylite.txt");

      List filteredLines;
      try (Stream<String> lines = Files.lines(filePath)) {
         filteredLines = lines.filter(s -> {
            return s.contains("BuildLabel=MICKEYLITE_");
         }).collect(Collectors.toList());
      }

      if (filteredLines.size() > 0) {
         version = (String)filteredLines.get(filteredLines.size() - 1);
      }

      version = version.replaceAll("#", "");
      return !version.equals("") ? version.replace("BuildLabel=MICKEYLITE_FC_", "") : "undefined";
   }

   public void sendStartUpNotification(Properties startupNotifyProps) throws Exception {
      Messenger.publish("startupNotification", startupNotifyProps);
   }

   private boolean checkForSplashScreen() {
      if (GraphicsEnvironment.isHeadless()) {
         return false;
      } else {
         String splash = Configuration.getString("splash.filename");
         return splash != null && new File(splash).exists();
      }
   }

   public int reinitialize(boolean allTables) {
      return 0;
   }

   public int restoreDB(String src) throws Exception {
      return 0;
   }

   public int fileBackup(String backupDir, String backupFileName) throws Exception {
      return 0;
   }

   public void startDB() throws Exception {
   }

   public void stopDB() throws Exception {
   }

   public int backupDB(String backupDir, String backupFile, int backupContentType) throws Exception {
      return 0;
   }

   public void runStandAlone() throws Exception {
   }

   public long getServerID() {
      return 0L;
   }

   public int restoreDB(String src, String password) throws Exception {
      return 0;
   }

   public int backupDB(String backupDir, String backupFile, int backupContentType, String archivePassword) throws Exception {
      return 0;
   }

   public void runStandAlone(String[] args) throws Exception {
   }

   class SplashScreenThread extends Thread implements MessageListener {
      boolean start = true;
      SplashScreen splash = null;

      @Override
      public void run() {
         try {
            Messenger.subscribe("startupNotification", this, true, null);
            Messenger.subscribe("splashNotification", this, true, null);
         } catch (Exception var2) {
            Server.OUT.warning("Exception occured while subscribing the splash screen ...");
            Server.OUT.log(Level.SEVERE, "Exception occured while subscribing the splash screen ...", (Throwable)var2);
         }

         this.splash = new SplashScreen(new JFrame(), Configuration.getString("splash.filename"), true);
         this.splash.setVisible(true);
         boolean alwaysOnTop = true;
         if (!Configuration.getBoolean("splash.alwaysontop", "true")) {
            alwaysOnTop = false;
         }

         this.splash.setAlwaysOnTop(alwaysOnTop);
         if (!Configuration.getBoolean("splash.percentage", "false")) {
            this.splash.showString("Starting the server...");
         }
      }

      @Override
      public void onMessage(Object message) {
         if (this.splash != null) {
            Properties props = (Properties)message;
            if (props.getProperty("TopicName").equals("startupNotification")) {
               this.splash.setVisible(false);
            } else {
               if (Configuration.getBoolean("splash.percentage", "false")) {
                  this.splash.showString(props.getProperty("progress") + "%");
               } else {
                  this.splash.showString(props.getProperty("message"));
               }

               this.splash.showProgress(Integer.valueOf(props.getProperty("progress")));
            }
         }
      }
   }
}
