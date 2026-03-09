package com.adventnet.db.adapter;

import com.adventnet.mfw.Starter;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.OSCheckUtil;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public abstract class DBInitializer {
   private static final String CLASS_NAME = DBInitializer.class.getName();
   private static Logger out = Logger.getLogger(CLASS_NAME);
   protected static final String SERVER_HOME = AppResources.SERVER_HOME;
   public String osName = System.getProperty("os.name").trim();
   protected boolean isWindows = OSCheckUtil.isWindows(OSCheckUtil.getOS());
   protected static final int MAX_RETRIES_COUNT = Integer.parseInt(Configuration.getString("DBStartupRetries", "120"));
   protected static final int CHECK_PID_STATUS_TIMEOUT = Integer.parseInt(Configuration.getString("check.pid.status.timeout", "25"));

   protected DBInitializer() {
   }

   public Process startDBServer(String[] startBatchFileArgs) throws IOException {
      String serverHome = SERVER_HOME + File.separator;
      String binHome = serverHome + "bin" + File.separator;
      out.log(Level.INFO, "{0} isWindows ::: {1}", new Object[]{this.osName, this.isWindows});
      List commandList = new ArrayList();
      if (this.isWindows) {
         if (this.osName.indexOf("95") < 0 && this.osName.indexOf("98") < 0) {
            commandList.add("cmd");
            commandList.add("/c");
            commandList.add(new File(binHome + "startDB.bat").getCanonicalPath());
         } else {
            commandList.add("command");
            commandList.add("/c");
            commandList.add("\"" + new File(binHome + "startDB.bat").getCanonicalPath() + "\"");
         }
      } else if (!this.isWindows) {
         commandList.add("/usr/bin/nohup");
         commandList.add("sh");
         commandList.add(new File(binHome + "startDB.sh").getCanonicalPath());
      }

      for (int i = 0; i < startBatchFileArgs.length; i++) {
         commandList.add(startBatchFileArgs[i]);
      }

      int size = commandList.size();
      String[] commandToExecute = commandList.toArray(new String[size]);
      out.log(Level.FINE, "Command to start DB server {0} ", commandList);
      Process p = Runtime.getRuntime().exec(commandToExecute);
      this.dump(p);
      return p;
   }

   public boolean startDBServer(int port, String host, String userName, String password) throws IOException {
      throw new UnsupportedOperationException("No default implementation available... ");
   }

   public void stopDBServer(int port, String host, String userName, String password) throws IOException {
      throw new UnsupportedOperationException("No default implementation available... ");
   }

   protected boolean isServerRunning(int port, String host) {
      return !this.isServerStarted(port, host);
   }

   public boolean isServerStarted() throws IOException {
      throw new UnsupportedOperationException("isServerStarted() is not implemented generically, it should be implemented DBAdapter specifically");
   }

   public void dump(Process p) {
      this.dump(p, null);
   }

   public void dump(Process p, Logger logger) {
      DBInitializer.ProcessWriter pw = new DBInitializer.ProcessWriter(new BufferedReader(new InputStreamReader(p.getErrorStream())), logger);
      DBInitializer.ProcessWriter pw1 = new DBInitializer.ProcessWriter(new BufferedReader(new InputStreamReader(p.getInputStream())), logger);
      pw.start();
      pw1.start();
   }

   public void dump(Process p, Logger logger, List<String> errMsg, AtomicBoolean notifyObj) {
      DBInitializer.ProcessWriter pw = new DBInitializer.ProcessWriter(new BufferedReader(new InputStreamReader(p.getErrorStream())), logger, errMsg, notifyObj);
      DBInitializer.ProcessWriter pw1 = new DBInitializer.ProcessWriter(
         new BufferedReader(new InputStreamReader(p.getInputStream())), logger, errMsg, notifyObj
      );
      pw.start();
      pw1.start();
   }

   public boolean checkServerStatus(String host, int port) {
      boolean isDemonstarted = false;
      Socket socket = null;

      try {
         socket = new Socket(host, port);
         isDemonstarted = true;
      } catch (Exception var12) {
      }

      if (socket != null) {
         try {
            socket.close();
         } catch (IOException var11) {
            out.log(Level.INFO, "Exception while closing socket ", (Throwable)var11);
         }
      }

      for (int count = 0; count < 5; count++) {
         try {
            out.log(Level.INFO, "checkServerStatus :: Trying to establish socket for host :: " + host + "  in port :: " + port);
            socket = new Socket(host, port);
            isDemonstarted = true;
         } catch (Exception var10) {
            try {
               out.log(Level.INFO, "checkServerStatus :: Waiting for 1 second ...");
               Thread.sleep(1000L);
            } catch (InterruptedException var9) {
            }
         }

         if (socket != null) {
            try {
               socket.close();
            } catch (IOException var8) {
               out.log(Level.INFO, "Exception while closing socket ", (Throwable)var8);
            }
         }

         if (isDemonstarted) {
            break;
         }
      }

      out.log(Level.INFO, "checkServerStatus :: going to return :: " + isDemonstarted);
      return isDemonstarted;
   }

   public boolean isServerStarted(int port, String host) {
      boolean serverStarted = false;
      Socket socket = null;

      for (int count = 0; count < MAX_RETRIES_COUNT; count++) {
         try {
            out.log(Level.INFO, "isServerStarted :: Trying to establish socket for host :: " + host + "  in port :: " + port);
            socket = new Socket(host, port);
            serverStarted = true;
         } catch (Exception var10) {
            try {
               out.log(Level.INFO, "isServerStarted :: Waiting for 1 second ...");
               Thread.sleep(1000L);
            } catch (InterruptedException var9) {
            }
         }

         if (socket != null) {
            try {
               socket.close();
            } catch (IOException var8) {
               out.log(Level.INFO, "Exception while closing socket ", (Throwable)var8);
            }
         }

         if (serverStarted) {
            break;
         }
      }

      out.log(Level.INFO, "isServerStarted :: going to return :: " + serverStarted);
      return serverStarted;
   }

   public Process stopDBServer(String[] stopBatchFileArgs) throws IOException {
      String binHome = SERVER_HOME + File.separator + "bin" + File.separator;
      List commandList = new ArrayList();
      String stopDB = "stopDB";
      if (this.isWindows) {
         if (this.osName.indexOf("95") < 0 && this.osName.indexOf("98") < 0) {
            commandList.add("cmd");
            commandList.add("/c");
            commandList.add(new File(binHome + "stopDB.bat").getCanonicalPath());
         } else {
            commandList.add("command");
            commandList.add("/c");
            commandList.add("\"" + new File(binHome + "stopDB.bat").getCanonicalPath() + "\"");
         }
      } else if (!this.isWindows) {
         commandList.add("sh");
         commandList.add(new File(binHome + "stopDB.sh").getCanonicalPath());
      }

      for (int i = 0; i < stopBatchFileArgs.length; i++) {
         commandList.add(stopBatchFileArgs[i]);
      }

      int size = commandList.size();
      String[] commandToExecute = commandList.toArray(new String[size]);
      out.log(Level.FINE, "Command to stop DB server {0} ", commandList);
      Process p = Runtime.getRuntime().exec(commandToExecute);
      this.dump(p);

      try {
         p.waitFor();
      } catch (InterruptedException var9) {
         var9.printStackTrace();
      }

      return p;
   }

   protected String buildString(String... args) {
      StringBuilder buffer = new StringBuilder();

      for (String str : args) {
         buffer.append(str);
      }

      return buffer.toString();
   }

   public static int checkAndChangeDBPort(String fileNameWithAbsolutePath, int newport) throws IOException {
      File dbParamsFile = new File(fileNameWithAbsolutePath);
      File tempDBParamsFile = new File(fileNameWithAbsolutePath + ".temp");
      if (!dbParamsFile.exists()) {
         throw new FileNotFoundException("Specified File Not Found :: [" + fileNameWithAbsolutePath + "]");
      } else {
         StringBuilder sb = new StringBuilder();
         BufferedReader br = null;
         BufferedWriter bw = null;
         int port = newport;

         try {
            br = new BufferedReader(new FileReader(dbParamsFile));

            for (String str = br.readLine(); str != null; str = br.readLine()) {
               str = str.trim();
               Pattern pat = Pattern.compile("(url=.*)(jdbc.*):([0-9]*)(.*)");
               Matcher mat = pat.matcher(str);
               if (mat.matches()) {
                  port = Integer.parseInt(mat.group(3));
                  String portString = ":" + port;
                  if (newport == -1) {
                     boolean isAvailable = Starter.isPortFree(port);
                     if (!isAvailable) {
                        port = Starter.getAvailablePort(port);
                     }
                  }

                  String newPortString = ":" + (newport == -1 ? port : newport);
                  sb.append(str.replaceAll(portString, newPortString));
                  sb.append("\n");
               } else {
                  sb.append(str);
                  sb.append("\n");
               }
            }

            bw = new BufferedWriter(new FileWriter(tempDBParamsFile));
            bw.write(sb.toString());
            dbParamsFile.delete();
            tempDBParamsFile.renameTo(dbParamsFile);
         } catch (IOException var17) {
            tempDBParamsFile.delete();
            out.log(Level.INFO, "Problem while writing to file");
            var17.printStackTrace();
         } catch (Exception var18) {
            var18.printStackTrace();
         } finally {
            if (br != null) {
               br.close();
            }

            if (bw != null) {
               bw.close();
            }
         }

         return port;
      }
   }

   public String getHostAddressName(String hostname) throws IOException {
      return InetAddress.getByName(hostname).getHostAddress();
   }

   public String getVersion() throws Exception {
      throw new UnsupportedOperationException("No default implementation available... ");
   }

   public byte getDBArchitecture() throws Exception {
      throw new UnsupportedOperationException("No default implementation available... ");
   }

   public String getDBDataDirectory() {
      File file = new File(System.getProperty("db.home") + File.separator + "data");
      if (file.exists()) {
         try {
            return file.getCanonicalPath();
         } catch (IOException var3) {
            var3.printStackTrace();
         }
      }

      return null;
   }

   public boolean preDBServerStartUp() throws IOException {
      return true;
   }

   public boolean postDBServerStartUp() throws IOException {
      return true;
   }

   public void preDBServerShutDown() {
   }

   public void postDBServerShutDown() {
   }

   class ProcessWriter extends Thread {
      BufferedReader br;
      Logger log = null;
      List<String> errMsgList = null;
      AtomicBoolean notifyObj = null;

      ProcessWriter(BufferedReader br, Logger logger) {
         this.br = br;
         this.log = logger;
      }

      ProcessWriter(BufferedReader br, Logger logger, List<String> errMsg, AtomicBoolean notifyVariable) {
         this.br = br;
         this.log = logger;
         this.errMsgList = errMsg;
         this.notifyObj = notifyVariable;
      }

      @Override
      public void run() {
         String line = "";

         try {
            while ((line = this.br.readLine()) != null) {
               if (this.errMsgList != null) {
                  for (String errMsg : this.errMsgList) {
                     if (line.toLowerCase(Locale.ENGLISH).contains(errMsg)) {
                        DBInitializer.out.log(Level.WARNING, "Error :::: {0}", line);
                        this.notifyObj.set(true);
                     }
                  }
               }

               if (this.log == null) {
                  DBInitializer.out.log(Level.INFO, line);
               } else {
                  this.log.info(line);
               }
            }
         } catch (Exception var4) {
            DBInitializer.out.log(Level.FINE, "Error Stream :: " + var4.getMessage());
         }
      }
   }
}
