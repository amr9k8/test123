package com.manageengine.ads.fw.ssh;

import com.maverick.sftp.SftpStatusException;
import com.maverick.ssh.HostKeyVerification;
import com.maverick.ssh.LicenseManager;
import com.maverick.ssh.PasswordAuthentication;
import com.maverick.ssh.PublicKeyAuthentication;
import com.maverick.ssh.Shell;
import com.maverick.ssh.ShellProcess;
import com.maverick.ssh.SshClient;
import com.maverick.ssh.SshConnector;
import com.maverick.ssh.SshException;
import com.maverick.ssh.SshIOException;
import com.maverick.ssh.SshSession;
import com.maverick.ssh.components.SshKeyPair;
import com.maverick.ssh.components.SshPublicKey;
import com.maverick.ssh2.Ssh2Context;
import com.sshtools.net.SocketTransport;
import com.sshtools.publickey.SshPrivateKeyFile;
import com.sshtools.publickey.SshPrivateKeyFileFactory;
import com.sshtools.scp.ScpClient;
import com.sshtools.sftp.SftpClient;
import java.io.BufferedReader;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.IOUtils;
import org.json.JSONException;
import org.json.JSONObject;

public class SSHConnectionProvider {
   private String host;
   private String userName;
   private String password;
   private String sshPrivateKeyPassphrase;
   private String sshPrivateKey;
   private int port = 22;
   private Boolean isRootUser;
   private Boolean hasSudoAccess;
   private String chmodPermission = "777";
   private SshClient client;
   public static final int LINUX_EXIT_SUCCESS = 0;
   public static final int LINUX_EXIT_FAILED = 1;
   private static final Lock PUT_FILE_LOCK = new ReentrantLock();
   private static int timeOut = 60000;
   private static final Logger LOGGER = Logger.getLogger(SSHConnectionProvider.class.getName());

   public SSHConnectionProvider(String host, String userName, String sshPrivateKey, String sshPrivatePassphrase, int port) {
      this.setdetails(host, userName, sshPrivateKey, sshPrivatePassphrase, port);
   }

   public SSHConnectionProvider(String host, String userName, String password) {
      this.setdetails(host, userName, password, this.port);
   }

   public SSHConnectionProvider(String host, String userName, String password, int port) {
      this.setdetails(host, userName, password, port);
   }

   private void setdetails(String host, String userName, String sshPrivateKey, String sshPrivateKeyPassphrase, int port) {
      this.host = host;
      this.userName = userName;
      this.sshPrivateKey = sshPrivateKey;
      this.sshPrivateKeyPassphrase = sshPrivateKeyPassphrase;
      this.port = port;
      this.isRootUser = true;
      this.hasSudoAccess = true;
   }

   private void setdetails(String host, String userName, String password, int port) {
      this.host = host;
      this.userName = userName;
      this.password = password;
      this.port = port;
      this.isRootUser = true;
      this.hasSudoAccess = true;
   }

   public static void setTimeOut(Integer timeOutSSH) {
      if (timeOutSSH != null) {
         timeOut = timeOutSSH;
      }
   }

   private void setIsRootUser() throws Exception {
      this.isRootUser = true;
      String output = this.executeCommand("id -u", 500).getOutput();
      if (output == null || !output.trim().equals("0")) {
         this.isRootUser = false;
      }

      LOGGER.log(Level.FINE, "IsUserRoot - " + this.isRootUser);
   }

   private void setHasSudoAccess() throws Exception {
      this.hasSudoAccess = true;
      if (this.executeCommand("sudo -S -p '' groups", 500).getExecutionStatusCode() != 0) {
         this.hasSudoAccess = false;
      }

      LOGGER.log(Level.FINE, "IsUserSudo - " + this.hasSudoAccess);
   }

   public void setChmodPermission(String permission) {
      this.chmodPermission = permission;
   }

   public void setPort(int port) {
      this.port = port;
   }

   public boolean connect() throws Exception {
      return this.connect(true);
   }

   public boolean connect(boolean checkForRootUser) throws Exception {
      boolean result = false;
      LicenseManager.addLicense(
         "----BEGIN 3SP LICENSE----\r\nProduct : Maverick Legacy Client\r\nLicensee: Zoho Corporation Private Limited\r\nComments: OEM Support\r\nType    : OEM Support (Client)\r\nCreated : 01-Jun-2023\r\n\r\n378720813043165BA600F3CF9CCEF4C82A09F636088F59A4\r\n0C378DA7867B3BD0AFE2A7EE7D5DC0431A449A5C1177EC3A\r\n50A9277239956A582CB9A42EC322925380EA11BD90D3B78A\r\n841B4D6CD6E503621288B060CC67B0FD8243A38089711CE0\r\nFA22E0D9861EEBB4A3D608B2E3ADB9D6AD297943A64141BE\r\nBD196564995BE5FC3FA250700F68941FA0A1446B89CE707E\r\n----END 3SP LICENSE----\r\n"
      );
      SshConnector con = SshConnector.createInstance();
      con.setInitialTimeout(timeOut);
      HostKeyVerification hkv = new HostKeyVerification() {
         public boolean verifyHost(String sshServerName, SshPublicKey key) {
            return true;
         }
      };
      Ssh2Context ssh2Context = (Ssh2Context)con.getContext(2);
      ssh2Context.setHostKeyVerification(hkv);
      this.client = con.connect(new SocketTransport(this.host, this.port), this.userName);
      if (this.sshPrivateKey != null) {
         result = this.keyConnect();
      } else if (this.password != null) {
         result = this.passConnect();
      }

      if (checkForRootUser && result) {
         this.setIsRootUser();
         if (!this.isRootUser) {
            this.setHasSudoAccess();
         }
      }

      return result;
   }

   private boolean keyConnect() throws Exception {
      try {
         PublicKeyAuthentication pk = new PublicKeyAuthentication();
         SshPrivateKeyFile pkf = SshPrivateKeyFileFactory.parse(this.sshPrivateKey.getBytes());
         SshKeyPair pair = pkf.toKeyPair(this.sshPrivateKeyPassphrase);
         pk.setPrivateKey(pair.getPrivateKey());
         pk.setPublicKey(pair.getPublicKey());
         this.client.authenticate(pk);
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "Exception while connecting ::" + this.host + " Exception", (Throwable)var4);
         throw var4;
      }

      return this.isConnected();
   }

   private boolean passConnect() throws Exception {
      try {
         PasswordAuthentication pwd = new PasswordAuthentication();
         pwd.setPassword(this.password);
         this.client.authenticate(pwd);
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "SSH Exception ::" + this.host + " Exception", (Throwable)var2);
         throw var2;
      }

      return this.isConnected();
   }

   public boolean isConnected() {
      return this.client.isConnected() && this.client.isAuthenticated();
   }

   public boolean isNonRootSudoUser() {
      return !this.isRootUser && this.hasSudoAccess;
   }

   public boolean getIsRootUser() {
      return this.isRootUser;
   }

   public boolean getIsNonSudoUser() {
      return !this.isRootUser && !this.hasSudoAccess;
   }

   public SSHConnectionProvider.SSHCommandOutput executeCommand(String command, int sleepInterval) throws Exception {
      int waitingCount = 0;
      SshSession sshSess = null;
      SSHConnectionProvider.SSHCommandOutput output = new SSHConnectionProvider.SSHCommandOutput();
      String outputMessage = "";
      String errorMessage = "";
      int executionStatus = 1;
      boolean checkExitCode = true;

      label129: {
         SSHConnectionProvider.SSHCommandOutput ie;
         try {
            sshSess = this.client.openSessionChannel();
            boolean isExecuted = sshSess.executeCommand(command);
            if (this.isNonRootSudoUser()) {
               OutputStream out = sshSess.getOutputStream();
               out.write((this.password + "\n").getBytes());
               out.flush();
            }

            while (sleepInterval > 0 && this.client.isConnected() && waitingCount < 5) {
               waitingCount++;

               try {
                  Thread.sleep(sleepInterval);
               } catch (InterruptedException var17) {
                  LOGGER.log(Level.INFO, var17.getMessage(), (Throwable)var17);
               }
            }

            if (isExecuted) {
               outputMessage = IOUtils.toString(sshSess.getInputStream(), "UTF-8").trim();
               errorMessage = IOUtils.toString(sshSess.getStderrInputStream(), "UTF-8").trim();
            } else {
               errorMessage = "Could not execute command";
               executionStatus = 1;
            }
            break label129;
         } catch (SshIOException var18) {
            if (!command.contains("reboot") && !command.contains("poweroff")) {
               break label129;
            }

            int var24 = 0;
            checkExitCode = false;
            outputMessage = "Shutdown command run successfully";
            errorMessage = "Shutdown command run successfully";
            output.setOutput(outputMessage);
            output.setErrorMessage(errorMessage);
            output.setExecutionStatusCode(var24);
            ie = output;
         } catch (Exception var19) {
            LOGGER.severe("Exception while Executing command on remote machine. Error:" + var19.getLocalizedMessage());
            throw var19;
         } finally {
            if (sshSess != null && !sshSess.isClosed()) {
               sshSess.close();
               if (checkExitCode) {
                  executionStatus = sshSess.exitCode();
               }
            }
         }

         return ie;
      }

      output.setOutput(outputMessage);
      output.setErrorMessage(errorMessage);
      output.setExecutionStatusCode(executionStatus);
      return output;
   }

   public boolean setCHMOD(String[] files) {
      SftpClient channel = null;

      try {
         channel = this.getChannelSftpConnection();

         for (String filepath : files) {
            channel.chmod(Integer.parseInt(this.chmodPermission, 8), filepath);
         }

         return true;
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while Setting permissions to the remote files. Error:", (Throwable)var15);
      } finally {
         try {
            channel.exit();
         } catch (SshException var14) {
            LOGGER.log(Level.SEVERE, "Exception while Setting permissions to the remote{0} files. Error:", (Throwable)var14);
         }
      }

      return false;
   }

   public boolean copyToRemoteHost(String source, String destination) throws Exception {
      return this.copyToRemoteHost(source, destination, null, false);
   }

   public boolean copyToRemoteHost(String source, String destination, String[] exclude) throws Exception {
      return this.copyToRemoteHost(source, destination, exclude, false);
   }

   public boolean copyToRemoteHost(String source, String destination, String[] exclude, boolean isAppend) throws Exception {
      SftpClient sftpClient = null;

      try {
         sftpClient = this.getChannelSftpConnection();

         try {
            sftpClient.cd(destination, false);
         } catch (SftpStatusException | SshException var18) {
            var18.getLocalizedMessage();

            try {
               sftpClient.mkdir(destination);
               sftpClient.cd(destination, false);
            } catch (Exception var17) {
               LOGGER.log(Level.INFO, "Sftp Exception", (Throwable)var17);
            }
         }

         this.executeCopy(new File(source), destination, sftpClient, exclude, isAppend);
         sftpClient.exit();
      } catch (Exception var19) {
         LOGGER.severe("Exception while Copying Files to remote machine. Error:" + var19.getLocalizedMessage());
         throw var19;
      } finally {
         if (sftpClient != null) {
            try {
               sftpClient.exit();
            } catch (SshException var16) {
               LOGGER.severe("Exception while Closing channel. Error:" + var16.getLocalizedMessage());
            }
         }
      }

      return true;
   }

   private boolean executeCopy(File localFile, String destPath, SftpClient clientChannel, String[] exclude, boolean isAppend) throws Exception {
      FileInputStream localfile = null;

      try {
         if (!localFile.isDirectory()) {
            try {
               localfile = new FileInputStream(localFile);
               PUT_FILE_LOCK.lock();
               if (isAppend) {
                  clientChannel.append(localfile, localFile.getName());
               } else {
                  clientChannel.put(localfile, localFile.getName());
               }

               return true;
            } finally {
               localfile.close();
               PUT_FILE_LOCK.unlock();
            }
         } else {
            for (String toExclude : exclude) {
               if (localFile.getName().equalsIgnoreCase(toExclude)) {
                  return true;
               }
            }

            clientChannel.mkdir(localFile.getName());
            destPath = destPath + "/" + localFile.getName();
            boolean chmodSet = this.setCHMOD(new String[]{destPath});
            if (!chmodSet) {
               LOGGER.severe("Failed to set permisson. Moving Forward .File: " + destPath);
            }

            clientChannel.cd(destPath);

            for (File file : localFile.listFiles()) {
               this.executeCopy(file, destPath, clientChannel, exclude, isAppend);
            }

            clientChannel.cd(destPath.substring(0, destPath.lastIndexOf(47)));
            return true;
         }
      } catch (Exception var28) {
         LOGGER.severe("Exception while Copying Files to remote machine. Error:" + var28);
         throw var28;
      } finally {
         try {
            if (localfile != null) {
               localfile.close();
            }
         } catch (Exception var26) {
            LOGGER.severe("Exception while Closing channel. Error:" + var26);
         }
      }
   }

   public SSHConnectionProvider.SSHCommandOutput executeCommand(String command) throws Exception {
      return this.executeCommand(command, 0);
   }

   public SSHConnectionProvider.SSHCommandOutput executeCommand(String command, String path) throws Exception {
      StringBuilder commandBuilder = new StringBuilder();
      if (path != null && !path.isEmpty()) {
         commandBuilder.append("cd ");
         commandBuilder.append(path);
         commandBuilder.append(" && ");
      }

      if (this.isNonRootSudoUser()) {
         commandBuilder.append("sudo -S -p '' ");
      }

      commandBuilder.append(command);
      return this.executeCommand(commandBuilder.toString());
   }

   private SSHConnectionProvider.SSHCommandOutput executeBashCommand(String filename, String path) throws Exception {
      StringBuilder commandBuilder = new StringBuilder();
      if (path != null && !path.isEmpty()) {
         commandBuilder.append("cd ");
         commandBuilder.append(path);
         commandBuilder.append(" && ");
      }

      if (this.isNonRootSudoUser()) {
         commandBuilder.append("sudo -S -p '' ");
      }

      commandBuilder.append("sh ");
      commandBuilder.append(filename);
      return this.executeCommand(commandBuilder.toString());
   }

   public int putFile(String filename, String path) throws Exception {
      int executionStatus = 19;
      SftpClient sftpClient = this.getChannelSftpConnection();
      sftpClient.put(new File(filename).getAbsolutePath(), path, false);
      sftpClient.exit();
      return 16;
   }

   public void createDirectory(String location) throws Exception {
      this.executeCommand("mkdir -p " + location);
   }

   public SSHConnectionProvider.SSHCommandOutput runBashCommand(String command, String location) throws Exception {
      SSHConnectionProvider.SSHCommandOutput output = this.executeBashCommand(command, location);
      if (output.getExecutionStatusCode() != 0 && output.getExecutionStatusCode() != -1 && !this.isRootUser) {
         this.hasSudoAccess = false;
         output = this.executeBashCommand(command, location);
      }

      return output;
   }

   public String executeBashFile(String src, String location) throws Exception {
      this.createDirectory(location);
      this.putFile(src, location);
      return this.runBashCommand(new File(src).getName(), location).getOutput();
   }

   public void transferFile(String filename, String location) throws Exception {
      this.createDirectory(location);
      this.putFile(filename, location);
   }

   public String executeFile(String filename, String[] arguments) throws Exception {
      StringBuilder commandBuilder = new StringBuilder();
      commandBuilder.append(filename);

      for (String argument : arguments) {
         commandBuilder.append(" ");
         commandBuilder.append(argument);
      }

      SSHConnectionProvider.SSHCommandOutput output = this.executeCommand(commandBuilder.toString(), null);
      if (output.getExecutionStatusCode() != 0 && output.getExecutionStatusCode() != -1 && !this.isRootUser) {
         this.hasSudoAccess = false;
         output = this.executeCommand(commandBuilder.toString(), null);
      }

      return output.getOutput();
   }

   public int copyThenExecute(String fileName) throws Exception {
      ScpClient scpCli = null;
      SshSession sshSess = null;

      int executionStatus;
      try {
         scpCli = new ScpClient(this.client);
         String remoteFile = "";
         scpCli.put(fileName, remoteFile, false);
         sshSess = this.client.openSessionChannel();
         boolean isExecuted = sshSess.executeCommand(remoteFile, "UTF-8");
         if (isExecuted) {
            executionStatus = 16;
         } else {
            executionStatus = 19;
         }
      } finally {
         if (scpCli != null) {
            scpCli.exit();
         }

         if (sshSess != null && !sshSess.isClosed()) {
            sshSess.close();
         }
      }

      return executionStatus;
   }

   public JSONObject getResult(String output) {
      JSONObject resultJson = null;
      String outputDelim = "output=";
      String jsonString = output.substring(output.indexOf(outputDelim) + outputDelim.length());

      try {
         resultJson = new JSONObject(jsonString);
      } catch (JSONException var6) {
         LOGGER.log(Level.INFO, var6.getMessage(), (Throwable)var6);
      }

      return resultJson;
   }

   public static boolean verifyCredentials(String deviceName, String userName, String password) throws IOException, SshException {
      return verifyCredentials(deviceName, userName, password, 22);
   }

   public static boolean verifyCredentials(String deviceName, String userName, String password, int port) throws UnknownHostException {
      boolean status = false;
      SSHConnectionProvider connectionProvider = new SSHConnectionProvider(deviceName, userName, password, port);
      InetAddress.getByName(deviceName);

      try {
         status = connectionProvider.connect();
      } catch (Exception var10) {
         LOGGER.log(Level.INFO, "Unknown Host  exception:", (Throwable)var10);
      } finally {
         connectionProvider.disconnect();
      }

      return status;
   }

   public void disconnect() {
      try {
         if (this.client != null) {
            this.client.exit();
         }

         if (this.client != null && this.client.isConnected()) {
            this.client.disconnect();
         }
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "Exception occured while closing connection::" + this.host + " Exception", (Throwable)var2);
      }
   }

   public SftpClient getChannelSftpConnection() throws Exception {
      return new SftpClient(this.client);
   }

   private HashMap executeCommand(Shell sshShell, String command) throws Exception {
      return this.executeCommand(sshShell, command, 5);
   }

   private HashMap executeCommand(Shell sshShell, String command, int timeOut) throws Exception {
      BufferedReader br = null;
      HashMap resultMap = new HashMap();
      Timer timer = new Timer();

      try {
         StringBuilder output = new StringBuilder();
         ShellProcess process = sshShell.executeCommand(command);
         br = new BufferedReader(new InputStreamReader(process.getInputStream()));
         timer.schedule(new SSHConnectionProvider.InterruptCommand(process), Long.valueOf((long)(timeOut * 1000)));

         String line;
         while ((line = br.readLine()) != null) {
            output.append(line);
         }

         resultMap.put("errorMessage", "");
         resultMap.put("output", output.toString());
         resultMap.put("executionStatus", process.getExitCode());
      } finally {
         if (br != null) {
            br.close();
         }

         timer.cancel();
      }

      return resultMap;
   }

   public HashMap initAndExecuteCommand(String command) throws Exception {
      HashMap hash = new HashMap();
      if (!this.connect()) {
         hash.put("outputMessage", "ads.common.error.invalid_credential");
         hash.put("errorMessage", "ads.common.error.invalid_credential");
         hash.put("executionStatus", 1);
         return hash;
      } else {
         SSHConnectionProvider.SSHCommandOutput output = this.executeCommand(command);
         hash.put("outputMessage", output.getOutput());
         hash.put("errorMessage", output.getErrorMessage());
         hash.put("executionStatus", output.getExecutionStatusCode());
         return hash;
      }
   }

   public HashMap executeCommandGetOutput(String command) throws Exception {
      HashMap hash = new HashMap();
      SSHConnectionProvider.SSHCommandOutput commandOutput = this.executeCommand(command);
      hash.put("outputMessage", commandOutput.getOutput());
      hash.put("errorMessage", commandOutput.getErrorMessage());
      hash.put("executionStatus", commandOutput.getExecutionStatusCode());
      return hash;
   }

   public String getLinuxDistribution() throws Exception {
      HashMap hash = this.initAndExecuteCommand("uname");
      int executionStatus = (Integer)hash.get("executionStatus");
      if (executionStatus == 1) {
         return "ERROR";
      } else {
         String outputMessage = ((String)hash.get("outputMessage")).toLowerCase();
         if (outputMessage.equalsIgnoreCase("freebsd")) {
            return "freebsd";
         } else {
            hash = this.executeCommandGetOutput("cat /etc/*-release");
            executionStatus = (Integer)hash.get("executionStatus");
            if (executionStatus == 1) {
               return "ERROR";
            } else {
               outputMessage = ((String)hash.get("outputMessage")).toLowerCase();
               if (outputMessage.contains("id=ubuntu") || outputMessage.contains("id=\"ubuntu\"")) {
                  return "ubuntu";
               } else if (outputMessage.contains("id=debian") || outputMessage.contains("id=\"debian\"")) {
                  return "debian";
               } else {
                  return outputMessage.contains("opensuse") ? "opensuse" : "linux";
               }
            }
         }
      }
   }

   public HashMap changeDirExecuteCommand(String command, String directory) throws Exception {
      HashMap resultMap = new HashMap();
      if (!this.connect()) {
         resultMap.put("errorMessage", "ads.error.network_error_or_auth_error");
         resultMap.put("executionStatus", 19);
         resultMap.put("output", "ads.error.network_error_or_auth_error");
         return resultMap;
      } else {
         Shell sshShell = null;

         try {
            try {
               sshShell = new Shell(this.client);
               if (directory != null) {
                  if (directory.contains("%USERHOMEDIR%")) {
                     HashMap temp = this.executeCommand(sshShell, "cd ~;pwd");
                     directory = directory.replace("%USERHOMEDIR%", (String)temp.get("output"));
                  }

                  resultMap = this.executeCommand(sshShell, "cd " + directory);
                  if ((Integer)resultMap.get("executionStatus") == 1) {
                     return resultMap;
                  }
               }

               resultMap = this.executeCommand(sshShell, command);
            } catch (Exception var21) {
               LOGGER.log(Level.INFO, var21.getMessage(), (Throwable)var21);
            }

            return resultMap;
         } finally {
            try {
               if (sshShell != null && !sshShell.isClosed()) {
                  sshShell.exit();
               }
            } catch (EOFException var19) {
               resultMap.put("errorMessage", "SSH session timed out");
               resultMap.put("executionStatus", 19);
               resultMap.put("output", "SSH session timed out");
            } catch (Exception var20) {
               LOGGER.log(Level.INFO, var20.getMessage(), (Throwable)var20);
               resultMap.put("errorMessage", var20.getMessage() == null ? "" : var20.getMessage());
               resultMap.put("executionStatus", 19);
               resultMap.put("output", var20.getMessage() == null ? "" : var20.getMessage());
            }
         }
      }
   }

   public HashMap copyThenExecute(String fileName, String fileNameWithDir, String remoteDir, String command, String arguments, int timeOut) throws Exception {
      HashMap resultMap = new HashMap();
      if (!this.connect()) {
         resultMap.put("errorMessage", "ads.error.network_error_or_auth_error");
         resultMap.put("executionStatus", 19);
         resultMap.put("output", "ads.error.network_error_or_auth_error");
         return resultMap;
      } else {
         ScpClient scpCli = null;
         Shell sshShell = null;

         try {
            sshShell = new Shell(this.client);
            if (remoteDir.contains("%USERHOMEDIR%")) {
               HashMap temp = this.executeCommand(sshShell, "cd ~;pwd");
               remoteDir = remoteDir.replace("%USERHOMEDIR%", (String)temp.get("output"));
            }

            this.executeCommand(sshShell, "cd " + remoteDir);
            scpCli = new ScpClient(this.client);
            scpCli.put(fileNameWithDir, remoteDir, false);
            resultMap = this.executeCommand(sshShell, command + " \"" + fileName + "\" " + arguments, timeOut);
            this.executeCommand(sshShell, "rm -f \"" + fileName + "\"");
         } finally {
            try {
               if (scpCli != null) {
                  scpCli.exit();
               }

               if (sshShell != null && !sshShell.isClosed()) {
                  sshShell.exit();
               }
            } catch (Exception var16) {
               LOGGER.log(Level.INFO, var16.getMessage(), (Throwable)var16);
               resultMap.put("errorMessage", var16.getMessage() == null ? "" : var16.getMessage());
               resultMap.put("executionStatus", 19);
               resultMap.put("output", var16.getMessage() == null ? "" : var16.getMessage());
            }
         }

         return resultMap;
      }
   }

   private static class InterruptCommand extends TimerTask {
      ShellProcess process = null;

      public InterruptCommand(ShellProcess process) {
         this.process = process;
      }

      @Override
      public void run() {
         try {
            this.process.getShell().exit();
         } catch (Exception var2) {
            SSHConnectionProvider.LOGGER.log(Level.INFO, var2.getMessage(), (Throwable)var2);
         }
      }
   }

   public static class SSHCommandOutput {
      private int status;
      private int executionStatusCode;
      private String output;
      private String errorMessage;

      public int getExecutionStatusCode() {
         return this.executionStatusCode;
      }

      public String getOutput() {
         return this.output;
      }

      public String getErrorMessage() {
         return this.errorMessage;
      }

      public void setExecutionStatusCode(int code) {
         this.executionStatusCode = code;
      }

      public void setOutput(String output) {
         this.output = output;
      }

      public void setErrorMessage(String errorMessage) {
         this.errorMessage = errorMessage;
      }
   }
}
