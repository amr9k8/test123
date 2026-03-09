package com.adventnet.tools.update;

import com.adventnet.tools.update.installer.ConsoleOut;
import com.adventnet.tools.update.installer.DiskSpace;
import com.adventnet.tools.update.installer.InstallProgress;
import com.adventnet.tools.update.installer.InstanceConfig;
import com.adventnet.tools.update.installer.OptionDialogInformer;
import com.adventnet.tools.update.installer.RevertProgress;
import com.adventnet.tools.update.installer.UpdateManager;
import com.adventnet.tools.update.installer.UpdateManagerParser;
import com.adventnet.tools.update.installer.VersionChecker;
import com.adventnet.tools.update.installer.VersionProfile;
import com.zoho.tools.util.CryptoHelper;
import com.zoho.tools.util.OSCheckUtil;
import java.awt.Dimension;
import java.awt.Font;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class UpdateManagerUtil {
   private static Logger out = Logger.getLogger(UpdateManagerUtil.class.getName());
   private static long progressCount = 0L;
   private static long filesCount = 0L;
   private static char[] spinChars = new char[]{'|', '/', '-', '\\'};
   private static int spinCount = 0;
   private static int imgCount = 0;
   private static String helpXmlFilePath = null;
   private static String helpHtmlFilePath = null;
   public static int INSTALL_IN_PROGRESS = 1;
   public static int INSTALL_COMPLETED = 2;
   private static int installState = -1;
   private static int revertState = -1;
   public static final int REVERT_IN_PROGRESS = 1;
   public static final int REVERT_COMPLETED = 2;
   public static final int NORMAL_EXIT = 0;
   public static final int ABNORMAL_EXIT = 1;
   private static int EXIT_STATUS = 1;
   private static String homeDir = ".";
   private static JDialog dialog = null;
   private static Font default_font = null;
   private static Font bold_font = null;
   private static boolean deploymentEnabled = false;
   private static boolean installStatus = false;
   public static final int OK_DETAILS = 400;
   public static final int YES = 402;
   public static final int NO = 403;
   private static String cmdPatchPatch = null;
   private static ArrayList uninstallList = new ArrayList();
   private static boolean supportUninstalltion = true;
   private static XmlData xmlData = null;
   private static boolean keepSubLableText = false;
   private static boolean keepMainLableText = false;
   private static boolean keepFileLableText = false;
   private static int state = 0;
   private static int currentCompletedPercentage = 0;
   private static int lengthyMessageLength = 0;
   public static final String CERT_URL = getUrlBasedOnDomain();
   private static boolean autoCloseOnSuccessfulCompletion = false;
   private static long autoCloseDelayTimeInSeconds = 2L;
   private static Map<String, String> userInformation;
   public static final FilenameFilter PPMFILEFILTER = new FilenameFilter() {
      @Override
      public boolean accept(File dir, String name) {
         return name.endsWith(".ppm");
      }
   };

   public static final String getUrlBasedOnDomain() {
      String domain = UpdateManager.getDomain();
      if (domain == null || domain.trim().isEmpty() || domain.equalsIgnoreCase("manageengine")) {
         return "https://updates.manageengine.com/certificates/latest.crt";
      } else if (domain.equalsIgnoreCase("intelliicu")) {
         return "http://updates.intelliicu.com/certificates/latest.crt";
      } else {
         throw new IllegalArgumentException("The domain " + domain + " specified in update_conf.xml is unknown");
      }
   }

   public static final String getKeyStoreBasedOnDomain() {
      String domain = UpdateManager.getDomain();
      if (domain == null || domain.trim().isEmpty() || domain.equalsIgnoreCase("manageengine")) {
         return "manageengine.keystore";
      } else if (domain.equalsIgnoreCase("intelliicu")) {
         return "delta_agent.keystore";
      } else {
         throw new IllegalArgumentException("The domain " + domain + " specified in update_conf.xml is unknown");
      }
   }

   public static void updateProgress(int percentageCompleted, String fileName, String status) {
      byte byte0 = 35;
      int len = fileName.length();
      if (len > 35) {
         fileName = fileName.substring(0, 35) + "...  ";
      } else {
         for (int i = 0; i < 40 - len; i++) {
            fileName = fileName + " ";
         }
      }

      if (percentageCompleted > 100) {
         percentageCompleted = 100;
      }

      currentCompletedPercentage = percentageCompleted;
      String message = status + "  " + fileName + percentageCompleted + CommonUtil.getString("% Completed");
      if (percentageCompleted < 100) {
         message = message + "     [" + spinChars[spinCount] + "]";
      }

      int messageLength = message.length();
      if (messageLength > lengthyMessageLength) {
         lengthyMessageLength = messageLength;
      } else {
         for (int i = messageLength; i < lengthyMessageLength; i++) {
            message = message + " ";
         }
      }

      ConsoleOut.print("\r" + message);
      spinCount++;
      if (spinCount == 4) {
         spinCount = 0;
      }
   }

   public static int getCurrentCompletedPercentage() {
      return currentCompletedPercentage;
   }

   public static void displayText(String s, long count, String status, boolean GUI, boolean install) {
      progressCount += count;
      double d = (double)progressCount / filesCount;
      int percen = (int)(d * 100.0);
      if (GUI) {
         if (install) {
            updateInstallUIProgress(percen, s, status);
         } else {
            updateRevertUIProgress(percen, s, status);
         }
      } else {
         updateProgress(percen, s, status);
      }
   }

   public static void setProgressCount(long count) {
      progressCount = 0L;
      filesCount = count;
   }

   public static void updateInstallUIProgress(int percentageCompleted, String fileName, String status) {
      updateInstallUIProgress(percentageCompleted, fileName, status, null, 0, null);
   }

   public static void updateInstallUIProgress(int percentageCompleted, String fileName, String status, String subStatus, int fontSize, String fontColor) {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         if (percentageCompleted > 98) {
            percentageCompleted = 98;
         }

         install.setPercenStatus(percentageCompleted);
         currentCompletedPercentage = percentageCompleted;
         if (fileName != null) {
            fileName = "<html>" + fileName + "</html>";
         }

         install.setFileLabelText(fileName);
         if (status != null) {
            install.setMainLabelText(status, fontSize, fontColor);
         }

         if (subStatus != null) {
            install.setSubLabelText(subStatus, fontSize, fontColor);
         }

         install.setPercenLabelText(percentageCompleted + " " + CommonUtil.getString("% Completed"));
      }
   }

   public static void setInstallState(int state) {
      installState = state;
   }

   public static int getInstallState() {
      return installState;
   }

   public static void startInstallAnimation() {
      new Thread(new Runnable() {
         @Override
         public void run() {
            InstallProgress install = InstallProgress.getInstance();

            while (UpdateManagerUtil.installState == UpdateManagerUtil.INSTALL_IN_PROGRESS) {
               if (UpdateManagerUtil.imgCount >= 9) {
                  UpdateManagerUtil.imgCount = 0;
               }

               if (install != null) {
                  install.updateImage("com/adventnet/tools/update/installer/images/install_" + (UpdateManagerUtil.imgCount + 1) + ".png");
               }

               UpdateManagerUtil.imgCount++;

               try {
                  Thread.sleep(200L);
               } catch (InterruptedException var3) {
               }
            }
         }
      }, "InstallAnimationThread").start();
   }

   public static void startInstallCompletionAnimation() {
      InstallProgress install;
      for (install = InstallProgress.getInstance(); imgCount <= 8; imgCount++) {
         install.updateImage("com/adventnet/tools/update/installer/images/install_" + (imgCount + 1) + ".png");

         try {
            Thread.sleep(200L);
         } catch (InterruptedException var4) {
         }

         if (imgCount == 9) {
            break;
         }
      }

      install.setPercenLabelText(100 + " " + CommonUtil.getString("% Completed"));
      install.setPercenStatus(100);

      for (int installCompCount = 0; installCompCount < 7; installCompCount++) {
         install.updateImage("com/adventnet/tools/update/installer/images/install_seal_" + (installCompCount + 1) + ".png");

         try {
            Thread.sleep(200L);
         } catch (InterruptedException var3) {
         }
      }
   }

   public static void startUnInstallCompletionAnimation() {
      RevertProgress revert;
      for (revert = RevertProgress.getInstance(); imgCount <= 7; imgCount++) {
         revert.updateImage("com/adventnet/tools/update/installer/images/uninstall_" + (imgCount + 1) + ".png");

         try {
            Thread.sleep(200L);
         } catch (InterruptedException var4) {
         }

         if (imgCount == 8) {
            break;
         }
      }

      for (int revertCompCount = 0; revertCompCount < 7; revertCompCount++) {
         revert.updateImage("com/adventnet/tools/update/installer/images/uninstall_seal_" + (revertCompCount + 1) + ".png");

         try {
            Thread.sleep(200L);
         } catch (InterruptedException var3) {
         }
      }
   }

   public static void setRevertState(int state) {
      revertState = state;
   }

   public static int getRevertState() {
      return revertState;
   }

   public static void startRevertAnimation() {
      new Thread(new Runnable() {
         @Override
         public void run() {
            RevertProgress revert = RevertProgress.getInstance();

            while (UpdateManagerUtil.revertState == 1) {
               if (UpdateManagerUtil.imgCount >= 8) {
                  UpdateManagerUtil.imgCount = 0;
               }

               if (revert != null) {
                  revert.updateImage("com/adventnet/tools/update/installer/images/uninstall_" + (UpdateManagerUtil.imgCount + 1) + ".png");
               }

               UpdateManagerUtil.imgCount++;

               try {
                  Thread.sleep(200L);
               } catch (InterruptedException var3) {
               }
            }
         }
      }, "UninstallAnimationThread").start();
   }

   public static void updateRevertUIProgress(int percentageCompleted, String fileName, String status) {
      updateRevertUIProgress(percentageCompleted, fileName, status, null, 0, null);
   }

   public static void updateRevertUIProgress(int percentageCompleted, String fileName, String status, String subStatus, int fontSize, String fontColor) {
      RevertProgress revert = RevertProgress.getInstance();
      if (revert != null) {
         if (percentageCompleted > 100) {
            percentageCompleted = 100;
         }

         revert.setPercenStatus(percentageCompleted);
         currentCompletedPercentage = percentageCompleted;
         if (fileName != null) {
            fileName = "<html>" + fileName + "</html>";
         }

         revert.setFileLabelText(fileName);
         if (status != null) {
            revert.setMainLabelText(status, fontSize, fontColor);
         }

         if (subStatus != null) {
            revert.setSubLabelText(subStatus, fontSize, fontColor);
         }

         revert.setPercenLabelText(percentageCompleted + " " + CommonUtil.getString("% Completed"));
      }
   }

   public static void updateTheUI() {
      RevertProgress revert = RevertProgress.getInstance();
      if (revert != null) {
         revert.updateTheVersion();
      }
   }

   public static void updateTheInstallUI() {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         install.updateTheVersion();
      }
   }

   public static void enableTheInstallUIButton() {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         install.enableTheButton();
      }
   }

   public static void setDefaultCursor() {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         install.setDefaultCursor();
      }
   }

   public static void enableLogButton() {
      if (UpdateManager.isGUI()) {
         InstallProgress install = InstallProgress.getInstance();
         if (install != null) {
            install.enableLogButton();
         }
      }
   }

   public static void disableLogButton() {
      if (UpdateManager.isGUI()) {
         InstallProgress install = InstallProgress.getInstance();
         if (install != null) {
            install.disableLogButton();
         }
      }
   }

   public static void updateTheSizeInInstallUI(long size) {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         String patchSize = getSizeString(size);
         install.setPPMSize(patchSize);
      }
   }

   public static void backingUIProgress(String contextName, String fileName) {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         if (contextName.equals("NoContext")) {
            contextName = "";
         } else {
            contextName = contextName + " " + CommonUtil.getString("context");
         }

         install.setMainLabelText(CommonUtil.getString("Backing up") + " " + contextName);
         if (fileName.length() > 55) {
            fileName = fileName.substring(0, 55) + "...";
         }

         install.setFileLabelText(fileName);
      }
   }

   public static void backingProgress(String contextName, String fileName) {
      if (contextName.equals("NoContext")) {
         contextName = "";
      } else {
         contextName = contextName + " " + CommonUtil.getString("context");
      }

      fileName = contextName + fileName;
      int len = fileName.length();
      if (len > 35) {
         fileName = fileName.substring(0, 35) + "...  ";
      } else {
         for (int i = 0; i < 40 - len; i++) {
            fileName = fileName + " ";
         }
      }

      String message = CommonUtil.getString("Backing up") + " " + fileName + "      [" + spinChars[spinCount] + "]";
      int messageLength = message.length();
      if (messageLength > lengthyMessageLength) {
         lengthyMessageLength = messageLength;
      } else {
         for (int i = messageLength; i < lengthyMessageLength; i++) {
            message = message + " ";
         }
      }

      ConsoleOut.print("\r" + message);
      spinCount++;
      if (spinCount == 4) {
         spinCount = 0;
      }
   }

   public static void showErrorMessage(String mesg, boolean keepMessageAlive) {
      if (keepMessageAlive) {
         keepMainLableText = keepMessageAlive;
      }

      setErrorMessage(mesg);
   }

   public static void setErrorMessage(String mesg) {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         install.mainLabel.setFont(getFont());
         install.setMainLabelText(mesg);
         install.failure();
      }
   }

   public static void setRevertCorruptMainLabelMessage(String mesg, String subMessage) {
      RevertProgress revert = RevertProgress.getInstance();
      if (revert != null) {
         revert.updateImage("com/adventnet/tools/update/installer/images/uninstall_pc.png");
         revert.mainLabel.setFont(getFont());
         revert.setMainLabelText(mesg);
         revert.setFileLabelText(subMessage);
         revert.setDefaultCursor();
      }
   }

   public static void setInstallCompletedMessage(String mesg, String subMessage) {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         install.mainLabel.setFont(getFont());
         install.setMainLabelText(mesg);
         install.setFileLabelText(subMessage);
      }
   }

   public static void setInstallMainLabelMessage(String mesg, String subMessage) {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         install.setMainLabelText(mesg);
         install.setFileLabelText(subMessage);
      }
   }

   public static void setInstallCorruptMainLabelMessage(String mesg, String subMessage) {
      InstallProgress install = InstallProgress.getInstance();
      if (install != null) {
         while (true) {
            if (imgCount <= 8) {
               install.updateImage("com/adventnet/tools/update/installer/images/install_" + (imgCount + 1) + ".png");

               try {
                  Thread.sleep(200L);
               } catch (InterruptedException var4) {
               }

               if (imgCount != 9) {
                  imgCount++;
                  continue;
               }
            }

            install.updateImage("com/adventnet/tools/update/installer/images/install_1.png");
            install.setMainLabelText(mesg);
            install.mainLabel.setFont(getFont());
            install.setFileLabelText(subMessage);
            break;
         }
      }
   }

   public static void setRevertCompletedMessage(String mesg, String subMessage) {
      RevertProgress revert = RevertProgress.getInstance();
      if (revert != null) {
         revert.mainLabel.setFont(getFont());
         revert.setMainLabelText(mesg);
         revert.setFileLabelText(subMessage);
      }
   }

   public static void setRevertMainLabelMessage(String mesg, String subMessage) {
      RevertProgress revert = RevertProgress.getInstance();
      if (revert != null) {
         revert.setMainLabelText(mesg);
         revert.setFileLabelText(subMessage);
      }
   }

   public static String getHelpHtmlFilePath() {
      return helpHtmlFilePath;
   }

   public static String getHelpXmlFilePath() {
      return helpXmlFilePath;
   }

   public static void setHelpHtmlFilePath(String help) {
      helpHtmlFilePath = CommonUtil.convertfilenameToOsFilename(help);
   }

   public static void setHelpXmlFilePath(String xml) {
      helpXmlFilePath = CommonUtil.convertfilenameToOsFilename(xml);
   }

   public static void startFailureCompletion() {
      InstallProgress install = InstallProgress.getInstance();
      install.mainLabel.setFont(getFont());
      install.installProgressBar.setVisible(false);
      install.setPercenLabelText(" ");
      install.setFileLabelText(CommonUtil.getString("Uninstalling"));

      while (imgCount <= 8) {
         install.updateImage("com/adventnet/tools/update/installer/images/install_" + (imgCount + 1) + ".png");

         try {
            Thread.sleep(200L);
         } catch (InterruptedException var2) {
         }

         if (imgCount == 9) {
            break;
         }

         imgCount++;
      }
   }

   public static void startInstallFailureAnimation() {
      new Thread(new Runnable() {
         @Override
         public void run() {
            InstallProgress install = InstallProgress.getInstance();

            while (UpdateManagerUtil.installState == UpdateManagerUtil.INSTALL_IN_PROGRESS) {
               if (UpdateManagerUtil.imgCount >= 8) {
                  UpdateManagerUtil.imgCount = 0;
               }

               if (install != null) {
                  install.updateImage("com/adventnet/tools/update/installer/images/uninstall_" + (UpdateManagerUtil.imgCount + 1) + ".png");
               }

               UpdateManagerUtil.imgCount++;

               try {
                  Thread.sleep(200L);
               } catch (InterruptedException var3) {
               }
            }
         }
      }, "InstallFailureAnimationThread").start();
   }

   public static void startInstallFailureAnimationCompletion() {
      InstallProgress install;
      for (install = InstallProgress.getInstance(); imgCount <= 7; imgCount++) {
         install.updateImage("com/adventnet/tools/update/installer/images/uninstall_" + (imgCount + 1) + ".png");

         try {
            Thread.sleep(200L);
         } catch (InterruptedException var2) {
         }

         if (imgCount == 8) {
            break;
         }
      }

      install.updateImage("com/adventnet/tools/update/installer/images/uninstall_1.png");
      install.setFileLabelText(CommonUtil.getString("Uninstallation completed"));
      keepFileLableText = true;
   }

   public static void updateFailureProgress(String fileName, String status) {
      byte byte0 = 35;
      int len = fileName.length();
      if (len > 35) {
         fileName = fileName.substring(0, 35) + "...  ";
      } else {
         for (int i = 0; i < 40 - len; i++) {
            fileName = fileName + " ";
         }
      }

      String message = status + "  " + fileName + "[" + spinChars[spinCount] + "]";
      int messageLength = message.length();
      if (messageLength > lengthyMessageLength) {
         lengthyMessageLength = messageLength;
      } else {
         for (int i = messageLength; i < lengthyMessageLength; i++) {
            message = message + " ";
         }
      }

      ConsoleOut.print("\r" + message);
      spinCount++;
      if (spinCount == 4) {
         spinCount = 0;
      }
   }

   public static void updateTheFailureInCMD() {
      ConsoleOut.println("\n" + CommonUtil.getString("Uninstallation Completed"));
   }

   public static String getSizeString(long size) {
      DecimalFormat sizeFormatter = new DecimalFormat("#0.00");
      String sizeString = null;
      if (size < 1024L) {
         sizeString = String.valueOf(String.valueOf(sizeFormatter.format(size))).concat(" bytes");
      } else if (size < 1048576L) {
         sizeString = String.valueOf(String.valueOf(sizeFormatter.format(size / 1024.0))).concat(" KB");
      } else if (size < 1073741824L) {
         sizeString = String.valueOf(String.valueOf(sizeFormatter.format(size / 1048576.0))).concat(" MB");
      } else if (size < 1099511627776L) {
         sizeString = String.valueOf(String.valueOf(sizeFormatter.format(size / 1.0737418E9F))).concat(" GB");
      } else {
         sizeString = String.valueOf(String.valueOf(sizeFormatter.format(size / 1.0995116E12F))).concat(" TB");
      }

      return sizeString;
   }

   public static void setExitStatus(int status) {
      EXIT_STATUS = status;
   }

   public static int getExitStatus() {
      return EXIT_STATUS;
   }

   public static void setHomeDirectory(String dir) {
      homeDir = dir;
   }

   public static String getHomeDirectory() {
      return homeDir;
   }

   public static void setParent(JDialog dia) {
      dialog = dia;
   }

   public static JDialog getParent() {
      return dialog;
   }

   public static void setFont(Font font) {
      default_font = font;
   }

   public static void setBoldFont(Font font) {
      bold_font = font;
   }

   public static Font getFont() {
      if (default_font == null) {
         default_font = new Font("Dialog", 0, 12);
         return default_font;
      } else {
         return default_font;
      }
   }

   public static Font getBoldFont() {
      if (bold_font == null) {
         bold_font = new Font("Dialog", 1, 12);
         return bold_font;
      } else {
         return bold_font;
      }
   }

   public static void enableDeploymentTool(boolean bool) {
      deploymentEnabled = bool;
   }

   public static boolean isDeploymentToolEnabled() {
      return deploymentEnabled;
   }

   public static ArrayList getTheListToUninstall() {
      return uninstallList;
   }

   public static void setTheListToUninstall(ArrayList list) {
      uninstallList = list;
   }

   public static ArrayList getTheListToUninstall(String selected, int index, boolean bool, JFrame frame, boolean GUI, boolean semiCMD) {
      ArrayList list = new ArrayList();
      String dirToUnzip = getHomeDirectory();
      String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile vProfile = VersionProfile.getInstance();
      vProfile.readDocument(specsFile, false, false);
      String ver = null;
      if (bool) {
         ver = selected.substring(0, selected.indexOf(" "));
      } else {
         ver = selected;
      }

      String[] pVersion = vProfile.getAllVersions();
      String[] newVersion = reverseOrder(pVersion);
      String patchVersion = newVersion[index];
      String type = vProfile.getTheAdditionalDetail(patchVersion, "Type");
      if (type == null) {
         type = "SP";
      }

      if (type.equals("FP")) {
         list.add(patchVersion);
      } else {
         String[] spVersions = vProfile.getTheVersions();
         int len = spVersions.length;

         for (int i = len; i > 0; i--) {
            String vers = spVersions[i - 1];
            list.add(vers);
            if (vers.equals(patchVersion)) {
               break;
            }
         }
      }

      if (type.equals("SP")) {
         boolean state = checkForCompatibility(ver, list, false, null, semiCMD, GUI);
         if (!state) {
            return null;
         } else {
            setTheListToUninstall(list);
            return list;
         }
      } else {
         check(patchVersion, list, GUI, semiCMD);
         setTheListToUninstall(list);
         return list;
      }
   }

   private static boolean check(String selVer, ArrayList list, boolean GUI, boolean semiCMD) {
      boolean compStatus = false;
      return checkForFPCompatibility(selVer, list, false, null, semiCMD, GUI);
   }

   private static String[] reverseOrder(String[] strArray) {
      String[] pVersion = strArray;
      int len = strArray.length;
      String[] newVersion = new String[len];
      int j = 0;

      for (int i = len; i > 0; i--) {
         newVersion[j] = pVersion[i - 1];
         j++;
      }

      return newVersion;
   }

   public static boolean checkForCompatibility(String version, ArrayList list, boolean bool, JFrame frame, boolean semiCMD, boolean GUI) {
      String dirToUnzip = getHomeDirectory();
      String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile vProfile = VersionProfile.getInstance();
      vProfile.readDocument(specsFile, false, false);
      String ver = null;
      if (bool) {
         ver = version.substring(0, version.indexOf(" "));
      } else {
         ver = version;
      }

      String[] pVersion = vProfile.getTheFPVersions();
      if (pVersion == null) {
         return true;
      } else {
         for (String fpVer : pVersion) {
            FeatureVersionComp fvc = vProfile.getVersionCompatibility(fpVer);
            if (fvc != null) {
               String patchOption = fvc.getCompPatchOption();
               String patchVersion = fvc.getCompPatchVersion();
               if (patchOption != null && patchVersion != null) {
                  String[] trunVersionArray = getTruncatedArray(list);
                  VersionChecker vChecker = new VersionChecker();
                  int opt = CommonUtil.parseOption(patchOption);
                  boolean status = vChecker.checkVersionCompatible(patchVersion, trunVersionArray, opt);
                  if (status) {
                     String message = CommonUtil.getString("The ServicePack version is dependent on the installed FeaturePack.");
                     String detailMessage = CommonUtil.getString("The FeaturePack: ")
                        + fpVer
                        + " "
                        + CommonUtil.getString("is dependent on the selected ServicePack: ")
                        + ver
                        + "\n"
                        + CommonUtil.getString("Uninstall the FeaturePack and proceed");
                     displayError(message, frame, GUI, detailMessage, semiCMD);
                     return false;
                  }
               }
            }
         }

         return true;
      }
   }

   public static boolean checkForFPCompatibility(String version, ArrayList list, boolean bool, JFrame frame, boolean semiCMD, boolean GUI) {
      String dirToUnzip = getHomeDirectory();
      String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile vProfile = VersionProfile.getInstance();
      vProfile.readDocument(specsFile, false, false);
      String ver = version;
      String[] pVersion = vProfile.getTheFPVersions();
      if (pVersion == null) {
         return true;
      } else {
         for (String fpVer : pVersion) {
            FeatureVersionComp fvc = vProfile.getVersionCompatibility(fpVer);
            if (fvc != null) {
               boolean check = featureCompatibility(ver, fvc, bool, frame, semiCMD);
               if (!check) {
                  list.add(fpVer);
               }
            }
         }

         return true;
      }
   }

   private static boolean featureCompatibility(String fpVersion, FeatureVersionComp fvc, boolean bool, JFrame frame, boolean semiCMD) {
      String[] versions = fvc.getVersions();
      int len = versions.length;
      if (len == 0) {
         return true;
      } else {
         for (int i = 0; i < len; i += 3) {
            String featureName = versions[i];
            String option = versions[i + 1];
            String versionName = versions[i + 2];
            int index = fpVersion.indexOf(featureName);
            if (index != -1) {
               ArrayList verList = new ArrayList();
               verList.add(fpVersion);
               String[] trunVersionArray = getTruncatedArray(verList);
               VersionChecker vChecker = new VersionChecker();
               int opt = CommonUtil.parseOption(option);
               boolean status = vChecker.checkVersionCompatible(versionName, trunVersionArray, opt);
               if (status) {
                  return false;
               }
            }
         }

         return true;
      }
   }

   private static String[] getTruncatedArray(ArrayList list) {
      String[] trunVersionArray = new String[0];
      int size = list.size();

      for (int i = 0; i < size; i++) {
         String installedVersion = (String)list.get(i);
         String patch = installedVersion.substring(installedVersion.lastIndexOf("-") + 1);
         int leng = trunVersionArray.length;
         String[] tmp = new String[leng + 1];
         System.arraycopy(trunVersionArray, 0, tmp, 0, leng);
         tmp[leng] = patch;
         trunVersionArray = tmp;
      }

      return trunVersionArray;
   }

   private static void showErrorDialog(final String message, final JFrame frame, final String details) {
      Runnable r = new Runnable() {
         @Override
         public void run() {
            OptionDialogInformer odi = new OptionDialogInformer();
            odi.showOptionDialog(frame, "Error", 0, 1, message, details, CommonUtil.getResourceBundle());
            OptionDialogInformer var2 = null;
         }
      };
      SwingUtilities.invokeLater(r);
   }

   public static void showDialog(final String message, final JFrame frame, final String details) {
      Runnable r = new Runnable() {
         @Override
         public void run() {
            OptionDialogInformer odi = new OptionDialogInformer();
            odi.showOptionDialog(frame, "Information", 0, 2, message, details, CommonUtil.getResourceBundle());
            OptionDialogInformer var2 = null;
         }
      };
      SwingUtilities.invokeLater(r);
   }

   private static int displayError(String message, JFrame frame, boolean GUI, String detailMessage, boolean semiCMD) {
      if (GUI) {
         showErrorDialog(CommonUtil.getString(message), frame, detailMessage);
         return 402;
      } else {
         return displayCMDError(message, detailMessage, 400, semiCMD);
      }
   }

   private static int displayCMDError(String message, String details, int option, boolean semiCMD) {
      int selectedOption = -1;
      PrintStream tempLogger = System.out;
      StringBuffer strBuf = new StringBuffer();
      if (option == 400 && !semiCMD) {
         if (!nullCheck(details)) {
            strBuf.append("\n [o]k \n [d]etails\n");
         } else {
            strBuf.append("\n [o]k \n ");
         }
      }

      ConsoleOut.println(message + strBuf.toString());
      if (!semiCMD) {
         InputStream ips = System.in;
         System.setIn(ips);

         while ((selectedOption = getFromUser(details, option)) == -1) {
         }

         System.setIn(ips);
      }

      return selectedOption;
   }

   private static boolean nullCheck(String value) {
      return value == null || value.equalsIgnoreCase("null") || value.trim().equals("");
   }

   private static int getFromUser(String details, int option) {
      String opt = null;
      int selectedOption = -1;
      BufferedReader bufred = new BufferedReader(new InputStreamReader(System.in));

      try {
         opt = bufred.readLine().trim();
         if (!nullCheck(opt)) {
            if (option == 400) {
               if (opt.equalsIgnoreCase(CommonUtil.getString("o")) || opt.equalsIgnoreCase(CommonUtil.getString("ok"))) {
                  selectedOption = 402;
               } else if ((opt.equalsIgnoreCase(CommonUtil.getString("d")) || opt.equalsIgnoreCase(CommonUtil.getString("details"))) && !nullCheck(details)) {
                  selectedOption = -1;
                  ConsoleOut.println("\n" + details);
               }
            }
         } else {
            selectedOption = -1;
         }
      } catch (Exception var6) {
         selectedOption = -1;
      }

      return selectedOption;
   }

   public static String getDisplayVersionName(String name) {
      String dirToUnzip = getHomeDirectory();
      String specsPath = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      File specFile = new File(specsPath);
      if (!specFile.exists()) {
         return name;
      } else {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String displayName = vProfile.getTheAdditionalDetail(name, "DisplayName");
         if (displayName == null || displayName.trim().equals("")) {
            displayName = name;
         }

         return displayName;
      }
   }

   public static String getOriginalVersion(String displayName) {
      String installDir = getHomeDirectory();
      String specsPath = installDir + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile vProfile = VersionProfile.getInstance();
      vProfile.readDocument(specsPath, false, false);
      String spVersion = null;
      String[] vect = vProfile.getAllVersions();
      if (vect == null) {
         return null;
      } else {
         for (String oriversion : vect) {
            String dName = vProfile.getTheAdditionalDetail(oriversion, "DisplayName");
            if (dName == null || dName.trim().equals("")) {
               dName = oriversion;
            }

            if (dName.equals(displayName)) {
               spVersion = oriversion;
               break;
            }
         }

         return spVersion;
      }
   }

   public static void setCMDPatchPath(String path) {
      cmdPatchPatch = path;
   }

   public static String getCMDPatchPath() {
      return cmdPatchPatch;
   }

   public static void setTaskStatus(boolean status) {
      installStatus = status;
   }

   public static boolean getTaskStatus() {
      return installStatus;
   }

   @Deprecated
   public static void setExecutablePermission(String file) throws Exception {
      Runtime runcmd = Runtime.getRuntime();
      Process pr = runcmd.exec("/bin/chmod 777 " + file);
   }

   public static String getTheAvailableBrowser() {
      String[] browsers = new String[]{"netscape", "mozilla", "firefox", "mozilla-firefox", "opera", "konqueror", "epiphany"};
      String browser = null;

      for (int count = 0; count < browsers.length; count++) {
         try {
            if (Runtime.getRuntime().exec(new String[]{"which", browsers[count]}).waitFor() == 0) {
               browser = browsers[count];
            }

            if (browser != null) {
               return browser;
            }
         } catch (Exception var4) {
         }
      }

      return null;
   }

   public static void setAllowUninstalltion(boolean uninstall) {
      supportUninstalltion = uninstall;
   }

   public static boolean getAllowUninstalltion() {
      return supportUninstalltion;
   }

   public static void displayReadMe(String fileUrl, int invocationType, String pathToAppend) {
      if (invocationType == 2) {
         CommonUtil.displayURL(getHomeDirectory() + File.separator + pathToAppend + File.separator + fileUrl, invocationType);
      } else {
         CommonUtil.displayURL(fileUrl);
      }
   }

   public static String longdateToString(long ld, String fmt) {
      long ldate = ld;
      String dateFormat = null;

      try {
         SimpleDateFormat formatter = new SimpleDateFormat(fmt);
         Date theCreatedDate = new Date(ldate);
         dateFormat = formatter.format(theCreatedDate);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return dateFormat;
   }

   public static String getNewText(String text, int fontSize, String fontColor) {
      return fontSize <= 0 && fontColor == null ? text : "<html><font " + getFontAtr(fontSize, fontColor) + ">" + text + "</font></html>";
   }

   public static String getFontAtr(int fontSize, String fontColor) {
      if (fontColor == null) {
         fontColor = "black";
      }

      return "size='" + fontSize + "' color='" + fontColor + "'";
   }

   public static int getNewWidth(int width) {
      return width > 700 ? 700 : width;
   }

   public static int getTextWidth(int fontSize, int subLabelLength, int mainLabelLength) {
      int textWidth = (subLabelLength + mainLabelLength) * 20 * fontSize;
      return textWidth > 425 ? 425 + textWidth / 425 + 20 : 425;
   }

   public static void resizeThirdPanel(int width, int height) {
      if (UpdateManager.isGUI() && (width > getParent().getWidth() || height > getParent().getHeight())) {
         getParent().setSize(new Dimension(getNewWidth(width), getNewWidth(height)));
         getParent().validate();
      }
   }

   public static void clearInstallStatus() {
      if (UpdateManager.isGUI()) {
         InstallProgress.getInstance().setMainLabelText("");
      }
   }

   public static void clearInstallSubStatus() {
      if (UpdateManager.isGUI()) {
         InstallProgress.getInstance().setSubLabelText("");
      }
   }

   public static void clearRevertStatus() {
      if (UpdateManager.isGUI()) {
         RevertProgress.getInstance().setMainLabelText("");
      }
   }

   public static void clearRevertSubStatus() {
      if (UpdateManager.isGUI()) {
         RevertProgress.getInstance().setSubLabelText("", 0, null);
      }
   }

   public static void clearInstallProgress(boolean forceClean) {
      if (UpdateManager.isGUI()) {
         if (!keepMainLableText || forceClean) {
            InstallProgress.getInstance().setMainLabelText("");
         }

         if (!keepSubLableText || forceClean) {
            InstallProgress.getInstance().setSubLabelText("");
         }

         if (!keepFileLableText || forceClean) {
            InstallProgress.getInstance().setFileLabelText("");
         }

         if (getParent().getWidth() > 425 || getParent().getHeight() > 425) {
            getParent().setSize(425, 425);
            getParent().validate();
         }
      }
   }

   public static void clearRevertProgress(boolean forceClean) {
      if (UpdateManager.isGUI()) {
         if (!keepMainLableText || forceClean) {
            RevertProgress.getInstance().setMainLabelText("");
         }

         if (!keepSubLableText || forceClean) {
            RevertProgress.getInstance().setSubLabelText("", 0, null);
         }

         if (!keepFileLableText || forceClean) {
            RevertProgress.getInstance().setFileLabelText("");
         }

         if (getParent().getWidth() > 425 || getParent().getHeight() > 425) {
            getParent().setSize(425, 425);
            getParent().validate();
         }
      }
   }

   public static void setXmlData(XmlData xml) {
      xmlData = xml;
   }

   public static XmlData getXmlData() {
      return xmlData;
   }

   public static void setSubLabelText(String message, int fontSize, String fontColor, boolean keepMessagetAlive) {
      if (UpdateManager.isGUI()) {
         if (keepMessagetAlive) {
            keepSubLableText = keepMessagetAlive;
         }

         if (state == 16) {
            InstallProgress.getInstance().setSubLabelText(message, fontSize, fontColor);
         } else if (state == 17) {
            RevertProgress.getInstance().setSubLabelText(message, fontSize, fontColor);
         }
      }
   }

   public static void setMainLabelText(String message, int fontSize, String fontColor, boolean keepMessagetAlive) {
      if (UpdateManager.isGUI()) {
         if (keepMessagetAlive) {
            keepMainLableText = keepMessagetAlive;
         }

         if (state == 16) {
            InstallProgress.getInstance().setMainLabelText(message, fontSize, fontColor);
         } else if (state == 17) {
            RevertProgress.getInstance().setMainLabelText(message, fontSize, fontColor);
         }
      }
   }

   public static void setState(int ustate) {
      state = ustate;
   }

   public static int getState() {
      return state;
   }

   public static void loadUIManager() {
      String os = getOS();

      try {
         if (os != null && UpdateManager.getUpdateConfProperty(os + "_uimanager") != null) {
            UIManager.setLookAndFeel(UpdateManager.getUpdateConfProperty(os + "_uimanager"));
         } else if (UpdateManager.getUpdateConfProperty("uimanager") != null) {
            UIManager.setLookAndFeel(UpdateManager.getUpdateConfProperty("uimanager"));
         }
      } catch (Exception var2) {
         out.log(Level.SEVERE, CommonUtil.getString("Error while loading UI Manager"), (Throwable)var2);
      }
   }

   public static String getOS() {
      if (System.getProperty("os.name").toLowerCase().contains("windows")) {
         return "windows";
      } else {
         return System.getProperty("os.name").toLowerCase().contains("linux") ? "linux" : null;
      }
   }

   public static boolean isDiskSpaceAvailable(String patchFilePath, String logsDir, String productHome) throws Exception {
      long unCompressedSize = getSizeCount(patchFilePath, productHome + File.separator + logsDir, productHome) * 3L;
      long patchSize = new File(patchFilePath).length();
      unCompressedSize += patchSize * 2L;
      DiskSpace space = DiskSpace.getInstance();
      long freeSpace = space.getFreeSpace(productHome);
      return unCompressedSize <= freeSpace;
   }

   private static void extractInf(String patchFilePath, String logsDir) throws Exception {
      InputStream xmlUnzipper = null;
      FileOutputStream xmlFile = null;
      ZipFile zipFile = null;

      try {
         zipFile = new ZipFile(patchFilePath);
         ZipEntry zEntry = zipFile.getEntry("inf.xml");
         String temp = logsDir + File.separator + "inf.xml";
         xmlUnzipper = zipFile.getInputStream(zEntry);
         CommonUtil.createAllSubDirectories(temp);
         xmlFile = new FileOutputStream(temp);
         byte[] dataRead = new byte[10240];
         int length = 0;

         while (length != -1) {
            length = xmlUnzipper.read(dataRead);
            if (length == -1) {
               break;
            }

            xmlFile.write(dataRead, 0, length);
         }
      } finally {
         if (xmlUnzipper != null) {
            xmlUnzipper.close();
         }

         if (xmlFile != null) {
            xmlFile.flush();
            xmlFile.close();
         }

         if (zipFile != null) {
            zipFile.close();
         }
      }
   }

   private static long getSizeCount(String patchFilePath, String logsDir, String productHome) throws Exception {
      ZipFile zipFile = null;

      long var31;
      try {
         long sizeCount = 0L;
         extractInf(patchFilePath, logsDir);
         File tempFile = new File(patchFilePath);
         zipFile = new ZipFile(tempFile);
         new ZipEntry("sdfa.sdf");
         XmlParser xmlParser = new XmlParser(logsDir + File.separator + "inf.xml");
         Hashtable hash = xmlParser.getXmlData().getContextTable();
         ArrayList selectedContext = new ArrayList();
         selectedContext.add(getContext(productHome + File.separator + "conf" + File.separator + "update_conf.xml"));

         for (int i = 0; i < selectedContext.size(); i++) {
            String selContext = (String)selectedContext.get(i);
            UpdateData updateData = (UpdateData)hash.get(selContext);
            Vector fileGrpVector = updateData.getContextVector();
            int size = fileGrpVector.size();
            ArrayList zipGrpVector = updateData.getZipFileGroup();
            int s = zipGrpVector.size();

            for (int j = 0; j < size; j++) {
               FileGroup filgrp = (FileGroup)fileGrpVector.elementAt(j);
               Vector fgFileNames = filgrp.getFileNameVector();
               Vector jarFileNames = filgrp.getJarNameVector();
               if (jarFileNames.size() == 0) {
                  for (int q = 0; q < fgFileNames.size(); q++) {
                     String jfileName = (String)fgFileNames.elementAt(q);
                     ZipEntry var29 = zipFile.getEntry(jfileName);
                     if (!var29.isDirectory()) {
                        sizeCount += var29.getSize();
                     }
                  }
               } else {
                  for (int a = 0; a < jarFileNames.size(); a++) {
                     int fileCount = 1;

                     for (int x = 0; x < fileCount; x++) {
                        String fgFileName = (String)fgFileNames.elementAt(x);
                        ZipEntry zipFileEntry = zipFile.getEntry(fgFileName);
                        sizeCount += zipFileEntry.getSize();
                     }
                  }
               }
            }

            for (int y = 0; y < s; y++) {
               ZipFileGroup zipfgFileNames = (ZipFileGroup)zipGrpVector.get(y);
               ArrayList zipFileNames = zipfgFileNames.getFilesList();

               for (int z = 0; z < zipFileNames.size(); z++) {
                  String zfileName = (String)zipFileNames.get(z);
                  ZipEntry var30 = zipFile.getEntry(zfileName);
                  if (!var30.isDirectory()) {
                     sizeCount += var30.getSize();
                  }
               }
            }
         }

         var31 = sizeCount;
      } finally {
         if (zipFile != null) {
            zipFile.close();
         }
      }

      return var31;
   }

   private static String getContext(String updateConfPath) {
      UpdateManagerParser parser = new UpdateManagerParser(updateConfPath);
      return parser.getGeneralProps().getProperty("SubProductName");
   }

   public static void setAutoCloseOnSuccessfulCompletion(boolean autoClose) {
      autoCloseOnSuccessfulCompletion = autoClose;
   }

   public static boolean autoCloseOnSuccessfulCompletion() {
      return autoCloseOnSuccessfulCompletion;
   }

   public static void setAutoCloseDelayTimeInSeconds(long autoCloseDelayTimeInSeconds) {
      UpdateManagerUtil.autoCloseDelayTimeInSeconds = autoCloseDelayTimeInSeconds;
   }

   public static long getAutoCloseDelayTimeInSeconds() {
      return autoCloseDelayTimeInSeconds;
   }

   public static void audit(String message) throws IOException {
      File auditDirPath = new File(getHomeDirectory() + File.separator + "logs" + File.separator + "audit");
      if (!auditDirPath.exists()) {
         out.log(Level.INFO, "Creating audit directory :: {0} :: {1}", new Object[]{auditDirPath, auditDirPath.mkdirs()});
      }

      File auditFile = new File(auditDirPath + File.separator + "um_audit.log");
      if (!auditFile.exists()) {
         out.log(Level.INFO, "Creating new audit file :: {0} :: {1}", new Object[]{auditFile, auditFile.createNewFile()});
      }

      try (BufferedWriter writer = new BufferedWriter(new FileWriter(auditFile, true))) {
         writer.write("[" + new Date() + "] [" + getUserInformation().get("USERNAME") + "] " + message + "\n");
      }
   }

   public static Map<String, String> getUserInformation() {
      if (userInformation != null) {
         return userInformation;
      } else {
         userInformation = new HashMap<>();
         Process userNameProc = null;

         Map domainName;
         try {
            userInformation.put("MACHINE NAME", InetAddress.getLocalHost().getHostName());
            String domainNamex = null;
            Map<String, String> userInfoMap = System.getenv();
            String userName;
            if (OSCheckUtil.isWindowsPlatform()) {
               userName = userInfoMap.get("USERNAME");
               domainNamex = userInfoMap.get("USERDOMAIN");
            } else {
               userNameProc = executeCommand("id", "-u", "-n");

               try (BufferedReader userNameReader = new BufferedReader(new InputStreamReader(userNameProc.getInputStream()))) {
                  userName = userNameReader.readLine();
               }

               userNameProc.waitFor();
            }

            if (userName != null) {
               userInformation.put("USERNAME", userName);
            }

            if (domainNamex != null) {
               userInformation.put("USERDOMAIN", domainNamex);
            }

            return userInformation;
         } catch (Exception var25) {
            out.info("Exception occurred while getting user information so returning empty map");
            domainName = Collections.emptyMap();
         } finally {
            if (userNameProc != null) {
               userNameProc.destroy();
            }
         }

         return domainName;
      }
   }

   private static Process executeCommand(String... commands) throws Exception {
      return new ProcessBuilder(commands).start();
   }

   public static XmlData getXmlData(Path infXmlPath) {
      if (Files.exists(infXmlPath)) {
         XmlParser xmlParser = new XmlParser(infXmlPath.toString());
         return xmlParser.getXmlData();
      } else {
         return new XmlData();
      }
   }

   public static XmlData getInfXmlData(String patchFilePath) {
      try (ZipFile patchZipFile = new ZipFile(patchFilePath)) {
         ZipEntry infEntry = patchZipFile.getEntry("inf.xml");

         XmlData var7;
         try (InputStream is = patchZipFile.getInputStream(infEntry)) {
            XmlParser parser = new XmlParser(is);
            var7 = parser.getXmlData();
         }

         return var7;
      } catch (IOException var36) {
         throw new IllegalArgumentException(var36);
      }
   }

   public static InstanceConfig getInstanceConfig(String instanceConfigPath) throws Exception {
      InstanceConfig instanceConfig;
      if (!new File(instanceConfigPath).exists()) {
         instanceConfig = InstanceConfig.getNewInstance();
         InstanceConfig.write(instanceConfigPath, instanceConfig);
         out.log(Level.INFO, "Generated new installation configuration");
      } else {
         instanceConfig = InstanceConfig.read(instanceConfigPath);
      }

      CryptoHelper.initialize(instanceConfig.getEncryptionKey());
      return instanceConfig;
   }

   public static boolean isContainerOfPatches(String patchFilePath) throws IOException {
      boolean var3;
      try (ZipFile ppmZipFile = new ZipFile(new File(patchFilePath))) {
         var3 = ppmZipFile.getEntry("patches.props") != null;
      }

      return var3;
   }

   public static Properties getReadmeProps(XmlData infXmlData) {
      Properties readmeProps = new Properties();

      try {
         String homeDir = getHomeDirectory();
         Path readMeVersionFile = Paths.get(homeDir, "Patch", infXmlData.getPatchVersion(), "readMeVersion.props");
         if (Files.exists(readMeVersionFile)) {
            try (FileInputStream fis = new FileInputStream(readMeVersionFile.toFile())) {
               readmeProps.load(fis);
            }
         }
      } catch (Exception var17) {
         out.log(Level.WARNING, "Some exception occurred while reading readme props file", (Throwable)var17);
      }

      if (readmeProps.isEmpty()) {
         readmeProps.setProperty("productVersion", UpdateManager.getReadmeVersion() != null ? UpdateManager.getReadmeVersion() : "");
         readmeProps.setProperty("language", UpdateManager.getReadmeVersion() != null ? UpdateManager.getReadmeLanguage() : "");
         readmeProps.setProperty("edition", UpdateManager.getReadmeVersion() != null ? UpdateManager.getReadmeEdition() : "");
      }

      return readmeProps;
   }

   public static void createReadMeProps(Path readMePropFile, String productVersion, String language, String edition, boolean recreateFile) {
      try {
         if (recreateFile) {
            out.log(Level.INFO, "Deleting the readmeProps file if exists as file recreation is set to true :: {0}", readMePropFile.toFile().delete());
         }

         if (!Files.exists(readMePropFile)) {
            out.log(Level.INFO, "Creating new readme.props directories if not present :: {0}", readMePropFile.getParent().toFile().mkdirs());

            try (FileOutputStream fos = new FileOutputStream(readMePropFile.toFile())) {
               Properties versionProp = new Properties();
               versionProp.put("productVersion", productVersion != null ? productVersion : "");
               versionProp.put("language", language != null ? language : "");
               versionProp.put("edition", edition != null ? edition : "");
               versionProp.store(fos, "ProductVersion");
            }
         }
      } catch (Exception var18) {
         out.log(Level.WARNING, "Some exception occurred while writing readme props file", (Throwable)var18);
      }
   }

   public static void haltOnInstallFailure() {
      if (Boolean.parseBoolean(System.getProperty("create.ppmerr.on.install.failure", "false"))) {
         try {
            String message = "Some exception occurred during previous patch installation / uninstallation. Please contact support team.";
            Path ppmErrFilePath = Paths.get(getHomeDirectory(), "Patch", "ppm.err");
            if (!Files.exists(ppmErrFilePath)) {
               try (FileOutputStream fos = new FileOutputStream(ppmErrFilePath.toFile(), true)) {
                  fos.write(message.getBytes());
               }
            }
         } catch (Exception var15) {
            out.log(Level.SEVERE, "Error Occurred while writing ppm.err file.", (Throwable)var15);
         }
      }
   }

   public static boolean validateUMRegion(String patchPath) {
      XmlData xmlData = getInfXmlData(patchPath);
      return xmlData != null && xmlData.getRegion().equals(UpdateManager.getRegion());
   }
}
