package com.manageengine.ads.fw.roboupdate;

import com.adventnet.tools.update.util.JarFileUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.mail.MailInterface;
import com.manageengine.ads.fw.roboupdate.process.RoboUpdateInfoParser;
import com.manageengine.ads.fw.roboupdate.process.RoboUpdateProcessUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.actions.RoboUpdateManager;
import com.manageengine.ads.startup.util.StartupUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.URLDecoder;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;

public class RoboUpdater implements ActionListener {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static String homeDir = "";
   private static String userHome = System.getProperty("user.dir");
   private static String ppmLib = null;
   private static String jreFolder = null;
   private static String backUpDir = "/patch/roboupdate/Backup";
   private static List<String> classpathList = null;
   private static List<String> pathList = null;
   private static JWindow window = null;
   private static boolean cancelUpdate = false;
   private static List<String> propKeys = Arrays.asList(
      "buildNo", "baseBuild", "productId", "patchFile", "version", "status", "updateStatus", "statusMessage", "sendMail"
   );

   public static void main(String[] args) {
      String message = "";

      try {
         out.log(Level.INFO, "RoboUpdater : " + System.getProperty("java.version"));
         int m = userHome.lastIndexOf("\\");
         homeDir = userHome.substring(0, m);
         System.setProperty("server.home", homeDir);
         String patchLocation = homeDir + "/Patch/Roboupdate";
         if (!checkPatchExists(patchLocation)) {
            message = "PATCH NOT AVAILABLE";
            RoboUpdateProcessUtil.printMessage(message);
            System.exit(0);
         }

         if (HAHandler.isHAEnabled()) {
            message = "HA NOT SUPPORTED";
            out.log(Level.INFO, "Roboupdate Not Supported for HighAvailability enabled setup. Hence Exiting Update..");
            RoboUpdateProcessUtil.printMessage(message);
            System.exit(0);
         }

         if ("true".equals(StartupUtil.getProductDetails("IS_CLUSTER_ENABLED", null))) {
            out.log(Level.INFO, "Roboupdate Not Supported for Load balancing enabled setup. Hence Exiting Update..");
            RoboUpdateProcessUtil.printMessage(message);
            System.exit(0);
         }

         if (!BackupDBUtil.isDBSupported()) {
            message = "DB NOT SUPPORTED";
            out.log(Level.INFO, "RoboUpdate not supported for configured database/version. Hence exiting update..");
            out.log(Level.INFO, BackupDBUtil.getErrorKey());
            RoboUpdateProcessUtil.printMessage(message);
            System.exit(0);
         }

         String productBuildNo = CommonUtil.getBuildNumber();
         RoboUpdateFileUtil.removePreviousPatchFromFile(Long.parseLong(productBuildNo));
         JSONObject patchDetails = RoboUpdateFileUtil.getPatchForUpdateFromFile();
         String tempPPMDir = patchLocation + File.separator + "temp";
         String fileName = RoboUpdateUtil.getParserFilePath(patchDetails, tempPPMDir);
         out.log(Level.INFO, "Gonna Use xml file from PPM : " + fileName);
         RoboUpdateInfoParser parser = new RoboUpdateInfoParser(fileName);
         ADSResourceBundle systemRb = getRUBundle(parser.getProperty("systemResourceBundleName"));
         boolean hideWindow = parser.getProperty("hideWindow") != null && Boolean.parseBoolean(parser.getProperty("hideWindow"));
         window = new JWindow();
         Border outside = BorderFactory.createLineBorder(Color.GRAY, 5);
         Border inside = BorderFactory.createLineBorder(Color.WHITE, 4);
         Border border = BorderFactory.createCompoundBorder(outside, inside);
         window.getRootPane().setBorder(border);
         ImageIcon splashIcon1 = new ImageIcon(homeDir + "\\images\\stop_btn.gif");
         JButton button = new JButton(systemRb.getString("ads.support.robo_update.stop"), splashIcon1);
         button.addActionListener(new RoboUpdater());
         button.setBorderPainted(false);
         button.setHorizontalTextPosition(0);
         button.setMargin(new Insets(-1, -1, -1, -1));
         button.setBackground(Color.white);
         button.setAlignmentX(0.0F);
         JLabel title = new JLabel(systemRb.getString("ads.support.roboupdate.title"));
         title.setForeground(Color.white);
         title.setBackground(Color.blue);
         title.setOpaque(true);
         title.setBorder(new EmptyBorder(0, 20, 0, 0));
         Container contain = window.getContentPane();
         contain.setLayout(new BorderLayout());
         contain.add(title, "North");
         JLabel string = new JLabel();
         string.setText(systemRb.getString("ads.support.roboupdate.checking_updates"));
         string.setAlignmentX(0.0F);
         JLabel imageLabel = new JLabel();
         ImageIcon splashIcon = new ImageIcon(homeDir + "\\images\\roboUpdate.png");
         Image spImg = splashIcon.getImage();
         int width = spImg.getWidth(splashIcon.getImageObserver());
         int height = spImg.getHeight(splashIcon.getImageObserver());
         imageLabel.setIcon(splashIcon);
         imageLabel.setSize(width, height);
         JLabel progressBar = new JLabel();
         splashIcon = new ImageIcon(homeDir + "\\images\\progressbar.gif");
         spImg = splashIcon.getImage();
         width = spImg.getWidth(splashIcon.getImageObserver());
         height = spImg.getHeight(splashIcon.getImageObserver());
         progressBar.setIcon(splashIcon);
         progressBar.setSize(width, height);
         progressBar.setAlignmentX(0.0F);
         JPanel panel = new JPanel();
         panel.setLayout(new GridBagLayout());
         addItem(panel, imageLabel, 1, 1, 1, 1, 17);
         Box sizeBox = Box.createVerticalBox();
         sizeBox.add(string);
         sizeBox.add(Box.createRigidArea(new Dimension(12, 8)));
         sizeBox.add(progressBar);
         sizeBox.add(Box.createRigidArea(new Dimension(12, 8)));
         sizeBox.add(button);
         addItem(panel, sizeBox, 1, 1, 1, 1, 10);
         panel.setBackground(Color.WHITE);
         window.add(panel);
         window.pack();
         window.setSize(500, 200);
         button.setVisible(false);
         centerWindow(window);
         String roboupdate = System.getProperty("roboupdate");
         ppmLib = System.getProperty("ppmLib");
         jreFolder = System.getProperty("jreFolder") != null ? System.getProperty("jreFolder") : "jre";
         String useJRENew = jreFolder.equalsIgnoreCase("jre_new") ? "true" : "false";
         pathList = parser.getPathForProcess("BackUpRestore");
         backUpDir = parser.getProperty("backUpLocation") == null ? backUpDir : parser.getProperty("backUpLocation");
         boolean isNewStartupEnabled = System.getProperty("isNewStartupEnabled") != null && System.getProperty("isNewStartupEnabled").equalsIgnoreCase("true");
         boolean isRunningAsService = StartupUtil.isRunningAsService(homeDir);
         if (!hideWindow && !isRunningAsService) {
            window.setVisible(true);
         }

         String version = null;
         Long buildNo = null;
         String ppmPatch = null;
         Long status = null;
         String command = null;
         Long productId = null;
         String maxMemory = parser.getProperty("Xmx");
         if (patchDetails != null && isValidBuild(patchDetails)) {
            buildNo = patchDetails.getLong("buildNo");
            productId = patchDetails.getLong("productId");
            ppmPatch = patchDetails.optString("patchFile", null);
            status = patchDetails.getLong("status");
            version = patchDetails.optString("version", null);
            if (status == 128L) {
               progressBar.setVisible(false);
               String keyMessage = systemRb.getString("ads.support.robo_update.previous_installation_failed");
               String msg = String.format("<html><p width=240>%s</p></html>", keyMessage);
               string.setText(msg);

               try {
                  Thread.sleep(5000L);
               } catch (Exception var53) {
                  out.log(Level.INFO, " ", (Throwable)var53);
               }

               patchDetails.put("updateStatus", false);
               patchDetails.put("statusMessage", "ads.support.robo_update.patch.installation_failed");
               RoboUpdateFileUtil.updateAuditToFile(patchDetails);
               message = "SERVICE PACK INSTALLATION FAILED";
               String mailMessage = MessageFormat.format(systemRb.getString("ads.support.robo_update.updatefailed.message"), CommonUtil.getBuildNumber());
               out.log(Level.INFO, "Service Pack failed mail going to be sent");
               sendMail(systemRb.getString("ads.support.robo_update.updatefailed.title"), mailMessage, systemRb);
            }

            String ppmName = ppmPatch.substring(ppmPatch.lastIndexOf("/") + 1);
            String preProcessorClassName = "";
            String isRetryableFailure = "false";
            out.log(Level.INFO, "Going to take Backup");
            if (status == 0L || status == 1024L || status == 4L) {
               if (!"true".equalsIgnoreCase(parser.getProperty("useNewStartup"))) {
                  int count = 0;
                  progressBar.setVisible(false);
                  String statusMessage = MessageFormat.format(systemRb.getString("ads.support.robo_update.update"), buildNo.toString());
                  string.setText(statusMessage);
                  button.setVisible(true);

                  while (count < 5) {
                     try {
                        Thread.sleep(1000L);
                        count++;
                     } catch (Exception var52) {
                        out.log(Level.INFO, " ", (Throwable)var52);
                     }
                  }

                  if (cancelUpdate) {
                     RoboUpdateProcessUtil.printMessage(message);
                     String jreProcessorClassName = parser.getProcessInfo("JREUpdater", "className");
                     boolean isJREUpdaterEnabled = jreProcessorClassName != null;
                     if (isJREUpdaterEnabled) {
                        command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "JREUpdater", "REVERT");
                        process(command);
                     }

                     System.exit(0);
                  }

                  button.setVisible(false);
                  progressBar.setVisible(true);
               }

               String backUpStatus = null;
               String ignoreBackUp = parser.getProperty("ignoreBackup");
               if (ignoreBackUp != null && ignoreBackUp.equalsIgnoreCase("true")) {
                  message = "BACKUP SUCCESS";
               } else {
                  string.setText(systemRb.getString("ads.admin.autobackup.backupinprogress"));
                  command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "BackUpRestore", "PREINSTALL");
                  process(command + " " + version + " " + buildNo + " " + ppmName);
                  command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "BackUpRestore", "INSTALL");
                  out.log(Level.INFO, "Going to take Backup with the command : " + command);
                  message = process(command);
                  out.log(Level.INFO, "Backup Status : " + message);
                  Properties updateStatus = RoboUpdateProcessUtil.convertStringToProperties(URLDecoder.decode(message, "UTF-8"));
                  message = (String)updateStatus.get("STATUS_MESSAGE");
                  isRetryableFailure = updateStatus.get("IS_RETRYABLE_FAILURE") != null ? (String)updateStatus.get("IS_RETRYABLE_FAILURE") : "false";
                  backUpStatus = "BACKUP SUCCESS".equalsIgnoreCase(message) ? "true" : "false";
               }

               if ("BACKUP SUCCESS".equalsIgnoreCase(message)) {
                  command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "BackUpRestore", "POSTINSTALL");
                  process(command + " " + version + " " + buildNo + " " + ppmName + " " + backUpStatus);
                  status = 2L;
               } else {
                  status = 4L;
               }
            }

            out.log(Level.INFO, "Finished Backup");
            out.log(Level.INFO, "Going to Copy files to ppmLib");
            if (status == 2L) {
               String ppmFile = patchLocation + File.separator + ppmName;

               try {
                  if (!new File(ppmFile).exists()) {
                     RoboUpdateProcessUtil.printMessage("PPM " + ppmName + " Not Found in Patch Folder");
                     status = 65528L;
                  } else if (RoboUpdateUtil.isDiskSpaceAvailable(ppmFile)) {
                     classpathList = parser.getClasspathForProcess("Roboupdater");

                     try {
                        if (RoboUpdateManager.updateWrapper(homeDir, ppmLib, useJRENew, "false")) {
                           if (!isNewStartupEnabled) {
                              RoboUpdateManager.copyFilesToPPMLib(classpathList, homeDir, ppmLib);
                           }

                           status = 32764L;
                        }
                     } catch (Exception var50) {
                        status = 65528L;
                        RoboUpdateManager.replaceWrapper(homeDir);
                        var50.printStackTrace();
                        out.log(Level.INFO, "Unable to Update Wrapper File : " + var50);
                     }
                  } else {
                     status = 65528L;
                     RoboUpdateProcessUtil.printMessage("Disk Space Not Available for Update.");
                     sendMail(
                        systemRb.getString("ads.support.robo_update.patchnotapplied.title"),
                        MessageFormat.format(systemRb.getString("ads.support.robo_update.insufficientspace.message"), buildNo.toString()),
                        systemRb
                     );
                  }
               } catch (Exception var51) {
                  status = 65528L;
                  RoboUpdateFileUtil.removePatchDetailsFromFile(productId, buildNo);
                  RoboUpdateProcessUtil.printMessage("The PPM file may be corrupted.Download again.");
               }

               String retryFailure = status == 65528L ? "true" : "false";
               RoboUpdateFileUtil.updateStatusToFile(productId, buildNo, status, retryFailure);
            }

            out.log(Level.INFO, "Copied files to ppmLib");
            out.log(Level.INFO, "Going to Execute Pre Processor with class : " + preProcessorClassName);
            if (status == 32764L) {
               command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "InstallPatch", "PREINSTALL");
               out.log(Level.INFO, "PreInstall command : " + command);
               message = process(command + " " + version + " " + buildNo + " " + ppmName);
               out.log(Level.INFO, "PreInstall response : " + message);
               Properties updateStatus = RoboUpdateProcessUtil.convertStringToProperties(URLDecoder.decode(message, "UTF-8"));
               out.log(Level.INFO, "prop : " + updateStatus);
               message = (String)updateStatus.get("STATUS_MESSAGE");
               Boolean processStatus = updateStatus.get("STATUS") != null && Boolean.parseBoolean((String)updateStatus.get("STATUS"));
               out.log(
                  Level.INFO,
                  "processStatus : "
                     + processStatus
                     + " : "
                     + !processStatus
                     + " : "
                     + updateStatus.get("STATUS")
                     + " : "
                     + Boolean.valueOf((String)updateStatus.get("STATUS"))
                     + " : "
                     + message
               );
               if (!processStatus) {
                  status = 4096L;
                  patchDetails.put("updateStatus", false);
                  patchDetails.put("statusMessage", "ads.support.robo_update.patch.pre_install.failed");
                  Enumeration e = updateStatus.propertyNames();

                  while (e.hasMoreElements()) {
                     String key = (String)e.nextElement();
                     if (!propKeys.contains(key)) {
                        patchDetails.put(key, updateStatus.getProperty(key));
                     }
                  }

                  RoboUpdateFileUtil.updateAuditToFile(patchDetails);
                  RoboUpdateManager.replaceWrapper(homeDir);
               } else {
                  status = 2048L;
               }

               RoboUpdateFileUtil.updateStatusToFile(productId, buildNo, status);
            }

            out.log(Level.INFO, "After executing Pre Processor.\nBefore Install Patch process");
            if (status == 256L || status == 2048L) {
               if (roboupdate != null && roboupdate.equalsIgnoreCase("true")) {
                  out.log(Level.INFO, "Going to apply patch");
                  String statusMessage = MessageFormat.format(systemRb.getString("ads.support.robo_update.update"), buildNo.toString());
                  string.setText(statusMessage);
                  button.setVisible(false);
                  progressBar.setVisible(true);
                  status = 128L;
                  RoboUpdateFileUtil.updateStatusToFile(productId, buildNo, status);

                  try {
                     File roboupdateLogFolder = new File(homeDir + File.separator + "logs" + File.separator + "roboupdate");
                     if (roboupdateLogFolder.exists()) {
                        RoboUpdateProcessUtil.printMessage("Deleting old roboupdate log files.");
                        FileUtils.deleteDirectory(roboupdateLogFolder);
                     }
                  } catch (Exception var49) {
                     out.log(Level.INFO, " ", (Throwable)var49);
                  }

                  checkForWrapperChanges(patchLocation, ppmName);
                  command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "InstallPatch", "INSTALL");
                  out.log(Level.INFO, "Going to Install PPM with the command : " + command);
                  message = process(command);
                  out.log(Level.INFO, "PPM Install Status : " + message);
                  Properties updateStatus = RoboUpdateProcessUtil.convertStringToProperties(URLDecoder.decode(message, "UTF-8"));
                  message = (String)updateStatus.get("STATUS_MESSAGE");
                  int error = updateStatus.get("ERROR_CODE") != null ? Integer.parseInt((String)updateStatus.get("ERROR_CODE")) : 0;
                  String productError = updateStatus.get("PRODUCT_ERROR") != null ? (String)updateStatus.get("PRODUCT_ERROR") : null;
                  if (message.equalsIgnoreCase("PATCH PREUPDATE FAILED")) {
                     status = 64L;
                     RoboUpdateFileUtil.updateStatusToFile(productId, buildNo, status);
                     patchDetails.put("updateStatus", false);
                     patchDetails.put("statusMessage", "ads.support.robo_update.patch.status_preupdate_failed");
                     patchDetails.put("isPreUpdateFailed", true);
                     RoboUpdateFileUtil.updateAuditToFile(patchDetails);
                     message = "RESTART SERVER";
                  } else if (message.equalsIgnoreCase("PATCH FAILED")) {
                     status = 64L;
                     RoboUpdateFileUtil.updateStatusToFile(productId, buildNo, status);
                     updateFailedRUMAudit(error, patchDetails);
                     if (productError != null) {
                        patchDetails.put("statusMessage", productError);
                     }

                     Enumeration e = updateStatus.propertyNames();

                     while (e.hasMoreElements()) {
                        String key = (String)e.nextElement();
                        if (!propKeys.contains(key)) {
                           patchDetails.put(key, updateStatus.getProperty(key));
                        }
                     }
                  } else if (message.equalsIgnoreCase("RESTART FOR NEW INSTALLER")) {
                     status = 256L;
                     RoboUpdateFileUtil.updateStatusToFile(productId, buildNo, status);
                  } else if (message.equalsIgnoreCase("PATCH APPLIED")) {
                     command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "InstallPatch", "POSTINSTALL");
                     message = process(command + " " + version + " " + buildNo + " " + ppmName + " true");
                     status = 32L;
                     patchDetails.put("updateStatus", true);
                     patchDetails.put("statusMessage", "ads.support.robo_update.patch.status_success");
                     RoboUpdateFileUtil.removePatchDetailsFromFile(productId, buildNo);
                     removePatch(patchLocation, ppmName);
                     out.log(Level.INFO, "RoboUpdateFileUtil.getPatchForUpdateFromFile() : " + RoboUpdateFileUtil.getPatchForUpdateFromFile());
                     String folder = System.getProperty("backUpDir");
                     out.log(Level.INFO, "Deleting BackupDB Files as PPM applied sucessfully. Folder : " + folder);
                     RoboUpdateUtil.clearFolder(folder);
                     if (RoboUpdateFileUtil.getPatchForUpdateFromFile() == null) {
                        patchDetails.put("sendMail", true);
                     }

                     RoboUpdateFileUtil.updateAuditToFile(patchDetails);
                     RoboUpdateProcessUtil.printMessage("Restarting Server");
                     message = "RESTART SERVER";
                  }

                  out.log(Level.INFO, "Patch applied with message : " + message);
               } else {
                  out.log(Level.INFO, "Restaring server as roboupdate is " + roboupdate);
                  message = "RESTART SERVER";
               }
            }

            out.log(Level.INFO, "Before reverting pre precessor, status : " + status);
            if (status == 4096L || status == 64L) {
               command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "InstallPatch", "REVERT");
               command = command + " " + status;
               out.log(Level.INFO, "Calling Revert PreInstall : " + command);
               message = process(command);
               out.log(Level.INFO, "Revert PreInstall status " + message);
               Properties updateStatus = RoboUpdateProcessUtil.convertStringToProperties(URLDecoder.decode(message, "UTF-8"));
               message = (String)updateStatus.get("STATUS_MESSAGE");
               Boolean processStatus = updateStatus.get("STATUS") != null && Boolean.parseBoolean((String)updateStatus.get("STATUS"));
               Boolean restoreDB = updateStatus.get("RESTORE_DB") == null || Boolean.parseBoolean((String)updateStatus.get("RESTORE_DB"));
               if (!processStatus) {
                  message = "REVERT PRE PROCESSOR FAILED";
                  status = 16384L;
                  patchDetails.put("updateStatus", false);
                  patchDetails.put("statusMessage", "ads.support.robo_update.patch.revert_pre_install.failed");
               } else {
                  message = "REVERT PRE PROCESSOR SUCCESS";
                  status = 8192L;
                  patchDetails.put("updateStatus", false);
                  patchDetails.put("statusMessage", "ads.support.robo_update.patch.revert_pre_install.success");
                  patchDetails.put("RESTORE_DB", restoreDB);
                  isRetryableFailure = updateStatus.get("IS_RETRYABLE_FAILURE") != null ? (String)updateStatus.get("IS_RETRYABLE_FAILURE") : "false";
               }

               String wrapperPath = homeDir + File.separator + "bin";
               File existingWrapper = new File(wrapperPath, "wrapper.exe");
               File oldWrapper = new File(wrapperPath, "wrapper_old.exe");
               if (oldWrapper.exists()) {
                  existingWrapper.delete();
                  oldWrapper.renameTo(existingWrapper);
               }

               RoboUpdateFileUtil.updateAuditToFile(patchDetails);
               RoboUpdateFileUtil.updateStatusToFile(productId, buildNo, status);
            }

            if (status == 4L || status == 8192L || status == 16384L) {
               String keyMessage = systemRb.getString("ads.support.robo_update.backup.failed");
               String msg = String.format("<html><p>%s</p></html>", keyMessage);
               string.setText(msg);

               try {
                  Thread.sleep(5000L);
               } catch (Exception var48) {
                  out.log(Level.INFO, " ", (Throwable)var48);
               }
            }

            if (status == 4L || status == 64L || status == 16L || status == 8192L) {
               boolean skipUpdate = status == 4L;
               String ignoreBackUpx = parser.getProperty("ignoreBackup");
               if (patchDetails.has("isPreUpdateFailed") && patchDetails.getBoolean("isPreUpdateFailed")) {
                  status = 512L;
               } else if ((ignoreBackUpx == null || !ignoreBackUpx.equalsIgnoreCase("true"))
                  && (!patchDetails.has("RESTORE_DB") || patchDetails.getBoolean("RESTORE_DB"))) {
                  string.setText(systemRb.getString("ads.support.robo_update.restore"));
                  command = RoboUpdateUtil.getProcessCommand(patchDetails, parser, "BackUpRestore", "REVERT");
                  command = command + " " + status;
                  out.log(Level.INFO, "Going to RestoreDB with the command : " + command);
                  message = process(command);
                  out.log(Level.INFO, "RestoreDB status : " + message);
                  Properties updateStatusx = RoboUpdateProcessUtil.convertStringToProperties(URLDecoder.decode(message, "UTF-8"));
                  message = (String)updateStatusx.get("STATUS_MESSAGE");
                  out.log(Level.INFO, "isRetryableFailure " + isRetryableFailure + " : " + updateStatusx);
                  if (message.contains("RESTORE SUCCESS")) {
                     status = 8L;
                     if (updateStatusx.get("IS_RETRYABLE_FAILURE") != null) {
                        isRetryableFailure = (String)updateStatusx.get("IS_RETRYABLE_FAILURE");
                     }
                  } else if (!message.contains("BACKUP REVERT SUCCESS")) {
                     status = 16L;
                  }
               } else {
                  status = 8L;
               }

               if (status == 8L) {
                  progressBar.setVisible(false);
                  message = "RESTART SERVER";
                  string.setText(systemRb.getString("ads.support.robo_update.restore.success"));
                  patchDetails.put("sendMail", true);
                  out.log(Level.INFO, "IS_RETRYABLE_FAILURE is set to " + isRetryableFailure);
                  if ("true".equalsIgnoreCase(isRetryableFailure)) {
                     out.log(Level.INFO, "IS_RETRYABLE_FAILURE is set to " + isRetryableFailure + ". So setting status to " + 0L);
                  }

                  String folder = System.getProperty("backUpDir");
                  out.log(Level.INFO, "Deleting BackupDB folder as Restore was sucessfull. Folder " + folder);
                  RoboUpdateUtil.clearFolder(folder);
                  status = 131056L;
               }

               RoboUpdateFileUtil.updateAuditToFile(patchDetails);
               RoboUpdateFileUtil.updateStatusToFile(productId, buildNo, status, isRetryableFailure, skipUpdate);
               String isNewStartupJarReplaced = RoboUpdateProcessUtil.getRUTempProp("isNewStartupJarReplaced");
               if ("true".equalsIgnoreCase(parser.getProperty("useNewStartup")) && !"true".equalsIgnoreCase(isNewStartupJarReplaced)) {
                  out.log(Level.INFO, "PPM detail removal on failure ");
                  patchDetails = RoboUpdateFileUtil.getPatchForUpdateFromFile();
                  if (patchDetails.optLong("status") == 131056L) {
                     RoboUpdateFileUtil.removePatchDetailsFromFile(productId, buildNo);
                  }
               }
            }

            if (status == 16L || status == 16384L) {
               progressBar.setVisible(false);
               string.setText(systemRb.getString("ads.support.robo_update.restore.failed"));
               message = "RESTORE FAILED";
               String mailMessage = MessageFormat.format(systemRb.getString("ads.support.robo_update.restore.failed.message"), CommonUtil.getBuildNumber());
               sendMail(systemRb.getString("ads.support.robo_update.restore.failed.title"), mailMessage, systemRb);
               RoboUpdateUtil.stopDB();
            }
         }
      } catch (Exception var54) {
         out.log(Level.INFO, " ", (Throwable)var54);
      }

      out.log(Level.INFO, "Going to return status : " + message);
      RoboUpdateProcessUtil.printMessage(message);
      if (window != null) {
         window.setVisible(false);
      }

      out.log(Level.INFO, "System exit");
      System.exit(0);
   }

   public static String process(String command) {
      String message = null;

      try {
         ArrayList commandList = new ArrayList();
         commandList.add("cmd.exe");
         commandList.add("/c");
         commandList.add(command);
         String line = null;
         ProcessBuilder probuilder = new ProcessBuilder(commandList);
         probuilder.redirectErrorStream(true);
         Process p1 = probuilder.start();
         BufferedReader in = new BufferedReader(new InputStreamReader(p1.getInputStream()));

         while ((line = in.readLine()) != null) {
            message = line;
            RoboUpdateProcessUtil.printMessage(line);
         }

         p1.waitFor();
         in.close();
      } catch (Exception var7) {
         RoboUpdateProcessUtil.printMessage("Exception while Executing Command : " + command);
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return message;
   }

   @Override
   public void actionPerformed(ActionEvent e) {
      cancelUpdate = true;
      window.setVisible(false);
   }

   public static void centerWindow(Window win) {
      Dimension scrSize = Toolkit.getDefaultToolkit().getScreenSize();
      int x = (scrSize.width - win.getWidth()) / 2;
      int y = (scrSize.height - win.getHeight()) / 2;
      win.setLocation(x, y);
   }

   private static void addItem(JPanel p, JComponent c, int x, int y, int width, int height, int align) {
      GridBagConstraints gc = new GridBagConstraints();
      gc.gridx = x;
      gc.gridy = y;
      gc.gridwidth = width;
      gc.gridheight = height;
      gc.weightx = 100.0;
      gc.weighty = 100.0;
      gc.insets = new Insets(5, 5, 5, 5);
      gc.anchor = align;
      gc.fill = 0;
      p.add(c, gc);
   }

   public static void sendMail(String title, String message, ADSResourceBundle rb) {
      try {
         JSONObject mailSettings = RoboUpdateFileUtil.getMailSettingsFromFile();
         out.log(Level.INFO, "Gonna send mail from RoboUpdater.sendMail");
         if (mailSettings != null && mailSettings.has("ADMIN_MAIL_ID")) {
            JSONObject settings = new JSONObject();
            settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
            settings.put("TO_ADDRESSES", mailSettings.optString("ADMIN_MAIL_ID", null));
            settings.put("SUBJECT", title);
            settings.put("MESSAGE", message);
            settings.put("ENABLE_HTML_FORMAT", true);
            String mailHandlerClass = mailSettings.optString("MAIL_HANDLER", null);
            MailInterface mailHandler = (MailInterface)Class.forName(mailHandlerClass).newInstance();
            mailHandler.sendMail(settings, mailSettings, rb);
         } else {
            if (mailSettings != null && mailSettings.has("PASSWORD")) {
               mailSettings.remove("PASSWORD");
            }

            out.log(Level.INFO, "Unable to send mail with the settings : " + mailSettings);
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }
   }

   private static void checkForWrapperChanges(String ppmLocation, String ppmName) {
      try {
         ArrayList<String> filesToExtract = new ArrayList<>();
         filesToExtract.add("bin" + File.separator + "wrapper.exe");
         filesToExtract.add("bin" + File.separator + "64bit" + File.separator + "wrapper.exe");
         JarFileUtil.extractJarFile(ppmLocation + File.separator + ppmName, filesToExtract, new File(ppmLocation));
         String buildArchitecture = CommonUtil.getBuildArchitecture();
         boolean is64bitBuild = buildArchitecture != null && buildArchitecture.equals("64");
         File wrapperFile = new File(ppmLocation, "bin" + File.separator + "wrapper.exe");
         File wrapper64File = new File(ppmLocation, "bin" + File.separator + "64bit" + File.separator + "wrapper.exe");
         if (wrapperFile.exists() || is64bitBuild && wrapper64File.exists()) {
            try {
               String homeDir = System.getProperty("server.home");
               String wrapperPath = homeDir + File.separator + "bin";
               File existingWrapper = new File(wrapperPath, "wrapper.exe");
               File oldWrapper = new File(wrapperPath, "wrapper_old.exe");
               existingWrapper.renameTo(oldWrapper);
            } catch (Exception var11) {
               out.log(Level.INFO, " ", (Throwable)var11);
            }

            FileUtils.deleteDirectory(new File(ppmLocation + File.separator + "bin"));
         }
      } catch (Exception var12) {
         out.log(Level.INFO, " ", (Throwable)var12);
      }
   }

   private static boolean checkPatchExists(String patchLocation) {
      try {
         File patchFolder = new File(patchLocation);
         if (patchFolder.exists()) {
            File[] patchFiles = patchFolder.listFiles();

            for (File file : patchFiles) {
               if (file.isFile() && file.getName().endsWith(".ppm")) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return false;
   }

   private static boolean removePatch(String patchLocation, String patchName) {
      try {
         File patchFile = new File(patchLocation, patchName);
         if (patchFile.exists()) {
            patchFile.delete();
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return false;
   }

   private static void updateFailedRUMAudit(int errorCode, JSONObject patchDetails) {
      try {
         String statusMessage = "ads.support.robo_update.patch.status_failed";
         if (errorCode == 100) {
            statusMessage = "ads.support.robo_update.patch.pre_install_failed";
         } else if (errorCode == 200) {
            statusMessage = "ads.support.robo_update.patch.post_install_failed";
         } else if (errorCode == 300) {
            statusMessage = "ads.support.robo_update.patch.server_backup_failed";
         } else if (errorCode == 400) {
            statusMessage = "ads.support.robo_update.patch.file_system_update_failed";
         } else if (errorCode == 700) {
            statusMessage = "ads.support.robo_update.patch.insufficient_user_privilege";
            patchDetails.put("RESTORE_DB", false);
         } else if (errorCode == 900) {
            statusMessage = "ads.support.robo_update.patch.service_pack_already_installed";
            patchDetails.put("RESTORE_DB", false);
         } else if (errorCode == 1000) {
            statusMessage = "ads.support.robo_update.patch.in_compataiable_product";
            patchDetails.put("RESTORE_DB", false);
         } else if (errorCode == 1100) {
            statusMessage = "ads.support.robo_update.patch.in_compataiable_ppm";
            patchDetails.put("RESTORE_DB", false);
         } else if (errorCode == 1200) {
            statusMessage = "ads.support.robo_update.patch.invalid_ppm";
            patchDetails.put("RESTORE_DB", false);
         } else if (errorCode != 0) {
            statusMessage = "ERROR_CODE:" + errorCode;
         }

         patchDetails.put("updateStatus", false);
         patchDetails.put("statusMessage", statusMessage);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   private static boolean isValidBuild(JSONObject patchDetails) {
      long currentBuild = Long.parseLong(CommonUtil.getBuildNumber(true));
      long baseBuild = patchDetails.optLong("baseBuild");
      long patchBuild = patchDetails.optLong("buildNo");
      return baseBuild <= currentBuild && currentBuild < patchBuild || baseBuild == 0L && currentBuild < patchBuild;
   }

   public static ADSResourceBundle getRUBundle(String baseNames) {
      ADSResourceBundle rb = null;

      try {
         Properties productDetails = CommonUtil.getProductDetails();
         String defaultLocale = null;
         if (productDetails.containsKey("product.default_locale")) {
            defaultLocale = productDetails.getProperty("product.default_locale");
         } else {
            defaultLocale = CommonUtil.getProductParamValue("DEFAULT_LOCALE");
         }

         Locale locale = defaultLocale != null ? I18NUtil.getLocale(defaultLocale) : Locale.getDefault();
         String[] baseNameList = baseNames.split(",");

         for (String baseName : baseNameList) {
            rb = new ADSResourceBundle(baseName, locale, Locale.US, rb);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return rb;
   }
}
