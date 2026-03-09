package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Properties;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import org.apache.commons.io.FileUtils;

public class IMWriteToFile extends IMBlockAction {
   private static final Lock FILE_COPY_LOCK = new ReentrantLock();

   @Override
   public void execute(HashMap input, Properties status) {
      File tempDir = null;
      BufferedWriter bw = null;

      try {
         try {
            String data = (String)input.get("data");
            String path = (String)input.get("path");
            String destinationDevice = (String)input.get("destinationDevice");
            String fileName = (String)input.get("fileName");
            boolean isAppend = Boolean.parseBoolean((String)input.get("isAppend"));
            boolean prependTimeStamp = Boolean.parseBoolean((String)input.get("prependTimeStamp"));
            if (prependTimeStamp) {
               data = System.getProperty("line.separator") + TimeUtil.formatDate(System.currentTimeMillis()) + System.getProperty("line.separator") + data;
            } else if (isAppend) {
               data = System.getProperty("line.separator") + data;
            }

            if (path.contains("%SERVER_HOME%")) {
               String serverDir = System.getProperty("product.home");
               if (serverDir == null) {
                  serverDir = System.getProperty("server.home");
               }

               if (serverDir == null) {
                  status.put("status", "false");
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.directory_not_found"));
                  return;
               }

               path = path.replace("%SERVER_HOME%", serverDir);
            }

            if (CommonUtil.isSameHost(destinationDevice)) {
               logger.log(Level.FINE, "Writing to file on local machine");
               this.writeToFileOnLocalMachine(destinationDevice, fileName, path, data, status, isAppend);
               return;
            }

            logger.log(Level.FINE, "Writing to file on remote machine :: " + destinationDevice);
            String tempDirName = this.executionId + "";
            Properties credentialDetails = new Properties();
            credentialDetails.setProperty("destinationDevice", destinationDevice);
            Properties credentials = IMUtil.getCredentials(credentialDetails, false);
            String osName = new String();
            if (credentials != null && credentials.get("TYPE") != null) {
               osName = (String)credentials.get("TYPE");
            }

            String tempDirPath = System.getProperty("server.dir") + File.separator + "temp" + File.separator + tempDirName;
            tempDir = new File(tempDirPath);
            if (!tempDir.exists()) {
               tempDir.mkdirs();
            }

            String tempFilePath = tempDirPath + File.separator + fileName;
            File tempFile = new File(tempFilePath);
            if (!tempFile.createNewFile()) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.unable_to_create_file"));
               status.put("status", "false");
               return;
            }

            bw = new BufferedWriter(new FileWriter(tempFile));
            bw.write(data);
            bw.close();
            if (osName.equalsIgnoreCase("windows")) {
               String userName = null;
               String password = null;
               if (credentials.get("USERNAME") != null) {
                  userName = (String)credentials.get("USERNAME");
                  password = (String)credentials.get("PASSWORD");
               }

               String tempPath = "\\\\" + destinationDevice + "\\" + path.replace(":", "$");
               FILE_COPY_LOCK.lock();
               ADSNativeHandler.copyFile(tempFilePath, tempPath + File.separator + fileName, destinationDevice, userName, password, isAppend);
               FILE_COPY_LOCK.unlock();
               this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.data_written_to_on", new String[]{fileName, destinationDevice}));
               status.put("status", "true");
            } else {
               credentialDetails.setProperty("credentialType", "linux");
               credentials = IMUtil.getCredentials(credentialDetails, false);
               Integer port = 22;
               if (credentials.get("PORT") != null && credentials.get("PORT") != "null") {
                  port = Integer.parseInt((String)credentials.get("PORT"));
               }

               String userName = null;
               String password = null;
               if (credentials.get("USERNAME") == null) {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_credentials"));
                  status.put("status", "false");
                  return;
               }

               userName = (String)credentials.get("USERNAME");
               password = (String)credentials.get("PASSWORD");
               if (password == null) {
                  password = credentials.getProperty("AUTH_CHALLENGE");
               }

               SSHConnectionProvider sshSession = new SSHConnectionProvider(destinationDevice, userName, password, port);
               sshSession.connect();
               boolean result = false;

               try {
                  result = sshSession.copyToRemoteHost(tempFilePath, path, null, isAppend);
               } catch (Exception var43) {
                  result = false;
                  logger.log(Level.INFO, var43.getMessage(), (Throwable)var43);
               }

               if (result) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.data_written_to_on", new String[]{fileName, destinationDevice}));
               } else {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_copy_file"));
                  credentials = IMUtil.getCredentials(credentialDetails, true);
                  if (credentials.get("USERNAME") == null) {
                     status.put("status", "false");
                     this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_credentials"));
                     sshSession.disconnect();
                     return;
                  }

                  userName = (String)credentials.get("USERNAME");
                  password = (String)credentials.get("PASSWORD");
                  if (password == null) {
                     password = credentials.getProperty("AUTH_CHALLENGE");
                  }

                  SSHConnectionProvider sshSession1 = new SSHConnectionProvider(destinationDevice, userName, password, port);
                  sshSession1.connect();

                  try {
                     result = sshSession1.copyToRemoteHost(tempFilePath, path, null, isAppend);
                  } catch (Exception var42) {
                     result = false;
                     logger.log(Level.INFO, var42.getMessage(), (Throwable)var42);
                  }

                  sshSession1.disconnect();
                  if (result) {
                     this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.data_written_to_on", new String[]{fileName, destinationDevice}));
                     status.put("status", "true");
                  } else {
                     this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_copy_file"));
                  }
               }

               sshSession.disconnect();
            }

            FileUtils.deleteDirectory(tempDir);
         } catch (ADSADException var44) {
            this.addExecutionAudit(3, rb.getString(var44.getExceptionMsg()));
            status.put("status", "false");
         } catch (Exception var45) {
            if (var45.getMessage().contains("Auth fail")) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured_Auth_Fail"));
               status.put("status", "false");
               return;
            } else {
               if (var45.getCause() instanceof UnknownHostException) {
                  this.addExecutionAudit(
                     3,
                     rb.getString("ads.incident_workflow.error_occured")
                        + ":  "
                        + rb.getString("ads.incident_workflow.cannot_find_host")
                        + "-> "
                        + (String)input.get("destinationDevice")
                  );
                  status.put("status", "false");
               } else {
                  logger.log(Level.INFO, "", (Throwable)var45);
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + var45.getMessage());
                  status.put("status", "false");
               }

               return;
            }
         }
      } finally {
         try {
            if (bw != null) {
               bw.close();
            }

            if (tempDir != null) {
               FileUtils.deleteDirectory(tempDir);
            }
         } catch (Exception var41) {
            logger.log(Level.INFO, "", (Throwable)var41);
         }
      }
   }

   private void writeToFileOnLocalMachine(String destinationDevice, String fileName, String path, String data, Properties status, boolean isAppend) {
      File file = null;
      BufferedWriter bw = null;

      try {
         file = new File(path + File.separator + fileName);
         if (!file.exists() && !file.createNewFile()) {
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.unable_to_create_file"));
            status.put("status", "false");
         } else {
            bw = new BufferedWriter(new FileWriter(file, isAppend));
            bw.write(data);
            this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.data_written_to_on", new String[]{fileName, destinationDevice}));
            status.put("status", "true");
         }
      } catch (Exception var18) {
         if (var18.toString().contains("The system cannot find the path specified")) {
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.cannot_find_location"));
         } else {
            this.addExecutionAudit(3, var18.toString());
         }

         status.put("status", "false");
         logger.log(Level.INFO, "", (Throwable)var18);
      } finally {
         try {
            if (bw != null) {
               bw.close();
            }
         } catch (Exception var17) {
            logger.log(Level.INFO, "", (Throwable)var17);
         }
      }
   }
}
