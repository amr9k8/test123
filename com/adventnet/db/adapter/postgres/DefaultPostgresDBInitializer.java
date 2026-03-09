package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.DBInitializer;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.ServerFailureException;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.OSCheckUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class DefaultPostgresDBInitializer extends DBInitializer {
   private static final Logger OUT = Logger.getLogger(DefaultPostgresDBInitializer.class.getName());
   private static final Logger PGLOGGER = Logger.getLogger("pglog");
   String dbhome;
   boolean isDaemonStarted = false;
   private static String socket = "";
   boolean printErrMessage = false;
   static String dbServiceName = null;
   protected static final int MAX_RETRIES_COUNT = Configuration.getInteger("DBStartupRetries", 120);
   protected Boolean hasDBService = null;
   protected String dataDirectory = null;
   protected String dataDirectoryOwnerName = null;
   protected Boolean isRootUser = null;
   protected int checkPIDStatusTimeout = Configuration.getInteger("check.pid.status.timeout", 25);
   private static AtomicBoolean pgctlErrorFlag = new AtomicBoolean(false);
   protected File pg_isReady = null;
   public static final Pattern DB_HOME_PATH_PATTERN = Pattern.compile("[\\w:\\\\ \\-/._()]*", 2);

   public void initialize(Properties properties) {
      String defaultDBHome = SERVER_HOME + File.separator + "pgsql";
      this.dbhome = properties != null ? properties.getProperty("db.home", System.getProperty("db.home", defaultDBHome)) : defaultDBHome;
      OUT.log(Level.INFO, "db.home ::: {0}", this.dbhome);
      if (!this.isWindows) {
         String sockethome = this.buildString(this.dbhome, File.separator, "tmp");

         try {
            File f = new File(sockethome);
            if (!f.exists()) {
               f.mkdir();
            }

            socket = f.getCanonicalPath();
         } catch (IOException var6) {
            var6.printStackTrace();
         }
      }

      try {
         this.dataDirectory = new File(this.buildString(this.dbhome, File.separator, "data")).getCanonicalPath();
      } catch (IOException var5) {
         OUT.severe("Exception occurred while initializing data directory" + var5.getMessage());
         var5.printStackTrace();
      }
   }

   @Override
   public boolean preDBServerStartUp() throws IOException {
      return true;
   }

   @Override
   public boolean postDBServerStartUp() throws IOException {
      return true;
   }

   @Override
   public boolean startDBServer(int port, String host, String userName, String password) throws IOException {
      if (!this.preDBServerStartUp()) {
         OUT.log(Level.WARNING, "Since prehandling of database server has failed, startDBServer is skipped.");
         return false;
      } else {
         Boolean isInvokedFromScript = Boolean.getBoolean("startscript");
         if (userName.equalsIgnoreCase("postgres")) {
            throw new IllegalArgumentException(
               "Username cannot be postgres. Hint: DB connecting user cannot be a super user. Provide a normal user credential."
            );
         } else if (!DB_HOME_PATH_PATTERN.matcher(this.dbhome).matches()) {
            throw new InvalidPathException(
               this.dbhome, "DB Home must be an absolute path containing only letter, numbers, space, characters like '-', '/', '.', '_'"
            );
         } else {
            File file = new File(this.dataDirectory + File.separator + "postmaster.pid");
            OUT.log(Level.INFO, "Checking for existence of postmaster.pid file :: {0}", file.exists());
            if (file.exists()) {
               OUT.log(Level.INFO, "Attempting to delete postmaster.pid :: {0}", file.delete());
            }

            file = new File(this.dataDirectory + File.separator + "backup_label");
            OUT.log(Level.INFO, "Checking for existence of backup_label file :: {0}", file.exists());
            if (file.exists()) {
               OUT.log(Level.INFO, "Attempting to delete backup_label :: {0}", file.delete());
            }

            if (!this.hasDBService()) {
               this.validateVersion();
               OUT.info("Checking for IPV6 support");
               InetAddress address = InetAddress.getByName("localhost");
               OUT.log(Level.INFO, "Resolved address of host [{0}] is [{1}]", new Object[]{host, address});
               if (address instanceof Inet6Address) {
                  PostgresConfUtil.grantAccessForHost("::1/128", false);
               }

               OUT.info("Going to start DB server using pg_ctl utility.");
               Process startDBProcess = this.executePgCtlUtility(port, host, "start");
               List<String> errMsgList = new ArrayList<>();
               errMsgList.add("address already in use");
               errMsgList.add("could not create any tcp/ip sockets");
               this.dump(startDBProcess, PGLOGGER, errMsgList, pgctlErrorFlag);

               try {
                  OUT.info("waitfor pgctl Utility returns :: " + startDBProcess.waitFor());
               } catch (InterruptedException var12) {
                  OUT.severe("Exception occured while executing the pg_ctl utility.");
                  var12.printStackTrace();
               }

               if (pgctlErrorFlag.get()) {
                  OUT.info("pgctl error flag returns :: " + pgctlErrorFlag.get());
                  throw new IOException("Trying to start PostgresSQL server failed");
               }
            } else {
               OUT.info("Going to start Windows DB service.");
               OUT.log(Level.INFO, "Windows DB service name :::: {0}", dbServiceName);
               this.dump(this.executeDBServiceCommand("start"));
            }

            this.isDaemonStarted = this.isServerStarted(port, host, userName);
            if (!this.isDaemonStarted) {
               if (this.isPgReady(port, host, userName) == 1) {
                  OUT.info("Database server is running but rejecting connections!!");
                  this.stopDBUsingPgCtlUtility(port, host, userName, isInvokedFromScript);
               }

               if (isInvokedFromScript) {
                  ConsoleOut.println("Trying to start PostgresSQL server failed ");
               }

               if (this.isWindows) {
                  Map<String, String> env = System.getenv();
                  String machineName = env.get("COMPUTERNAME");
                  String domain = env.get("USERDOMAIN");
                  String appUserName = env.get("USERNAME");
                  if (!appUserName.equalsIgnoreCase(machineName + "$")) {
                     String message = "Please login to the system as "
                        + domain
                        + "\\"
                        + appUserName
                        + " and execute initPgsql.bat script with administrator privileges. If issue is not yet solved, please contact support.";
                     OUT.log(Level.SEVERE, message);
                     if (isInvokedFromScript) {
                        ConsoleOut.println(message);
                     }

                     throw new ServerFailureException(10018, message);
                  }
               }

               throw new ConnectException("Trying to start PostgresSQL server failed ");
            } else {
               if (isInvokedFromScript) {
                  ConsoleOut.println("Database server successfully started...");
               }

               if (!this.postDBServerStartUp()) {
                  OUT.warning("Handling for post DB Startup is not successfull!!");
               }

               return this.isDaemonStarted;
            }
         }
      }
   }

   private void validateVersion() throws IOException {
      try {
         String version = this.getVersion();
         String[] versionIndex = version.split("\\.");
         String shortVersion = versionIndex[0] + "." + versionIndex[1];
         Float dbVer = new Float(shortVersion);
         if (dbVer < new Float("9.2")) {
            throw new UnsupportedOperationException(
               "Trying to connect to an incompatible version, PostgreSQL " + version + ". Only PostgreSQL versions 9.2 and above are supported"
            );
         }
      } catch (Exception var5) {
         throw new IOException(var5.getMessage(), var5);
      }
   }

   @Override
   public void stopDBServer(int port, String host, String userName, String password) throws IOException {
      Boolean isInvokedFromScript = Boolean.getBoolean("stopscript");
      if (this.isDaemonStarted || isInvokedFromScript) {
         if (userName.equalsIgnoreCase("postgres")) {
            throw new IllegalArgumentException(
               "Username cannot be postgres. Hint: DB connecting user cannot be a super user. Provide a normal user credential."
            );
         }

         this.checkForPgIsReadybinary();
         OUT.info("Stopping PgSQL Server ...");
         if (!this.hasDBService()) {
            if (!this.checkServerStatus(host, port, userName)) {
               if (this.isPgReady(port, host, userName) != 1) {
                  OUT.info("Database server not running.");
                  if (isInvokedFromScript) {
                     ConsoleOut.println("Database server not running.");
                  }

                  return;
               }

               OUT.info("Database server is running but rejecting connections");
            }

            this.preDBServerShutDown();
            this.stopDBUsingPgCtlUtility(port, host, userName, isInvokedFromScript);
         } else {
            OUT.info("Going to stop Windows DB service.");
            OUT.log(Level.INFO, "Windows DB service name :::: {0}", dbServiceName);
            this.preDBServerShutDown();
            this.dump(this.executeDBServiceCommand("stop"));
            if (!this.isServerStopped(port, host, userName)) {
               if (isInvokedFromScript) {
                  ConsoleOut.println("Unable to stop DB server !!!");
               }

               OUT.severe("Unable to stop DB server !!!");
            } else if (isInvokedFromScript) {
               ConsoleOut.println("Shutdown completed.....");
            }
         }
      }

      this.postDBServerShutDown();
   }

   private void stopDBUsingPgCtlUtility(int port, String host, String userName, boolean isInvokedFromScript) throws IOException {
      OUT.info("Going to stop DB server using pg_ctl utility.");
      Process stopDBProcess = this.executePgCtlUtility(port, host, "stop");
      List<String> errMsgList = new ArrayList<>();
      errMsgList.add("server does not shut down");
      this.dump(stopDBProcess, PGLOGGER, errMsgList, pgctlErrorFlag);

      try {
         OUT.info("waitfor pgctl Utility stop returns :: " + stopDBProcess.waitFor());
      } catch (InterruptedException var8) {
         OUT.severe("Exception occured while executing the pg_ctl utility.");
         var8.printStackTrace();
      }

      if (stopDBProcess.exitValue() != 0 || pgctlErrorFlag.get()) {
         OUT.info("pgctl error flag returns :: " + pgctlErrorFlag.get());
         OUT.severe("Trying to stop PostgresSQL server using pg_ctl utility failed");
      }

      if (!this.isServerStopped(port, host, userName)) {
         if (isInvokedFromScript) {
            ConsoleOut.println("Unable to stop DB server !!!");
         }

         OUT.severe("Unable to stop DB server !!!");
      } else if (isInvokedFromScript) {
         ConsoleOut.println("Shutdown completed.....");
      }
   }

   private Process executeDBServiceCommand(String operation) throws IOException {
      List<String> commandToBeExecuted = new ArrayList<>();
      commandToBeExecuted.add("sc");
      commandToBeExecuted.add(operation);
      commandToBeExecuted.add(dbServiceName);
      OUT.log(Level.INFO, "Command to be executed ::: {0}", commandToBeExecuted);
      ProcessBuilder process = new ProcessBuilder(commandToBeExecuted);
      return process.start();
   }

   public Process executePgCtlUtility(int port, String host, String operation) throws IOException {
      List<String> commandList = new ArrayList<>();
      this.dbhome = this.dbhome.replace("/", File.separator);
      String pgctlPath = this.buildString(this.dbhome, File.separator, "bin", File.separator, this.isWindows ? "pg_ctl.exe" : "pg_ctl");
      File pg_ctl = new File(pgctlPath);
      if (!pg_ctl.exists()) {
         OUT.log(Level.INFO, "pg_ctl path :: {0}", pgctlPath);
         String errMsg = pgctlPath + " file does not exist. Please check whether the AntiVirus software has quarantined the file.";
         ConsoleOut.println(errMsg);
         throw new IOException(errMsg);
      } else {
         commandList.add(pg_ctl.getCanonicalPath());
         if (!operation.equals("status") && !operation.equals("reload")) {
            commandList.add("-w");
            commandList.add("-D");
            commandList.add(this.dataDirectory);
            commandList.add("-o");
            commandList.add("\"-p" + port + "\"");
            if ("start".equals(operation)) {
               commandList.add(operation);
            } else if ("stop".equals(operation)) {
               commandList.add(operation);
               commandList.add("-s");
               commandList.add("-m");
               commandList.add("fast");
            }
         } else {
            commandList.add(operation);
            commandList.add("-D");
            commandList.add(this.dataDirectory);
         }

         OUT.log(Level.SEVERE, "Command :: {0}", commandList);
         File extLibDir = new File(this.dbhome + File.separator + "extlib");
         if (!this.isWindows && this.isCurrentUserLinuxRootUser()) {
            List<String> commandList1 = new ArrayList<>();
            commandList1.add("su");
            commandList1.add("-");
            commandList1.add(this.getDataDirectoryOwnerName());
            commandList1.add("-c");
            StringBuilder str = new StringBuilder();

            for (String string : commandList) {
               string = string.replaceAll("\"", "\\\"");
               str.append(string);
               str.append(" ");
            }

            if (!this.isWindows && extLibDir.exists()) {
               String ldLibPath = this.buildString("/lib:", extLibDir.getCanonicalPath(), ":$LD_LIBRARY_PATH");
               ldLibPath = "LD_LIBRARY_PATH=" + ldLibPath + " ";
               commandList1.add(ldLibPath + str.toString());
            } else {
               commandList1.add(str.toString());
            }

            OUT.log(Level.FINE, "Command to be executed {0} ", Arrays.asList(commandList1));
            return this.executeCommand(commandList1, null);
         } else {
            Properties envProp = new Properties();
            if (!this.isWindows && extLibDir.exists()) {
               String ldLibPath = this.buildString("/lib:", extLibDir.getCanonicalPath(), ":$LD_LIBRARY_PATH");
               envProp.put("LD_LIBRARY_PATH", ldLibPath);
            }

            if (!Configuration.getString("OPENSSL_CONF", "").isEmpty()) {
               envProp.put("OPENSSL_CONF", Configuration.getString("OPENSSL_CONF"));
            }

            OUT.log(Level.FINE, "Command to be executed {0} ", commandList);
            return this.executeCommand(commandList, envProp);
         }
      }
   }

   private boolean isCurrentUserLinuxRootUser() throws IOException {
      if (this.isRootUser == null) {
         String currentUserID = getUserID(null);
         OUT.log(Level.FINE, "currentuser :::: {0}", currentUserID);
         this.isRootUser = currentUserID.trim().equals("0");
      }

      return this.isRootUser;
   }

   private static String getUserID(String userName) throws IOException {
      List<String> commandToBeExecuted = new ArrayList<>();
      commandToBeExecuted.add("id");
      commandToBeExecuted.add("-g");
      if (userName != null) {
         commandToBeExecuted.add(userName);
      }

      ProcessBuilder process = new ProcessBuilder(commandToBeExecuted);
      Process start = process.start();
      String id = new BufferedReader(new InputStreamReader(start.getInputStream())).readLine();
      start.destroy();
      return id;
   }

   private String getDataDirectoryOwnerName() throws IOException {
      if (this.dataDirectoryOwnerName == null) {
         List<String> cmd = new ArrayList<>();
         cmd.add("stat");
         if (OSCheckUtil.getOSName().toLowerCase(Locale.ENGLISH).indexOf("mac os") != -1) {
            cmd.add("-f");
            cmd.add("%Su");
         } else {
            cmd.add("-c");
            cmd.add("%U");
         }

         cmd.add(this.dataDirectory);
         OUT.log(Level.INFO, "Command to be executed ::: {0}", cmd);
         ProcessBuilder ps = new ProcessBuilder(cmd);
         Process ownerProcess = ps.start();
         String ipStream = new BufferedReader(new InputStreamReader(ownerProcess.getInputStream())).readLine();
         if (ipStream == null) {
            this.dump(ownerProcess);
            throw new IOException("Error occured while getting data directory owner name.");
         }

         this.dataDirectoryOwnerName = ipStream.trim();
         OUT.log(Level.INFO, "dataDirectoryOwnerName :::: {0}", this.dataDirectoryOwnerName);
         ownerProcess.destroy();
      }

      return this.dataDirectoryOwnerName;
   }

   public boolean createDB(int port, String host, String userName, String passwd, String dbName) {
      OUT.info("Checking is DB server ready to accept connection...");
      if (this.isDBExists(port, host, userName, passwd, dbName)) {
         return true;
      } else {
         try {
            for (int retry = 0; retry < MAX_RETRIES_COUNT; retry++) {
               String createDBCmd = "CREATE DATABASE " + (this.isWindows ? "\\\"" + dbName + "\\\"" : "\"" + dbName + "\"");
               createDBCmd = createDBCmd + " OWNER = " + (this.isWindows ? "\\\"" + userName + "\\\"" : "\"" + userName + "\"");
               Process p = this.executeCommand(port, host, userName, passwd, "postgres", createDBCmd);
               BufferedReader errBuf = new BufferedReader(new InputStreamReader(p.getErrorStream()));
               BufferedReader ipBuf = new BufferedReader(new InputStreamReader(p.getInputStream()));
               String errorStream = null;
               String ipStream = ipBuf.readLine();
               String chkErrorMsg = " database \"" + dbName + "\" already exists";

               while (true) {
                  if ((errorStream = errBuf.readLine()) != null) {
                     OUT.log(Level.INFO, "ErrorStream ::: {0}", errorStream);
                     errorStream = errorStream.toLowerCase(Locale.ENGLISH);
                     if (errorStream.contains(chkErrorMsg.toLowerCase(Locale.ENGLISH))) {
                        OUT.log(Level.FINE, "Database {0} already exists", dbName);
                        this.dump(p);
                        return true;
                     }

                     if (!errorStream.contains("the database system is starting up")
                        && !errorStream.contains("could not connect to server: connection refused")) {
                        if (errorStream.contains("the database system is shutting down") || errorStream.contains("password authentication failed for user")) {
                           OUT.log(Level.SEVERE, "Problem while creating database {0}.", dbName);
                           this.dump(p);
                           return false;
                        }
                        continue;
                     }

                     OUT.info("Retrying createDB command");
                     p.destroy();
                  }

                  if (ipStream != null && ipStream.equalsIgnoreCase("CREATE DATABASE")) {
                     OUT.log(Level.INFO, "Database {0} created successfully...", dbName);
                     this.dump(p);
                     return true;
                  }
                  break;
               }
            }
         } catch (Exception var14) {
            OUT.log(Level.SEVERE, " \n \n Exception during createDB execution {0}.", (Throwable)var14);
         }

         return false;
      }
   }

   public boolean isDBExists(int port, String host, String userName, String passwd, String dbName) {
      int retrycount = 0;

      while (true) {
         label525: {
            if (retrycount < MAX_RETRIES_COUNT) {
               Process p = null;

               try {
                  String isDBExistsCmd = "SELECT 'exists' FROM pg_database WHERE datname='" + dbName + "'";
                  p = this.executeCommand(port, host, userName, passwd, "postgres", isDBExistsCmd);

                  try (
                     BufferedReader errBuf = new BufferedReader(new InputStreamReader(p.getErrorStream()));
                     BufferedReader ipBuf = new BufferedReader(new InputStreamReader(p.getInputStream()));
                  ) {
                     String errorStream = null;
                     String chkErrorMsg = "the database system is starting up";

                     while ((errorStream = errBuf.readLine()) != null) {
                        OUT.log(Level.INFO, "ErrorStream ::: {0}", errorStream);
                        errorStream = errorStream.toLowerCase(Locale.ENGLISH);
                        if (!errorStream.contains("the database system is starting up")
                           && !errorStream.contains("could not connect to server: connection refused")) {
                           if (errorStream.contains("the database system is shutting down") || errorStream.contains("password authentication failed for user")) {
                              OUT.log(Level.SEVERE, "Problem while connecting database.");
                              this.dump(p);
                              return false;
                           }

                           if (errorStream.contains(chkErrorMsg)) {
                              continue;
                           }

                           OUT.info("Database server is not ready to accept connection.");
                           p.destroy();
                           break;
                        }

                        OUT.info("Retrying DB exists command");
                        p.destroy();
                        break;
                     }

                     String ipStream = null;
                     String dataRetrieved = null;

                     while ((ipStream = ipBuf.readLine()) != null) {
                        dataRetrieved = dataRetrieved + ipStream;
                     }

                     if (dataRetrieved != null && dataRetrieved.contains("exists")) {
                        OUT.log(Level.INFO, "Database already exists");
                        this.dump(p);
                        return true;
                     }
                  }
               } catch (IOException var69) {
                  OUT.log(Level.SEVERE, " \n \n Exception while checking existance of DB {0}.", (Throwable)var69);
                  break label525;
               } finally {
                  if (p != null) {
                     p.destroy();
                  }
               }
            }

            return false;
         }

         retrycount++;
      }
   }

   protected Process executeCommand(int port, String host, String userName, String passwd, String dbName, String commandToBeExecute) throws IOException {
      return this.executeCommand(port, host, userName, passwd, dbName, commandToBeExecute, null);
   }

   protected Process executeCommand(int port, String host, String userName, String passwd, String dbName, String commandToBeExecute, List<String> otherArgs) throws IOException {
      try {
         List<String> commandList = new ArrayList<>();
         commandList.add(new File(this.buildString(this.dbhome, File.separator, "bin", File.separator, "psql")).getCanonicalPath());
         commandList.add("-U");
         commandList.add(userName);
         commandList.add("-p");
         commandList.add(String.valueOf(port));
         if (!host.equals("localhost")) {
            commandList.add("-h");
            commandList.add(host);
         } else {
            String hostAddress = this.getHostAddressName(host);
            OUT.log(Level.INFO, "hostAddress of localhost is {0}", hostAddress);
            commandList.add("-h");
            commandList.add(hostAddress);
         }

         if (otherArgs != null && !otherArgs.isEmpty()) {
            commandList.addAll(otherArgs);
         }

         commandList.add("-c");
         commandList.add(commandToBeExecute);
         commandList.add("-d");
         commandList.add(dbName);
         commandList.add("-w");
         OUT.log(Level.INFO, "Command to be executed :::: {0} ", commandList);
         Properties envProp = new Properties();
         envProp.setProperty("PGPASSWORD", passwd);
         File extLibDir = new File(this.dbhome + File.separator + "extlib");
         if (!this.isWindows && extLibDir.exists()) {
            String ldLibPath = this.buildString("/lib:", extLibDir.getCanonicalPath(), ":$LD_LIBRARY_PATH");
            envProp.setProperty("LD_LIBRARY_PATH", ldLibPath);
         }

         if (!Configuration.getString("OPENSSL_CONF", "").isEmpty()) {
            envProp.setProperty("OPENSSL_CONF", Configuration.getString("OPENSSL_CONF"));
         }

         return this.executeCommand(commandList, envProp);
      } catch (Exception var12) {
         var12.printStackTrace();
         return null;
      }
   }

   protected Process executeFile(int port, String host, String userName, String password, String dbName, String filePath) throws IOException {
      List<String> commandList = new ArrayList<>();
      commandList.add(new File(this.buildString(this.dbhome, File.separator, "bin", File.separator, "psql")).getCanonicalPath());
      commandList.add("-U");
      commandList.add(userName);
      commandList.add("-p");
      commandList.add(String.valueOf(port));
      if (!host.equals("localhost")) {
         commandList.add("-h");
         commandList.add(host);
      } else {
         String hostAddress = this.getHostAddressName(host);
         OUT.log(Level.FINE, "hostAddress of localhost is {0}", hostAddress);
         commandList.add("-h");
         commandList.add(hostAddress);
      }

      commandList.add("-f");
      commandList.add(new File(filePath).getAbsolutePath());
      commandList.add("-d");
      commandList.add(dbName);
      commandList.add("-w");
      Properties envProp = new Properties();
      envProp.setProperty("PGPASSWORD", password);
      File extLibDir = new File(this.dbhome + File.separator + "extlib");
      if (!this.isWindows && extLibDir.exists()) {
         String ldLibPath = this.buildString("/lib:", extLibDir.getCanonicalPath(), ":$LD_LIBRARY_PATH");
         envProp.setProperty("LD_LIBRARY_PATH", ldLibPath);
      }

      if (!Configuration.getString("OPENSSL_CONF", "").isEmpty()) {
         envProp.setProperty("OPENSSL_CONF", Configuration.getString("OPENSSL_CONF"));
      }

      return this.executeCommand(commandList, envProp);
   }

   Process executeCommand(List<String> commandList, Properties envVariables) throws IOException {
      OUT.log(Level.INFO, "Command to be executed {0} ", commandList);
      ProcessBuilder processBuilder = new ProcessBuilder(commandList);
      Map<String, String> environment = processBuilder.environment();
      if (envVariables != null) {
         Enumeration<Object> keys = envVariables.keys();

         while (keys.hasMoreElements()) {
            String key = (String)keys.nextElement();
            environment.put(key, envVariables.getProperty(key));
         }
      }

      return processBuilder.start();
   }

   public boolean checkServerStatus(String host, int port, String userName) throws IOException {
      try {
         if (this.pg_isReady == null) {
            this.checkForPgIsReadybinary();
         }

         boolean isRunning = this.getServerStatus(host, port, userName, true);
         if (isRunning && Boolean.getBoolean("startscript")) {
            ConsoleOut.println("Database server already running.");
         }

         return isRunning;
      } catch (IOException var7) {
         String errMsg = var7.getMessage();
         if (errMsg.indexOf("Access is denied") != -1) {
            ConsoleOut.println(
               "Unable execute "
                  + this.pg_isReady.getAbsolutePath()
                  + " file. Access is denied.\n* Please check whether the Antivirus software preventing pg_isready file execution."
            );
         } else if (errMsg.indexOf("The system cannot find the file specified") != -1) {
            String errorMsg = this.pg_isReady.getAbsolutePath() + " file does not exist. Kindly check whether the AntiVirus software has quarantined the file.";
            ConsoleOut.println(errorMsg);
         }

         throw var7;
      }
   }

   @Deprecated
   public boolean isServerStarted(int port, String host, String userName, String password) {
      return this.isServerStarted(port, host, userName);
   }

   public boolean isServerStarted(int port, String host, String userName) {
      OUT.log(Level.INFO, "is DB registered as a service ::: {0}", this.hasDBService());
      if (this.hasDBService() && !this.getServiceStatus("RUNNING")) {
         OUT.severe("Unable to START Windows DB service... Returning false...");
         return false;
      } else {
         boolean isServerStarted = false;

         try {
            isServerStarted = this.getServerStatus(host, port, userName, true);
         } catch (IOException var6) {
            OUT.log(Level.SEVERE, "Exception occured while checking server status.", (Throwable)var6);
         }

         OUT.log(Level.INFO, "isServerStarted :: going to return :: {0}", isServerStarted);
         return isServerStarted;
      }
   }

   public boolean isServerStopped(int port, String host, String userName) {
      boolean isServerStopped = false;

      try {
         isServerStopped = !this.getServerStatus(host, port, userName, false);
      } catch (IOException var8) {
         OUT.log(Level.SEVERE, "Exception occured while checking server status", (Throwable)var8);
      }

      boolean isPidFileDeleted = false;
      OUT.log(Level.INFO, "isServerStopped :: going to return :: {0}", isServerStopped);
      OUT.log(Level.INFO, "is DB registered as a service ::: {0}", this.hasDBService());
      if (this.hasDBService() && !this.getServiceStatus("STOPPED")) {
         OUT.severe("Unable to STOP Windows DB service... Returning false...");
         return false;
      } else {
         try {
            File postmasterPid = new File(this.buildString(this.dataDirectory, File.separator, "postmaster.pid"));
            OUT.log(Level.INFO, "Check PID status default timeout ", CHECK_PID_STATUS_TIMEOUT);

            for (int i = 0; i < CHECK_PID_STATUS_TIMEOUT; i++) {
               if (!postmasterPid.exists()) {
                  isPidFileDeleted = true;
                  OUT.info("postmaster.pid file doesn't exist.");
                  break;
               }

               OUT.warning("postmaster.pid file exist. Waiting for DB server shutdown...");
               Thread.sleep(1000L);
            }
         } catch (InterruptedException var9) {
            OUT.log(Level.SEVERE, null, var9);
         }

         OUT.log(Level.INFO, "isServerStopped method returning status ::: {0}", isServerStopped);
         return isServerStopped && isPidFileDeleted;
      }
   }

   protected boolean getServerStatus(String host, int port, String userName, boolean getActiveStatus) throws IOException {
      boolean serverStatus = false;
      boolean serverStartedProcessingRequest = false;

      for (int count = 0; count < MAX_RETRIES_COUNT; count++) {
         int pgReady = this.isPgReady(port, host, userName);
         if (getActiveStatus && pgReady == 0) {
            serverStatus = true;
         } else if (getActiveStatus && serverStartedProcessingRequest && pgReady == 2) {
            OUT.log(Level.INFO, "DB server failed to process request ");
            serverStatus = false;
         } else if (!getActiveStatus && pgReady == 2) {
            serverStatus = false;
         } else if (pgReady == 1 && !serverStartedProcessingRequest) {
            serverStartedProcessingRequest = true;
         }

         OUT.log(Level.INFO, "isServerRunning :: {0}", serverStatus);
         if (pgReady == 0 || pgReady == 2) {
            break;
         }

         try {
            Thread.sleep(1000L);
         } catch (InterruptedException var10) {
            OUT.log(Level.FINE, null, var10);
         }
      }

      return serverStatus;
   }

   protected void validateDataDirectory(String host, int port, String userName, String password) throws IOException {
      OUT.info("Validating data_directory path with running server.");
      Process executeCommand = this.executeCommand(port, host, userName, password, "postgres", "SHOW data_directory");
      BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(executeCommand.getInputStream()));
      BufferedReader errorReader = new BufferedReader(new InputStreamReader(executeCommand.getErrorStream()));
      String line = null;

      while ((line = bufferedReader.readLine()) != null) {
         if (line.endsWith("data")) {
            OUT.info("dataDirectory path from server ::" + line);
            break;
         }
      }

      this.dump(executeCommand, null, null, pgctlErrorFlag);
      if (line != null && !this.dataDirectory.equals(new File(line.trim()).getCanonicalPath())) {
         throw new IOException("Could not start Postgres database, The port " + port + " is in use.");
      } else {
         String errorStream = null;

         while ((errorStream = errorReader.readLine()) != null) {
            OUT.log(Level.SEVERE, "ErrorStream ::: {0}", errorStream);
            errorStream = errorStream.toLowerCase(Locale.ENGLISH);
            if (errorStream.contains("password authentication failed for user")) {
               ConsoleOut.println(
                  "password authentication failed for user: " + userName + ". Given credentials do not match with running postgres server instance."
               );
               throw new IOException(
                  "password authentication failed for user: " + userName + " since port: " + port + " is occupied by another server instance"
               );
            }
         }
      }
   }

   protected boolean getServiceStatus(String serviceMsg) {
      if (!this.hasDBService()) {
         return false;
      } else {
         for (int count = 0; count < MAX_RETRIES_COUNT; count++) {
            try {
               Thread.sleep(1000L);
               Process statusProcess = null;
               statusProcess = this.executeDBServiceCommand("query");
               BufferedReader buf = new BufferedReader(new InputStreamReader(statusProcess.getInputStream()));
               String inputStream = null;

               while ((inputStream = buf.readLine()) != null) {
                  OUT.info(inputStream);
                  if (inputStream.contains("STATE")) {
                     statusProcess.destroy();
                     if (inputStream.contains(serviceMsg)) {
                        OUT.log(Level.INFO, "isWindowsServiceStarted returning :: true");
                        return true;
                     }
                     break;
                  }
               }
            } catch (InterruptedException var6) {
               OUT.log(Level.FINE, null, var6);
            } catch (IOException var7) {
               OUT.log(Level.FINE, "ioe :: {0}", (Throwable)var7);
            }

            OUT.log(Level.INFO, "isWindowsServiceStarted :: false");
         }

         return false;
      }
   }

   protected boolean hasDBService() {
      if (this.hasDBService == null) {
         this.hasDBService = dbServiceName != null && this.isWindows;
      }

      return this.hasDBService;
   }

   public boolean isDBReadyToAcceptConnection(int port, String host, String userName, String passwd) throws IOException {
      float version = 0.0F;

      try {
         String ver = this.getVersion();
         if (ver != null) {
            ver = ver.substring(0, ver.lastIndexOf("."));
            version = new Float(ver);
         }
      } catch (Exception var21) {
         throw new IOException(var21);
      }

      OUT.info("Checking is DB server ready to accept connection...");

      for (int retry = 0; retry < MAX_RETRIES_COUNT; retry++) {
         String createDBCmd = "SELECT 1";
         Process p = this.executeCommand(port, host, userName, passwd, "postgres", createDBCmd);
         BufferedReader errBuf = null;
         BufferedReader ipBuf = null;

         try {
            errBuf = new BufferedReader(new InputStreamReader(p.getErrorStream()));
            ipBuf = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String errorStream = null;
            String ipStream = ipBuf.readLine();
            String chkErrorMsg = "the database system is starting up";

            while (true) {
               if ((errorStream = errBuf.readLine()) != null) {
                  OUT.log(Level.INFO, "ErrorStream ::: {0}", errorStream);
                  errorStream = errorStream.toLowerCase(Locale.ENGLISH);
                  if (errorStream.contains("the database system is shutting down") || errorStream.contains("password authentication failed for user")) {
                     OUT.log(Level.SEVERE, "Problem while connecting database.");
                     this.dump(p);
                     return false;
                  }

                  if (errorStream.contains("could not initiate gssapi security context") && version >= 14.0F) {
                     OUT.log(Level.INFO, "Assuming PostgreSQL 14 and above and user {0} doesn't exists", userName);
                     p.destroy();
                     return false;
                  }

                  if (errorStream.contains(chkErrorMsg)) {
                     continue;
                  }

                  OUT.info("Database server is not ready to accept connection.");
                  p.destroy();
               }

               if (ipStream != null) {
                  OUT.log(Level.INFO, "Database server responsing...\nDatabase server is now READY to accept connections!!!");
                  this.dump(p);
                  return true;
               }

               try {
                  TimeUnit.SECONDS.sleep(1L);
               } catch (InterruptedException var19) {
                  OUT.log(Level.FINE, null, var19);
               }
               break;
            }
         } finally {
            if (errBuf != null) {
               errBuf.close();
            }

            if (ipBuf != null) {
               ipBuf.close();
            }
         }
      }

      return false;
   }

   void checkForPgIsReadybinary() throws IOException {
      String pgIsreadyPath = this.buildString(this.dbhome, File.separator, "bin", File.separator, this.isWindows ? "pg_isready.exe" : "pg_isready");
      this.pg_isReady = new File(pgIsreadyPath);
      OUT.info(this.pg_isReady.getAbsolutePath() + " isExists :: " + this.pg_isReady.exists());
      if (!this.pg_isReady.exists()) {
         OUT.log(Level.SEVERE, "pg_isready binary does not exist. This may cause problem while checking server status if the startDBServer is true.");
         if (Boolean.getBoolean("stopscript") || Boolean.getBoolean("startscript")) {
            ConsoleOut.println("ERROR : pg_isready file, which is mandatory for DB server start/stop, does not exist.");
         }

         throw new IOException("pg_isready file, which is mandatory for DB server start/stop, does not exist.");
      }
   }

   public int isPgReady(int port, String host, String userName) throws IOException {
      if (this.pg_isReady == null) {
         this.checkForPgIsReadybinary();
      }

      int exitCode = 0;
      List<String> commandList = new ArrayList<>();
      commandList.add(this.pg_isReady.getAbsolutePath());
      if (!host.equals("localhost")) {
         commandList.add("--host");
         commandList.add(host);
      } else {
         commandList.add("--host");
         commandList.add(this.getHostAddressName(host));
      }

      commandList.add("--port");
      commandList.add(Integer.toString(port));
      commandList.add("-t");
      commandList.add(Integer.toString(MAX_RETRIES_COUNT));
      commandList.add("--username");
      commandList.add(userName);
      Properties envProp = null;
      if (!Configuration.getString("OPENSSL_CONF", "").isEmpty()) {
         envProp = new Properties();
         envProp.setProperty("OPENSSL_CONF", Configuration.getString("OPENSSL_CONF"));
      }

      Process isReadyProc = this.executeCommand(commandList, envProp);
      this.dump(isReadyProc);

      try {
         exitCode = isReadyProc.waitFor();
      } catch (InterruptedException var9) {
         OUT.log(Level.FINE, null, var9);
         OUT.warning("isReadyProc interrupted, hence returning false");
      }

      OUT.info("pg_isready returning status :: " + exitCode);
      return exitCode;
   }

   @Override
   public boolean isServerStarted() throws IOException {
      DBAdapter dbAdapter = RelationalAPI.getInstance().getDBAdapter();
      Properties props = dbAdapter.getDBProps();
      OUT.log(Level.FINEST, "props :: {0}", props);
      this.checkForPgIsReadybinary();
      return this.checkServerStatus(props.getProperty("Server"), (Integer)props.get("Port"), props.getProperty("username"));
   }

   @Override
   public String getHostAddressName(String hostname) throws IOException {
      String hostAddressName = super.getHostAddressName(hostname);
      OUT.log(Level.FINE, "Resolved hostAddressName :: {0}", hostAddressName);
      return hostAddressName;
   }

   @Override
   public String getVersion() throws Exception {
      String postgres = this.dbhome + File.separator + "bin" + File.separator + "postgres" + (this.isWindows ? ".exe" : "");
      if (new File(postgres).exists()) {
         OUT.fine("Getting current version using 'postgres' binary.");
         List<String> commandList = new ArrayList<>();
         commandList.add(postgres);
         commandList.add("-V");
         Process postgresProcess = this.executeCommand(commandList, null);
         String pgVersion = new BufferedReader(new InputStreamReader(postgresProcess.getInputStream())).readLine();
         int waitFor = postgresProcess.waitFor();
         OUT.log(Level.FINE, "postgresProcess waitFor :: {0}", waitFor);
         postgresProcess.destroy();
         if (pgVersion != null) {
            pgVersion = pgVersion.substring(pgVersion.lastIndexOf("PostgreSQL)") + "PostgreSQL)".length() + 1).trim();
            if (pgVersion.contains("(")) {
               pgVersion = pgVersion.substring(0, pgVersion.indexOf("(")).trim();
            }
         }

         OUT.log(Level.FINE, "Returning version {0}", pgVersion);
         return pgVersion;
      } else {
         Connection conn = null;
         String version = null;

         try {
            conn = RelationalAPI.getInstance().getConnection();
            version = this.executeVersionQuery(conn);
            version = version.substring(version.indexOf(32) + 1, version.indexOf(44));
            if (version.contains("(")) {
               version = version.substring(0, version.indexOf("(")).trim();
            }
         } finally {
            if (conn != null) {
               conn.close();
            }
         }

         return version;
      }
   }

   private String executeVersionQuery(Connection conn) throws SQLException, QueryConstructionException {
      DataSet ds = null;
      String version = null;

      try {
         ds = RelationalAPI.getInstance().executeQuery("SELECT version()", conn);
         if (ds.next()) {
            version = ds.getAsString(1);
         }
      } finally {
         if (ds != null) {
            ds.close();
         }
      }

      return version;
   }

   @Override
   public byte getDBArchitecture() throws Exception {
      File pgArchFile = new File(this.dbhome + File.separator + "bin" + File.separator + "PG_ARCH");
      if (pgArchFile.exists()) {
         try {
            return new Byte(new String(Files.readAllBytes(pgArchFile.toPath())).trim());
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }

      byte arch = -1;
      Connection conn = null;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         String version = this.executeVersionQuery(conn);
         arch = Byte.parseByte(version.substring(version.lastIndexOf(32) + 1, version.lastIndexOf(45)));
      } finally {
         if (conn != null) {
            conn.close();
         }
      }

      return arch;
   }

   @Override
   public String getDBDataDirectory() {
      Connection conn = null;
      String dir = null;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         dir = RelationalAPI.getInstance().getDBAdapter().getDBSystemProperty(conn, "data_directory");
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         if (conn != null) {
            try {
               conn.close();
            } catch (SQLException var11) {
               var11.printStackTrace();
            }
         }
      }

      return dir;
   }
}
