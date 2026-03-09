package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import com.zoho.tools.WordUtils;
import com.zoho.tools.util.FileUtil;
import com.zoho.update.state.StateKeeper;
import java.awt.Dialog.ModalityType;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipFile;
import javax.swing.JFrame;

public class EULAUtils {
   private static Logger out = Logger.getLogger(EULAUtils.class.getName());

   public static EULA getEULA(String serverHome, String patchFilePath) throws Exception {
      Path patchPath = Paths.get(patchFilePath).normalize();
      XmlData xmlData = UpdateManagerUtil.getInfXmlData(patchPath.toString());
      String serverHomeString = Paths.get(serverHome).normalize().toString();
      String eulaPath = "";
      String confpath = UpdateManager.getUpdateConfPath().equals(".") ? "conf" : UpdateManager.getUpdateConfPath();
      Path backupEULA = null;
      EULA eula = null;
      String homeDir = UpdateManagerUtil.getHomeDirectory();
      File patchFile = patchPath.toFile();
      if (!patchFile.getCanonicalPath().startsWith(serverHomeString) && UpdateManager.isInvokedFromAutoUpgrade()) {
         throw new IOException("The patch file path " + patchFile.getCanonicalPath() + " provided is outside the target directory path :: " + serverHomeString);
      } else {
         EULA var20;
         try (ZipFile patch = new ZipFile(patchFile)) {
            if (homeDir == null || homeDir.equals(".")) {
               out.log(Level.INFO, "Home Directory not set, setting it with serverHome :: {0}", serverHomeString);
               UpdateManagerUtil.setHomeDirectory(serverHomeString);
            }

            String context = UpdateManager.getSubProductName(confpath);
            String edition = UpdateManager.getEdition(confpath);
            String eulaFolders = Paths.get(serverHomeString, "Patch", xmlData.getPatchVersion(), context).normalize().toString();
            String eulaFile = null;
            UpdateData data = (UpdateData)xmlData.getContextTable().get(context);
            Map<String, String> eulaMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            if (data != null) {
               eulaMap = data.getEula();
            }

            if (edition != null && eulaMap.containsKey(edition)) {
               eulaFile = eulaMap.get(edition);
            } else {
               eulaFile = eulaMap.get("default");
            }

            if (eulaFile == null || eulaFile.trim().isEmpty()) {
               return eula;
            }

            eula = new EULA();
            eulaPath = Paths.get(eulaFolders, eulaFile).normalize().toString();
            out.log(Level.INFO, "Create eula folder structure if not exists :: {0}", Paths.get(eulaFolders).normalize().toFile().mkdirs());
            Unzipper.extractPatches(patch.getInputStream(patch.getEntry(eulaFile)), eulaPath);
            Path eulaInBaseBuild = Paths.get(serverHomeString, eulaFile).normalize();
            backupEULA = Paths.get(eulaPath).normalize();
            if (!Files.exists(eulaInBaseBuild)) {
               eula.setEULAPath(backupEULA);
               eula.setEULAConstant(EULA.EULAConstants.EULA_FILE_ADDED);
               return eula;
            }

            if (Files.exists(backupEULA) && FileUtil.isFilesDiffer(eulaInBaseBuild.toFile(), backupEULA.toFile())) {
               eula.setEULAPath(backupEULA);
               eula.setEULAConstant(EULA.EULAConstants.EULA_FILE_MODIFIED);
               return eula;
            }

            eula.setEULAPath(backupEULA);
            eula.setEULAConstant(EULA.EULAConstants.EULA_FILE_UNMODIFIED);
            var20 = eula;
         }

         return var20;
      }
   }

   public static void deleteEULA(Path eulaPath) {
      if (eulaPath != null) {
         out.log(Level.INFO, "Deletion status: {0} of EULA file : {1}", new Object[]{eulaPath.toFile().delete(), eulaPath.toFile().getAbsolutePath()});
      } else {
         out.log(Level.INFO, "The EULA file doesn't exist");
      }
   }

   static void getConsentForEULA(String patchPath, JFrame parentFrame) throws Exception {
      try {
         String context = UpdateManager.getSubProductName(UpdateManager.getUpdateConfPath());
         out.info("Going to get consent if license present or modified for the context " + context);
         EULA eula = getEULA(UpdateManagerUtil.getHomeDirectory(), patchPath);
         StringBuilder licenseBuilder = new StringBuilder();
         String licenseText = null;
         if (eula != null) {
            out.log(Level.INFO, "Going to get the consent for EULA : {0} from user", eula.getEULAPath().toFile().getName());
            UpdateManagerUtil.audit(eula.getEULAConstant().getMessage());
            if (eula.getEULAConstant() == EULA.EULAConstants.EULA_FILE_UNMODIFIED) {
               return;
            }

            licenseBuilder = getEULAContent(eula.getEULAPath());
            licenseText = licenseBuilder.toString();
            deleteEULA(eula.getEULAPath());
         }

         if (licenseText != null && !licenseText.trim().isEmpty()) {
            if (UpdateManager.isGUI()) {
               LicenseUI licenseUI = new LicenseUI(licenseBuilder, parentFrame);
               licenseUI.pack();
               licenseUI.setModal(true);
               licenseUI.setModalityType(ModalityType.DOCUMENT_MODAL);
               licenseUI.setVisible(true);
            } else {
               UpdateManagerCMD.getConsentForLicense(licenseBuilder);
            }

            UpdateManagerUtil.audit("License terms and conditions agreed");
            out.log(Level.INFO, "License terms and conditions agreed");
         } else {
            out.info("License is neither present nor modified for the context " + context + " .So skipping the consent.");
         }

         StateKeeper.set("LICENSE_CONSENT_OBTAINED_FROM_USER");
      } catch (OutOfMemoryError var7) {
         String outOfMemoryError = "There is not enough memory to display the terms of license agreement. Hint :: Increase the JVM memory size in UpdateManager script and proceed.";
         UpdateManagerUtil.audit("There is not enough memory to display the license agreement.");
         if (UpdateManager.isGUI()) {
            UMOptionPane.showErroDialog(parentFrame, outOfMemoryError);
         } else {
            ConsoleOut.println(outOfMemoryError);
         }

         System.exit(1);
      } catch (Exception var8) {
         throw var8;
      }
   }

   private static StringBuilder getEULAContent(Path licensePath) throws Exception {
      StringBuilder licenseBuilder = new StringBuilder();
      String line = null;

      try (BufferedReader reader = new BufferedReader(new FileReader(licensePath.toFile()))) {
         while ((line = reader.readLine()) != null) {
            line = !UpdateManager.isGUI() ? WordUtils.wrap(line, 80) : line;
            licenseBuilder.append(line);
            licenseBuilder.append("\n");
         }
      }

      return licenseBuilder;
   }
}
