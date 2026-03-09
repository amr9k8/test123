package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.PatchesInfoHolder;
import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.VersionComparator;
import com.adventnet.tools.update.XmlData;
import com.zoho.tools.util.FileUtil;
import com.zoho.tools.util.UpgradeUtil;
import com.zoho.update.state.StateKeeper;
import java.awt.Frame;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

public class Common {
   private static Logger out = Logger.getLogger(Common.class.getName());
   private String fileName = null;
   private String dirToUnzip = null;
   private String confProductName = null;
   private String confProductVersion = null;
   private XmlData xmlData = null;
   private boolean isGUI = false;
   private boolean isPreValidationRequired = true;
   private final String corruptMessage = CommonUtil.getString("The file may be corrupted.Download again.");
   private final String corruptDiscSpaceMessage = "The file may be corrupted or check for the available disk space.";
   private final String directoryMessage = "The directory that you have specified doesnot exist.";
   private final String fileNotExistMessage = "The file that you have specified doesnot exist.";
   private final String invalidFile = "The format of the file that you have specified is not supported.";
   private final String jarCompatibleMessage = "The required criteria for installing this patch is missing.";
   private final String notCompatibleMessage = "The file that you have specified is not compatible with this product.";
   private final String validatorMissingMessage = "customPatchValidator entry is missing.";
   private final String versionCompatibleMessage = "The file that you have specified is not compatible with the version of the product.";
   private JFrame frame = null;
   private static JDialog validatingDialog = null;
   private static Thread thr = null;

   public Common(String dirToUnzip, String patchFileName, boolean isGUI, String confProductName) {
      this(dirToUnzip, patchFileName, isGUI, confProductName, true);
   }

   public Common(String dirToUnzip, String patchFileName, boolean isGUI, String confProductName, boolean isPreValidationRequired) {
      this.dirToUnzip = dirToUnzip;
      this.fileName = patchFileName;
      this.confProductName = UpdateManager.getProductName(UpdateManager.getUpdateConfPath());
      this.confProductVersion = UpdateManager.getProductVersion(UpdateManager.getUpdateConfPath());
      this.isGUI = isGUI;
      this.isPreValidationRequired = isPreValidationRequired;
   }

   public boolean install(JFrame frame) {
      this.frame = frame;
      boolean isInstallSuccess = true;
      File ppmFile = new File(this.fileName);
      Path umScriptUpgrade = Paths.get("");
      boolean status = false;
      if (this.xmlData == null) {
         if (!ppmFile.getName().endsWith(".ppm") || !ppmFile.exists()) {
            this.displayError(CommonUtil.getString("The ppm file doesnot exist or not in proper format."));
            UpdateManager.getUpdateState().setErrorCode(1200);
            return false;
         }

         status = this.writeInfFile();
         if (!status) {
            out.severe("ERRError in writing inf.xml file.");
            return false;
         }

         boolean fileCorrupt = this.readInfFile();
         if (!fileCorrupt) {
            this.displayError(this.corruptMessage);
            UpdateManager.getUpdateState().setErrorCode(1200);
            return false;
         }
      }

      if (this.xmlData != null) {
         umScriptUpgrade = Paths.get(
            UpdateManagerUtil.getHomeDirectory(),
            "Patch",
            this.xmlData.getPatchVersion(),
            UpdateManager.getSubProductName(UpdateManager.getUpdateConfPath()),
            "PreInstall",
            "upgradeUMScripts.st"
         );
      }

      if (UpdateManager.getAlreadyCompletedPrePostClassName() == null && !Files.exists(umScriptUpgrade)) {
         StateKeeper.reset();
      }

      out.info("Going to validate the patch file " + ppmFile);
      if (!UpdateManagerUtil.validateUMRegion(this.fileName)) {
         String umRegion = UpdateManager.getRegion();
         String message = umRegion.equals("US")
            ? "\"US\" region and patch is created in some other region"
            : "some other region and patch is created in \"US\" region";
         this.displayError(
            "Region mismatch occurs between created Patch and the UpdateManager running build. UpdateManager is running in "
               + message
               + ".So the patch "
               + "\""
               + ppmFile.getName()
               + "\""
               + " cannot be installed."
         );
         if (UpdateManager.getAlreadyCompletedPrePostClassName() != null || Files.exists(umScriptUpgrade)) {
            try {
               FileUtil.deleteFiles(Paths.get(this.dirToUnzip, "Patch", this.xmlData.getPatchVersion()).toString());
               FileUtil.deleteFiles(
                  Paths.get(
                        this.dirToUnzip,
                        "Patch",
                        "logs",
                        this.xmlData.getPatchVersion() + UpdateManager.getSubProductName(UpdateManager.getUpdateConfPath()) + "log.txt"
                     )
                     .toString()
               );
               FileUtil.deleteFiles(Paths.get(this.dirToUnzip, "Patch", "tmp").toString());
               Files.deleteIfExists(Paths.get(this.dirToUnzip, "Patch", "inf.xml"));
            } catch (IOException var34) {
               out.log(Level.SEVERE, var34.getMessage(), (Throwable)var34);
            }
         }

         return false;
      } else {
         File dir = new File(this.dirToUnzip);
         File t = new File(this.dirToUnzip + File.separator + "Patch");
         if (!t.exists()) {
            t.mkdir();
         }

         try {
            if (!dir.isDirectory()) {
               this.displayError("The directory that you have specified doesnot exist.");
               return false;
            } else if (!ppmFile.exists()) {
               this.displayError("The file that you have specified doesnot exist.");
               UpdateManager.getUpdateState().setErrorCode(1200);
               return false;
            } else if (!this.fileName.endsWith(".ppm")) {
               this.displayError("The format of the file that you have specified is not supported.");
               UpdateManager.getUpdateState().setErrorCode(1200);
               return false;
            } else {
               if (this.xmlData.getResourceFile() != null) {
                  status = this.extractAndLoadResourceFileFromPPM();
                  if (!status) {
                     String errMsg = "Problem in reading Resource file.";
                     this.displayError(errMsg);
                     return false;
                  }
               }

               if (UpdateManager.getAlreadyCompletedPrePostClassName() == null) {
                  UpdateManager.resetReadMe();
                  if (!UpdateManager.isPatchAppliedSuccessfully(Paths.get(this.fileName))) {
                     out.log(Level.INFO, "Deleting the readme.props file if exists :: {0}", UpdateManager.getReadMePropFile().toFile().delete());
                  }
               }

               UpgradeUtil.notifyStatus(Paths.get(this.fileName), this.xmlData, PatchInstallationState.PATCH_VALIDATION_STARTED);
               UpgradeUtil.notifyStatus(Paths.get(this.fileName), this.xmlData, PatchInstallationState.PATCH_INTEGRITY_STARTED);
               String patchFileName = Paths.get(this.fileName).getFileName().toString();

               try {
                  String password = UpdateManager.getInstanceConfig().getKeyStorePassword();
                  String validationMessage = CommonUtil.getString(
                     "The integrity of the patch is being checked. Please do not shutdown or kill the process as it needs some time."
                  );
                  if (this.isGUI) {
                     validatingDialog = (JDialog)this.showMessge(validationMessage);
                  } else {
                     thr = (Thread)this.showMessge(validationMessage);
                  }

                  PatchIntegrityState patchIntegrityState = PatchIntegrityVerifier.verifyPatch(
                     this.fileName, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", password
                  );
                  if (patchIntegrityState != PatchIntegrityState.SUCCESS) {
                     if (patchIntegrityState == PatchIntegrityState.CONTENTS_MODIFIED) {
                        FileUtil.deleteFiles(Paths.get(this.dirToUnzip, "Patch", "tmp").toString());
                        Files.deleteIfExists(Paths.get(this.dirToUnzip, "Patch", "inf.xml"));
                     }

                     boolean isCertificateImported = false;
                     if (patchIntegrityState == PatchIntegrityState.NO_KEYSTORE_FILE
                        || patchIntegrityState == PatchIntegrityState.SIGNATURE_DOES_NOT_MATCH
                        || patchIntegrityState == PatchIntegrityState.NO_CERTIFICATES) {
                        if (this.isGUI) {
                           UpdateManagerUI ui = UpdateManager.getUi();
                           if (ui != null) {
                              ui.importCertificateActionPerformed();
                              isCertificateImported = true;
                           }
                        } else {
                           if (thr != null) {
                              ConsoleOut.println("\n");
                              thr.interrupt();
                              thr.stop();
                              thr = null;
                           }

                           new UpdateManagerCMD().importCertificate(UpdateManagerUtil.getHomeDirectory());
                           isCertificateImported = true;
                        }
                     }

                     if (!isCertificateImported) {
                        UpgradeUtil.notifyStatus(Paths.get(this.fileName), this.xmlData, PatchInstallationState.PATCH_VALIDATION_FAILED);
                        out.severe(patchIntegrityState.getMessage());
                        this.displayError(patchIntegrityState.getMessage());
                        return false;
                     }

                     if (!this.isGUI && thr == null) {
                        thr = (Thread)this.showMessge(validationMessage);
                     }

                     PatchIntegrityState newPatchIntegrityState = PatchIntegrityVerifier.verifyPatch(
                        this.fileName, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", password
                     );
                     if (newPatchIntegrityState != PatchIntegrityState.SUCCESS) {
                        UpgradeUtil.notifyStatus(Paths.get(this.fileName), this.xmlData, PatchInstallationState.PATCH_VALIDATION_FAILED);
                        this.displayError(newPatchIntegrityState.getMessage());
                        return false;
                     }
                  }
               } finally {
                  if (validatingDialog != null) {
                     this.frame.setEnabled(true);
                     validatingDialog.dispose();
                     validatingDialog = null;
                  }

                  if (thr != null) {
                     ConsoleOut.println("\n");
                     thr.interrupt();
                     thr.stop();
                     thr = null;
                  }
               }

               out.info("Going to check for trusted certificate");
               if (!JarSignerUtils.isTrustedArchive(this.fileName)) {
                  if (!UpdateManager.isInvokedFromAutoUpgrade()) {
                     out.severe("Given patch is signed using self signed certificate");
                     UpdateManagerUtil.audit("Attempting to get consent for Self Signed patch");
                     if (this.isGUI) {
                        DevelopmentWarningDialog developmentWarningDialog = new DevelopmentWarningDialog();
                        developmentWarningDialog.pack();
                        developmentWarningDialog.setModal(true);
                        developmentWarningDialog.setVisible(true);
                     } else {
                        UpdateManagerCMD.getConsentForSelfSignedCertificates("patch");
                     }

                     UpdateManagerUtil.audit("Consent obtained for Self Signed patch");
                     out.log(Level.WARNING, "Consent obtained for Self Signed patch");
                     UpgradeUtil.notifyStatus(Paths.get(this.fileName), this.xmlData, PatchInstallationState.CONSENT_ACCEPTED_FOR_SELF_SIGNED_PPM);
                  } else {
                     out.info("Obtaining patch consent for self-signed patch were skipped as Updatemanager is invoked from Autoupgrade");
                  }
               }

               UpgradeUtil.notifyStatus(Paths.get(this.fileName), this.xmlData, PatchInstallationState.PATCH_INTEGRITY_COMPLETED);
               boolean isHotSwappablePatch = PatchesInfoHolder.isHotSwappablePatch(patchFileName);
               boolean isContainerOfPatches = UpdateManagerUtil.isContainerOfPatches(this.fileName);
               if (!StateKeeper.isSet("LICENSE_CONSENT_OBTAINED_FROM_USER")
                  && !isHotSwappablePatch
                  && !isContainerOfPatches
                  && !UpdateManager.isInvokedFromAutoUpgrade()) {
                  EULAUtils.getConsentForEULA(this.fileName, frame);
               }

               if (this.isPreValidationRequired && !isHotSwappablePatch) {
                  try {
                     String var45 = CommonUtil.getString(
                        "Product readiness and patch compatibility are being checked. Please do not shutdown or kill the process as it needs some time."
                     );
                     if (this.isGUI) {
                        validatingDialog = (JDialog)this.showMessge(var45);
                     } else {
                        thr = (Thread)this.showMessge(var45);
                     }

                     UpdateManager.getUpdateState().setCurrentState(18, System.currentTimeMillis());
                     String toUpgradePrdtName = this.xmlData.getProductName();
                     String toUpgradePrdtVersion = this.xmlData.getProductVersion();
                     if (this.xmlData.getFeatureCompatibility() != null && !this.xmlData.getFeatureCompatibility().isEmpty()) {
                        if (!VersionComparator.isProductsCompatible(this.confProductName, this.confProductVersion, this.xmlData)) {
                           this.displayError("The file that you have specified is not compatible with this product.");
                           return false;
                        }
                     } else {
                        if (!this.confProductName.equals(toUpgradePrdtName)) {
                           String prdNotCompatMsg = this.getProductMisMatchError(toUpgradePrdtName);
                           this.displayError(prdNotCompatMsg);
                           return false;
                        }

                        if (!this.isProductVersionCompatible(this.confProductVersion, toUpgradePrdtVersion)) {
                           this.displayError("The file that you have specified is not compatible with the version of the product.");
                           return false;
                        }
                     }

                     if (!isContainerOfPatches) {
                        if (this.xmlData.getCustomPatchValidator() != null) {
                           this.addCustomPatchValidatorProperties();
                           PreProcessor prePro = null;

                           try {
                              prePro = new PreProcessor(this.xmlData, this.fileName);
                              UpdateManagerUtil.setState(18);
                              boolean isPatchValidationSuccess = prePro.invokeCustomSPValidation(
                                 UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "tmp",
                                 this.xmlData.getCustomPatchValidator().getValidatorClass(),
                                 this.xmlData.getCustomPatchValidator().getDependentClassesList(),
                                 this.xmlData
                              );
                              if (!isPatchValidationSuccess) {
                                 out.info("Patch Validation denied to apply this patch.");
                                 UpgradeUtil.notifyStatus(Paths.get(this.fileName), this.xmlData, PatchInstallationState.PATCH_VALIDATION_FAILED);
                                 return false;
                              }

                              out.info("Patch Validation process completed and this patch can be applied.");
                           } finally {
                              if (prePro != null) {
                                 prePro.closeZipFile();
                              }
                           }
                        }
                     } else {
                        out.info("Custom patch validation process is skipped, as the given patch is container of patches.");
                     }

                     if (!this.isJarFilesCompatible()) {
                        this.displayError("The required criteria for installing this patch is missing.");
                        return false;
                     }
                  } finally {
                     if (validatingDialog != null) {
                        this.frame.setEnabled(true);
                        validatingDialog.dispose();
                        validatingDialog = null;
                     }

                     if (thr != null) {
                        ConsoleOut.println("\n");
                        thr.interrupt();
                        thr.stop();
                        thr = null;
                     }
                  }
               } else if (isHotSwappablePatch) {
                  out.info("Pre-Validation(s) were skipped as the patch is HotSwappable.");
               } else {
                  out.info("Pre-Validation(s) were skipped.");
               }

               UpgradeUtil.notifyStatus(Paths.get(this.fileName), this.xmlData, PatchInstallationState.PATCH_VALIDATION_COMPLETED);
               UpdateManager.setProductStats("prevalidation.completed", "true");
               return isInstallSuccess;
            }
         } catch (Exception var38) {
            isInstallSuccess = false;
            out.log(Level.SEVERE, "ERR:" + this.corruptMessage, (Throwable)var38);
            this.displayError(this.corruptMessage);
            UpdateManagerUtil.setExitStatus(1);
            return isInstallSuccess;
         }
      }
   }

   private boolean isProductVersionCompatible(String confProductVersion, String toUpgradeProductVersion) {
      VersionComparator.VersionDiffType compareVersion = VersionComparator.compareVersion(confProductVersion, toUpgradeProductVersion);
      return compareVersion != VersionComparator.VersionDiffType.LOWER;
   }

   private String getProductMisMatchError(String toUpgradeProductName) {
      return CommonUtil.getString(
         toUpgradeProductName.replaceAll("AdventNet", "").replaceAll("ManageEngine", "").trim()
            + " patch can not be applied over "
            + this.confProductName.replaceAll("AdventNet", "").replaceAll("ManageEngine", "").trim()
      );
   }

   public boolean isJarFilesCompatible() {
      HashMap jarCompatible = this.xmlData.getJarCompatible();
      if (jarCompatible != null && !jarCompatible.isEmpty()) {
         Object[] jarNameKey = jarCompatible.keySet().toArray();
         JarChecker jarCheck = new JarChecker();
         int len = jarNameKey.length;
         boolean checkBoolean = false;

         for (int i = 0; i < len; i++) {
            String jarName = (String)jarNameKey[i];
            HashMap properties = (HashMap)jarCompatible.get(jarName);
            Object[] propArray = properties.keySet().toArray();
            int length = propArray.length;

            for (int j = 0; j < length; j++) {
               String v = (String)propArray[j];
               String nameJar = UpdateManagerUtil.getHomeDirectory() + File.separator + jarName;
               nameJar = CommonUtil.convertfilenameToOsFilename(nameJar);
               if (new File(nameJar).exists()) {
                  String value = jarCheck.getTheSubAttributesValue(nameJar, v);
                  String value1 = (String)properties.get(v);
                  if (value.trim().equals(value1.trim())) {
                     checkBoolean = true;
                  }
               }
            }
         }

         return checkBoolean;
      } else {
         return true;
      }
   }

   private void addCustomPatchValidatorProperties() {
      this.xmlData.getCustomPatchValidator().addProperty("patchversion", this.xmlData.getPatchVersion());
      this.xmlData.getCustomPatchValidator().addProperty("product", UpdateManager.getProductName(UpdateManager.getUpdateConfPath()));
      this.xmlData.getCustomPatchValidator().addProperty("version", UpdateManager.getProductVersion(UpdateManager.getUpdateConfPath()));
      this.xmlData.getCustomPatchValidator().addProperty("home", UpdateManagerUtil.getHomeDirectory());
      this.xmlData.getCustomPatchValidator().addProperty("mode", String.valueOf(UpdateManager.isGUI()));
   }

   private boolean readInfFile() {
      String temp = this.dirToUnzip + File.separator + "Patch" + File.separator + "inf.xml";

      try {
         this.xmlData = UpdateManagerUtil.getXmlData(Paths.get(temp));
         UpdateManagerUtil.setXmlData(this.xmlData);
         return true;
      } catch (Exception var3) {
         out.log(Level.SEVERE, "ERR : " + var3);
         UpdateManagerUtil.setExitStatus(1);
         return false;
      }
   }

   public XmlData getXmlData() {
      return this.xmlData;
   }

   public Vector getTheContext() {
      Vector conVector = new Vector();
      Hashtable contextTable = this.xmlData.getContextTable();
      Enumeration enum1 = contextTable.keys();

      while (enum1.hasMoreElements()) {
         conVector.addElement(enum1.nextElement());
      }

      return conVector;
   }

   public String getPatchFileNamePath() {
      return this.fileName;
   }

   public String getPatchReadme() {
      return this.xmlData.getPatchReadme();
   }

   public String getPatchVersion() {
      return this.xmlData.getPatchVersion();
   }

   public String getInstallationDirectory() {
      return this.dirToUnzip;
   }

   public String getConfProductName() {
      return this.confProductName;
   }

   public String getConfProductVersion() {
      return this.confProductVersion;
   }

   public String getPatchDescription() {
      return this.xmlData.getPatchDescription();
   }

   public Hashtable getContextTable() {
      return this.xmlData.getContextTable();
   }

   public HashMap getTheCompatibleContext(String confSubProductName) {
      Hashtable hash = this.getContextTable();
      HashMap contextList = new HashMap();
      if (hash != null) {
         Object[] enum1 = hash.keySet().toArray();
         int size = enum1.length;

         for (int i = size; i > 0; i--) {
            String contextName = (String)enum1[i - 1];
            UpdateData updateData = (UpdateData)hash.get(contextName);
            String type = updateData.getContextType();
            if (type.equals("Optional")) {
               Vector depenVec = updateData.getDependencyVector();
               String desc = updateData.getContextDescription();
               if (depenVec.contains(confSubProductName)) {
                  contextList.put(contextName, desc);
               }
            }
         }
      }

      return contextList;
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

   private void displayError(String message) {
      message = CommonUtil.getString(message);
      out.severe("ERR:" + message);
      UpdateManagerUtil.setExitStatus(1);
      if (this.isGUI) {
         this.showErrorDialog(message, this.frame);
      } else {
         ConsoleOut.println(message);
      }
   }

   private boolean extractAndLoadResourceFileFromPPM() throws Exception {
      String resourceFileName = this.xmlData.getResourceFile();
      String locationFilePath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", "tmp", resourceFileName).toString();
      ZipFile ppmZipFile = null;

      try {
         ppmZipFile = new ZipFile(this.fileName);
         ZipEntry ze = ppmZipFile.getEntry(resourceFileName);
         if (ze == null) {
            out.log(Level.SEVERE, "Resource file \"{0}\" is not present inside the patch(.ppm) file.", resourceFileName);
            return false;
         }

         InputStream is = ppmZipFile.getInputStream(ze);
         this.extractFile(is, locationFilePath);
      } finally {
         if (ppmZipFile != null) {
            ppmZipFile.close();
         }
      }

      UpdateManager.setResourceBundle(locationFilePath);
      CommonUtil.setResourceBundle(locationFilePath.substring(0, locationFilePath.lastIndexOf(".")), UpdateManager.getLanguage(), UpdateManager.getCountry());
      if (UpdateManager.isGUI()) {
         UpdateManager.getUi().init();
      }

      return true;
   }

   private boolean writeInfFile() {
      ZipFile zipFile = null;

      boolean var16;
      try {
         zipFile = new ZipFile(this.fileName);
         ZipEntry zEntry = zipFile.getEntry("inf.xml");
         if (zEntry != null) {
            String temp = this.dirToUnzip + File.separator + "Patch" + File.separator + "inf.xml";
            InputStream xmlUnzipper = zipFile.getInputStream(zEntry);
            this.extractFile(xmlUnzipper, temp);
            return true;
         }

         this.displayError("The format of the file that you have specified is not supported.");
         var16 = false;
      } catch (Exception var14) {
         this.displayError("The file may be corrupted or check for the available disk space.");
         UpdateManagerUtil.setExitStatus(1);
         out.log(Level.SEVERE, "ERR:", (Throwable)var14);
         UpdateManager.getUpdateState().setErrorCode(1200);
         return false;
      } finally {
         try {
            if (zipFile != null) {
               zipFile.close();
            }
         } catch (IOException var13) {
            out.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
         }
      }

      return var16;
   }

   private void extractFile(InputStream is, String filePath) throws Exception {
      FileOutputStream fos = null;

      try {
         CommonUtil.createAllSubDirectories(filePath);
         fos = new FileOutputStream(filePath);
         int length = 0;
         byte[] dataRead = new byte[10240];

         while (length != -1) {
            length = is.read(dataRead);
            if (length == -1) {
               break;
            }

            fos.write(dataRead, 0, length);
         }
      } finally {
         is.close();
         if (fos != null) {
            fos.flush();
            fos.close();
         }
      }
   }

   public boolean validateFile(JFrame frame, String[] files) {
      try {
         boolean status = this.extractAdditionalFiles(this.fileName, files);
         if (!status) {
            this.displayError("The format of the file that you have specified is not supported.");
            return false;
         } else {
            return true;
         }
      } catch (Exception var4) {
         this.displayError("The format of the file that you have specified is not supported.");
         UpdateManagerUtil.setExitStatus(1);
         return false;
      }
   }

   private boolean extractAdditionalFiles(String fileName, String[] files) {
      ZipFile zipFile = null;

      try {
         zipFile = new ZipFile(fileName);
         if (files == null) {
            return true;
         } else {
            for (String name : files) {
               ZipEntry zent = zipFile.getEntry(name);
               if (zent == null) {
                  name = this.convertSlash(name);
                  zent = zipFile.getEntry(name);
                  if (zent == null) {
                     return false;
                  }
               }

               InputStream input = zipFile.getInputStream(zent);
               String path = this.dirToUnzip + File.separator + name;
               this.extractFile(input, path);
            }

            return true;
         }
      } catch (Exception var19) {
         var19.printStackTrace();
         this.displayError("The format of the file that you have specified is not supported.");
         UpdateManagerUtil.setExitStatus(1);
         return false;
      } finally {
         try {
            if (zipFile != null) {
               zipFile.close();
            }
         } catch (IOException var18) {
            out.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
         }
      }
   }

   private String convertSlash(String name) {
      if (name != null) {
         name = name.replace('/', '\\');
      }

      return name;
   }

   private Object showMessge(String message) {
      if (!this.isGUI) {
         final String msg = message;
         Runnable r = new Runnable() {
            @Override
            public void run() {
               int i = 1;
               ConsoleOut.print(msg);
               ConsoleOut.println("");

               while (true) {
                  StringBuilder ext = new StringBuilder();

                  for (int j = 0; j < i; j++) {
                     ext.append(".");
                  }

                  for (int k = i; k < 10; k++) {
                     ext.append(" ");
                  }

                  ConsoleOut.print("\r" + ext.toString());

                  try {
                     Thread.sleep(500L);
                  } catch (InterruptedException var4) {
                  }

                  if (++i == 10) {
                     i = 0;
                  }
               }
            }
         };
         Thread thr = new Thread(r);
         thr.start();
         ConsoleOut.println("");
         return thr;
      } else {
         JDialog validatingDialog = new JDialog((Frame)this.frame, "Validating the given Patch");
         validatingDialog.setSize(700, 100);
         validatingDialog.setLocationRelativeTo(this.frame);
         validatingDialog.setResizable(false);
         validatingDialog.setDefaultCloseOperation(0);
         StringBuilder msg = new StringBuilder();
         msg.append("<html>");
         if (message.lastIndexOf(".") > -1) {
            String[] splitString = message.split("\\.");

            for (int n = 0; n < splitString.length; n++) {
               msg.append(splitString[n].trim()).append(".");
               if (n < splitString.length - 1) {
                  msg.append("<br/>");
               }
            }
         } else {
            msg.append(message);
         }

         msg.append("</html>");
         JLabel jl = new JLabel(msg.toString(), 0);
         validatingDialog.add(jl);
         validatingDialog.setVisible(true);
         this.frame.setEnabled(false);
         return validatingDialog;
      }
   }

   public static JDialog getValidatingDialogBox() {
      return validatingDialog;
   }

   public static Thread getPrevalidationMessageDisplayThread() {
      return thr;
   }
}
