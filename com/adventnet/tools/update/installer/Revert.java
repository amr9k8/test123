package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.FileGroup;
import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import com.adventnet.tools.update.XmlParser;
import com.zoho.tools.util.UpgradeUtil;
import com.zoho.update.state.StateKeeper;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Map;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public class Revert implements Runnable {
   private static Logger out = Logger.getLogger(Revert.class.getName());
   private ArrayList revertList = null;
   private Common common = null;
   private boolean GUI = false;
   private JFrame frame = null;
   private XmlData infXmlData;

   public Revert(Common common, ArrayList revertVersions, boolean GUI, JFrame frame) {
      this.common = common;
      this.revertList = revertVersions;
      this.GUI = GUI;
      this.frame = frame;
   }

   public void doReverting() {
      RevertPatch revertVersion = new RevertPatch(this.common, this.GUI, false);
      String dirToUnzip = this.common.getInstallationDirectory();
      out.info(CommonUtil.getString("Patch Uninstallation started"));
      if (!dirToUnzip.equals("")) {
         String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
         File specsInf = new File(specsFile);
         if (specsInf.isFile()) {
            UpdateManagerUtil.setRevertState(1);
            UpdateManagerUtil.startRevertAnimation();
            VersionProfile vprofile = VersionProfile.getInstance();
            vprofile.readDocument(specsFile, false, false);
            int revertSize = this.revertList.size();

            for (int i = 0; i < revertSize; i++) {
               String rversion = (String)this.revertList.get(i);
               out.info(CommonUtil.getString("Uninstalling version:") + rversion);
               Map<String, String> userInfoMap = UpdateManagerUtil.getUserInformation();
               String userInformation = !userInfoMap.isEmpty() ? userInfoMap.toString() : "No user Information available";
               out.info(CommonUtil.getString("User Information :  ") + userInformation);
               String displayName = vprofile.getTheAdditionalDetail(rversion, "DisplayName");
               if (displayName == null || displayName.isEmpty()) {
                  displayName = vprofile.getTheAdditionalDetail(rversion, "Name");
               }

               String msg = "Going to uninstall the patch :: " + displayName;
               if (!this.GUI) {
                  ConsoleOut.println("\n" + (i > 0 ? "\n" : "") + msg);
               } else if (revertSize > 1) {
                  JOptionPane.showMessageDialog(UpdateManagerUtil.getParent(), msg, "", 1);
               }

               String patchName = vprofile.getTheAdditionalDetail(rversion, "PatchName");
               Path patchFilePath = Paths.get(dirToUnzip, "Patch", patchName);
               if (!UpdateManagerUtil.validateUMRegion(patchFilePath.toString())) {
                  String umRegion = UpdateManager.getRegion();
                  String message = umRegion.equals("US")
                     ? "\"US\" region and patch is created in some other region"
                     : "some other region and patch is created in \"US\" region";
                  this.displayError(
                     "Region mismatch occurs between created Patch and the UpdateManager running build. UpdateManager is running in "
                        + message
                        + ".So the patch "
                        + "\""
                        + patchName
                        + "\""
                        + " cannot be uninstalled."
                  );
                  String corruptMessage = CommonUtil.getString("Problem in uninstallation.");
                  if (this.GUI) {
                     UpdateManagerUtil.setRevertState(2);
                     UpdateManagerUtil.setRevertCorruptMainLabelMessage(corruptMessage, " ");
                  } else {
                     ConsoleOut.println(corruptMessage);
                  }

                  UpdateManagerUtil.setExitStatus(1);
                  return;
               }

               File patchFile = patchFilePath.toFile();
               UpgradeUtil.notifyStatus(patchFile.toPath(), this.infXmlData, PatchInstallationState.PATCH_REVERT_STARTED);
               String[] contextList = vprofile.getTheContext(rversion);
               int conLength = contextList.length;

               for (int j = conLength; j > 0; j--) {
                  String rcontext = contextList[j - 1];

                  try {
                     StateKeeper.loadFromFile(Paths.get(dirToUnzip, "Patch", rversion, rcontext, "migrationStates.ser").toString());
                  } catch (IOException var25) {
                     out.log(Level.WARNING, var25.getMessage(), (Throwable)var25);
                  }

                  LoggingUtil logg = new LoggingUtil();
                  out.info(CommonUtil.getString("Context Name:") + rcontext);

                  try {
                     String dirName = dirToUnzip + File.separator + "Patch" + File.separator + "logs";
                     File t = new File(dirName);
                     if (!t.isDirectory()) {
                        t.mkdir();
                     }

                     String logName = null;
                     if (rcontext.equals("NoContext")) {
                        logName = rversion + "Rlog.txt";
                     } else {
                        logName = rversion + rcontext + "Rlog.txt";
                     }

                     logg.init(dirName + File.separator + logName);
                  } catch (Exception var24) {
                     out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while uninstalling"), (Throwable)var24);
                  }

                  boolean fileCorrupt = revertVersion.readInfoFile(rversion, rcontext, logg);
                  if (!fileCorrupt) {
                     String errMsg = CommonUtil.getString("Unexpected error.The directory may be corrupted.");
                     out.severe("ERR:" + errMsg);
                     if (this.GUI) {
                        UpdateManagerUtil.setRevertState(2);
                        UpdateManagerUtil.setRevertCorruptMainLabelMessage(errMsg, " ");
                     } else {
                        ConsoleOut.println(errMsg);
                     }

                     UpdateManagerUtil.setExitStatus(1);
                     return;
                  }

                  UpdateManager.getUpdateState().setCurrentState(11, System.currentTimeMillis());
                  revertVersion.extractEEARForReverting();
                  UpdateManager.getUpdateState().setCurrentState(14, System.currentTimeMillis());
                  boolean postBoolean = revertVersion.revertPostInvocationClasses();
                  if (!postBoolean) {
                     return;
                  }

                  UpdateManagerUtil.clearRevertProgress(false);
                  UpdateManager.getUpdateState().setCurrentState(13, System.currentTimeMillis());
                  revertVersion.startReverting();
                  UpdateManager.getUpdateState().setCurrentState(10, System.currentTimeMillis());
                  boolean preBoolean = revertVersion.revertPreInvocationClasses();
                  if (!preBoolean) {
                     return;
                  }

                  UpdateManagerUtil.clearRevertProgress(false);
                  UpdateManager.getUpdateState().setCurrentState(15, System.currentTimeMillis());
                  revertVersion.compressEEARAfterReverting();
                  revertVersion.deleteBackupDir();
               }

               if (this.infXmlData != null && CommonUtil.isWindowsPlatform()) {
                  String productID = this.infXmlData.getProductID();
                  if (productID != null) {
                     String displayVersion = UpdateManager.getProductVersion(UpdateManager.getUpdateConfPath());
                     String path = dirToUnzip + File.separator + "Patch" + File.separator + rversion + File.separator + productID + ".reg";
                     File backUpFile = new File(path);
                     boolean status;
                     if (backUpFile.exists()) {
                        status = RegistryEditorUtil.importRegistryEntries(backUpFile.toString());
                        out.log(Level.INFO, "Registry entries import status : {0}", status);
                     } else {
                        status = RegistryEditorUtil.updateVersion(productID, displayVersion);
                     }

                     out.log(Level.INFO, "DisplayVersion : {0} update in Windows Registry hive status : {1}", new Object[]{displayVersion, status});
                  } else {
                     out.log(Level.INFO, "DisplayVersion update in Windows Registry skipped as product GUID is not included in inf.xml");
                  }
               }

               UpgradeUtil.notifyStatus(patchFilePath, this.infXmlData, PatchInstallationState.PATCH_REVERT_COMPLETED);
               String patchType = vprofile.getTheAdditionalDetail(rversion, "Type");
               if (patchType == null) {
                  patchType = "SP";
               }

               if (patchFile.exists()) {
                  patchFile.delete();
               }

               revertVersion.deleteDir(new File(dirToUnzip + File.separator + "Patch" + File.separator + rversion));
               vprofile.removeVersion(rversion, specsFile, patchType);
            }

            String uim = CommonUtil.getString("Uninstalled successfully");
            out.info(uim);
            UpdateManager.reset(false);
            if (this.GUI) {
               UpdateManagerUtil.clearRevertProgress(true);
               UpdateManagerUtil.setRevertState(2);
               UpdateManagerUtil.startUnInstallCompletionAnimation();
               UpdateManagerUtil.setRevertCompletedMessage(uim, " ");
               UpdateManagerUtil.updateTheUI();
               UpdateManagerUtil.setExitStatus(0);
            } else {
               ConsoleOut.println("\n\n" + uim);
               UpdateManagerUtil.setExitStatus(0);
               UpdateManagerUtil.setTaskStatus(true);
            }
         }
      }
   }

   @Override
   public void run() {
      System.setProperty("create.ppmerr.on.install.failure", "false");
      long count = 0L;

      try {
         count = this.getSizeCount();
      } catch (Exception var5) {
         String corruptMessage = CommonUtil.getString("Problem in uninstallation.");
         out.log(Level.SEVERE, corruptMessage, (Throwable)var5);
         if (this.GUI) {
            UpdateManagerUtil.setRevertState(2);
            UpdateManagerUtil.setRevertCorruptMainLabelMessage(corruptMessage, " ");
         } else {
            ConsoleOut.println(corruptMessage);
         }

         UpdateManagerUtil.setExitStatus(1);
         return;
      }

      UpdateManagerUtil.setProgressCount(count);
      UpdateManagerUtil.setState(17);
      this.doReverting();
      if (UpdateManager.getUpdateConfProperty("showstats") != null && "true".equalsIgnoreCase(UpdateManager.getUpdateConfProperty("showstats"))) {
         UpdateManager.getUpdateState().printStates();
      }
   }

   public long getSizeCount() throws Exception {
      long sizeCount = 0L;
      String dirToUnzip = this.common.getInstallationDirectory();
      String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      File specsInf = new File(specsFile);
      if (specsInf.isFile()) {
         VersionProfile vprofile = VersionProfile.getInstance();
         vprofile.readDocument(specsFile, false, false);
         int versionList = this.revertList.size();

         for (int i = 0; i < versionList; i++) {
            String versionDir = (String)this.revertList.get(i);
            String dirName = dirToUnzip + File.separator + "Patch" + File.separator + versionDir;
            String temp = dirName + File.separator + "inf.xml";
            String[] contextList = vprofile.getTheContext(versionDir);
            if (new File(temp).exists()) {
               XmlParser xmlParser = new XmlParser(temp);
               this.infXmlData = xmlParser.getXmlData();

               for (String contextDir : contextList) {
                  String contextDirectory = null;
                  if (contextDir.equals("NoContext")) {
                     contextDirectory = dirName;
                  } else {
                     contextDirectory = dirName + File.separator + contextDir;
                  }

                  Hashtable hashTable = this.infXmlData.getContextTable();
                  UpdateData updateData = (UpdateData)hashTable.get(contextDir);
                  Vector fileGrpVector = updateData.getContextVector();
                  int size = fileGrpVector.size();

                  for (int k = 0; k < size; k++) {
                     FileGroup filgrp = (FileGroup)fileGrpVector.elementAt(k);
                     Vector fgFileNames = filgrp.getFileNameVector();
                     Vector jarFileNames = filgrp.getJarNameVector();
                     if (jarFileNames.size() == 0) {
                        int s = fgFileNames.size();

                        for (int q = 0; q < s; q++) {
                           String name = (String)fgFileNames.elementAt(q);
                           name = CommonUtil.convertfilenameToOsFilename(name);
                           if (name.startsWith(contextDir)) {
                              name = name.substring(contextDir.length() + 1);
                           }

                           File file = new File(contextDirectory + File.separator + name);
                           if (file.exists()) {
                              sizeCount += file.length();
                           } else {
                              sizeCount += 200L;
                           }
                        }
                     } else {
                        int jarSize = jarFileNames.size();

                        for (int a = 0; a < jarSize; a++) {
                           int fileCount = 1;

                           for (int x = 0; x < fileCount; x++) {
                              String fgFileName = (String)fgFileNames.elementAt(x);
                              fgFileName = CommonUtil.convertfilenameToOsFilename(fgFileName);
                              if (fgFileName.startsWith(contextDir)) {
                                 fgFileName = fgFileName.substring(contextDir.length() + 1);
                              }

                              if (fgFileName.endsWith(".ujar")) {
                                 fgFileName = fgFileName.substring(0, fgFileName.lastIndexOf(".ujar")) + ".jar";
                              }

                              File jarFile = new File(contextDirectory + File.separator + fgFileName);
                              if (jarFile.exists()) {
                                 sizeCount += jarFile.length();
                              } else {
                                 sizeCount += 200L;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return sizeCount;
   }

   private void displayError(String message) {
      message = CommonUtil.getString(message);
      out.severe("ERR:" + message);
      UpdateManagerUtil.setExitStatus(1);
      if (UpdateManager.isGUI()) {
         this.showErrorDialog(message, this.frame);
      } else {
         ConsoleOut.println(message);
      }
   }

   private void showErrorDialog(final String message, final JFrame frame) {
      Runnable r = new Runnable() {
         @Override
         public void run() {
            UMOptionPane.showErroDialog(frame, message);
         }
      };
      SwingUtilities.invokeLater(r);
   }
}
