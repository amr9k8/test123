package com.adventnet.persistence.fos.filereplication;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.fos.FOSConfig;
import com.adventnet.persistence.fos.FOSErrorCode;
import com.adventnet.persistence.fos.FOSErrorHandler;
import com.adventnet.persistence.fos.FOSException;
import com.adventnet.persistence.fos.FOSUtil;
import com.adventnet.persistence.fos.IPHandler;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.OSCheckUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** @deprecated */
public class DefaultFileReplicationHandler implements FileReplicationHandler {
   private static final Logger OUT = Logger.getLogger(DefaultFileReplicationHandler.class.getName());
   private static String server_home = AppResources.SERVER_HOME;
   private static boolean scheduleRunning = false;
   private ScheduledThreadPoolExecutor executor;
   private FOSErrorHandler replErrorHandler;
   private DefaultFileReplicationHandler.ReplicationTask replTask = null;
   private String masterIP;
   private long delay = 0L;
   private int waitForCompletionInSecs;

   @Override
   public void initialize(FOSConfig config, String confPath) throws FOSException {
      try {
         Properties replProps = FileUtils.readPropertyFile(new File(confPath));
         OUT.log(Level.FINER, "Replication properties:{0}", new Object[]{replProps});
         this.delay = Long.parseLong(replProps.getProperty("repl.scheduledelay", "2"));
         this.waitForCompletionInSecs = Integer.parseInt(replProps.getProperty("repl.waitforcompletion", "120"));
         this.replErrorHandler = config.errorHandler();
         this.masterIP = config.getPeerIP();
         this.executor = new ScheduledThreadPoolExecutor(1);
         this.replTask = new DefaultFileReplicationHandler.ReplicationTask(this.masterIP, this.replErrorHandler, replProps);
      } catch (IOException var4) {
         throw new FOSException(FOSErrorCode.ERROR_MISC, var4.getMessage());
      }
   }

   @Override
   public void startReplication() throws FOSException {
      OUT.info("Starting replication schedule");
      this.executor.scheduleWithFixedDelay(this.replTask, 0L, this.delay, TimeUnit.MINUTES);
      scheduleRunning = true;
   }

   @Override
   public void stopReplication() throws FOSException {
      try {
         OUT.info("Stopping File replication");
         this.executor.shutdownNow();

         int cnt;
         for (cnt = 0; !this.executor.isTerminated() && cnt < this.waitForCompletionInSecs; cnt += 2) {
            OUT.log(Level.FINER, " waiting for executor to shutdown");
            Thread.sleep(2000L);
         }

         if (cnt >= this.waitForCompletionInSecs) {
            this.replErrorHandler
               .handleError(
                  new FOSException(
                     FOSErrorCode.ERROR_IN_STOPPING_REPLICATION_SCHEDULE,
                     "Replication schedule termination did not completein [" + this.waitForCompletionInSecs + "]. Try starting the build"
                  )
               );
         } else {
            OUT.finer("Scheduler is shutdown successfully");
            scheduleRunning = false;
         }
      } catch (Exception var2) {
         throw new FOSException(FOSErrorCode.ERROR_MISC, var2.getMessage());
      }
   }

   @Override
   public boolean completePendingReplication() {
      OUT.info("Completing pending replication in slave");

      try {
         if (!IPHandler.ping(this.masterIP)) {
            throw new Exception("Remote host unreachable while trying to replicate pending files");
         }
      } catch (Exception var2) {
         this.replErrorHandler.handleError(new FOSException(FOSErrorCode.ERROR_PING_FAILURE_DURING_REPLICATION, var2.getMessage()));
         return false;
      }

      this.replTask.replicateFiles(true);
      return true;
   }

   @Override
   public boolean replicateOnce(FOSConfig config, List<String> files) throws FOSException {
      if (scheduleRunning) {
         OUT.log(Level.SEVERE, "Replication cannot be done as replication schedule is already running.");
         return false;
      } else {
         try {
            Criteria c = new Criteria(new Column("FOSNodeDetails", "IP"), config.ipaddr(), 1);
            DataObject dobj = DataAccess.get("FOSNodeDetails", c);
            if (dobj == null) {
               throw new Exception("No other node is present in FOS");
            } else {
               String peerIP = dobj.getRow("FOSNodeDetails").get("IP").toString();
               Properties replProps = FileUtils.readPropertyFile(new File(config.replConf()));
               DefaultFileReplicationHandler.ReplicationTask task = new DefaultFileReplicationHandler.ReplicationTask(peerIP, config.errorHandler(), replProps);

               for (String entry : files) {
                  task.invokeReplScript("MIRROR", entry, null, null, true);
               }

               return true;
            }
         } catch (Exception var10) {
            var10.printStackTrace();
            throw new FOSException(FOSErrorCode.ERROR_MISC, var10.getMessage());
         }
      }
   }

   private void assertDir(File dir) {
      if (!dir.isDirectory()) {
         throw new IllegalArgumentException("[" + dir.getAbsolutePath() + "] is not a directory");
      }
   }

   private class ProcessWriter extends Thread {
      BufferedReader br;
      Logger log = null;

      ProcessWriter(BufferedReader br, Logger logger) {
         this.br = br;
         this.log = logger;
      }

      @Override
      public void run() {
         String line = "";

         try {
            while ((line = this.br.readLine()) != null) {
               this.log.finer(line);
            }
         } catch (Exception var3) {
            DefaultFileReplicationHandler.OUT.severe(var3.getMessage());
         }
      }
   }

   class ReplicationTask implements Runnable {
      private boolean useCredentials;
      private String shareName;
      private String userName;
      private String password;
      private String remoteInstallationDir;
      private String replLog;
      private String replScriptFile;
      private String masterIP;
      private Map<Integer, String> mirrorDirMap = new HashMap<>();
      private Map<Integer, String> copyDirMap = new HashMap<>();
      private Map<Integer, List<String>> mirror_excludeDirMap = new HashMap<>();
      private Map<Integer, List<String>> mirror_excludeFileMap = new HashMap<>();
      private Map<Integer, List<String>> copy_excludeDirMap = new HashMap<>();
      private Map<Integer, List<String>> copy_excludeFileMap = new HashMap<>();
      private FOSErrorHandler replErrorHandler;

      public ReplicationTask(String masterIP, FOSErrorHandler errHandler, Properties replProps) throws FOSException {
         this.useCredentials = Boolean.valueOf(replProps.getProperty("repl.usecredentials", "false"));
         if (this.useCredentials) {
            DefaultFileReplicationHandler.OUT.finer("Use credentials enabled");
            this.shareName = FOSUtil.getValue(replProps, "repl.sharename");
            this.userName = FOSUtil.getValue(replProps, "repl.username");
            this.password = CryptoUtil.decrypt(replProps.getProperty("repl.password"));
            if (this.password.contains("!")) {
               throw new FOSException(
                  FOSErrorCode.UNSUPPORTED_CHARACTER_IN_PASSWORD, "exclamation is not supported in password. Please reset the password and try again"
               );
            }

            this.password = "\"" + FOSUtil.sanitizeCredential(this.password) + "\"";
         }

         this.remoteInstallationDir = replProps.getProperty("repl.remoteinstallationDir", "default");
         this.replLog = replProps.getProperty("repl.log", "../logs/fileRepl.txt");
         this.replScriptFile = replProps.getProperty("repl.script", "ReplicateFiles.bat");
         String prefix = "\\\\" + masterIP + "\\" + this.remoteInstallationDir + "\\";
         this.mirrorDirMap = FOSUtil.getIndexVsDirMap(replProps.getProperty("repl.mirrorlist", ""));
         this.mirror_excludeDirMap = FOSUtil.getIndexVsExcludeDirMap(prefix, this.mirrorDirMap, replProps.getProperty("repl.mirror.excludedir", ""));
         this.mirror_excludeFileMap = FOSUtil.getIndexVsExcludeDirMap(prefix, this.mirrorDirMap, replProps.getProperty("repl.mirror.excludefile", ""));
         this.copyDirMap = FOSUtil.getIndexVsDirMap(replProps.getProperty("repl.copylist", ""));
         this.copy_excludeDirMap = FOSUtil.getIndexVsExcludeDirMap(prefix, this.copyDirMap, replProps.getProperty("repl.copy.excludedir", ""));
         this.copy_excludeFileMap = FOSUtil.getIndexVsExcludeDirMap(prefix, this.copyDirMap, replProps.getProperty("repl.copy.excludefile", ""));
         this.masterIP = masterIP;
         this.replErrorHandler = errHandler;
         this.print_excludeMaps();
         if (this.useCredentials && !FOSUtil.checkNetUseCommand(masterIP, this.shareName, this.userName, this.password)) {
            throw new FOSException(FOSErrorCode.NETUSE_COMMAND_EXECUTION_FAILED, "NET USE command execution failed");
         }
      }

      @Override
      public void run() {
         this.replicateFiles(false);
      }

      private void replicateFiles(boolean onTakeOver) {
         for (Entry<Integer, String> entry : this.mirrorDirMap.entrySet()) {
            DefaultFileReplicationHandler.OUT.log(Level.FINER, "Mirroring directory :[ " + entry.getValue() + " ]");
            this.invokeReplScript(
               "MIRROR", entry.getValue(), this.mirror_excludeDirMap.get(entry.getKey()), this.mirror_excludeFileMap.get(entry.getKey()), onTakeOver
            );
         }

         for (Entry<Integer, String> entry : this.copyDirMap.entrySet()) {
            DefaultFileReplicationHandler.OUT.log(Level.FINER, "Copying directory :[ " + entry.getValue() + " ]");
            this.invokeReplScript(
               "COPY", entry.getValue(), this.copy_excludeDirMap.get(entry.getKey()), this.copy_excludeFileMap.get(entry.getKey()), onTakeOver
            );
         }
      }

      private void assertDirs() {
         for (Entry<Integer, String> entry : this.mirrorDirMap.entrySet()) {
            DefaultFileReplicationHandler.this.assertDir(new File(DefaultFileReplicationHandler.server_home + File.separator + entry.getValue()));
         }

         for (Entry<Integer, String> entry : this.copyDirMap.entrySet()) {
            DefaultFileReplicationHandler.this.assertDir(new File(DefaultFileReplicationHandler.server_home + File.separator + entry.getValue()));
         }
      }

      private void assertReplicationScript(String scriptFile) {
         File file = new File(DefaultFileReplicationHandler.server_home + File.separator + "bin/" + scriptFile);
         if (!file.exists() || !file.canExecute()) {
            throw new IllegalArgumentException("Invalid replication script :[" + scriptFile + "]. Either file not found or do not have execute permission");
         }
      }

      private void invokeReplScript(String operation, String dir, List<String> excludeDirList, List<String> excludeFileList, boolean onTakeOver) {
         Process p = null;
         int exitValue = -1;

         try {
            boolean isWindows = OSCheckUtil.isWindows(OSCheckUtil.getOS());
            List<String> commandList = new ArrayList<>();
            this.assertReplicationScript(this.replScriptFile);
            if (isWindows) {
               commandList.add("cmd");
               commandList.add("/c");
               commandList.add(this.replScriptFile);
               commandList.add(this.masterIP);
               if (this.useCredentials) {
                  commandList.add("netuse");
                  commandList.add(this.shareName);
                  commandList.add(this.userName);
                  commandList.add(this.password);
               } else {
                  commandList.add("shareEnabled");
               }

               commandList.add(this.remoteInstallationDir);
               commandList.add(operation);
               commandList.add(this.replLog);
               commandList.add(dir);
               if (excludeDirList != null && excludeDirList.size() > 0) {
                  commandList.add("/XD");
                  commandList.addAll(excludeDirList);
               }

               if (excludeFileList != null && excludeFileList.size() > 0) {
                  commandList.add("/XF");
                  commandList.addAll(excludeFileList);
               }
            } else {
               commandList.add("sh");
               commandList.add("replScriptFile");
            }

            ProcessBuilder pb = new ProcessBuilder(commandList);
            File file = new File(DefaultFileReplicationHandler.server_home + File.separator + "bin/");
            pb.directory(file);
            p = pb.start();
            if (isWindows && this.useCredentials) {
               commandList.set(commandList.lastIndexOf(this.password), "password=*******");
            }

            DefaultFileReplicationHandler.OUT.log(Level.FINER, "Command to be executed {0} ", commandList);
            DefaultFileReplicationHandler.ProcessWriter pw = DefaultFileReplicationHandler.this.new ProcessWriter(
               new BufferedReader(new InputStreamReader(p.getInputStream())), DefaultFileReplicationHandler.OUT
            );
            DefaultFileReplicationHandler.ProcessWriter pw1 = DefaultFileReplicationHandler.this.new ProcessWriter(
               new BufferedReader(new InputStreamReader(p.getErrorStream())), DefaultFileReplicationHandler.OUT
            );
            pw1.start();
            pw.start();
            p.waitFor();
            exitValue = p.exitValue();
         } catch (Exception var17) {
            this.replErrorHandler.handleError(new FOSException(FOSErrorCode.ERROR_FILE_REPLICATION, var17.getMessage()));
         } finally {
            p.destroy();
         }

         DefaultFileReplicationHandler.OUT
            .log(
               Level.INFO,
               "{0} task Completed for dir {1}. Process Return code :[ {2} ] process Error code :[ {3} ]",
               new Object[]{operation, dir, exitValue, onTakeOver}
            );
         this.processErrorCode(operation, dir, exitValue, onTakeOver);
      }

      private void processErrorCode(String operation, String dir, int exitValue, boolean onTakeOver) {
         if (exitValue > 7 && exitValue < 16) {
            this.replErrorHandler
               .handleReplicationError(exitValue, dir, "Warning: Some of the files or directories could not be copied. Refer Replicaiton log", onTakeOver);
         }

         if (exitValue == 16) {
            this.replErrorHandler.handleReplicationError(exitValue, dir, "Error:Serious error. Robocopy did not copy any files.", onTakeOver);
         }
      }

      public void print_excludeMaps() {
         DefaultFileReplicationHandler.OUT.finer(this.mirror_excludeDirMap.toString());
         DefaultFileReplicationHandler.OUT.finer(this.mirror_excludeFileMap.toString());
         DefaultFileReplicationHandler.OUT.finer(this.mirrorDirMap.toString());
      }
   }
}
