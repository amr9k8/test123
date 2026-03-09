package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.FeatureCompInfo;
import com.adventnet.tools.update.FeaturePrdVersionInfo;
import com.adventnet.tools.update.FeatureVersionComp;
import com.adventnet.tools.update.FileGroup;
import com.adventnet.tools.update.PatchesInfoHolder;
import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import com.adventnet.tools.update.ZipFileGroup;
import com.zoho.tools.util.FileUtil;
import com.zoho.tools.util.UpgradeUtil;
import com.zoho.update.state.StateKeeper;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TimeZone;
import java.util.Vector;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.JFrame;
import javax.swing.JOptionPane;

public class ApplyPatch implements Runnable {
   private static Logger out = Logger.getLogger(ApplyPatch.class.getName());
   private ArrayList selectedContext = null;
   private String dirToUnzip = null;
   private String versionDir = null;
   private Common common = null;
   private boolean GUI = false;
   private JFrame frame = null;
   private boolean showMessage = true;

   public ApplyPatch(ArrayList context, String dir, String patchVersion, Common common, boolean GUI, JFrame frame) {
      this.selectedContext = context;
      this.dirToUnzip = dir;
      this.versionDir = patchVersion;
      this.common = common;
      this.GUI = GUI;
      this.frame = frame;
   }

   public ApplyPatch(ArrayList context, String dir, String patchVersion, Common common, boolean GUI, JFrame frame, boolean showMessage) {
      this.selectedContext = context;
      this.dirToUnzip = dir;
      this.versionDir = patchVersion;
      this.common = common;
      this.GUI = GUI;
      this.frame = frame;
      this.showMessage = showMessage;
   }

   public boolean isPatchAlreadyInstalled() {
      String specsFile = this.dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      if (!new File(specsFile).exists()) {
         return false;
      } else {
         VersionProfile verProfile = VersionProfile.getInstance();
         verProfile.readDocument(specsFile, false, false);
         if (verProfile.getRootElement() == null) {
            String errMsg = "\"" + specsFile + "\" which holds already applied patch details is Empty.";
            if (this.GUI) {
               JOptionPane.showMessageDialog(UpdateManagerUtil.getParent(), errMsg, "Error", 0);
            } else {
               ConsoleOut.println("\n" + errMsg + "\n");
            }

            throw new RuntimeException(errMsg);
         } else {
            int size = this.selectedContext.size();
            int versionInt = verProfile.isVersionPresent(this.versionDir, specsFile);
            if (versionInt == 0) {
               return false;
            } else {
               ArrayList contextToInstall = new ArrayList();

               for (int i = 0; i < size; i++) {
                  String select = (String)this.selectedContext.get(i);
                  int contextInt = verProfile.isContextPresent(this.versionDir, select, specsFile);
                  if (contextInt == 6) {
                     contextToInstall.add(select);
                  }
               }

               this.selectedContext = contextToInstall;
               if (!contextToInstall.isEmpty()) {
                  return false;
               } else {
                  if (!this.GUI) {
                     out.severe("This Service Pack is already installed");
                     UpdateManagerUtil.setTaskStatus(false);
                  }

                  if (UpdateManager.getUpdateState() != null) {
                     UpdateManager.getUpdateState().setErrorCode(900);
                  }

                  return true;
               }
            }
         }
      }
   }

   @Override
   public void run() {
      String patchFile = this.common.getPatchFileNamePath();
      UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_IN_PROGRESS);
      UpdateManagerUtil.startInstallAnimation();
      long sizeCount = 0L;

      try {
         sizeCount = this.getSizeCount();
      } catch (Exception var29) {
         out.log(Level.SEVERE, var29.getMessage(), (Throwable)var29);
         String corruptMessage = CommonUtil.getString("The file may be corrupted.Download again.");
         out.severe("ERR:" + corruptMessage);
         this.abort(corruptMessage);
         return;
      }

      boolean discSpaceCheck = true;
      String discProperty = System.getProperty("tools.discSpaceCheck");
      if (discProperty != null && discProperty.equalsIgnoreCase("false")) {
         discSpaceCheck = false;
      }

      if (discSpaceCheck) {
         DiskSpace space = DiskSpace.getInstance();
         long freeSpace = 0L;
         if (this.dirToUnzip != null) {
            freeSpace = space.getFreeSpace(this.dirToUnzip);
         } else {
            freeSpace = space.getFreeSpace(UpdateManagerUtil.getHomeDirectory());
         }

         long unCompressedSize = sizeCount * 3L;
         long patchSize = new File(patchFile).length();
         unCompressedSize += patchSize * 2L;
         if (unCompressedSize > freeSpace) {
            String diskSpaceError = CommonUtil.getString("Not enough space available for installation of Service Pack");
            out.info(CommonUtil.getString("ERROR CODE") + " : " + 800);
            UpdateManager.getUpdateState().setErrorCode(800);
            out.severe("ERR:" + diskSpaceError);
            this.abort(diskSpaceError);
            return;
         }
      }

      out.info("Patch Integrity verification is done again before installation to ensure PPM is not tampered.");
      PatchIntegrityState patchIntegrityState = PatchIntegrityVerifier.verifyPatch(
         patchFile, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", UpdateManager.getInstanceConfig().getKeyStorePassword()
      );
      if (patchIntegrityState != PatchIntegrityState.SUCCESS) {
         String patchIntegrityMessage = patchIntegrityState.getMessage();
         out.severe(patchIntegrityMessage);
         this.abort(patchIntegrityMessage);
      } else {
         UpdateManagerUtil.setProgressCount(sizeCount);
         if (this.GUI) {
            UpdateManagerUtil.updateTheSizeInInstallUI(sizeCount);
         }

         if (!this.GUI && UpdateManager.getAlreadyCompletedPrePostClassName() == null) {
            ConsoleOut.println("\n" + CommonUtil.getString("Started to apply the patch.") + "\n");
         }

         out.info(CommonUtil.getString("The ppm file path : ") + patchFile);
         out.info(CommonUtil.getString("The Patch Version : ") + this.versionDir);
         Map<String, String> userInfoMap = UpdateManagerUtil.getUserInformation();
         String userInformation = !userInfoMap.isEmpty() ? userInfoMap.toString() : "No user Information available";
         out.info(CommonUtil.getString("User Information :  ") + userInformation);
         int size = this.selectedContext.size();

         for (int i = 0; i < size; i++) {
            String s = (String)this.selectedContext.get(i);
            out.info(CommonUtil.getString("Context Name") + " : " + s);
            LoggingUtil logg = new LoggingUtil();

            try {
               String dirName = this.dirToUnzip + File.separator + "Patch" + File.separator + "logs";
               File t = new File(dirName);
               if (!t.isDirectory()) {
                  t.mkdir();
               }

               String logName = null;
               if (s.equals("NoContext")) {
                  logName = this.versionDir + "log.txt";
               } else {
                  logName = this.versionDir + s + "log.txt";
               }

               logg.init(dirName + File.separator + logName);
            } catch (Exception var28) {
               var28.printStackTrace();
            }

            UpdateManagerUtil.setState(16);
            UpgradeUtil.notifyStatus(Paths.get(patchFile), this.common.getXmlData(), PatchInstallationState.PATCH_INSTALLATION_STARTED);
            boolean b = this.installPatch(s, logg);
            if (UpdateManager.getUpdateConfProperty("showstats") != null && "true".equalsIgnoreCase(UpdateManager.getUpdateConfProperty("showstats"))) {
               UpdateManager.getUpdateState().printStates();
            }

            try {
               new PreProcessor().cleanup();
            } catch (Exception var27) {
               out.log(Level.FINE, "Cleaning up the tmp directory created for patch validation process got failed.", (Throwable)var27);
            }

            if (!b) {
               UpgradeUtil.notifyStatus(Paths.get(patchFile), this.common.getXmlData(), PatchInstallationState.PATCH_INSTALLATION_FAILED);
               UpdateManagerUtil.setExitStatus(1);
               return;
            }

            if (size == i + 1) {
               this.writeSpecsFile(s, sizeCount, true);
            } else {
               this.writeSpecsFile(s, sizeCount, false);
            }

            try {
               StateKeeper.writeToFile(Paths.get(this.dirToUnzip, "Patch", this.common.getPatchVersion(), s, "migrationStates.ser").toString());
            } catch (IOException var26) {
               out.log(Level.WARNING, var26.getMessage(), (Throwable)var26);
            }
         }

         try {
            XmlData infXmlData = UpdateManagerUtil.getXmlData(Paths.get(this.dirToUnzip, "Patch", "inf.xml"));
            Map<String, Properties> cleanUpFiles = infXmlData.getCleanUpFiles();
            if (!cleanUpFiles.isEmpty()) {
               String dirPath = Paths.get(this.dirToUnzip).normalize().toString();
               List<String> serverFolders = new ArrayList<>();
               serverFolders.add(Paths.get(dirPath, "bin").toString());
               serverFolders.add(Paths.get(dirPath, "conf").toString());
               serverFolders.add(Paths.get(dirPath, "lib").toString());
               serverFolders.add(Paths.get(dirPath, "webapps").toString());
               Map<Boolean, List<String>> deletedFilesMap = new HashMap<>();
               Map<Boolean, List<String>> regexMap = new HashMap<>();

               for (Entry<String, Properties> entries : cleanUpFiles.entrySet()) {
                  Properties properties = entries.getValue();
                  String folder = entries.getKey();
                  boolean isRegex = Boolean.parseBoolean(properties.getProperty("isRegex", "false"));
                  boolean isWritable = Boolean.parseBoolean(properties.getProperty("setWritable", "false"));
                  if (!isRegex) {
                     Path filePath = Paths.get(dirPath, folder);
                     String file = filePath.toString();
                     if (Files.exists(filePath)) {
                        this.updateMap(deletedFilesMap, file, isWritable);
                     }
                  } else {
                     String file = this.convertToOsFileName(dirPath + File.separator) + (CommonUtil.isWindowsPlatform() ? folder.replace("/", "\\\\") : folder);
                     this.updateMap(regexMap, file, isWritable);
                  }
               }

               this.replaceAndGet(deletedFilesMap, this.applyCriteria(regexMap));

               for (Entry<Boolean, List<String>> entriesx : deletedFilesMap.entrySet()) {
                  List<String> tempFiles = new ArrayList<>();

                  try {
                     for (String deleteFilePath : entriesx.getValue()) {
                        Path tempFilePath = Paths.get(deleteFilePath).normalize();
                        String tempString = tempFilePath.toString();
                        if (!serverFolders.contains(tempString)) {
                           if (!tempString.startsWith(new File(this.dirToUnzip).getCanonicalPath())) {
                              out.log(Level.INFO, "The path {0} was outside server home, so deletion is restricted", tempString);
                           } else {
                              File tempFile = Paths.get(tempString).toFile();
                              setWritePermissions(tempFile.toPath(), entriesx.getKey());
                              tempFiles.add(tempFile.getCanonicalPath());
                           }
                        } else {
                           out.log(Level.INFO, "Skipping the deletion of directory {0} because it should not be deleted as its a server folder", deleteFilePath);
                        }
                     }

                     out.log(
                        Level.INFO,
                        "The list of file(s)/folder(s) that are available for deletion for TempFiles Cleanup are :: {0}. Note:: The file(s)/folder(s) won't be deleted if already not removed from the path.",
                        tempFiles
                     );
                     FileUtil.deleteFiles(tempFiles.toArray(new String[0]));
                  } catch (Exception var30) {
                     out.log(Level.SEVERE, "Exception in deleting files {0} defined in inf.xml file after installation {1}", new Object[]{tempFiles, var30});
                  }
               }
            }
         } catch (Exception var31) {
            out.log(Level.SEVERE, "Some Exception in deleting the user defined tempFiles present in inf.xml file after installation", (Throwable)var31);
         }

         out.info(CommonUtil.getString("Service Pack installed successfully"));
         String toUpgrdPrdtName = this.common.getXmlData().getProductName();
         String toUpgrdPrdtVersion = this.common.getXmlData().getProductVersion();
         out.log(
            Level.INFO,
            "Service pack [ {0} ] installed successfully and upgraded to \"{1} ({2})\".",
            new Object[]{this.versionDir, toUpgrdPrdtName, toUpgrdPrdtVersion}
         );
         if (CommonUtil.isWindowsPlatform()) {
            String productID = this.common.getXmlData().getProductID();
            if (productID != null) {
               String path = UpdateManagerUtil.getHomeDirectory()
                  + File.separator
                  + "Patch"
                  + File.separator
                  + this.common.getXmlData().getPatchVersion()
                  + File.separator
                  + productID
                  + ".reg";
               File backUpFile = new File(path);
               if (backUpFile.exists()) {
                  out.log(Level.INFO, "Registry Entries file type deletion status : {0]", backUpFile.delete());
               }

               if (UpdateManager.isRegistryBackUpEnabled(UpdateManager.getUpdateConfPath())) {
                  out.log(
                     Level.INFO, "Registry entries export status before updating registry : {0}", RegistryEditorUtil.exportRegistrySubKeys(productID, path)
                  );
               }

               String displayVersion = UpdateManager.getProductVersion(UpdateManager.getUpdateConfPath());
               out.log(
                  Level.INFO,
                  "DisplayVersion : {0} update in Windows Registry hive status : {1}",
                  new Object[]{displayVersion, RegistryEditorUtil.updateVersion(productID, displayVersion)}
               );
            } else {
               out.log(Level.INFO, "DisplayVersion update in Windows Registry skipped as product GUID is not included in inf.xml");
            }
         }

         UpdateManager.reset(true);
         if (this.GUI) {
            UpdateManagerUtil.updateTheInstallUI();
            UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
            UpdateManagerUtil.startInstallCompletionAnimation();
            UpdateManagerUtil.clearInstallProgress(true);
            UpdateManagerUtil.setInstallCompletedMessage(CommonUtil.getString("Service Pack installed successfully"), " ");
            if (!UpdateManagerUtil.autoCloseOnSuccessfulCompletion()) {
               UpdateManagerUtil.enableTheInstallUIButton();
            }

            UpdateManagerUtil.setExitStatus(0);
         } else {
            ConsoleOut.println("\n\n" + CommonUtil.getString("Service Pack installed successfully"));
            UpdateManagerUtil.setExitStatus(0);
            UpdateManagerUtil.setTaskStatus(true);
         }

         if (UpdateManagerUtil.autoCloseOnSuccessfulCompletion() || this.common.getXmlData().getAutoClose()) {
            try {
               if (UpdateManagerUtil.autoCloseOnSuccessfulCompletion()) {
                  long milliseconds = UpdateManagerUtil.getAutoCloseDelayTimeInSeconds() * 1000L;
                  Thread.sleep(milliseconds);
               } else {
                  Thread.sleep(this.common.getXmlData().getAutoCloseDelay());
               }
            } catch (InterruptedException var25) {
               out.log(Level.SEVERE, var25.getMessage(), (Throwable)var25);
            }

            if (this.GUI) {
               if (UpdateManager.isInvokedForAutoApplyOfPatches()) {
                  InstallUI intall = (InstallUI)InstallProgress.getInstance().getTopLevelAncestor();
                  intall.setVisible(false);
               } else {
                  UpdateManager.getUi().setVisible(false);
               }
            }
         }
      }
   }

   private void updateMap(Map<Boolean, List<String>> deletedFilesMap, String file, boolean isWritable) {
      if (!deletedFilesMap.containsKey(isWritable)) {
         List<String> list = new ArrayList<>();
         list.add(file);
         deletedFilesMap.put(isWritable, list);
      } else {
         deletedFilesMap.get(isWritable).add(file);
      }
   }

   public boolean installPatch(String contextName, LoggingUtil logg) {
      Unzipper unzipper = null;

      try {
         String currentPrdtName = this.common.getConfProductName();
         String currentPrdtVersion = this.common.getConfProductVersion();
         String toUpgrdPrdtName = this.common.getXmlData().getProductName();
         String toUpgrdPrdtVersion = this.common.getXmlData().getProductVersion();
         out.log(
            Level.INFO,
            "Going to upgrade from \"{0} ({1})\" to \"{2} ({3})\".",
            new Object[]{currentPrdtName, currentPrdtVersion, toUpgrdPrdtName, toUpgrdPrdtVersion}
         );
         String patchFileName = Paths.get(this.common.getPatchFileNamePath()).getFileName().toString();
         boolean isHotSwappablePatch = PatchesInfoHolder.isHotSwappablePatch(patchFileName);
         unzipper = new Unzipper(this.common, contextName, this.GUI, logg);
         UpdateManager.getUpdateState().setCurrentState(12, System.currentTimeMillis());
         if (!unzipper.initializeUnzipper()) {
            UpdateManager.getUpdateState().setErrorCode(300);
            out.info(CommonUtil.getString("ERROR CODE") + " : " + 300);
            out.info(CommonUtil.getString("ERROR IN ") + "  : " + CommonUtil.getString("File backup"));
            UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
            UpdateManagerUtil.setDefaultCursor();
            return false;
         } else {
            if (!isHotSwappablePatch) {
               UpgradeUtil.notifyStatus(
                  Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.PRE_PROCESSOR_EXECUTION_STARTED
               );
               UpdateManager.getUpdateState().setCurrentState(10, System.currentTimeMillis());
               boolean preBoolean = unzipper.invokePreInstallationClasses();
               UpdateManagerUtil.clearInstallProgress(false);
               if (!preBoolean) {
                  UpgradeUtil.notifyStatus(
                     Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.PRE_PROCESSOR_EXECUTION_FAILED
                  );
                  UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
                  UpdateManagerUtil.setDefaultCursor();
                  return false;
               }

               UpgradeUtil.notifyStatus(
                  Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.PRE_PROCESSOR_EXECUTION_COMPLETED
               );
            }

            UpdateManager.getUpdateState().setCurrentState(11, System.currentTimeMillis());
            unzipper.extractBaseEEARFiles();
            UpdateManager.getUpdateState().setCurrentState(12, System.currentTimeMillis());
            UpgradeUtil.notifyStatus(Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.FILE_BACKUP_STARTED);
            if (!unzipper.backupFiles()) {
               UpgradeUtil.notifyStatus(Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.FILE_BACKUP_FAILED);
               UpdateManager.getUpdateState().setErrorCode(300);
               out.info(CommonUtil.getString("ERROR CODE") + " : " + 300);
               out.info(CommonUtil.getString("ERROR IN") + "   : " + CommonUtil.getString("Back up"));
               UpdateManagerUtil.haltOnInstallFailure();
               return false;
            } else {
               UpgradeUtil.notifyStatus(Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.FILE_BACKUP_COMPLETED);
               UpdateManager.getUpdateState().setCurrentState(13, System.currentTimeMillis());
               UpgradeUtil.notifyStatus(Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.FILE_UPDATE_STARTED);
               boolean corrupt = unzipper.startUnzipping();
               if (!corrupt) {
                  UpgradeUtil.notifyStatus(Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.FILE_UPDATE_FAILED);
                  UpdateManager.getUpdateState().setErrorCode(400);
                  out.info(CommonUtil.getString("ERROR CODE") + " : " + 400);
                  out.info(CommonUtil.getString("ERROR IN") + "   : " + CommonUtil.getString("File Update"));
                  return false;
               } else {
                  UpgradeUtil.notifyStatus(
                     Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.FILE_UPDATE_COMPLETED
                  );
                  if (!isHotSwappablePatch) {
                     UpgradeUtil.notifyStatus(
                        Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.POST_PROCESSOR_EXECUTION_STARTED
                     );
                     UpdateManager.getUpdateState().setCurrentState(14, System.currentTimeMillis());
                     boolean postBoolean = unzipper.invokePostInstallationClasses();
                     UpdateManagerUtil.clearInstallProgress(false);
                     if (!postBoolean) {
                        UpgradeUtil.notifyStatus(
                           Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.POST_PROCESSOR_EXECUTION_FAILED
                        );
                        UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
                        UpdateManagerUtil.setDefaultCursor();
                        return false;
                     }

                     UpgradeUtil.notifyStatus(
                        Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.POST_PROCESSOR_EXECUTION_COMPLETED
                     );
                  } else {
                     unzipper.copyPPMFile();
                  }

                  UpdateManager.getUpdateState().setCurrentState(15, System.currentTimeMillis());
                  unzipper.compressUpdatedEEARFiles();

                  try {
                     FileUtil.deleteFiles(Paths.get(this.dirToUnzip, "patchtemp").toString(), Paths.get(this.dirToUnzip, "eeartemp").toString());
                  } catch (IOException | RuntimeException var16) {
                     out.log(Level.SEVERE, "Ignoring the problem, while deleting the patchtemp/eeartemp directory.", (Throwable)var16);
                  }

                  UpdateManager.cleanupUnWantedInfo();
                  this.resetScriptPermissions(unzipper.getUpdatedShList());
                  UpgradeUtil.notifyStatus(
                     Paths.get(this.common.getPatchFileNamePath()), this.common.getXmlData(), PatchInstallationState.PATCH_INSTALLATION_COMPLETED
                  );
                  return true;
               }
            }
         }
      } finally {
         if (unzipper != null) {
            unzipper.closeZipFile();
         }
      }
   }

   private void resetScriptPermissions(List<String> scriptBinFiles) {
      List<String> permissionChangedFiles = new ArrayList<>();
      permissionChangedFiles.addAll(scriptBinFiles);

      for (String script : scriptBinFiles) {
         try {
            out.log(Level.INFO, "Going to reset permissions upgraded script/bin file {0} to 700.", script);
            FileUtil.setLinuxExecutablePermission(Paths.get(this.dirToUnzip, script).toString(), "700");
            permissionChangedFiles.remove(script);
            out.log(Level.INFO, "Permissions reset successfully for upgraded script/bin file {0} to 700.", script);
         } catch (Exception var6) {
            out.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
            out.log(Level.SEVERE, "Permissions unset for upgraded script/bin files {0} due to an issue.", permissionChangedFiles);
         }
      }
   }

   private void writeSpecsFile(String selected, long sizeCount, boolean detailsToWrite) {
      XmlData xmlData = this.common.getXmlData();
      String displayName = xmlData.getDisplayName();
      String patchVersion = xmlData.getPatchVersion();
      if (displayName == null) {
         displayName = patchVersion;
      }

      String patchType = xmlData.getPatchType();
      if (patchType == null || patchType.equals("")) {
         patchType = "SP";
      }

      String patchContentType = xmlData.getPatchContentType();
      if (patchContentType == null) {
         patchContentType = "Consolidated";
      }

      String feature = xmlData.getFeatureName();
      String patchDescription = xmlData.getPatchDescription();
      String patchFileName = this.common.getPatchFileNamePath();
      patchFileName = patchFileName.substring(patchFileName.lastIndexOf(File.separator) + 1);
      String compPatchOption = null;
      String compPatchVersion = null;
      ArrayList compFeatureList = null;
      ArrayList fcomp = xmlData.getFeatureCompatibility();
      if (fcomp != null && !fcomp.isEmpty()) {
         for (int a = 0; a < fcomp.size(); a++) {
            FeatureCompInfo fci = (FeatureCompInfo)fcomp.get(a);
            if (fci.getProductName().equals(this.common.getConfProductName())) {
               Object[] obj = fci.getPrdVersionInfo();
               if (obj != null && obj.length > 0) {
                  for (Object o : obj) {
                     FeaturePrdVersionInfo fpvi = (FeaturePrdVersionInfo)o;
                     if (fpvi.getProductVersion().equals(this.common.getConfProductVersion())) {
                        FeatureVersionComp fvc = fpvi.getFeatureVersionComp();
                        if (fvc != null) {
                           compPatchVersion = fvc.getCompPatchVersion();
                           compPatchOption = fvc.getCompPatchOption();
                           if (patchType.equals("FP")) {
                              String[] verr = fvc.getVersions();

                              for (int b = 0; b < verr.length; b += 3) {
                                 String featureName = verr[b];
                                 String featureOption = verr[b + 1];
                                 String featureValue = verr[b + 2];
                                 if (compFeatureList == null) {
                                    compFeatureList = new ArrayList();
                                 }

                                 compFeatureList.add(featureName);
                                 compFeatureList.add(featureOption);
                                 compFeatureList.add(featureValue);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      long fileSize = 0L;
      if (detailsToWrite) {
         fileSize = sizeCount;
      } else {
         fileSize = 0L;
      }

      String patchSize = String.valueOf(fileSize);
      String DATE_FORMAT1 = "dd MMMMM yyyy";
      String date1 = this.getTheFormatedDate(DATE_FORMAT1);
      String DATE_FORMAT2 = "h:mm a";
      String date2 = this.getTheFormatedDate(DATE_FORMAT2);
      String date = date1 + " " + date2;
      String[] detailsArray = new String[]{
         "Size",
         patchSize,
         "Date",
         date,
         "Description",
         patchDescription,
         "PatchName",
         patchFileName,
         "DisplayName",
         displayName,
         "Type",
         patchType,
         "ContentType",
         patchContentType,
         "FeatureName",
         feature
      };
      String specsFile = this.dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile verProfile = VersionProfile.getInstance();
      if (new File(specsFile).exists()) {
         verProfile.readDocument(specsFile, false, false);
         int isPresent = verProfile.addContext(this.versionDir, selected, specsFile, detailsArray);
         if (isPresent == 0) {
            verProfile.addVersion(this.versionDir, selected, specsFile, detailsArray, patchType, compPatchVersion, compPatchOption, compFeatureList);
         }
      } else {
         verProfile.createDocument(specsFile, this.versionDir, selected, detailsArray, patchType, compPatchVersion, compPatchOption, compFeatureList);
      }
   }

   private String getTheFormatedDate(String format) {
      Calendar cal = Calendar.getInstance(TimeZone.getDefault());
      SimpleDateFormat sdf = new SimpleDateFormat(format);
      sdf.setTimeZone(TimeZone.getDefault());
      return sdf.format(cal.getTime());
   }

   public long getSizeCount() throws Exception {
      long sizeCount = 0L;
      ZipFile ppmZipFile = null;

      try {
         String fileName = this.common.getPatchFileNamePath();
         File tempFile = new File(fileName);
         ppmZipFile = new ZipFile(tempFile);
         Hashtable hash = UpdateManagerUtil.getXmlData(Paths.get(this.dirToUnzip, "Patch", "inf.xml")).getContextTable();

         for (int i = 0; i < this.selectedContext.size(); i++) {
            String selContext = (String)this.selectedContext.get(i);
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
                     ZipEntry zipFileEntry = ppmZipFile.getEntry(jfileName);
                     if (!zipFileEntry.isDirectory()) {
                        sizeCount += zipFileEntry.getSize();
                     }
                  }
               } else {
                  for (int a = 0; a < jarFileNames.size(); a++) {
                     int fileCount = 1;

                     for (int x = 0; x < fileCount; x++) {
                        String fgFileName = (String)fgFileNames.elementAt(x);
                        ZipEntry zipFileEntry = ppmZipFile.getEntry(fgFileName);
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
                  ZipEntry zipFileEntry = ppmZipFile.getEntry(zfileName);
                  if (!zipFileEntry.isDirectory()) {
                     sizeCount += zipFileEntry.getSize();
                  }
               }
            }
         }
      } finally {
         if (ppmZipFile != null) {
            ppmZipFile.close();
         }
      }

      return sizeCount;
   }

   public ArrayList getSelectedContext() {
      return this.selectedContext;
   }

   private void abort(String message) {
      if (this.GUI) {
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
         UpdateManagerUtil.setInstallCorruptMainLabelMessage(message, " ");
         UpdateManagerUtil.setDefaultCursor();
      } else {
         ConsoleOut.println(message);
      }

      UpdateManagerUtil.setExitStatus(1);
   }

   private Map<Boolean, List<String>> applyCriteria(final Map<Boolean, List<String>> files) throws Exception {
      final Map<Boolean, List<String>> criteriaFiles = new HashMap<>();

      try {
         Files.walkFileTree(Paths.get(this.dirToUnzip), EnumSet.noneOf(FileVisitOption.class), Integer.MAX_VALUE, new SimpleFileVisitor<Path>() {
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
               ApplyPatch.this.replaceAndGet(criteriaFiles, ApplyPatch.this.getPatternMatchedMap(files, file));
               return FileVisitResult.CONTINUE;
            }

            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
               ApplyPatch.this.replaceAndGet(criteriaFiles, ApplyPatch.this.getPatternMatchedMap(files, dir));
               return FileVisitResult.CONTINUE;
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public FileVisitResult visitFile(Object x0, BasicFileAttributes x1) throws IOException {
               return this.visitFile((Path)x0, x1);
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public FileVisitResult preVisitDirectory(Object x0, BasicFileAttributes x1) throws IOException {
               return this.preVisitDirectory((Path)x0, x1);
            }
         });
      } catch (IOException var4) {
         out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return criteriaFiles;
   }

   private void replaceAndGet(Map<Boolean, List<String>> criteriaFiles, Map<Boolean, List<String>> patternMatchedMap) {
      for (Entry<Boolean, List<String>> entries : patternMatchedMap.entrySet()) {
         boolean key = entries.getKey();
         List<String> value = entries.getValue();
         if (!criteriaFiles.containsKey(key)) {
            criteriaFiles.put(key, value);
         } else {
            criteriaFiles.get(key).addAll(value);
         }
      }
   }

   private Map<Boolean, List<String>> getPatternMatchedMap(Map<Boolean, List<String>> files, Path visitedPath) {
      Map<Boolean, List<String>> patternFiles = new HashMap<>();
      List<String> patterns = new ArrayList<>();
      String visitedFile = visitedPath.toString();

      for (Entry<Boolean, List<String>> fileEntries : files.entrySet()) {
         List<String> fileList = fileEntries.getValue();
         boolean isWritable = fileEntries.getKey();

         for (String file : fileList) {
            Pattern filePattern = Pattern.compile(file);
            if (filePattern.matcher(visitedFile).matches()) {
               out.log(
                  Level.INFO, "The file that is obtained to be deleted from the given file path :: {0} in CleanUp are :: {1}", new Object[]{file, visitedFile}
               );
               patterns.add(visitedFile);
            }
         }

         if (!patternFiles.containsKey(isWritable)) {
            patternFiles.put(isWritable, patterns);
         } else {
            patternFiles.get(isWritable).addAll(patterns);
         }
      }

      return patternFiles;
   }

   private String convertToOsFileName(String canonicalPath) {
      if (File.separatorChar != '/') {
         String[] specialChars = new String[]{"\\", "^", "$", "+", "(", ")", "[", "]", "{", "}"};

         for (String specialChar : specialChars) {
            canonicalPath = canonicalPath.replace(specialChar, "\\" + specialChar);
         }
      }

      return canonicalPath;
   }

   private static void setWritePermissions(Path directoryPath, boolean setWritable) throws IOException {
      if (setWritable) {
         out.log(
            Level.INFO,
            "Going to check {0} filePath has  write permission(s) . Write Permission is :: {1} ",
            new Object[]{directoryPath.toFile().getAbsolutePath(), Files.isWritable(directoryPath)}
         );
         if (Files.exists(directoryPath)) {
            Path parent = directoryPath.getParent();
            if (Files.exists(parent) && !Files.isWritable(parent)) {
               setWritePermissions(parent, true);
            }

            out.log(Level.INFO, "Setting write permissions for the path {0} as it don't have write permission(s).", directoryPath.toFile().getCanonicalPath());
            FileUtil.modifyFilePermission(directoryPath.toString(), false);
         }
      }
   }
}
