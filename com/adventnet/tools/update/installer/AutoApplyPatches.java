package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.PatchesInfoHolder;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import com.zoho.tools.util.UpgradeUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AutoApplyPatches {
   private static final Logger OUT = Logger.getLogger(AutoApplyPatches.class.getName());

   public void applyPatches(PatchesCompatibilityVerifier pcv) {
      String patchCompatibilityClass = UpdateManager.patchesCompatibilityVerifierImplementationClass();
      patchCompatibilityClass = patchCompatibilityClass == null
         ? AutoApplyPatches.ContainerPatchesCompatibilityVerifier.class.getName()
         : patchCompatibilityClass;
      Path patchesFolderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "patches");
      List<String> patchesToBeAppliedInOrder = new ArrayList<>(1);

      try (UpdateManagerClassLoader classLoader = UpdateManagerClassLoader.getInstance()) {
         pcv = (PatchesCompatibilityVerifier)classLoader.loadClass(patchCompatibilityClass).newInstance();
         if (Files.isDirectory(patchesFolderPath)) {
            String[] patchFilesList = patchesFolderPath.toFile().list(UpdateManagerUtil.PPMFILEFILTER);
            List<String> patchFiles = new ArrayList<>();
            if (patchFilesList != null) {
               patchFiles.addAll(Arrays.asList(patchFilesList));
            }

            if (!patchFiles.isEmpty()) {
               for (String patchFile : patchFiles) {
                  Path patchFilePath = Paths.get(patchesFolderPath.toString(), patchFile);
                  if (UpdateManager.isPatchAppliedSuccessfully(patchFilePath)) {
                     this.deleteFile(patchFilePath);
                  }
               }
            }

            if (UpdateManager.isInvokedFromAutoUpgrade()) {
               patchFiles = new ArrayList<>();
               patchFilesList = patchesFolderPath.toFile().list(UpdateManagerUtil.PPMFILEFILTER);
               if (patchFilesList != null) {
                  patchFiles.addAll(Arrays.asList(patchFilesList));
               }

               for (String patchName : patchFiles) {
                  try {
                     Path patchFilePath = Paths.get(patchesFolderPath.toString(), patchName);
                     if (UpdateManagerUtil.isContainerOfPatches(patchFilePath.toString())) {
                        Unzipper.extractPatchesFromPatch(patchFilePath.toString(), UpdateManagerUtil.getHomeDirectory());
                     }
                  } catch (Exception var22) {
                     OUT.log(Level.SEVERE, var22.getMessage(), (Throwable)var22);
                  }
               }
            }

            patchFiles = new ArrayList<>();
            patchFilesList = patchesFolderPath.toFile().list(UpdateManagerUtil.PPMFILEFILTER);
            if (patchFilesList != null) {
               patchFiles.addAll(Arrays.asList(patchFilesList));
            }

            if (!patchFiles.isEmpty()) {
               patchesToBeAppliedInOrder = pcv.getPatchesOrdered(patchesFolderPath, patchFiles);
               if (patchesToBeAppliedInOrder != null && !patchesToBeAppliedInOrder.isEmpty()) {
                  OUT.log(Level.INFO, "Patches going to be applied in the following order :: {0}", patchesToBeAppliedInOrder);
                  List<String> patchFilesCloned = new ArrayList<>(patchFiles);

                  for (String patchFilex : patchFiles) {
                     if (patchesToBeAppliedInOrder.contains(patchFilex)) {
                        patchFilesCloned.remove(patchFilex);
                     }
                  }

                  patchFiles = patchFilesCloned;
               } else {
                  OUT.severe("PatchesCompatibilityVerifier returned null or empty list of patches.");
               }

               if (!patchFiles.isEmpty()) {
                  this.moveIncompatiblePatches(patchFiles);
               }
            } else {
               OUT.info("No patch files available to be installed.");
            }
         }

         this.clearIncompatiblePatches();
         if (patchesToBeAppliedInOrder != null && !patchesToBeAppliedInOrder.isEmpty()) {
            try {
               List<Path> pathOfPatchFilesInOrder = new ArrayList<>(patchesToBeAppliedInOrder.size());

               for (String patchFileName : patchesToBeAppliedInOrder) {
                  pathOfPatchFilesInOrder.add(patchesFolderPath.resolve(patchFileName));
               }

               for (Path patchFilePath : pathOfPatchFilesInOrder) {
                  if (UpdateManager.getAlreadyCompletedPrePostClassName() == null) {
                     pcv.verifyPatch(patchFilePath);
                  }

                  boolean isHotSwappablePatch = pcv.isHotSwappablePatch(patchFilePath);
                  PatchesInfoHolder.addPatchInfo(patchFilePath.getFileName().toString(), isHotSwappablePatch);
               }
            } catch (Throwable var23) {
               OUT.log(Level.SEVERE, "Problem while loading class to verify whether the Patches got tampered or not", var23);
               throw new IllegalArgumentException(var23);
            }
         }
      } catch (Throwable var26) {
         OUT.log(Level.SEVERE, "Problem while loading patches compatibility class", var26);
         throw new RuntimeException(var26);
      }

      this.applyPatches(patchesFolderPath, patchesToBeAppliedInOrder);
   }

   private void cleanUp(Path patchesFolderPath) {
      if (Files.exists(patchesFolderPath.resolve("patches.props"))) {
         this.deleteFile(patchesFolderPath.resolve("patches.props"));
      }
   }

   private void deleteFile(Path patchFilePath) {
      try {
         Files.delete(patchFilePath);
         OUT.log(Level.INFO, "File : {0} deleted successfully", patchFilePath);
      } catch (IOException var3) {
         OUT.severe("Problem while deleting the already successfully applied patch file :: " + patchFilePath + ". \n" + var3.getMessage());
         OUT.info("Marking the patch file \"" + patchFilePath + "\" for deleteOnExit.");
         patchFilePath.toFile().deleteOnExit();
      }
   }

   private void moveIncompatiblePatches(List<String> patchesList) {
      Path patchesFolderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "patches");
      Path inCompatiblePatchesFolderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "incompatible_patches");
      if (!Files.exists(inCompatiblePatchesFolderPath)) {
         OUT.log(Level.INFO, "Directory {0} created, status {1}.", new Object[]{inCompatiblePatchesFolderPath, inCompatiblePatchesFolderPath.toFile().mkdir()});
      }

      try {
         for (String patchFile : patchesList) {
            Path source = patchesFolderPath.resolve(patchFile);
            Path target = inCompatiblePatchesFolderPath.resolve(patchFile);
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            OUT.log(Level.INFO, "File {0} moved successfully to destination {1}.", new Object[]{source, target});
         }
      } catch (IOException var8) {
         throw new RuntimeException(var8);
      }
   }

   private void clearIncompatiblePatches() {
      try {
         Path incompatible_patches_path = Paths.get(UpdateManagerUtil.getHomeDirectory(), "incompatible_patches");
         if (incompatible_patches_path.toFile().exists()) {
            OUT.info("Cleaning up incompatible_patches folder content.");
            CommonUtil.deleteFiles(incompatible_patches_path.toString());
         }
      } catch (Exception var4) {
         OUT.log(Level.SEVERE, "Problem while clearing the incompatible_patches folder content is ignored.", (Throwable)var4);
      }

      try {
         Path patchesFolderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "patches");
         String[] patchFilesList = patchesFolderPath.toFile().list();
         if (Files.isDirectory(patchesFolderPath) && patchFilesList != null && patchFilesList.length == 0) {
            Files.delete(patchesFolderPath);
         }
      } catch (IOException var3) {
         OUT.log(Level.SEVERE, "Problem while clearing empty patches folder.", (Throwable)var3);
      }
   }

   private void applyPatches(Path patchesFolderPath, List<String> patchFilesInOrder) {
      if (UpdateManager.getAlreadyCompletedPrePostClassName() == null) {
         String messageContent = "There {0} available to be applied. Going to apply {1}";
         if (patchFilesInOrder.size() == 1) {
            messageContent = MessageFormat.format(messageContent, " is a patch file ", " it.");
         } else {
            messageContent = MessageFormat.format(messageContent, "are " + patchFilesInOrder.size() + " patches", " them one by one. ");
         }

         messageContent = CommonUtil.getString(messageContent);
         UpgradeUtil.showMessageOnClient(messageContent, 0);
      }

      UpdateManager.setIsInvokedFromAutoApplyOfPatches(true);
      int totalPatches = UpdateManager.getAlreadyAppliedPatchesCount();

      for (int i = 0; i < patchFilesInOrder.size(); i++) {
         String patchFileName = patchFilesInOrder.get(i);
         Path patchFilePath = Paths.get(patchesFolderPath.toString(), patchFileName);
         if (!UpdateManager.isPatchAppliedSuccessfully(patchFilePath)) {
            totalPatches++;
         }
      }

      for (int ix = 0; ix < patchFilesInOrder.size(); ix++) {
         if (ix < patchFilesInOrder.size() - 1) {
            UpdateManagerUtil.setAutoCloseOnSuccessfulCompletion(true);
         } else {
            UpdateManagerUtil.setAutoCloseOnSuccessfulCompletion(UpdateManager.isInvokedFromAutoUpgrade());
            if (UpdateManager.isGUI()) {
               UpdateManagerUtil.setAutoCloseOnSuccessfulCompletion(false);
            }
         }

         String patchFileName = patchFilesInOrder.get(ix);
         Path patchFilePath = Paths.get(patchesFolderPath.toString(), patchFileName);
         if (!UpdateManager.isPatchAppliedSuccessfully(patchFilePath)) {
            OUT.info("Going to apply the patch :: " + patchFileName);
            if (UpdateManager.getAlreadyCompletedPrePostClassName() == null && patchFilesInOrder.size() > 1) {
               String messageContent = "Going to apply patch " + (UpdateManager.getSuccessfullyAppliedPatchesCount() + 1) + " out of " + totalPatches;
               messageContent = CommonUtil.getString(messageContent);
               UpgradeUtil.showMessageOnClient(messageContent, 0);
            }

            this.applyThisPatch(patchFilePath.toString());
            if (UpdateManager.getUpdateState().getCurrentPrePostClassInProgress() != null
               && UpdateManager.getUpdateState().getCurrentState() == 10
               && UpdateManager.getUpdateState().getErrorCode() == 0) {
               return;
            }

            OUT.info("Checking whether patch applied successfully to clean it up.");
            if (UpdateManager.isPatchAppliedSuccessfully(patchFilePath)) {
               UpdateManager.incrementSuccessfullyAppliedPatchesCount();
               this.deleteFile(patchFilePath);
            } else {
               OUT.info("Patch not applied successfully.");
               this.writeToErrFile();
               this.cleanUp(patchesFolderPath);
               this.moveIncompatiblePatches(Collections.singletonList(patchFileName));
               if (UpdateManager.isGUI()) {
                  return;
               }

               System.exit(1);
            }
         }
      }

      OUT.info("\n\nSuccessfully applied all the patches. \n\nTotally applied patches count :: " + UpdateManager.getSuccessfullyAppliedPatchesCount());
      this.clearIncompatiblePatches();
      this.cleanUp(patchesFolderPath);
   }

   private void writeToErrFile() {
      File errFile = new File(UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "ppm.err");
      if (errFile.exists()) {
         OUT.log(Level.INFO, "Existing ppm.err file deletion status : {0}.", errFile.delete());
      }

      try {
         OUT.log(Level.INFO, "ppm.err file creation status : {0}.", errFile.createNewFile());

         try (BufferedWriter writer = new BufferedWriter(new FileWriter(errFile.toString(), true))) {
            writer.append("Error occurred when applying PPM, UpdateManager exiting with error code : ")
               .append(String.valueOf(UpdateManager.getUpdateState().getErrorCode()));
            writer.append(System.lineSeparator());
            writer.append("Please refer Upgrade logs for more information");
         }
      } catch (IOException var15) {
         OUT.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
      }
   }

   private void applyThisPatch(String patchFilePath) {
      UpdateManager.i18N();
      UpdateManager.resetUpdateState();
      if (!UpdateManager.isGUI()) {
         if (UpdateManager.isInvokedFromAutoUpgrade()) {
            UpdateManager.setPatchPath(patchFilePath);
         }

         OUT.info(CommonUtil.getString("Invoking UpdateManager AutoApply in CMD mode"));
         XmlData infXmlData = UpdateManagerUtil.getInfXmlData(patchFilePath);
         ArrayList contexts = new ArrayList();
         Hashtable contextTable = infXmlData.getContextTable();
         Enumeration keys = contextTable.keys();

         while (keys.hasMoreElements()) {
            if (keys.nextElement().equals("NoContext")) {
               contexts.add("NoContext");
            }
         }

         if (contexts.isEmpty()) {
            contexts.add(UpdateManager.getSubProductName("conf"));
         }

         UpdateManagerCMD comm = new UpdateManagerCMD(
            UpdateManager.getProductName("conf"), UpdateManager.getSubProductName("conf"), UpdateManager.isPreValidationRequired()
         );
         UpdateManagerUtil.setCMDPatchPath(patchFilePath);
         comm.installPatch(UpdateManagerUtil.getHomeDirectory(), patchFilePath, contexts);
      } else {
         OUT.info(CommonUtil.getString("Invoking UpdateManager AutoApply in UI mode"));
         UpdateManagerUI ui = UpdateManager.getUi();
         if (ui == null) {
            ui = new UpdateManagerUI(UpdateManager.getProductName("conf"), UpdateManager.getSubProductName("conf"), true);
            ui.init();
            ui.setPPMPath(patchFilePath);
            ui.showUI(true);
         }

         if (ui.validateTheFile(patchFilePath, UpdateManager.isPreValidationRequired())) {
            ui.callActionPerformed(patchFilePath);
         }
      }
   }

   private static class ContainerPatchesCompatibilityVerifier implements PatchesCompatibilityVerifier {
      ContainerPatchesCompatibilityVerifier() {
      }

      @Override
      public void verifyPatch(Path patchPath) {
      }

      @Override
      public boolean isHotSwappablePatch(Path patchPath) {
         return false;
      }

      @Override
      public List<String> getPatchesOrdered(Path patchesFolderPath, List<String> patches) {
         List<String> patchInfoList = new ArrayList<>();
         File patchesPropsFile = new File(patchesFolderPath + File.separator + "patches.props");
         if (patchesPropsFile.exists()) {
            try (FileReader reader = new FileReader(patchesPropsFile)) {
               Properties properties = new Properties();
               properties.load(reader);
               if (properties.containsKey("patch")) {
                  String[] patch = properties.getProperty("patch").split(",");
                  int size = patch.length;
                  patchInfoList = new ArrayList<>(size);

                  for (int i = 0; i < size; i++) {
                     patchInfoList.add(patch[i]);
                  }
               }
            } catch (IOException var21) {
               Logger.getLogger(AutoApplyPatches.ContainerPatchesCompatibilityVerifier.class.getName()).log(Level.SEVERE, var21.getMessage(), (Throwable)var21);
            }
         }

         for (String fileName : new ArrayList<>(patchInfoList)) {
            if (!patches.contains(fileName)) {
               patchInfoList.remove(fileName);
            }
         }

         return patchInfoList;
      }
   }
}
