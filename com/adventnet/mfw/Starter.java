package com.adventnet.mfw;

import com.adventnet.db.migration.DBMigrationInterface;
import com.adventnet.db.schema.analyze.DBDiffHandler;
import com.adventnet.mfw.diskutil.DiskSpaceMonitor;
import com.adventnet.mfw.logging.LoggerUtil;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.tools.prevalent.Wield;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.FileCleanUpTracker;
import com.zoho.mickey.server.InformationDumpListener;
import com.zoho.mickey.server.InformationDumpRequest;
import com.zoho.mickey.startup.ServerStartupHooks;
import com.zoho.mickey.tools.RuntimePatchUpdaterListener;
import com.zoho.mickey.tools.RuntimePatchUpdaterRequest;
import com.zoho.net.handshake.HandShakeClient;
import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeUtil;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Console;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.RandomAccessFile;
import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.ServerSocket;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLDecoder;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Scanner;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.juli.ClassLoaderLogManager;

public class Starter {
   private static ServerInterface server = null;
   public static boolean extshutdown = false;
   public static boolean restart = false;
   public static boolean started = false;
   private static boolean isSafeStart = false;
   private static final String SERVERCLASS = "com.zoho.mickey.startup.MEServer";
   private static DiskSpaceMonitor diskSpaceMonitor = null;
   private static Properties startupNotifyProps = new Properties();
   private static boolean isJARsLoaded = false;
   public static boolean isCatalinaShutdownHookDisabled = false;
   private static boolean isJuliShutdownHookDisabled = false;
   private static Logger log = null;
   private static Logger out = null;
   private static String server_home = AppResources.SERVER_HOME;
   private static ServerFailureHandler serverFailure = null;
   private static final String SERVERFAILURECLASS = "com.adventnet.mfw.ServerFailureHandlerImpl";

   public static Logger getLogger() {
      if (log == null) {
         log = Logger.getLogger(Starter.class.getName());
      }

      return log;
   }

   public static Logger getPatchUpdatorLogger() {
      if (out == null) {
         out = Logger.getLogger(PatchUpdater.class.getName());
      }

      return out;
   }

   public static void initialize() throws Exception {
      String path = Starter.class.getProtectionDomain().getCodeSource().getLocation().getFile();
      path = URLDecoder.decode(path, "UTF-8");
      File runJar = new File(path);
      File serverFile = runJar.getParentFile().getParentFile();
      String serverPath = serverFile.getCanonicalPath();
      ConsoleOut.println("Starting Server from location: " + serverPath);
      if (isSafeStart()) {
         ConsoleOut.println("Starting Server in Safe Mode.");
      }

      System.setProperty("server.dir", serverPath);
   }

   public static void startShutDownListener() throws IOException {
      HandShakeUtil.startHandShakeServer();
      HandShakeUtil.addMessageHandler(new ShutdownListener(server));
   }

   public static Properties getProperties(String path) {
      if (!new File(path).exists()) {
         return null;
      } else {
         FileInputStream fis = null;
         Properties props = new Properties();

         Object var4;
         try {
            fis = new FileInputStream(path);
            props.load(fis);
            return props;
         } catch (Exception var14) {
            var14.printStackTrace();
            var4 = null;
         } finally {
            if (fis != null) {
               try {
                  fis.close();
               } catch (Exception var13) {
                  var13.printStackTrace();
               }
            }
         }

         return (Properties)var4;
      }
   }

   public static void consoleOutAfterServerStartUp(long startupTime) {
      ConsoleOut.println("");
      ConsoleOut.println("Server started in :: [" + startupTime + " ms]");
      ConsoleOut.println("");
      System.out.println("Server started in :: [" + startupTime + " ms]");
      System.setProperty("serverstarttime", String.valueOf(startupTime));
      String configConnectProtocol = Configuration.getString("connect.protocol");
      String sysConnectProtocol = System.getProperty("connect.protocol");
      String connectProtocol = sysConnectProtocol != null && !sysConnectProtocol.isEmpty()
         ? sysConnectProtocol
         : (configConnectProtocol != null && !configConnectProtocol.isEmpty() ? configConnectProtocol : "http");
      String configBindAddress = Configuration.getString("bindaddress");
      String sysBindAddress = System.getProperty("bindaddress");
      String bindaddress = sysBindAddress != null && !sysBindAddress.isEmpty()
         ? sysBindAddress
         : (configBindAddress != null && !configBindAddress.isEmpty() ? configBindAddress : "localhost");
      String clientURL = connectProtocol
         + "://"
         + bindaddress
         + ":"
         + System.getProperty("port.check", System.getProperty("http.port"))
         + System.getProperty("index.page", "");
      ConsoleOut.println("Connect to: [ " + clientURL + " ]");
      if (Configuration.getString("start.webclient") != null) {
         FileOutputStream fos = null;

         try {
            System.setProperty("clientURL", clientURL);
            fos = new FileOutputStream(new File(server_home + "/conf/webclient.conf"));
            byte[] b = clientURL.getBytes();
            fos.write(b);
            fos.close();
            openWebClient();
         } catch (Exception var19) {
            var19.printStackTrace();
         } finally {
            if (fos != null) {
               try {
                  fos.close();
               } catch (Exception var18) {
                  var18.printStackTrace();
               }
            }
         }
      }
   }

   public static void openWebClient() throws Exception {
      String clientURL = System.getProperty("clientURL", "");
      String fileURL = server_home + "/conf/webclient.conf";
      File webClientFile = new File(fileURL);
      if (clientURL.equals("") && webClientFile.exists()) {
         BufferedReader br = null;

         try {
            br = new BufferedReader(new FileReader(fileURL));
            if (br != null) {
               clientURL = br.readLine();
            }
         } finally {
            if (br != null) {
               try {
                  br.close();
               } catch (Exception var17) {
                  var17.printStackTrace();
               }
            }
         }
      }

      if (Configuration.getString("start.webclient", "false").equals("true") && System.getProperty("os.name").toLowerCase().indexOf("windows") != -1) {
         try {
            Runtime.getRuntime().exec("rundll32 url.dll,FileProtocolHandler " + clientURL);
         } catch (Exception var18) {
            throw new RuntimeException("Error occured while trying to start web Client", var18);
         }
      }

      if (new File(Configuration.getString("start.webclient")).exists() && System.getProperty("os.name").indexOf("Linux") != -1) {
         String browser = null;
         new Properties();
         Properties props = getProperties(Configuration.getString("start.webclient"));

         for (int i = 1; i <= props.size(); i++) {
            String checkBrowser = props.getProperty("browser" + i);
            Process p = Runtime.getRuntime().exec(new String[]{"which", checkBrowser});
            int status = p.waitFor();
            if (status == 0) {
               InputStream ip = p.getInputStream();
               InputStreamReader ipr = new InputStreamReader(ip);
               BufferedReader br = new BufferedReader(ipr);

               String str;
               while ((str = br.readLine()) != null) {
                  browser = str;
               }
               break;
            }
         }

         if (browser != null) {
            browser = browser + " " + clientURL;
            Runtime.getRuntime().exec(browser);
         }
      }
   }

   public static ServerInterface getServerInstance() {
      return server;
   }

   public static void start() throws Exception {
      long startTime = System.currentTimeMillis();

      try {
         loadSystemProperties();
         initialize();
         getLogger().log(Level.INFO, "System Properties :: {0}", System.getProperties());
         checkAndChangePorts();
         addShutdownHook();
         getLogger().info("Shutdown Hook added successfully");
         LogManager logManager = LogManager.getLogManager();
         if (logManager instanceof ClassLoaderLogManager) {
            ((ClassLoaderLogManager)logManager).setUseShutdownHook(false);
         }

         isJuliShutdownHookDisabled = true;
         getLogger().log(Level.INFO, "ClassLoaderLogManager (Juli) shutdown hook disabled..");
         server = getNewServerClassInstance();
         String fileName = server_home + "/conf/Persistence/persistence-configurations.xml";
         ConfigurationParser parser = new ConfigurationParser(fileName);
         String startupHook = parser.getConfigurationValue("ServerStartupHook");
         ServerStartupHooks hook = null;
         if (startupHook != null && !startupHook.isEmpty()) {
            hook = (ServerStartupHooks)Thread.currentThread().getContextClassLoader().loadClass(startupHook).newInstance();
            hook.preStartServer();
         }

         try {
            String productName = parser.getConfigurationValue("ProductName");
            validateLicense(productName);
         } catch (Exception var11) {
            getServerFailureHandler().handle(new ServerFailureException(10017, "License Validation Failed", var11));
            throw var11;
         }

         System.setOut(new Starter.SysLogStream(true));
         System.setErr(new Starter.SysLogStream(false));
         startShutDownListener();
         HandShakeUtil.addMessageHandler(new InformationDumpListener(server));
         HandShakeUtil.addMessageHandler(new RuntimePatchUpdaterListener());
         initializeDiskSpaceMonitor();
         server.startServer(startupNotifyProps);
         long currentTime = System.currentTimeMillis();
         System.setProperty("serverstartedtime", String.valueOf(currentTime));
         long startupTime = currentTime - startTime;
         consoleOutAfterServerStartUp(startupTime);
         started = true;
         getLogger().log(Level.INFO, "System Properties after server startup :: {0}", System.getProperties());
         if (hook != null) {
            hook.postStartServer();
         }
      } catch (Throwable var12) {
         var12.printStackTrace();
         ConsoleOut.println("\n\nProblem while Starting Server");
         getLogger().log(Level.SEVERE, "Problem while Starting Server  ", var12);
         System.exit(-1);
      }
   }

   public static void initializeDiskSpaceMonitor() throws Exception {
      if (isDiskSpaceMonitoringEnabled()) {
         diskSpaceMonitor = new DiskSpaceMonitor();
         diskSpaceMonitor.createDiskSpaceScheduleFromProps(System.getProperties());
         getLogger().log(Level.FINE, "Initialized DiskSpaceMonitor in Starter");
      }
   }

   public static void shutDownDiskSpaceMonitor() {
      if (diskSpaceMonitor != null) {
         diskSpaceMonitor.cancelDiskSpaceScheduler();
      }
   }

   public static boolean isDiskSpaceMonitoringEnabled() {
      return Configuration.getString("diskcheck.enable", "true").equalsIgnoreCase("true");
   }

   public static void loadSystemProperties() {
      Properties properties = getProperties(server_home + "/conf/system_properties.conf");
      if (properties == null) {
         properties = getProperties(server_home + "/conf/systemproperties.conf");
      }

      if (properties != null) {
         properties.putAll(System.getProperties());
         System.setProperties(properties);
      }
   }

   public static void getServerStatus() {
      HandShakePacket pingMessage = null;

      try {
         HandShakeClient hsc = HandShakeUtil.getHandShakeClient();
         if (hsc == null) {
            ConsoleOut.println("Received response message : Server is not running");
            return;
         }

         pingMessage = hsc.getPingMessage("PING");
      } catch (IOException var2) {
         var2.printStackTrace();
         getLogger().warning("Exception while get PING status(IO Exception). " + var2.getMessage());
         ConsoleOut.println("Exception while get PING status(IO Exception). " + var2.getMessage());
      } catch (ClassNotFoundException var3) {
         getLogger().warning("Exception while get PING status(ClassNotFoundException). " + var3.getMessage());
         ConsoleOut.println("Exception while get PING status(ClassNotFoundException). " + var3.getMessage());
      }

      getLogger().info("Received response message :: " + pingMessage.toString());
      ConsoleOut.println("Received response message :: " + pingMessage.toString());
   }

   public static void main(String[] args) throws Exception {
      System.setProperty("app.home", AppResources.SERVER_HOME);
      String scriptValue = System.getProperty("gen.db.password");
      if (null == scriptValue) {
         System.setProperty("gen.db.password", "false");
      }

      FileCleanUpTracker.getInstance().deleteMarkedFiles();
      String javaArg = null;
      if (args.length >= 1) {
         javaArg = args[0];
         isSafeStart = Boolean.parseBoolean(javaArg);
      }

      if (!isSafeStart && "DBMigration".equals(javaArg)) {
         loadSystemProperties();
         startMigration(Configuration.getString("db.migration.main.class", "com.adventnet.db.migration.DBMigration"), args);
      }

      if (!isSafeStart && "SchemaAnalyzer".equals(javaArg)) {
         analyzeSchema(Configuration.getString("schema.analyzer.main.class", "com.adventnet.db.schema.analyze.DBDiffTool"), args);
      } else if (!isSafeStart && "runStandalone".equals(javaArg)) {
         String loggerName = System.getProperty("standalone.logger.name", "runStandAlone");
         System.setProperty("gen.db.password", "false");
         LoggerUtil.initLog(loggerName);
         String[] cmdArgs = null;
         if (args.length >= 2) {
            cmdArgs = new String[args.length - 1];
            System.arraycopy(args, 1, cmdArgs, 0, args.length - 1);
         }

         runStandAlone(cmdArgs);
      } else if ("reinitDB".equals(javaArg)) {
         LoggerUtil.initLog("reinitialize");
         String forceFul = "false";
         if (args.length == 2) {
            forceFul = args[1];
         }

         ReinitializeDB.reinitDB(forceFul);
      } else if ("backupDB".equals(javaArg)) {
         System.setProperty("gen.db.password", "false");
         LoggerUtil.initLog("backup");
         if (args.length % 2 == 1) {
            Properties p = new Properties();

            for (int i = 1; i < args.length; i += 2) {
               p.setProperty(args[i].toLowerCase(Locale.ENGLISH), args[i + 1]);
            }

            BackupDB.backup(p);
         } else {
            BackupDB.showHelpMessage();
         }
      } else if ("restoreDB".equals(javaArg)) {
         LoggerUtil.initLog("restore");
         if (args.length == 1) {
            ConsoleOut.println("File to be restored is not specified");
            System.exit(1);
         }

         String restoreFile = args[1];
         String password = null;
         if (args.length == 4) {
            if (args[2].equals("-p")) {
               password = args[3];
            }
         } else if (args.length == 3 && args[2].equals("-p")) {
            Console console = System.console();
            if (console == null) {
               ConsoleOut.println("Password for the file to be restored is not specified");
               System.exit(1);
            } else {
               while (true) {
                  char[] passwordArray = console.readPassword("Enter Password : ");
                  if (passwordArray.length > 0) {
                     password = new String(passwordArray);
                     break;
                  }

                  console.printf("Password cannot be empty\n");
               }
            }
         }

         RestoreDB.restoreDB(restoreFile, password);
      } else if ("startDB".equals(javaArg)) {
         System.setProperty("gen.db.password", "false");
         LoggerUtil.initLog("startDB");
         StartDB.startDBServer();
      } else if ("stopDB".equals(javaArg)) {
         LoggerUtil.initLog("stopDB");
         StopDB.stopDBServer();
      } else if ("shutdown".equals(javaArg)) {
         LoggerUtil.initLog("shutdown");
         String host = "localhost";
         if (args.length > 1) {
            host = args[1];
         }

         Shutdown.shutdown(host);
      } else if ("serverStatus".equals(javaArg)) {
         getServerStatus();
      } else if ("infodump".equals(javaArg)) {
         StringBuilder sb = new StringBuilder();

         for (int i = 1; i < args.length; i++) {
            sb.append(args[i]).append(' ');
         }

         InformationDumpRequest.threadDump("localhost", sb.toString().trim());
      } else if ("patchUpdater".equalsIgnoreCase(javaArg)) {
         RuntimePatchUpdaterRequest.jarSwap(args[1].trim());
      } else {
         if (null == scriptValue) {
            System.setProperty("gen.db.password", "true");
         }

         int retryLock = Configuration.getInteger("lock.retry", 15);
         File f = new File("lockfile");
         FileChannel fc = new RandomAccessFile(f, "rw").getChannel();
         FileLock lock = null;
         int index = 0;

         for (index = 0; index < retryLock && fc.tryLock() == null; index++) {
            Thread.sleep(200L);
         }

         if (index == retryLock || !checkShutdownListenerPort()) {
            String msg = "Already Server seems to be running";
            ConsoleOut.println(msg);
            ConsoleOut.println("Error Code : 10000");
            getServerFailureHandler().handle(new ServerFailureException(10000, "Server Instance Already Running"));
            getLogger().info("Already another server instance running : error code : 10000");
            System.exit(-1);
         }

         if (LoggerUtil.reloadLoggingProperties()) {
            log = null;
         }

         start();
      }
   }

   public static ServerFailureHandler getServerFailureHandler() throws Exception {
      if (serverFailure == null) {
         URLClassLoader ucl = (URLClassLoader)Thread.currentThread().getContextClassLoader();
         String serverFailureClassStr = Configuration.getString("serverFailure.class", "com.adventnet.mfw.ServerFailureHandlerImpl");
         Class serverFailureClass = ucl.loadClass(serverFailureClassStr);
         serverFailure = (ServerFailureHandler)serverFailureClass.newInstance();
      }

      return serverFailure;
   }

   public static void startMigration(String className, String[] args) throws Exception {
      String logFileName = "db_migration_" + (args.length > 1 ? args[1] : "") + "_";
      LoggerUtil.initLog(logFileName);
      initialize();
      LoadJars();
      getLogger().info("db.migration.main.class ::: " + className);
      DBMigrationInterface dbm = (DBMigrationInterface)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
      dbm.migrateDB(args.length > 1 ? args[1] : null, args.length > 2 ? args[2] : null);
   }

   public static void analyzeSchema(String className, String[] args) throws Exception {
      loadSystemProperties();
      String logFileName = "schema_analyzer_" + (args.length > 1 ? args[1] : "") + "_";
      LoggerUtil.initLog(logFileName);
      initialize();
      LoadJars();
      getLogger().info("schema.analyzer.main.class ::: " + className);
      DBDiffHandler analyzer = (DBDiffHandler)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
      if (args.length == 1) {
         analyzer.compareSchemaVsTableDef();
      } else if (args.length == 3) {
         analyzer.compareSchema(args[1], args[2]);
      } else {
         ConsoleOut.println("Improper Usage!!");
         System.exit(0);
      }
   }

   public static void runStandAlone() throws Exception {
      runStandAlone(null);
   }

   public static void runStandAlone(String[] args) throws Exception {
      LoadJars();
      getNewServerClassInstance().runStandAlone(args);
   }

   public static boolean isSafeStart() {
      return isSafeStart;
   }

   public static void LoadJars() throws Exception {
      if (!isJARsLoaded) {
         List<URL> jarsList = getAllJarURLs();
         getLogger().log(Level.FINE, "The list jars to be added to UCL are {0}", jarsList);
         URLClassLoader ucl = new URLClassLoader(jarsList.toArray(new URL[0]));
         Thread.currentThread().setContextClassLoader(ucl);
         isJARsLoaded = true;
      } else {
         getLogger().log(Level.INFO, "LoadJARs already called. JARs have been loaded in previous server initialization");
      }
   }

   private static List<URL> getAllJarURLs() throws Exception {
      String classpathFile = server_home + File.separator + "conf" + File.separator + "classpath.conf";
      FileInputStream fis = null;
      List<URL> jarsToLoad = new ArrayList<>();
      Properties cpProps = new Properties();
      File source = new File(server_home + File.separator + "fixes");
      File destn = new File(server_home + File.separator + "lib" + File.separator + "fix");
      File patch = new File(destn.getPath() + File.separator + "patch.jar");
      if (!destn.exists()) {
         getPatchUpdatorLogger().log(Level.INFO, "is lib/fix directory created : " + destn.mkdir());
      }

      if (patch.exists()) {
         if (!patch.delete()) {
            throw new RuntimeException(
               "lib" + File.separator + "fix" + File.separator + "patch.jar cannot be DELETED. Check whether it is opened or it is used by any other program"
            );
         }

         getPatchUpdatorLogger().log(Level.INFO, "old patch.jar is deleted SUCCESSFULLY");
      }

      File webapps = new File(server_home + File.separator + "webapps");
      File[] contexts = null;
      if (webapps.exists()) {
         contexts = webapps.listFiles();

         for (File context : contexts) {
            File dir = new File(context.getPath() + File.separator + "WEB-INF" + File.separator + "classes");
            if (dir.exists()) {
               try {
                  PatchUpdater.deleteAllClassFiles(dir);
               } catch (Exception var20) {
                  throw new RuntimeException(
                     dir.getPath() + File.separator + "classes directory cannot be DELETED. Check whether it is opened or it is used by any other program"
                  );
               }
            }
         }
      } else {
         getPatchUpdatorLogger().log(Level.WARNING, "webapps directory is missing. Hence the patch(es) for web application(s) will be SKIPPED");
      }

      if (source.exists()) {
         File[] srcFiles = source.listFiles();
         if (srcFiles.length > 0) {
            List<String> contextList = new ArrayList<>();
            contextList.add("lib_fix");
            if (contexts != null & contexts.length > 0) {
               for (File contextx : srcFiles) {
                  String fileName = contextx.getName();
                  if (fileName.endsWith(".wjar") && fileName.contains("_")) {
                     String cntxt = fileName.split("_")[0];
                     if (!contextList.contains(cntxt)) {
                        contextList.add(cntxt);
                     }
                  }
               }
            }

            PatchUpdater.createPatchToLoad(source, patch, contextList);
            if (patch.exists()) {
               getPatchUpdatorLogger().info("PatchUpdater - Going to add jar from Directory lib/" + destn.getName());
               getPatchUpdatorLogger().log(Level.FINEST, "Adding URL for jar file :: {0} to classpath", patch.getAbsoluteFile());
               jarsToLoad.add(patch.toURI().toURL());
               getPatchUpdatorLogger().log(Level.FINEST, "Adding URL for jar file :: {0} to classpath", destn.getAbsoluteFile());
               jarsToLoad.add(destn.toURI().toURL());
            } else {
               getPatchUpdatorLogger().log(Level.WARNING, "patch.jar is missing and Patch Loading is skipped. Hence Product loads the jar(s) without PATCH");
            }
         } else {
            getPatchUpdatorLogger().log(Level.WARNING, "The 'fixes' directory is EMPTY. Product loads the jar(s) without PATCH");
         }
      } else {
         getPatchUpdatorLogger().log(Level.WARNING, "The 'fixes' directory is missing. Product loads the jar(s) without PATCH");
      }

      try {
         fis = new FileInputStream(new File(classpathFile));
         cpProps.load(fis);
      } finally {
         if (fis != null) {
            fis.close();
         }
      }

      Enumeration<?> e = cpProps.propertyNames();

      while (e.hasMoreElements()) {
         String dirName = cpProps.getProperty((String)e.nextElement());
         String dirPath = server_home + File.separator + dirName;
         addJars(dirPath, jarsToLoad);
      }

      if (Configuration.getString("external.lib.path") != null) {
         String externalLib = Configuration.getString("external.lib.path");
         addJars(externalLib, jarsToLoad);
      }

      return jarsToLoad;
   }

   private static void addJars(String dirPath, List<URL> jarsToLoad) throws MalformedURLException, UnsupportedEncodingException {
      getLogger().log(Level.INFO, "Going to add jars from Directory : {0} to classpath", dirPath);
      File jarsList = new File(dirPath);
      File[] toLoad = jarsList.listFiles();
      if (toLoad != null) {
         for (File file : toLoad) {
            if (file.getName().endsWith(".jar")) {
               getLogger().log(Level.FINEST, "Adding URL for jar file :: {0} to classpath", file.getAbsoluteFile());
               jarsToLoad.add(file.toURI().toURL());
            }

            if (file.isDirectory()) {
               getLogger().log(Level.FINEST, "Adding URL for directory :: {0} to classpath", file.getAbsoluteFile());
               jarsToLoad.add(new File(file.getPath() + '/').toURI().toURL());
            }
         }
      }
   }

   public static void validateLicense(String productName) throws Exception {
      Wield wield = Wield.getInstance();
      wield.applyLicense("false", productName, null);
   }

   public static void handleDisabledShutdownHooks() {
      if (isJuliShutdownHookDisabled) {
         log.log(Level.INFO, "Handling juli shutdown hook");
         LogManager logManager = LogManager.getLogManager();
         if (logManager instanceof ClassLoaderLogManager) {
            log.log(Level.INFO, "Shutting down log manager..resetting bufferes");
            ((ClassLoaderLogManager)logManager).shutdown();
         }

         isJuliShutdownHookDisabled = false;
      }
   }

   private static void addShutdownHook() {
      Runtime.getRuntime().addShutdownHook(new Thread() {
         @Override
         public void run() {
            try {
               if (Starter.extshutdown) {
                  ConsoleOut.println("System halted");
               } else {
                  ConsoleOut.println("System going to Shutdown --- received process interrupt");
                  Starter.server.shutDown(true);
               }
            } catch (Exception var5) {
               ConsoleOut.println("Problem during shutting down refer logs");
            } finally {
               Starter.handleDisabledShutdownHooks();
            }
         }
      });
   }

   private static void checkFreePortFromList(int actualPort, List portList, String key, Properties newPorts, List occupiedPorts) {
      String altPorts = "";
      String portName = newPorts.getProperty(key + ".name");
      if (isPortFree(actualPort)) {
         newPorts.setProperty(key, actualPort + "");
      } else {
         for (int i = 0; i < portList.size(); i++) {
            int port = Integer.valueOf((String)portList.get(i));
            if (isPortFree(port)) {
               newPorts.setProperty(key, port + "");
               portList.remove(port + "");
               break;
            }
         }
      }

      int port = actualPort;
      if (newPorts.getProperty(key) == null) {
         altPorts = actualPort + ",";
         portList.remove(actualPort + "");
         port = getFreePort(actualPort, null, portName, occupiedPorts);
         newPorts.setProperty(key, port + "");
      }

      if (newPorts.getProperty(key) == null) {
         throw new IllegalArgumentException("Port not free for :: [" + key + "]");
      } else {
         occupiedPorts.add(port + "");

         for (int j = 0; j < portList.size(); j++) {
            altPorts = altPorts + portList.get(j) + (j == portList.size() - 1 ? "" : ",");
         }

         if (portList.size() > 0) {
            newPorts.setProperty("alternate." + key, altPorts);
         }
      }
   }

   private static void checkAndChangePorts() throws Exception {
      String portsFileStr = server_home + "/conf/ports.properties";
      Properties portProps = getProperties(portsFileStr);
      if (new File(portsFileStr).exists()) {
         OutputStream fos = null;

         try {
            Properties newPortProps = new Properties();
            List occupiedPorts = new ArrayList();
            Enumeration e = portProps.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               if (portProps.getProperty(key).equals("")) {
                  throw new IllegalArgumentException("Value not Specified For key [" + key + "] in port.porperties.");
               }
            }

            e = portProps.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               if (!key.toLowerCase().startsWith("alternate.") && !key.toLowerCase().endsWith(".name")) {
                  if (!portProps.getProperty(key + ".name", "not set").equals("not set")) {
                     newPortProps.setProperty(key + ".name", portProps.getProperty(key + ".name"));
                  }

                  String alternateKey = "alternate." + key;
                  List altPortsList = new ArrayList();
                  int port = Integer.valueOf(portProps.getProperty(key));
                  if (portProps.getProperty(alternateKey) != null) {
                     String altPortStr = portProps.getProperty("alternate." + key);
                     StringTokenizer stk = new StringTokenizer(altPortStr, ",", false);

                     while (stk.hasMoreTokens()) {
                        String tok = stk.nextToken();
                        altPortsList.add(tok);
                     }
                  }

                  checkFreePortFromList(port, altPortsList, key, newPortProps, occupiedPorts);
               }
            }

            fos = new FileOutputStream(new File(portsFileStr));
            newPortProps.store(fos, "Ports");
         } finally {
            if (fos != null) {
               fos.close();
            }
         }
      }
   }

   public static void checkAndChangeMysqlPort(String fileNameWithAbsolutePath, int newport) {
      try {
         File mysqldsPath = new File(fileNameWithAbsolutePath);
         if (!mysqldsPath.exists()) {
            throw new FileNotFoundException("Specified File Not Found :: [" + fileNameWithAbsolutePath + "]");
         }

         StringBuilder buffer = new StringBuilder();
         BufferedReader br = null;
         BufferedWriter bw = null;

         try {
            br = new BufferedReader(new FileReader(mysqldsPath));

            for (String str = br.readLine(); str != null; str = br.readLine()) {
               Pattern pat = Pattern.compile("(.*url=.*)(jdbc.*):([0-9]*)(.*)");
               Matcher mat = pat.matcher(str);
               if (mat.matches()) {
                  int port = Integer.parseInt(mat.group(3));
                  String portString = ":" + port;
                  if (newport == -1) {
                     boolean isAvailable = isPortFree(port);
                     if (!isAvailable) {
                        port = getAvailablePort(port);
                     }
                  }

                  String newPortString = ":" + (newport == -1 ? port : newport);
                  buffer.append(str.replaceAll(portString, newPortString) + "\n");
               } else {
                  buffer.append(str);
                  buffer.append("\n");
               }
            }

            bw = new BufferedWriter(new FileWriter(mysqldsPath));
            bw.write(buffer.toString());
         } catch (Exception var16) {
            var16.printStackTrace();
         } finally {
            if (br != null) {
               br.close();
            }

            if (bw != null) {
               bw.close();
            }
         }
      } catch (Exception var18) {
         getLogger().log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
      }
   }

   public static boolean checkShutdownListenerPort() {
      return !HandShakeUtil.isServerListening();
   }

   public static int getFreePort(int port, Scanner scanner) {
      return getFreePort(port, scanner, null, new ArrayList());
   }

   private static int getFreePort(int port, Scanner scanner, String portName, List occupiedPorts) {
      if (scanner == null) {
         scanner = new Scanner(System.in);
      }

      if (isPortFree(port) && !occupiedPorts.contains(port + "")) {
         return port;
      } else {
         if (portName == null || portName.equals("")) {
            portName = "the server";
         }

         int newport = port;

         do {
            newport = getAvailablePort(newport);
         } while (occupiedPorts.contains(newport + ""));

         ConsoleOut.println("\nThe port " + port + " required for starting " + portName + " is already being used by another application");
         ConsoleOut.print("Please <enter> to proceed with this port " + newport + " [or] enter a valid port [or] Press e/E to Exit : ");
         if (scanner.hasNextLine()) {
            String input = scanner.nextLine();
            if (input != null) {
               if (input.trim().equals("")) {
                  return newport;
               }

               try {
                  int newport1 = -1;

                  try {
                     newport1 = Integer.parseInt(input.trim());
                  } catch (NumberFormatException var8) {
                     var8.printStackTrace();
                     System.exit(0);
                  }

                  return getFreePort(newport1, scanner, portName, occupiedPorts);
               } catch (Exception var9) {
                  getLogger().log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
                  return getFreePort(port, scanner, portName, occupiedPorts);
               }
            }
         }

         return newport;
      }
   }

   public static boolean isPortFree(int port) {
      String bindAddress = Configuration.getString("bindaddress");
      return isPortFree(port, bindAddress);
   }

   private static boolean isPortFree(int port, String bindAddress) {
      if (port <= 0) {
         return false;
      } else {
         ServerSocket sock = null;

         boolean var4;
         try {
            if (bindAddress == null) {
               sock = new ServerSocket(port);
            } else {
               sock = new ServerSocket(port, 0, InetAddress.getByName(bindAddress));
            }

            return true;
         } catch (Exception var14) {
            var4 = false;
         } finally {
            if (sock != null) {
               try {
                  sock.close();
               } catch (Exception var13) {
                  var13.printStackTrace();
               }
            }
         }

         return var4;
      }
   }

   public static int getAvailablePort(int port) {
      if (port <= 0) {
         port = 1024;
      }

      while (!isPortFree(++port)) {
      }

      return port;
   }

   public static void changePort(String portsFileStrWithAbsolutePath, String portName, int newPort) throws Exception {
      File portFile = new File(portsFileStrWithAbsolutePath);
      if (!portFile.exists()) {
         throw new FileNotFoundException("The given file :: [" + portFile + "] doesnot exists");
      } else {
         FileOutputStream fos = null;
         FileInputStream fis = null;
         Properties portProps = new Properties();

         try {
            fis = new FileInputStream(portFile);
            portProps = new Properties();
            portProps.load(fis);
            portProps.setProperty(portName, newPort + "");
         } catch (Exception var19) {
            var19.printStackTrace();
         } finally {
            if (fis != null) {
               fis.close();
            }
         }

         try {
            fos = new FileOutputStream(portFile);
            portProps.store(fos, "ports");
         } catch (Exception var18) {
            var18.printStackTrace();
         } finally {
            if (fos != null) {
               fos.close();
            }
         }
      }
   }

   public static boolean isStarted() {
      return started;
   }

   private static String buildString(String... strArray) {
      StringBuilder strBuff = new StringBuilder();

      for (String string : strArray) {
         strBuff.append(string);
      }

      return strBuff.toString();
   }

   public static ServerInterface getNewServerClassInstance() throws Exception {
      LoadJars();
      if (server == null) {
         URLClassLoader ucl = (URLClassLoader)Thread.currentThread().getContextClassLoader();
         String serverClassStr = Configuration.getString("server.class");
         if (serverClassStr != null && !serverClassStr.isEmpty()) {
            Class serverClass = ucl.loadClass(serverClassStr);
            return (ServerInterface)serverClass.newInstance();
         } else {
            throw new Exception("Configuration for server class is not defined");
         }
      } else {
         getLogger().log(Level.INFO, "Server instance already created.");
         return getServerInstance();
      }
   }

   public static class SysLogStream extends PrintStream {
      Logger logger = null;

      public SysLogStream(boolean isOut) throws Exception {
         super(System.err);
         this.logger = isOut ? Logger.getLogger("SYSOUT") : Logger.getLogger("SYSERR");
      }

      @Override
      public void println(String message) {
         this.log(message);
      }

      @Override
      public void println(Object message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(long message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(int message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(float message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(double message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(char[] message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(char message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void println(boolean message) {
         this.log(message ? "true" : "false");
      }

      @Override
      public void println() {
      }

      @Override
      public void print(String message) {
         this.log(message);
      }

      @Override
      public void print(Object message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(long message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(int message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(float message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(double message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(char[] message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(char message) {
         this.log(String.valueOf(message));
      }

      @Override
      public void print(boolean message) {
         this.log(message ? "true" : "false");
      }

      @Override
      public void flush() {
      }

      @Override
      public void close() {
      }

      @Override
      public boolean checkError() {
         return false;
      }

      @Override
      protected void setError() {
      }

      @Override
      public void write(int b) {
         this.log(String.valueOf(b));
      }

      @Override
      public void write(byte[] buf, int off, int len) {
         this.log(new String(buf, off, len));
      }

      private void log(String logMessage) {
         this.logger.log(Level.INFO, logMessage);
      }
   }
}
