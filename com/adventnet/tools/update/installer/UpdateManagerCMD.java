package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.zoho.tools.CertificateUtil;
import com.zoho.tools.WordUtils;
import com.zoho.tools.util.NetworkUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UpdateManagerCMD {
   private static Logger out = Logger.getLogger(UpdateManagerCMD.class.getName());
   private String confProductName;
   private String confProductVersion;
   private String confSubProductName;
   private boolean isPreValidationRequired;

   public UpdateManagerCMD(String confProductName, String confSubProductName, boolean isPreValidationRequired) {
      this.confProductName = confProductName;
      this.confProductVersion = UpdateManager.getProductVersion(UpdateManager.getUpdateConfPath());
      this.confSubProductName = confSubProductName;
      this.isPreValidationRequired = isPreValidationRequired;
   }

   UpdateManagerCMD() {
   }

   static String getInput() {
      String inpStr = "";

      try {
         BufferedReader bufred = new BufferedReader(new InputStreamReader(System.in));
         inpStr = bufred.readLine().trim();
      } catch (Exception var2) {
         System.err.println(var2.toString());
      }

      return inpStr;
   }

   private void displayInstalledServicePack(String insDir) {
      String dirToUnzip = null;
      if (insDir == null) {
         ConsoleOut.print("\n" + CommonUtil.getString("Enter the product installation directory:"));
         dirToUnzip = getInput();
      } else {
         dirToUnzip = insDir;
      }

      File dir = new File(dirToUnzip);
      if (!dir.exists()) {
         ConsoleOut.println("\n" + CommonUtil.getString("The installation directory doesn't exists"));
      } else {
         String specsPath = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
         File sFile = new File(specsPath);
         if (!sFile.exists()) {
            ConsoleOut.println("\n" + CommonUtil.getString("No ServicePack is installed"));
            this.continueCheck();
         }

         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         String[] versionArray = vProfile.getAllVersions();
         if (versionArray == null) {
            ConsoleOut.println("\n" + CommonUtil.getString("No ServicePack is installed"));
            this.continueCheck();
         }

         ConsoleOut.println("\n" + CommonUtil.getString("Installed ServicePack(s)"));
         int size = versionArray.length;

         for (int i = size; i > 0; i--) {
            String version = versionArray[i - 1];
            String desc = vProfile.getTheAdditionalDetail(version, "Description");
            String displayName = vProfile.getTheAdditionalDetail(version, "DisplayName");
            if (displayName == null || displayName.trim().equals("")) {
               displayName = version;
            }

            ConsoleOut.println("\n " + displayName + " [" + desc.trim() + "]");
            String[] array = vProfile.getTheContext(version);
            if (array != null) {
               for (String cont : array) {
                  if (!cont.equals(this.confSubProductName)) {
                     ConsoleOut.println("   |_______" + cont);
                  }
               }
            }
         }
      }
   }

   private void revert(String dirToUnzip) {
      File dir = new File(dirToUnzip);
      if (!dir.exists()) {
         ConsoleOut.println("\n" + CommonUtil.getString("The directory that you have specified doesnot exist."));
         this.continueCheck();
      }

      String specsPath = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      File sFile = new File(specsPath);
      if (!sFile.exists()) {
         ConsoleOut.println("\n" + CommonUtil.getString("No Service Pack is installed"));
         this.continueCheck();
      }

      VersionProfile vProfile = VersionProfile.getInstance();
      vProfile.readDocument(specsPath, false, false);
      String[] vect = vProfile.getAllVersions();
      if (vect == null) {
         ConsoleOut.println("\n" + CommonUtil.getString("No Service Pack is installed"));
         this.continueCheck();
      }

      ArrayList list = this.getTheVersionToRevert(vect, vProfile);
      if (list != null) {
         Common common = new Common(dirToUnzip, "", false, this.confProductName);
         Revert revertVersion = new Revert(common, list, false, null);

         try {
            Thread revertThread = new Thread(revertVersion);
            revertThread.start();
            revertThread.join();
            this.continueCheck();
         } catch (Exception var11) {
         }
      }
   }

   private ArrayList getTheVersionToRevert(String[] v, VersionProfile vProfile) {
      String[] vect = v;
      ArrayList list = null;
      int size = v.length;
      boolean correct = false;

      while (!correct) {
         ConsoleOut.println("\n" + CommonUtil.getString("Uninstall "));
         ConsoleOut.println("\n" + CommonUtil.getString("Note: Selected Service Pack version and its dependent resources will be automatically removed."));
         ConsoleOut.println("\n" + CommonUtil.getString("Installed Service Pack(s)"));
         int j = 1;

         for (int i = size; i > 0; i--) {
            String version = vect[i - 1];
            String displayName = vProfile.getTheAdditionalDetail(version, "DisplayName");
            if (displayName == null || displayName.trim().equals("")) {
               displayName = version;
            }

            ConsoleOut.println("\n " + j + " " + displayName);
            j++;
         }

         ConsoleOut.print("\n" + CommonUtil.getString("Enter the number from the above list to uninstall the corresponding Service Pack:"));

         try {
            String selected = getInput();
            int sel = Integer.parseInt(selected);
            String ds = vProfile.getTheAdditionalDetail(vect[size - sel], "DisplayName");
            list = UpdateManagerUtil.getTheListToUninstall(ds, sel - 1, false, null, false, false);
            correct = true;
         } catch (Exception var11) {
            list = null;
            ConsoleOut.println(CommonUtil.getString("Invalid entry"));
         }
      }

      return list;
   }

   private ArrayList getTheContext(Vector v) {
      ArrayList list = new ArrayList();
      Vector vec = v;
      int size = v.size();
      boolean correct = false;

      while (!correct) {
         ConsoleOut.println("\n" + CommonUtil.getString("INSTALL"));
         ConsoleOut.println("\n" + CommonUtil.getString("To install single upgrade    Usage: 1"));
         ConsoleOut.println("\n" + CommonUtil.getString("To install multiple upgrades Usage: 1,2"));

         for (int i = 0; i < size; i++) {
            ConsoleOut.println("\n " + (i + 1) + " " + vec.elementAt(i));
         }

         ConsoleOut.print("\n" + CommonUtil.getString("Enter the number from the above list to install the corresponding upgrade:"));
         String selected = getInput();
         if (!selected.equals("")) {
            try {
               StringTokenizer stoken = new StringTokenizer(selected, ",");

               while (stoken.hasMoreTokens()) {
                  Object obj = vec.elementAt(Integer.parseInt(stoken.nextToken()) - 1);
                  if (!list.contains(obj)) {
                     list.add(obj);
                  }
               }

               correct = true;
            } catch (Exception var9) {
               ConsoleOut.println(CommonUtil.getString("Invalid entry"));
            }
         }
      }

      return list;
   }

   public void installPatch(String dirToUnzip, String ppmPath, ArrayList context) {
      Common common = new Common(dirToUnzip, ppmPath, false, this.confProductName, this.isPreValidationRequired);
      if (common.install(null)) {
         if (this.applyContainerOfPatches(ppmPath)) {
            return;
         }

         Vector v = common.getTheContext();
         if (v.contains(this.confSubProductName)) {
            String patchVersion = common.getPatchVersion();
            ApplyPatch apply = new ApplyPatch(context, dirToUnzip, patchVersion, common, false, null, false);
            if (!apply.isPatchAlreadyInstalled()) {
               this.startInstalling(apply, false, false);
            }
         } else {
            ConsoleOut.println(CommonUtil.getString("The selected Service Pack does not contains Mandatory upgrade"));
         }
      }
   }

   public void commandLineInstall() {
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      boolean isDeploymentToolEnabled = UpdateManagerUtil.isDeploymentToolEnabled();
      String outPutStr = "\n" + CommonUtil.getString("Press i to  Install") + "\n      ";
      if (UpdateManagerUtil.getAllowUninstalltion()) {
         outPutStr = outPutStr + CommonUtil.getString("u to  Uninstall") + "\n      ";
      }

      outPutStr = outPutStr + CommonUtil.getString("c to  Import Certificate") + "\n      ";
      outPutStr = outPutStr
         + CommonUtil.getString("v to  View installed ServicePack versions")
         + "\n      "
         + CommonUtil.getString("e to  Exit")
         + "\n"
         + CommonUtil.getString("Choose an Option:");
      ConsoleOut.print(outPutStr);
      String input = getInput();
      if (input.equalsIgnoreCase(CommonUtil.getString("i"))) {
         ConsoleOut.print("\n" + CommonUtil.getString("Enter the patch file to install:"));
         String patchPath = getInput();
         UpdateManagerUtil.setCMDPatchPath(patchPath);
         UpdateManager.setPatchPath(patchPath);
         if (this.applyContainerOfPatches(patchPath)) {
            this.commandLineInstall();
         } else {
            Common common = new Common(dirToUnzip, patchPath, false, this.confProductName, this.isPreValidationRequired);
            if (common.install(null)) {
               HashMap hashList = common.getTheCompatibleContext(this.confSubProductName);
               ArrayList alist = null;
               String patchVersion = common.getPatchVersion();
               Vector v = common.getTheContext();
               if (v.contains(this.confSubProductName)) {
                  if (hashList.isEmpty()) {
                     alist = new ArrayList();
                     alist.add(this.confSubProductName);
                  } else {
                     alist = this.getTheOptionalContext(hashList, dirToUnzip, patchVersion);
                  }
               } else if (v.contains("NoContext")) {
                  alist = new ArrayList();
                  alist.add("NoContext");
               } else {
                  alist = this.getTheContext(v);
               }

               ApplyPatch apply = new ApplyPatch(alist, dirToUnzip, patchVersion, common, false, null);
               if (!apply.isPatchAlreadyInstalled()) {
                  boolean continueToApplyAnotherPatch = true;
                  if (UpdateManagerUtil.autoCloseOnSuccessfulCompletion() || common.getXmlData().getAutoClose()) {
                     continueToApplyAnotherPatch = false;
                  }

                  this.startInstalling(apply, continueToApplyAnotherPatch);
               } else {
                  ConsoleOut.println("\n" + CommonUtil.getString("This Service Pack is already installed"));
                  this.continueCheck();
               }
            } else {
               ConsoleOut.println("\n" + CommonUtil.getString("Please re-try ..."));
               this.commandLineInstall();
            }
         }
      } else if (input.equalsIgnoreCase(CommonUtil.getString("u"))) {
         if (UpdateManagerUtil.getAllowUninstalltion()) {
            this.revert(dirToUnzip);
         } else {
            ConsoleOut.println("\n" + CommonUtil.getString("Uninstalltion of patch not supported"));
            this.continueCheck();
         }
      } else if (input.equalsIgnoreCase(CommonUtil.getString("v"))) {
         this.displayInstalledServicePack(dirToUnzip);
         this.continueCheck();
      } else if (input.equalsIgnoreCase(CommonUtil.getString("c"))) {
         this.importCertificate(dirToUnzip);
         this.commandLineInstall();
      } else if (input.equalsIgnoreCase(CommonUtil.getString("e"))) {
         System.exit(0);
      } else {
         ConsoleOut.println("\n" + CommonUtil.getString("Wrong input. Please re-try ..."));
         this.commandLineInstall();
      }
   }

   public static void getConsentForSelfSignedCertificates(String context) {
      ConsoleOut.println("\n");
      ConsoleOut.println(new String(new char[60]).replace("\u0000", "*"));
      if (context == null) {
         ConsoleOut.println(CommonUtil.getString(MessageConstants.SELF_SIGNED_CERTIFICATE_WARNING_TITLE).toUpperCase());
      } else if (context.equals("certificate")) {
         ConsoleOut.println(CommonUtil.getString(MessageConstants.SELF_SIGNED_CERTIFICATE_WARNING_TITLE).toUpperCase());
      } else {
         ConsoleOut.println(CommonUtil.getString(MessageConstants.SELF_SIGNED_PATCH_WARNING_TITLE).toUpperCase());
      }

      ConsoleOut.println(CommonUtil.getString(MessageConstants.SELF_SIGNED_WARNING_HEADER).toUpperCase());
      ConsoleOut.println(new String(new char[60]).replace("\u0000", "*"));
      String importSelfSignedCert = context.equals("patch")
         ? CommonUtil.getString(MessageConstants.SELF_SIGNED_WARNING_MESSAGE)
         : CommonUtil.getString(MessageConstants.IMPORT_SELF_SIGNED_CERTIFICATE);
      ConsoleOut.println(WordUtils.wrap(importSelfSignedCert.replace(System.lineSeparator(), ""), 60));
      ConsoleOut.println("\n");
      ConsoleOut.println(CommonUtil.getString(MessageConstants.GET_CONSENT1_INPUT));
      String input = getInput();
      if (input.equalsIgnoreCase("a")) {
         try {
            UpdateManagerUtil.audit("Pressed Advanced option (a) for L1 consent - self signed " + context);
         } catch (IOException var7) {
            out.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         }

         ConsoleOut.println("\n");
         ConsoleOut.println(WordUtils.wrap(CommonUtil.getString(MessageConstants.ACCEPT_RISKS_MESSAGE), 60));
         ConsoleOut.println("\n");
         ConsoleOut.println(CommonUtil.getString(MessageConstants.GET_CONSENT2_INPUT));
         input = getInput();
         if (input.equalsIgnoreCase("p")) {
            try {
               UpdateManagerUtil.audit("Pressed Proceed option (p) for L2 consent - self signed " + context);
            } catch (IOException var6) {
               out.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
            }

            ConsoleOut.println(new String(new char[60]).replace("\u0000", "*"));
            ConsoleOut.println("\n");
         } else {
            try {
               UpdateManagerUtil.audit("Pressed option (" + input + ") for L2 consent - self signed " + context);
               UpdateManagerUtil.audit("Rejecting consent for Self Signed " + context);
            } catch (IOException var5) {
               out.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
            }

            ConsoleOut.println(new String(new char[60]).replace("\u0000", "*"));
            System.exit(0);
         }
      } else {
         try {
            UpdateManagerUtil.audit("Pressed option (" + input + ") for L1 consent - self signed " + context);
            UpdateManagerUtil.audit("Rejecting consent for Self Signed " + context);
         } catch (IOException var4) {
            out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
         }

         ConsoleOut.println(new String(new char[60]).replace("\u0000", "*"));
         System.exit(0);
      }
   }

   private void continueCheck() {
      ConsoleOut.println("\n" + CommonUtil.getString("Do you want to continue ?"));
      ConsoleOut.print("\n" + CommonUtil.getString("Yes(y) No(n)"));
      boolean correct = false;

      while (!correct) {
         String in = getInput();
         if (in.equalsIgnoreCase(CommonUtil.getString("y")) || in.equalsIgnoreCase(CommonUtil.getString("yes"))) {
            this.commandLineInstall();
            correct = true;
         } else if (!in.equalsIgnoreCase(CommonUtil.getString("n")) && !in.equalsIgnoreCase(CommonUtil.getString("no"))) {
            ConsoleOut.print("\n" + CommonUtil.getString("Enter Yes(y) No(n)"));
         } else {
            System.exit(0);
         }
      }
   }

   private void startInstalling(ApplyPatch apply, boolean recursive) {
      this.startInstalling(apply, recursive, true);
   }

   private void startInstalling(ApplyPatch apply, boolean recursive, boolean exit) {
      try {
         Thread installThread = new Thread(apply);
         installThread.start();
         installThread.join();
         if (recursive) {
            this.continueCheck();
         } else if (exit) {
            int status = UpdateManagerUtil.getExitStatus();
            if (status == 0) {
               if (System.getProperty("IsWebUpdate") == null) {
                  System.exit(0);
               } else {
                  UpdateManagerUtil.setTaskStatus(true);
               }
            } else if (System.getProperty("IsWebUpdate") == null) {
               System.exit(2);
            } else {
               UpdateManagerUtil.setTaskStatus(false);
            }
         }
      } catch (Exception var6) {
      }
   }

   private ArrayList getTheOptionalContext(HashMap v, String dirToUnzip, String versionDir) {
      ArrayList list = new ArrayList();
      list.add(this.confSubProductName);
      HashMap vec = v;
      Object[] hashContext = v.keySet().toArray();
      int size = hashContext.length;
      String specsPath = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      boolean isAllInstalled = false;
      if (new File(specsPath).exists()) {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);

         for (int j = 0; j < size; j++) {
            String context = (String)hashContext[j];
            int conPresent = vProfile.isContextPresent(versionDir, context, specsPath);
            if (conPresent != 1) {
               isAllInstalled = false;
               break;
            }

            vec.remove(context);
            isAllInstalled = true;
         }
      }

      hashContext = vec.keySet().toArray();
      size = hashContext.length;
      if (isAllInstalled) {
         return list;
      } else {
         boolean correct = false;

         while (!correct) {
            ConsoleOut.println("\n" + CommonUtil.getString("Do you want to install the optional upgrades ?"));
            ConsoleOut.print("\n" + CommonUtil.getString("Yes(y) No(n)") + "\n" + CommonUtil.getString("Enter your choice:"));
            String input = getInput();
            if (!input.equalsIgnoreCase(CommonUtil.getString("y")) && !input.equalsIgnoreCase(CommonUtil.getString("yes"))) {
               if (input.equalsIgnoreCase(CommonUtil.getString("n")) || input.equalsIgnoreCase(CommonUtil.getString("no"))) {
                  return list;
               }

               ConsoleOut.println("\n" + CommonUtil.getString("Wrong input. Please re-try ..."));
            } else {
               ConsoleOut.println("\n" + CommonUtil.getString("The optional upgrades and their description"));
               int k = 0;

               for (int i = size; i > 0; i--) {
                  String key = (String)hashContext[i - 1];
                  ConsoleOut.println("\n " + (k + 1) + " " + key + " [ " + vec.get(key) + " ] ");
                  k++;
               }

               ConsoleOut.println(
                  "\n"
                     + CommonUtil.getString("Note :  To install single upgrade Usage : 1")
                     + "\n\t"
                     + CommonUtil.getString("To install multiple upgrades Usage:1,2")
               );
               ConsoleOut.print("\n" + CommonUtil.getString("\nEnter the number from the above list to install the corresponding upgrade:"));
               String selected = getInput();
               if (!selected.equals("")) {
                  try {
                     StringTokenizer stoken = new StringTokenizer(selected, ",");

                     while (stoken.hasMoreTokens()) {
                        Object obj = hashContext[size - Integer.parseInt(stoken.nextToken())];
                        if (!list.contains(obj)) {
                           list.add(obj);
                        }
                     }

                     correct = true;
                  } catch (Exception var16) {
                     ConsoleOut.println(CommonUtil.getString("Invalid entry"));
                  }
               }
            }
         }

         return list;
      }
   }

   public void cmdInstallProcesss(String dirToUnzip, String option, String patch, String version) {
      if (option.equals("i")
         && UpdateManager.getAlreadyCompletedPrePostClassName() != null
         && (
            !CertificateUtil.isKeyStoreExists(dirToUnzip + File.separator + "conf")
               || PatchIntegrityVerifier.verifyPatch(
                     patch, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", UpdateManager.getInstanceConfig().getKeyStorePassword()
                  )
                  == PatchIntegrityState.SIGNATURE_DOES_NOT_MATCH
         )) {
         this.importCertificate(dirToUnzip);
      }

      this.cmdInstallProcesss(dirToUnzip, option, patch, version, true);
   }

   public void cmdInstallProcesss(String dirToUnzip, String option, String patch, String version, boolean displayNameAsVersion) {
      out.info("The product directory:" + dirToUnzip);
      File dir = new File(dirToUnzip);
      if (!dir.exists()) {
         out.severe("The product directory doesnot exists");
         ConsoleOut.println("\n" + CommonUtil.getString("The directory that you have specified doesnot exist."));
      } else {
         String spVersion = version;
         if (displayNameAsVersion) {
            spVersion = UpdateManagerUtil.getOriginalVersion(version);
         }

         if (option.equalsIgnoreCase("i")) {
            if (this.applyContainerOfPatches(patch)) {
               return;
            }

            Common common = new Common(dirToUnzip, patch, false, this.confProductName, this.isPreValidationRequired);
            if (common.install(null)) {
               HashMap hashList = common.getTheCompatibleContext(this.confSubProductName);
               ArrayList alist = null;
               String patchVersion = common.getPatchVersion();
               Vector v = common.getTheContext();
               if (v.contains(this.confSubProductName)) {
                  if (hashList.isEmpty()) {
                     alist = new ArrayList();
                     alist.add(this.confSubProductName);
                  } else {
                     alist = this.getTheOptionalContext(hashList, dirToUnzip, patchVersion);
                  }
               } else if (v.contains("NoContext")) {
                  alist = new ArrayList();
                  alist.add("NoContext");
               } else {
                  alist = this.getTheContext(v);
               }

               ApplyPatch apply = new ApplyPatch(alist, dirToUnzip, patchVersion, common, false, null);
               if (!apply.isPatchAlreadyInstalled()) {
                  boolean continueToApplyAnotherPatch = true;
                  if (UpdateManagerUtil.autoCloseOnSuccessfulCompletion() || common.getXmlData().getAutoClose()) {
                     continueToApplyAnotherPatch = false;
                  }

                  this.startInstalling(apply, continueToApplyAnotherPatch);
               }
            }
         } else if (option.equalsIgnoreCase("u")) {
            String dispMess = CommonUtil.getString("No Service Pack is installed");
            String specsPath = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
            File sFile = new File(specsPath);
            if (!sFile.exists()) {
               out.severe("ERR:" + dispMess);
               ConsoleOut.println("\n" + dispMess);
               UpdateManagerUtil.setTaskStatus(false);
               return;
            }

            VersionProfile vProfile = VersionProfile.getInstance();
            vProfile.readDocument(specsPath, false, false);
            String[] vect = vProfile.getAllVersions();
            if (vect == null) {
               out.severe("ERR:" + dispMess);
               ConsoleOut.println("\n" + dispMess);
               return;
            }

            int length = vect.length;
            int versionAt = -1;
            ArrayList list = new ArrayList();
            int k = 0;

            for (int i = length; i > 0; i--) {
               String ver = vect[i - 1];
               if (ver.equals(spVersion)) {
                  versionAt = k + 1;
                  break;
               }

               k++;
            }

            if (versionAt != -1) {
               String ds = vProfile.getTheAdditionalDetail(vect[length - versionAt], "DisplayName");
               list = UpdateManagerUtil.getTheListToUninstall(ds, versionAt - 1, false, null, false, true);
            }

            if (list == null) {
               return;
            }

            if (list.isEmpty()) {
               out.severe("ERR:" + CommonUtil.getString("The specified Service Pack version is not installed"));
               ConsoleOut.println("\n" + CommonUtil.getString("The specified Service Pack version is not installed"));
               return;
            }

            Common common = new Common(dirToUnzip, "", false, this.confProductName);
            Revert revertVersion = new Revert(common, list, false, null);

            try {
               Thread revertThread = new Thread(revertVersion);
               revertThread.start();
               revertThread.join();
            } catch (Exception var22) {
            }
         } else if (option.equalsIgnoreCase("v")) {
            out.info("View installed ServicePack versions");
            this.displayInstalledServicePack(dirToUnzip);
         } else {
            if (!option.equalsIgnoreCase("e")) {
               out.info("Wrong input given");
               ConsoleOut.println("\n" + CommonUtil.getString("Wrong input."));
               return;
            }

            out.info("Exiting UpdateManager");
            System.exit(0);
         }
      }
   }

   public void cmdImportCertificateProcesss(String homeDir, String importCertFile) {
      if (!new File(importCertFile).getName().endsWith("crt") && !new File(importCertFile).getName().endsWith("cer")) {
         ConsoleOut.println(CommonUtil.getString(MessageConstants.INVALID_CERTIFICATE_FILE_EXTENSION));
      } else {
         if (!new File(importCertFile).exists()) {
            ConsoleOut.println(CommonUtil.getString(MessageConstants.CERTIFICATE_NOT_EXIST));
         } else {
            try {
               if (!Files.exists(Paths.get(UpdateManagerUtil.getHomeDirectory(), UpdateManager.getUpdateConfPath(), "um_instance.config"))) {
                  out.log(
                     Level.INFO,
                     "The um_instance.config file does not exist. Deleting the keystore file if exists, to ensure the generated instance config file and keystore are in sync. Keystore file deleted :: {0}",
                     Paths.get(UpdateManagerUtil.getHomeDirectory(), UpdateManager.getUpdateConfPath(), CertificateUtil.KEYSTORE).toFile().delete()
                  );
                  UpdateManager.readInstanceConfig();
                  NetworkUtil.getProxy();
               }

               String password = UpdateManager.getInstanceConfig().getKeyStorePassword();
               if (CertificateUtil.isCertificateExists(importCertFile, homeDir + File.separator + "conf", password)) {
                  String alias = CertificateUtil.getAlias(importCertFile, homeDir + File.separator + "conf", password);
                  out.log(Level.INFO, "Certificate already exists with alias {0}.", alias);
                  UpdateManagerUtil.audit("Certificate already exists with alias " + alias);
                  ConsoleOut.println(CommonUtil.getString(MessageConstants.CERTIFICATE_EXISTS));
                  return;
               }

               if (CertificateUtil.isSelfSigned(importCertFile)) {
                  UpdateManagerUtil.audit("Attempting to get consent for Self Signed certificate");
                  getConsentForSelfSignedCertificates("certificate");
                  UpdateManagerUtil.audit("Consent obtained for Self Signed certificate");
               }

               CertificateUtil.importCertificate(importCertFile, homeDir + File.separator + "conf", password);
               String alias = CertificateUtil.getAlias(importCertFile, homeDir + File.separator + "conf", password);
               out.log(Level.INFO, "Certificate imported with alias {0}.", alias);
               UpdateManagerUtil.audit("Certificate imported with alias " + alias);
               ConsoleOut.println(CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE_SUCCESS));
            } catch (Exception var5) {
               out.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
               ConsoleOut.println(CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE_FAILED));
            }
         }
      }
   }

   public boolean applyContainerOfPatches(String patchPath) {
      try {
         if (UpdateManagerUtil.isContainerOfPatches(patchPath)) {
            if (UpdateManager.getAlreadyAppliedPatchesCount() == 0) {
               Unzipper.extractPatchesFromPatch(patchPath, UpdateManagerUtil.getHomeDirectory());
            }

            UpdateManager.setIsInvokedFromAutoApplyOfPatches(true);
            new AutoApplyPatches().applyPatches(null);
            return true;
         } else {
            return false;
         }
      } catch (Exception var3) {
         throw new RuntimeException(var3);
      }
   }

   void importCertificate(String homeDirectory) {
      String message = CommonUtil.getString(MessageConstants.CMD_IMPORT_CERTIFICATE_DESCRIPTION);
      if (message.contains("${cert.url")) {
         String placeHolder = message.substring(message.indexOf("${cert.url"));
         placeHolder = placeHolder.substring(0, placeHolder.indexOf("}") + 1);
         message = message.replace(placeHolder, UpdateManagerUtil.CERT_URL);
      }

      ConsoleOut.println("\n" + WordUtils.wrap(message, 80));
      ConsoleOut.print("\n" + CommonUtil.getString(MessageConstants.GET_CERTIFICATE_INPUT));
      String importCertFile = getInput();
      this.cmdImportCertificateProcesss(homeDirectory, importCertFile);
   }

   static void getConsentForLicense(StringBuilder licenseText) throws Exception {
      Map<String, String> userInformation = UpdateManagerUtil.getUserInformation();
      String userName = userInformation.get("USERNAME");
      userName = userName != null && !userName.trim().isEmpty() ? userName : "";
      ConsoleOut.println("\n");
      ConsoleOut.println(new String(new char[60]).replace("\u0000", "*"));
      ConsoleOut.println(WordUtils.wrap(CommonUtil.getString(MessageConstants.EULA_TITLE).toUpperCase(), 80));
      ConsoleOut.println("   " + WordUtils.wrap(CommonUtil.getString(MessageConstants.EULA_DESCRIPTION), 80));
      ConsoleOut.println(new String(new char[60]).replace("\u0000", "*"));
      ConsoleOut.println(licenseText.toString());
      ConsoleOut.println("\n\n");
      ConsoleOut.println(WordUtils.wrap(CommonUtil.getString(MessageConstants.EULA_AGREE_CONSENT), 80));
      ConsoleOut.println(WordUtils.wrap(CommonUtil.getString(MessageConstants.EULA_DISAGREE_CONSENT), 80));
      ConsoleOut.println("\n");
      String input = getInput();
      if (input.equalsIgnoreCase("A")) {
         try {
            UpdateManagerUtil.audit("User " + userName + " pressed Agree option (A) and accepted the license terms and conditions.");
         } catch (IOException var7) {
            out.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         }
      } else if (input.equalsIgnoreCase("D")) {
         try {
            UpdateManagerUtil.audit("User " + userName + " pressed Disagree option (D) and rejected the license terms and conditions.");
         } catch (IOException var6) {
            out.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
         }

         System.exit(1);
      } else {
         try {
            UpdateManagerUtil.audit(
               "User " + userName + " pressed option (" + input + ") for agreeing or disagreeing license terms and conditions; hence rejecting the consent."
            );
         } catch (IOException var5) {
            out.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
         }

         ConsoleOut.println(new String(new char[60]).replace("\u0000", "*"));
         System.exit(1);
      }
   }
}
