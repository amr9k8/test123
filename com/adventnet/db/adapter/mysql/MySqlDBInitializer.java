package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.DBInitializer;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.OSCheckUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MySqlDBInitializer extends DBInitializer {
   private static final String CLASS_NAME = MySqlDBInitializer.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   String socket = null;
   String dbhome;
   public static boolean isDemonStarted = false;
   boolean printErrMessage = false;
   private static List<String> commandTemplate = new ArrayList<>();

   public MySqlDBInitializer() {
      this.dbhome = Configuration.getString("db.home", SERVER_HOME + File.separator + "mysql");

      try {
         this.dbhome = new File(System.getProperty("db.home")).getCanonicalPath();
      } catch (Exception var6) {
      }

      if (this.osName.toLowerCase().indexOf("windows") == -1) {
         String sockFile = Configuration.getString("mysql.socket");
         if (sockFile != null) {
            try {
               File dbFile = new File(sockFile);
               this.socket = dbFile.getCanonicalPath();
            } catch (IOException var5) {
               var5.printStackTrace();
            }
         } else {
            String sockethome = this.dbhome + File.separator + "tmp";

            try {
               File f = new File(sockethome);
               if (!f.exists()) {
                  f.mkdir();
               }

               this.socket = f.getCanonicalPath();
            } catch (IOException var4) {
               var4.printStackTrace();
            }
         }
      }
   }

   public boolean getMySQLAdminPingStatus() throws IOException {
      Properties dbProps = PersistenceInitializer.getDefaultDBProps();
      String mysqlstr = dbProps.getProperty("url");
      String userName = dbProps.getProperty("username", "root");
      String passwd = dbProps.getProperty("password");
      int port = PersistenceUtil.getPort(mysqlstr);
      return this.getMySQLAdminPingStatus(userName, port, passwd);
   }

   public boolean getMySQLAdminPingStatus(String userName, int port, String passwd) throws IOException {
      boolean pingStatus = false;
      Process p = this.executeCommand(port, "localhost", userName, passwd, new String[]{"ping"});
      BufferedReader buf = new BufferedReader(new InputStreamReader(p.getInputStream()));
      String str = null;

      while ((str = buf.readLine()) != null) {
         OUT.info(str);
         if (str.contains("mysqld is alive")) {
            pingStatus = true;
            break;
         }
      }

      OUT.log(Level.INFO, "getMySQLAdminPingStatus :: returning :: [{0}]", pingStatus);
      return pingStatus;
   }

   @Override
   public boolean startDBServer(int port, String host, String userName, String password) throws IOException, ConnectException {
      OUT.log(Level.INFO, "host :: [{0}], port :: [{1}]", new Object[]{host, port});
      boolean serverRunning = this.checkServerStatus(host, port);
      OUT.log(Level.INFO, "serverRunning :: [{0}]", serverRunning);
      if (!serverRunning) {
         serverRunning = this.getMySQLAdminPingStatus(userName, port, password);
      }

      if (serverRunning) {
         String datadirstr = null;
         String[] cmd = new String[]{"variables"};
         Process p = this.executeCommand(port, host, userName, password, cmd);
         BufferedReader bis = new BufferedReader(new InputStreamReader(p.getInputStream()));
         String inputStream = null;
         String portStr = null;

         while ((inputStream = bis.readLine()) != null) {
            if (inputStream.indexOf("datadir") >= 0) {
               OUT.log(Level.INFO, "inputStream :: [{0}]", inputStream);
               StringTokenizer stringTokenizer = new StringTokenizer(inputStream, "|", false);

               while (stringTokenizer.hasMoreTokens()) {
                  inputStream = stringTokenizer.nextToken();
               }

               datadirstr = inputStream.trim();
               if (portStr != null) {
                  break;
               }
            }

            if (inputStream.indexOf(" port ") >= 0) {
               OUT.log(Level.INFO, "inputStream :: [{0}]", inputStream);
               inputStream = inputStream.replaceAll("\\|", "");
               inputStream = inputStream.replaceAll("port", "");
               portStr = inputStream.trim();
               if (datadirstr != null) {
                  break;
               }
            }
         }

         OUT.log(Level.INFO, "datadirstr :: [{0}], portStr :: [{1}]", new Object[]{datadirstr, portStr});
         datadirstr = datadirstr == null ? null : new File(datadirstr).getParentFile().getCanonicalPath();
         String dbhomestr = new File(this.dbhome).getCanonicalPath();
         OUT.log(Level.INFO, "datadirstr :: [{0}], dbhomestr :: [{1}], portStr :: [{2}]", new Object[]{datadirstr, dbhomestr, portStr});
         if (datadirstr != null && datadirstr.equals(dbhomestr)) {
            if (Integer.parseInt(portStr) != port) {
               throw new ConnectException("Unable to start MySQL server on port " + port + ", since another instance of this mysql is running in this port.");
            }

            return true;
         }

         if (Configuration.getString("useAvailableDBPort", "false").equals("false")) {
            throw new ConnectException("Unable to start MySQL server on port " + port + ", since another instance of mysql is running in this port.");
         }

         port = checkAndChangeDBPort(PersistenceInitializer.getDBParamsFilePath(), -1);
         System.setProperty("generate.dbparams", "true");
      }

      if (!this.preDBServerStartUp()) {
         OUT.log(Level.WARNING, "Since prehandling of database server has failed, startDBServer is skipped.");
         return false;
      } else {
         List<String> commandList = new ArrayList<>();
         commandList.add(String.valueOf(port));
         if (this.osName.toLowerCase().indexOf("windows") == -1 && this.socket != null) {
            commandList.add(this.socket);
         }

         int size = commandList.size();
         String[] startBatchFileArgs = commandList.toArray(new String[size]);
         this.startDBServer(startBatchFileArgs);
         isDemonStarted = this.isServerStarted(port, host) ? true : this.getMySQLAdminPingStatus(userName, port, password);
         if (!this.postDBServerStartUp()) {
            OUT.warning("Handling for post DB Startup is not successfull!!");
         }

         return isDemonStarted;
      }
   }

   public void stopDBServer(int port, String userName, String passwd) throws IOException {
      Boolean isInvokedFromScript = Boolean.getBoolean("stopscript");
      if (isDemonStarted || isInvokedFromScript) {
         List<String> commandList = new ArrayList<>();
         commandList.add(String.valueOf(port));
         commandList.add(userName);
         if (this.osName.toLowerCase().indexOf("windows") == -1 && this.socket != null) {
            commandList.add(this.socket);
         }

         if (passwd != null) {
            commandList.add(passwd);
         }

         int size = commandList.size();
         String[] stopBatchFileArgs = commandList.toArray(new String[size]);
         this.stopDBServer(stopBatchFileArgs);
      }
   }

   public boolean createDB(int port, String host, String userName, String passwd, String dbName) {
      try {
         String[] crtDBCmd = new String[]{"create ", dbName};
         Process p = this.executeCommand(port, host, userName, passwd, crtDBCmd);
         BufferedReader buf = new BufferedReader(new InputStreamReader(p.getErrorStream()));
         String errorStream = buf.readLine();
         String chkErrorMsg = " database exists";
         errorStream = errorStream != null ? errorStream.toLowerCase() : null;
         OUT.log(Level.INFO, "errorStream :: [{0}]", errorStream);
         if (errorStream != null && errorStream.indexOf(chkErrorMsg) == -1) {
            OUT.log(Level.SEVERE, "Problem while creating database {0}.", dbName);
            OUT.log(Level.SEVERE, "{0}", errorStream);
            return false;
         } else {
            return true;
         }
      } catch (Exception var11) {
         OUT.log(Level.SEVERE, " \n \n Problem while creating database {0}.", (Throwable)var11);
         return false;
      }
   }

   private Process executeCommand(int port, String host, String userName, String passwd, String[] cmd) throws IOException {
      List<String> commandList = new ArrayList<>();
      if (commandTemplate.isEmpty()) {
         this.dbhome = this.dbhome.replace('/', File.separatorChar);
         String binaryName = "mysqladmin" + (OSCheckUtil.getOS() == 2 ? ".exe" : "");
         File mysqlAdmin = new File(this.dbhome + File.separatorChar + "bin" + File.separatorChar + binaryName);
         if (!mysqlAdmin.exists()) {
            OUT.log(Level.INFO, "mysqld path :: {0}", mysqlAdmin.getCanonicalPath());
            throw new IOException("mysqld does not exists. Make sure whether the mysql DB bundled with the product.");
         }

         commandList.add(mysqlAdmin.getCanonicalPath());
         commandList.add("--no-defaults");
         commandList.add("-u");
         commandList.add(userName);
         if (passwd != null && !passwd.equals("")) {
            commandList.add("--password=" + passwd);
         }

         commandList.add("--port=" + port);
         commandList.add("-h");
         commandList.add(!host.equals("localhost") ? host : this.getHostAddressName(host));
         commandTemplate.addAll(commandList);
      } else {
         commandList.addAll(commandTemplate);
      }

      commandList.addAll(Arrays.asList(cmd));
      Process procBuilder = new ProcessBuilder(commandList).start();
      if (passwd != null && !passwd.equals("")) {
         commandList.set(commandList.indexOf("--password=" + passwd), "--password=*******");
      }

      OUT.log(Level.INFO, "Command to be executed {0} ", commandList);
      return procBuilder;
   }

   public void startDBServer(int port, String host) throws IOException, ConnectException {
      if (!this.preDBServerStartUp()) {
         OUT.log(Level.WARNING, "Since prehandling of database server has failed, startDBServer is skipped.");
      } else {
         List<String> commandList = new ArrayList<>();
         commandList.add(String.valueOf(port));
         String[] startBatchFileArgs = commandList.toArray(new String[commandList.size()]);
         this.startDBServer(startBatchFileArgs);
         isDemonStarted = this.isServerStarted(port, host);
         if (!isDemonStarted) {
            throw new ConnectException("Trying to start MySQL server failed ");
         } else {
            if (!this.postDBServerStartUp()) {
               OUT.warning("Handling for post DB Startup is not successfull!!");
            }
         }
      }
   }

   @Override
   public void stopDBServer(int port, String host, String userName, String password) throws IOException {
      Boolean isInvokedFromScript = Boolean.getBoolean("stopscript");
      String pidFileDirectory = null;
      String[] cmd = new String[]{"variables"};
      Process p = this.executeCommand(port, host, userName, password, cmd);
      BufferedReader bis = new BufferedReader(new InputStreamReader(p.getInputStream()));
      String inputStream = null;

      while ((inputStream = bis.readLine()) != null) {
         if (inputStream.indexOf("pid_file") >= 0) {
            OUT.log(Level.INFO, "inputStream :: [{0}]", inputStream);
            inputStream = inputStream.replaceAll("\\|", "");
            inputStream = inputStream.replaceAll("pid_file", "");
            pidFileDirectory = inputStream.trim();
         }
      }

      if (pidFileDirectory == null) {
         OUT.log(Level.WARNING, "PID file could not be found.Either DB server is not started or PID file location has been changed in database.");
      } else {
         File pidFile = new File(pidFileDirectory);
         if (isDemonStarted || isInvokedFromScript) {
            Process proc = this.executeCommand(port, host, userName, password, new String[]{"shutdown"});
            this.dump(proc);

            try {
               proc.waitFor();
            } catch (InterruptedException var19) {
               var19.printStackTrace();
            } finally {
               proc.destroy();
            }

            OUT.log(Level.INFO, "Check PID status default timeout ", CHECK_PID_STATUS_TIMEOUT);
            if (!pidFile.exists()) {
               OUT.log(Level.INFO, "DB server shutdown successful.");
               return;
            }

            for (int retryCount = 0; retryCount < CHECK_PID_STATUS_TIMEOUT; retryCount++) {
               if (!pidFile.exists()) {
                  OUT.log(Level.INFO, "{0} file doesn't exist. DB server shutdown successful.", pidFile.getName());
                  return;
               }

               OUT.log(Level.WARNING, "{0} file exist. Waiting for DB server shutdown.", pidFile.getName());

               try {
                  Thread.sleep(1000L);
               } catch (InterruptedException var18) {
                  var18.printStackTrace();
               }
            }

            OUT.log(Level.SEVERE, "waited {0} secs for DB server shutdown. Unable to stop DB server. ", CHECK_PID_STATUS_TIMEOUT);
         }
      }
   }

   @Override
   public boolean isServerStarted() throws IOException {
      Properties props = RelationalAPI.getInstance().getDBAdapter().getDBProps();
      OUT.log(Level.FINEST, "props :: {0}", props);
      return this.isServerStarted((Integer)props.get("Port"), props.getProperty("Server"));
   }

   @Override
   public String getVersion() throws Exception {
      String mysql = new File(System.getProperty("db.home")).getAbsolutePath()
         + File.separator
         + "bin"
         + File.separator
         + "mysql"
         + (this.isWindows ? ".exe" : "");
      if (new File(mysql).exists()) {
         OUT.info("Getting current version using 'mysql' binary.");
         List<String> commandList = new ArrayList<>();
         commandList.add(mysql);
         commandList.add("-V");
         Process mysqlProcess = this.executeCommand(commandList, null);
         String myVersion = new BufferedReader(new InputStreamReader(mysqlProcess.getInputStream())).readLine();
         int waitFor = mysqlProcess.waitFor();
         OUT.log(Level.INFO, "mysqlProcess waitFor :: {0}", waitFor);
         mysqlProcess.destroy();
         if (myVersion != null) {
            myVersion = myVersion.substring(myVersion.indexOf("Distrib") + 7, myVersion.indexOf(",")).trim();
         }

         OUT.log(Level.INFO, "Returning version {0}", myVersion);
         return myVersion;
      } else {
         Connection conn = null;
         String version = null;

         try {
            conn = RelationalAPI.getInstance().getConnection();
            version = RelationalAPI.getInstance().getDBAdapter().getDBSystemProperty(conn, "version");
            if (version.contains("-")) {
               version = version.substring(0, version.indexOf("-"));
            }
         } finally {
            if (conn != null) {
               conn.close();
            }
         }

         return version;
      }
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

   @Override
   public String getDBDataDirectory() {
      Connection conn = null;
      String dir = null;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         dir = RelationalAPI.getInstance().getDBAdapter().getDBSystemProperty(conn, "datadir");
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         try {
            if (conn != null) {
               conn.close();
            }
         } catch (SQLException var11) {
            var11.printStackTrace();
         }
      }

      return dir;
   }

   @Override
   public byte getDBArchitecture() throws Exception {
      Connection conn = null;
      byte arch = -1;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         String version = RelationalAPI.getInstance().getDBAdapter().getDBSystemProperty(conn, "version_compile_machine");
         if (!version.contains("unknown")) {
            arch = (byte)(version.contains("64") ? 64 : 32);
         }
      } finally {
         if (conn != null) {
            conn.close();
         }
      }

      return arch;
   }

   void invalidateCommandTemplate() {
      commandTemplate.clear();
   }
}
