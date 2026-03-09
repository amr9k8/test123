package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.ClassLoaderUtil;
import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.FileGroup;
import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import com.adventnet.tools.update.XmlParser;
import com.adventnet.tools.update.ZipFileGroup;
import com.zoho.tools.util.FileUtil;
import com.zoho.tools.util.UpgradeUtil;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLConnection;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.Vector;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;

public class RevertPatch {
   private static Logger out = Logger.getLogger(RevertPatch.class.getName());
   private Vector fileGrpVector = null;
   private ArrayList zipfg = null;
   private Set<String> deletedFiles = null;
   private Hashtable<String, Set<String>> deletedJarEntries = null;
   private String versionToRevert = null;
   private String previousVersion = null;
   private String contextDir = null;
   private Object[] preInstallArray = null;
   private Object[] postInstallArray = null;
   private Common common = null;
   private boolean GUI = false;
   private LoggingUtil logg = null;
   private boolean fromFailure = false;
   UpdateJar jarUpdater = new UpdateJar();
   String installDir = null;
   String dirName = null;
   private XmlData infXmlData;
   private Path patchFilePath;

   public RevertPatch(Common common, boolean GUI, boolean fromFailure) {
      this.common = common;
      this.GUI = GUI;
      this.fromFailure = fromFailure;
      this.installDir = common.getInstallationDirectory();
      this.deleteEEARTemp();
   }

   public void extractEEARForReverting() {
      this.dirName = this.installDir + File.separator + "Patch" + File.separator + this.versionToRevert;
      if (this.zipfg.size() != 0) {
         int s = this.zipfg.size();

         for (int a = 0; a < s; a++) {
            ZipFileGroup zip = null;
            zip = (ZipFileGroup)this.zipfg.get(a);
            if (new File(this.installDir + File.separator + zip.getZipName()).isDirectory()) {
               new File(this.installDir + File.separator + "eeartemp" + File.separator + zip.getZipName()).mkdirs();
            }

            if (!new File(zip.getZipName()).isDirectory()) {
               this.jarUpdater.extractEEARFiles(zip.getZipName(), this.installDir + File.separator + "eeartemp");
            } else {
               try {
                  this.jarUpdater.revertEEARFiles(new File(zip.getZipName()), new File(this.installDir + File.separator + "eeartemp"));
               } catch (Exception var5) {
                  ConsoleOut.println("Exception occured while reverting EEAR file : " + zip.getZipName());
                  var5.printStackTrace();
               }
            }
         }
      }
   }

   public void revertEEARFiles() {
      this.dirName = this.installDir + File.separator + "Patch" + File.separator + this.versionToRevert;
      if (this.zipfg.size() != 0) {
         int s = this.zipfg.size();

         for (int a = 0; a < s; a++) {
            ZipFileGroup zip = null;
            zip = (ZipFileGroup)this.zipfg.get(a);

            try {
               this.jarUpdater
                  .revertEEARFiles(
                     new File(this.dirName + File.separator + this.contextDir + File.separator + zip.getZipName()),
                     new File(this.installDir + File.separator + "eeartemp" + File.separator + zip.getZipName())
                  );
            } catch (Exception var5) {
            }
         }
      }

      File inputFile = null;
      inputFile = new File(this.dirName + File.separator + this.contextDir + File.separator + "newFiles");
      if (inputFile.exists()) {
         try {
            BufferedReader in = new BufferedReader(new FileReader(inputFile.toString()));

            String st;
            while ((st = in.readLine()) != null) {
               CommonUtil.deleteFiles(this.installDir + File.separator + st);
               this.deleteDirRecursive(Paths.get(st));
            }

            in.close();
         } catch (Exception var6) {
            var6.printStackTrace();
         }
      }
   }

   private void deleteDirRecursive(Path st) {
      for (int i = 0; i < this.zipfg.size(); i++) {
         ZipFileGroup zipFileGroup = (ZipFileGroup)this.zipfg.get(i);
         if (st.endsWith(zipFileGroup.getZipName())) {
            return;
         }
      }

      try (DirectoryStream<Path> dirSteam = Files.newDirectoryStream(st.getParent())) {
         if (!dirSteam.iterator().hasNext()) {
            Files.deleteIfExists(st.getParent());
            this.deleteDirRecursive(st.getParent());
         }
      } catch (IOException var15) {
         throw new RuntimeException(var15);
      }
   }

   public void startReverting() {
      UpdateManagerUtil.haltOnInstallFailure();
      this.cleanUpTempDirectory();
      this.revertEEARFiles();
      this.dirName = this.installDir + File.separator + "Patch" + File.separator + this.versionToRevert;
      UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.FILE_RESTORE_STARTED);
      List<String> deletedFilesList = new ArrayList<>(this.deletedFiles);
      int deletedFilesCount = this.deletedFiles.size();

      for (int l = deletedFilesCount - 1; l >= 0; l--) {
         String deletedFileName = deletedFilesList.get(l);
         if (!this.contextDir.equals("NoContext") && deletedFileName.startsWith(this.contextDir)) {
            deletedFileName = deletedFileName.substring(this.contextDir.length() + 1);
         }

         deletedFileName = CommonUtil.convertfilenameToOsFilename(deletedFileName);
         this.showStatus("Restoring", deletedFileName, 45 + 5 * (deletedFilesCount - l) / deletedFilesCount);
         out.info("Restoring : " + deletedFileName);
         this.logg.log("Restoring : " + deletedFileName);
         this.overWriteFiles(this.dirName, deletedFileName);
      }

      List<String> jarNames = new ArrayList<>(this.deletedJarEntries.keySet());

      for (int k = jarNames.size() - 1; k >= 0; k--) {
         String jarName = jarNames.get(k);
         jarName = CommonUtil.convertfilenameToOsFilename(jarName);
         out.info("Restoring deleted entries in jar : " + jarName);
         this.logg.log("Restoring deleted entries in jar : " + jarName);
         String backupJar = null;
         if (this.contextDir.equals("NoContext")) {
            backupJar = jarName;
         } else {
            backupJar = this.contextDir + File.separator + jarName;
         }

         String inputJar = this.dirName + File.separator + backupJar;
         this.revertTheBackedJarFile(inputJar, jarName, this.installDir, new Vector());
      }

      UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.FILE_RESTORE_COMPLETED);
      UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.FILE_REVERT_STARTED);
      int size = this.fileGrpVector.size();

      for (int i = size - 1; i >= 0; i--) {
         FileGroup filgrp = (FileGroup)this.fileGrpVector.elementAt(i);
         Vector fgJarNames = filgrp.getJarNameVector();
         Vector fgFileNames = filgrp.getFileNameVector();
         List<String> tempWritableFiles = filgrp.getTempWritableFiles();
         if (fgJarNames.size() == 0) {
            for (int j = fgFileNames.size() - 1; j >= 0; j--) {
               String fileName = (String)fgFileNames.elementAt(j);
               if (!this.contextDir.equals("NoContext") && fileName.startsWith(this.contextDir)) {
                  fileName = fileName.substring(this.contextDir.length() + 1);
               }

               boolean containsTempWritableFiles = tempWritableFiles.contains(fileName);
               fileName = CommonUtil.convertfilenameToOsFilename(fileName);
               this.logg.log(fileName);
               out.info(fileName);
               int prg = 50 + 12 * (fgFileNames.size() - j) / fgFileNames.size();
               if (this.fromFailure) {
                  this.updateFailureProgress(fileName, prg, "Reverting File Changes");
               } else {
                  this.showStatus("Reverting File Changes", fileName, prg);
               }

               Path filePath = Paths.get(UpdateManagerUtil.getHomeDirectory(), fileName);
               if (containsTempWritableFiles && !Files.isWritable(filePath)) {
                  FileUtil.modifyFilePermission(filePath.toString(), false);
               }

               this.overWriteFiles(this.dirName, fileName);
               if (containsTempWritableFiles && Files.isWritable(filePath)) {
                  FileUtil.modifyFilePermission(filePath.toString(), true);
               }
            }
         } else {
            for (int a = fgJarNames.size() - 1; a >= 0; a--) {
               String jarFileName = (String)fgFileNames.elementAt(0);
               if (jarFileName.endsWith(".ujar")) {
                  if (!this.contextDir.equals("NoContext") && jarFileName.startsWith(this.contextDir)) {
                     jarFileName = jarFileName.substring(this.contextDir.length() + 1);
                  }

                  int index = jarFileName.lastIndexOf(".ujar");
                  String jar = jarFileName.substring(0, index) + ".jar";
                  jar = CommonUtil.convertfilenameToOsFilename(jar);
                  int prgx = 62 + 8 * (fgJarNames.size() - a) / fgJarNames.size();
                  if (this.fromFailure) {
                     this.updateFailureProgress(jar, prgx, "Reverting File Changes");
                  } else {
                     this.showStatus("Reverting File Changes", jar, prgx);
                  }

                  String backupJar = null;
                  if (this.contextDir.equals("NoContext")) {
                     backupJar = jar;
                  } else {
                     backupJar = this.contextDir + File.separator + jar;
                  }

                  String inputJar = this.dirName + File.separator + backupJar;
                  this.revertTheBackedJarFile(inputJar, jar, this.installDir, fgFileNames);
               }
            }
         }
      }

      this.cleanUpTempDirectory();
      UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.FILE_REVERT_COMPLETED);
   }

   private void deleteEEARTemp() {
      try {
         FileUtil.deleteFiles(Paths.get(this.installDir, "eeartemp").toString());
      } catch (IOException | RuntimeException var2) {
         out.log(Level.SEVERE, "Ignoring the problem, while deleting the eeartemp directory.", (Throwable)var2);
      }
   }

   public void compressEEARAfterReverting() {
      if (this.zipfg.size() != 0) {
         int s = this.zipfg.size();

         for (int a = 0; a < s; a++) {
            ZipFileGroup zip = null;
            zip = (ZipFileGroup)this.zipfg.get(a);
            if (new File(this.installDir + File.separator + zip.getZipName()).isDirectory()) {
               new File(this.installDir + File.separator + "eeartemp" + File.separator + zip.getZipName()).mkdirs();
            }

            if (!new File(this.installDir + File.separator + zip.getZipName()).isDirectory()) {
               if (!new File(this.installDir + File.separator + "eeartemp" + File.separator + zip.getZipName()).exists()) {
                  try {
                     Files.deleteIfExists(Paths.get(this.installDir + File.separator + zip.getZipName()));
                  } catch (IOException var6) {
                     throw new RuntimeException(var6);
                  }
               } else {
                  this.jarUpdater
                     .compressUpdatedEEARFiles(
                        this.installDir + File.separator + "eeartemp" + File.separator + zip.getZipName(), this.installDir + File.separator + zip.getZipName()
                     );
               }
            } else {
               try {
                  this.jarUpdater
                     .revertEEARFiles(
                        new File(this.installDir + File.separator + "eeartemp" + File.separator + zip.getZipName()),
                        new File(this.installDir + File.separator + zip.getZipName())
                     );
               } catch (Exception var5) {
                  ConsoleOut.println("Exception occured while reverting EEAR file : " + zip.getZipName());
                  var5.printStackTrace();
               }
            }
         }
      }

      this.deleteEEARTemp();
   }

   private void revertTheBackedJarFile(String backupJar, String jarFileName, String dir, Vector fgFileNames) {
      String installDir = dir;

      try {
         if (new File(backupJar).exists()) {
            String message = "Going to revert the " + jarFileName + " contents.";
            this.logg.log(message);
            out.info(message);
            String path = installDir
               + File.separator
               + "patchtemp"
               + File.separator
               + "jarupdate"
               + File.separator
               + jarFileName.substring(0, jarFileName.length() - 4);
            Set<String> newlyAddedEntriesInJar = this.getNewlyAddedEntriesInJar(path, fgFileNames, backupJar);
            this.jarUpdater.addSkipJarEntries(newlyAddedEntriesInJar);
            this.jarUpdater.unzipTheRevertJarFile(backupJar, jarFileName, installDir);
            this.jarUpdater.jarUpdatedJar(jarFileName);
            this.jarUpdater.copyUpdatedJarFile(jarFileName, installDir + File.separator + jarFileName);
         } else {
            String errMsg = CommonUtil.getString("The Jar File to be updated is not present") + jarFileName;
            this.logg.log(errMsg);
            out.severe("ERR:" + errMsg);
            File deleteJarFile = new File(installDir + File.separator + jarFileName);
            if (deleteJarFile.exists()) {
               deleteJarFile.delete();
            }
         }
      } catch (Exception var9) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while reverting the jar ") + jarFileName, (Throwable)var9);
         throw new IllegalArgumentException(var9);
      }
   }

   private Set<String> getNewlyAddedEntriesInJar(String path, Vector addedAndModifiedEntries, String backupJarFilePath) throws IOException {
      Set<String> newEntries = new TreeSet<>();
      ArrayList modifiedEntries = new ArrayList();
      JarFile backupJarFile = new JarFile(backupJarFilePath);
      Enumeration entries = backupJarFile.entries();

      while (entries.hasMoreElements()) {
         ZipEntry jarFileEntry = (ZipEntry)entries.nextElement();
         String jarFileEntryName = jarFileEntry.getName();
         if (addedAndModifiedEntries.contains(jarFileEntryName)) {
            modifiedEntries.add(jarFileEntryName);
         }
      }

      int size = addedAndModifiedEntries.size();

      for (int i = 1; i < size; i++) {
         String fName = (String)addedAndModifiedEntries.elementAt(i);
         if (!modifiedEntries.contains(fName)) {
            newEntries.add(fName);
         }
      }

      return newEntries;
   }

   public void deleteBackupDir() {
      String installDir = this.common.getInstallationDirectory();
      String dirName = installDir + File.separator + "Patch" + File.separator + this.versionToRevert;
      File versionDir = null;
      if (this.contextDir.equals("NoContext")) {
         versionDir = new File(dirName);
      } else {
         versionDir = new File(dirName + File.separator + this.contextDir);
      }

      this.showStatus("Deleting backup directory", "", 98);
      this.deleteDir(versionDir);
      this.cleanUpTempDirectory();
      this.showStatus("Cleaned up backup contents", "", 100);
   }

   private boolean contextPrePostUnInstallation(
      String classNameWithPackage,
      String backUpDir,
      Properties prop,
      ArrayList dependentClassesList,
      ArrayList classPathList,
      int classIndex,
      boolean isPreRevertClass
   ) {
      classNameWithPackage = CommonUtil.convertfilenameToOsFilename(classNameWithPackage);
      String className = classNameWithPackage.substring(classNameWithPackage.lastIndexOf(File.separator) + 1, classNameWithPackage.indexOf(".class"));

      try {
         String dirToUnzip = this.common.getInstallationDirectory();
         ArrayList classPathUrls = new ArrayList();
         if (dependentClassesList != null) {
            for (int i = 0; i < dependentClassesList.size(); i++) {
               String dependentFile = (String)dependentClassesList.get(i);
               File destFile = new File(backUpDir + dependentFile);
               if (!destFile.getName().endsWith(".zip")) {
                  classPathUrls.add(destFile.toURI().toURL());
               }
            }
         }

         boolean isJarsLoadedFromClasspathEntries = false;
         Path classPathConf_Path = Paths.get(dirToUnzip, "conf", "classpath.conf");
         if (classPathConf_Path.toFile().exists()) {
            Properties pathProperties = new Properties();

            try (InputStream is = new FileInputStream(classPathConf_Path.toFile())) {
               pathProperties.load(is);
            }

            for (Object key : pathProperties.keySet()) {
               String dirName = pathProperties.getProperty((String)key);
               Path folderPath = Paths.get(dirToUnzip, dirName);
               UpdateManagerClassLoader.addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
            }
         } else if (classPathList != null && !classPathList.isEmpty()) {
            isJarsLoadedFromClasspathEntries = true;

            for (Object classPathEntry : classPathList) {
               if (!classPathEntry.toString().endsWith(".zip")) {
                  classPathUrls.add(Paths.get(dirToUnzip, (String)classPathEntry).toUri().toURL());
               }
            }
         }

         if (!isJarsLoadedFromClasspathEntries) {
            Path binFolderPath = Paths.get(dirToUnzip, "bin");
            UpdateManagerClassLoader.addAllJarFilesOfFolderToList(binFolderPath.toFile(), classPathUrls);
         }

         URL[] urlAry = new URL[classPathUrls.size()];

         for (int k = 0; k < classPathUrls.size(); k++) {
            URL url = (URL)classPathUrls.get(k);
            urlAry[k] = url;
            URLConnection urlCon = url.openConnection();
            urlCon.setDefaultUseCaches(false);
         }

         URLClassLoader urlclsldr = null;
         String errorMessage = null;
         Object[] listOfFilesToModify = null;

         boolean isFilesToBeBackedUp;
         int type;
         try {
            urlclsldr = new URLClassLoader(urlAry);
            Thread.currentThread().setContextClassLoader(urlclsldr);
            classNameWithPackage = classNameWithPackage.replace(File.separator, ".");
            Class prePostClass = urlclsldr.loadClass(classNameWithPackage.substring(0, classNameWithPackage.lastIndexOf(".class")));
            Object prePostObj = prePostClass.newInstance();
            Properties p = null;
            if (prop == null) {
               p = new Properties();
            } else {
               p = prop;
            }

            String confProductName = this.common.getConfProductName();
            String confProductVersion = this.common.getConfProductVersion();
            p.put("product", confProductName);
            p.put("version", confProductVersion);
            p.put("home", this.installDir);
            p.put("mode", String.valueOf(this.GUI));
            p.put("patchversion", this.versionToRevert);
            p.put("context", this.contextDir);
            if (this.previousVersion != null) {
               p.put("previousversion", this.previousVersion);
            }

            Class[] constArgs = new Class[]{p.getClass()};
            Method init = prePostClass.getMethod("revert", constArgs);
            Object[] constArgsVal = new Object[]{p};
            Integer returnValue = (Integer)init.invoke(prePostObj, constArgsVal);
            type = returnValue;
            Method gftm = prePostClass.getMethod("getFilesToModify", null);
            listOfFilesToModify = (Object[])gftm.invoke(prePostObj, null);
            Method gem = prePostClass.getMethod("getErrorMsg", null);
            errorMessage = (String)gem.invoke(prePostObj, null);
            Method isfbp = prePostClass.getMethod("isFilesToBeBackedUp", null);
            Boolean bol = (Boolean)isfbp.invoke(prePostObj, null);
            isFilesToBeBackedUp = bol;
         } finally {
            if (urlclsldr != null) {
               urlclsldr.close();
               ClassLoaderUtil.unloadNativeLibraries();
            }
         }

         if (type != 1) {
            UpdateManagerUtil.haltOnInstallFailure();
         }

         if (type == 1) {
            UpdateManager.getUpdateState().setCurrentClassStats(true, System.currentTimeMillis());
            this.revertBackupFiles(listOfFilesToModify, backUpDir + className + ".class", isFilesToBeBackedUp);
            return true;
         } else if (type == 2) {
            UpdateManager.getUpdateState().setCurrentClassStats(false, System.currentTimeMillis());
            this.revertBackupFiles(listOfFilesToModify, backUpDir + className + ".class", isFilesToBeBackedUp);
            this.displayError(errorMessage);
            return false;
         } else if (type == 3) {
            UpdateManager.getUpdateState().setCurrentClassStats(true, System.currentTimeMillis());
            this.revertBackupFiles(listOfFilesToModify, backUpDir + className + ".class", isFilesToBeBackedUp);
            return true;
         } else if (type == 4) {
            UpdateManager.getUpdateState().setCurrentClassStats(true, System.currentTimeMillis());
            this.revertAllBackupFiles(listOfFilesToModify, this.postInstallArray, backUpDir, classIndex, isFilesToBeBackedUp);
            return true;
         } else {
            if (errorMessage != null) {
               this.displayError(errorMessage);
            }

            UpdateManager.getUpdateState().setCurrentClassStats(false, System.currentTimeMillis());
            return false;
         }
      } catch (Exception var49) {
         var49.printStackTrace();
         out.log(Level.SEVERE, "ERR: " + CommonUtil.getString("Unexpected Error"));
         this.logg.fail(CommonUtil.getString("Unexpected Error"), var49);
         this.displayError("Unexpected Error");
         return false;
      }
   }

   public boolean revertPostInvocationClasses(int indx) {
      String header = "Uninstalling post invocation classes";
      out.info(CommonUtil.getString(header));
      int size = indx;
      if (indx == 0) {
         out.info(CommonUtil.getString("No post invocation class files are present for uninstalling."));
         return true;
      } else {
         UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.POST_PROCESSOR_REVERT_EXECUTION_STARTED);
         int prg = 0;

         for (int i = indx; i > 0; i -= 4) {
            this.showStatus(header, "", prg);

            try {
               String installDir = this.common.getInstallationDirectory();
               String fileName = (String)this.postInstallArray[i - 4];
               UpdateManager.getUpdateState().setCurrentPrePostClassInProgress(fileName, System.currentTimeMillis());
               if (fileName == null || fileName.equals("")) {
                  UpdateManager.getUpdateState().setCurrentClassStats(false, System.currentTimeMillis());
                  return false;
               }

               out.info(CommonUtil.getString("Executing class:") + fileName);
               ArrayList depenList = (ArrayList)this.postInstallArray[i - 3];
               ArrayList depenClassPath = (ArrayList)this.postInstallArray[i - 2];
               Properties prop = (Properties)this.postInstallArray[i - 1];
               if (!this.contextDir.equals("NoContext") && fileName.startsWith(this.contextDir)) {
                  fileName = fileName.substring(this.contextDir.length() + 1);
               }

               String dir = installDir + File.separator + "Patch" + File.separator + this.versionToRevert + File.separator;
               if (!this.contextDir.equals("NoContext")) {
                  dir = dir + this.contextDir + File.separator;
               }

               dir = dir + "PostInstall" + File.separator;
               boolean postSuccess = this.contextPrePostUnInstallation(fileName, dir, prop, depenList, depenClassPath, i - 4, false);
               if (!postSuccess) {
                  UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.POST_PROCESSOR_REVERT_EXECUTION_FAILED);
                  return false;
               }
            } catch (Exception var13) {
               out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception in post invocation."), (Throwable)var13);
               return false;
            }

            prg = 45 * (size - i + 4) / size;
            this.showStatus(header, "", prg);
         }

         UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.POST_PROCESSOR_REVERT_EXECUTION_COMPLETED);
         return true;
      }
   }

   public boolean revertPostInvocationClasses() {
      return this.revertPostInvocationClasses(this.postInstallArray.length);
   }

   public boolean revertPreInvocationClasses(int indx) {
      String header = "Uninstalling pre invocation classes";
      out.info(CommonUtil.getString(header));
      int size = indx;
      if (indx == 0) {
         out.info(CommonUtil.getString("No pre invocation class files are present for uninstalling."));
         return true;
      } else {
         UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.PRE_PROCESSOR_REVERT_EXECUTION_STARTED);
         int prg = 71;

         for (int i = indx; i > 0; i -= 4) {
            this.showStatus(header, "", prg);

            try {
               String installDir = this.common.getInstallationDirectory();
               String fileName = (String)this.preInstallArray[i - 4];
               UpdateManager.getUpdateState().setCurrentPrePostClassInProgress(fileName, System.currentTimeMillis());
               out.info(CommonUtil.getString("Executing class:") + fileName);
               ArrayList depenList = (ArrayList)this.preInstallArray[i - 3];
               ArrayList depenClassPath = (ArrayList)this.preInstallArray[i - 2];
               Properties prop = (Properties)this.preInstallArray[i - 1];
               if (!this.contextDir.equals("NoContext") && fileName.startsWith(this.contextDir)) {
                  fileName = fileName.substring(this.contextDir.length() + 1);
               }

               String dir = installDir + File.separator + "Patch" + File.separator + this.versionToRevert + File.separator;
               if (!this.contextDir.equals("NoContext")) {
                  dir = dir + this.contextDir + File.separator;
               }

               dir = dir + "PreInstall" + File.separator;
               boolean preSuccess = this.contextPrePostUnInstallation(fileName, dir, prop, depenList, depenClassPath, i - 4, true);
               if (!preSuccess) {
                  UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.PRE_PROCESSOR_REVERT_EXECUTION_FAILED);
                  return false;
               }
            } catch (Exception var13) {
               var13.printStackTrace();
               this.logg.fail(CommonUtil.getString("Unexpected Error"), var13);
               out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Unexpected Error"));
               this.displayError("Unexpected Error");
               return false;
            }

            prg = 70 + 20 * (size - i + 4) / size;
            this.showStatus(header, "", prg);
         }

         UpgradeUtil.notifyStatus(this.patchFilePath, this.infXmlData, PatchInstallationState.PRE_PROCESSOR_REVERT_EXECUTION_COMPLETED);
         return true;
      }
   }

   public boolean revertPreInvocationClasses() {
      return this.revertPreInvocationClasses(this.preInstallArray.length);
   }

   private void revertAllBackupFiles(Object[] listOfFilesToModify, Object[] prepostArray, String dir, int classIndex, boolean isFilesToBeBackedUp) {
      Object[] obj = prepostArray;
      int size = prepostArray.length;
      int len = prepostArray.length;

      for (int i = len; i > classIndex; i -= 4) {
         try {
            String fileName = null;
            fileName = (String)obj[i - 4];
            if (File.separator.equals("/")) {
               fileName = fileName.replace('\\', '/');
            } else {
               fileName = fileName.replace('/', '\\');
            }

            int lastIndex = fileName.lastIndexOf(File.separator);
            String backupDirName = fileName.substring(lastIndex + 1);
            this.revertBackupFiles(listOfFilesToModify, dir + backupDirName, isFilesToBeBackedUp);
         } catch (Exception var13) {
            String errMsg = CommonUtil.getString("Exception while reverting back up files.");
            out.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var13);
            this.logg.fail(errMsg, var13);
            return;
         }
      }
   }

   private void revertBackupFiles(Object[] listOfFilesToModify, String backupDir, boolean isFilesToBeBackedUp) {
      if (isFilesToBeBackedUp) {
         if (listOfFilesToModify != null) {
            for (int i = 0; i < listOfFilesToModify.length; i++) {
               try {
                  String fileName = (String)listOfFilesToModify[i];
                  String installDir = this.common.getInstallationDirectory();
                  File file = new File(backupDir + File.separator + fileName);
                  if (file.exists()) {
                     FileInputStream input = new FileInputStream(file);
                     this.writeFile(input, installDir + File.separator + fileName);
                  }
               } catch (Exception var9) {
                  String errMsg = CommonUtil.getString("Exception while taking backup for pre invokation classes");
                  this.logg.fail(errMsg, var9);
                  out.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var9);
               }
            }

            if (new File(backupDir).exists()) {
               CommonUtil.deleteFiles(backupDir);
            }
         }
      }
   }

   public boolean readInfoFile(String version, String contextVersion, LoggingUtil logg) {
      this.logg = logg;
      this.versionToRevert = version;
      String installDir = this.common.getInstallationDirectory();
      String dirName = installDir + File.separator + "Patch" + File.separator + this.versionToRevert;
      this.contextDir = contextVersion;
      String specsPath = installDir + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile vProfile = VersionProfile.getInstance();
      if (new File(specsPath).exists() && vProfile.getTheVersions() != null) {
         vProfile.readDocument(specsPath, false, false);
         String patchType = vProfile.getTheAdditionalDetail(this.versionToRevert, "Type");
         if (patchType == null || patchType.trim().equals("")) {
            patchType = "SP";
         }

         if (patchType.equals("SP")) {
            String[] versionArray = vProfile.getTheVersions();
            int len = versionArray.length;
            if (len == 1) {
               this.previousVersion = "BaseVersion";
            } else {
               this.previousVersion = versionArray[len - 2];
            }
         }

         String patchName = vProfile.getTheAdditionalDetail(this.versionToRevert, "PatchName");
         if (patchName != null) {
            this.patchFilePath = Paths.get(installDir, "Patch", patchName);
         }
      }

      if (this.patchFilePath == null) {
         this.patchFilePath = Paths.get(this.common.getPatchFileNamePath());
      }

      try {
         String temp = dirName + File.separator + "inf.xml";
         if (!new File(temp).exists()) {
            return false;
         } else {
            XmlParser xmlParser = new XmlParser(temp);
            this.infXmlData = xmlParser.getXmlData();
            UpdateData updateData = (UpdateData)this.infXmlData.getContextTable().get(this.contextDir);
            this.fileGrpVector = updateData.getContextVector();
            this.zipfg = updateData.getZipFileGroup();
            this.preInstallArray = updateData.getPreInstallArray();
            this.postInstallArray = updateData.getPostInstallArray();
            this.deletedFiles = updateData.getFilesMarkedForDelete();
            this.deletedJarEntries = updateData.getAllJarEntriesMarkedForDelete();
            return true;
         }
      } catch (Exception var11) {
         String errMsg = CommonUtil.getString("Exception in reading inf file");
         logg.fail(errMsg, var11);
         out.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var11);
         UpdateManagerUtil.setExitStatus(1);
         return false;
      }
   }

   private void overWriteFiles(String source, String dest) {
      String installDir = this.common.getInstallationDirectory();
      FileInputStream readFile = null;

      try {
         String patchFilePath = null;
         String destFilePath = null;
         String fileName = null;
         if (this.contextDir.equals("NoContext")) {
            fileName = dest;
         } else {
            fileName = this.contextDir + File.separator + dest;
         }

         patchFilePath = source + File.separator + fileName;
         destFilePath = installDir + File.separator + dest;
         File backupFile = new File(patchFilePath);
         if (FileUtil.isFileExists(backupFile, backupFile.getName())) {
            if (backupFile.isDirectory()) {
               this.copyFolder(Paths.get(source, fileName).toFile(), Paths.get(installDir, dest).toFile());
            } else {
               readFile = new FileInputStream(patchFilePath);
               this.writeFile(readFile, destFilePath);
            }
         } else {
            File fileToDelete = new File(installDir + File.separator + dest);
            if (FileUtil.isFileExists(fileToDelete, fileToDelete.getName())) {
               Files.delete(fileToDelete.toPath());
               String msg = "Deleted newly added file : " + fileToDelete.getName();
               out.info(msg);
               this.deleteEmptyDirs(fileToDelete.getParentFile());
            } else {
               out.severe("File not exists in backupdir as well as in product's home directory.");
            }
         }
      } catch (Exception var19) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while overwriting files."), (Throwable)var19);
      } finally {
         if (readFile != null) {
            try {
               readFile.close();
            } catch (IOException var18) {
               out.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
            }
         }
      }
   }

   public void deleteEmptyDirs(File dirToDel) {
      int len = dirToDel.listFiles().length;
      if (len == 0) {
         dirToDel.delete();
         String parent = dirToDel.getParent();
         File parentFile = new File(parent);
         this.deleteEmptyDirs(parentFile);
      }
   }

   public void deleteDir(File dirToDel) {
      if (dirToDel.isDirectory()) {
         for (File file : dirToDel.listFiles()) {
            if (file.isDirectory()) {
               this.deleteDir(file);
            } else if (!file.delete()) {
               file.deleteOnExit();
            }
         }
      }

      if (!dirToDel.delete()) {
         dirToDel.deleteOnExit();
      }
   }

   private void copyFolder(File sourceFolder, File destinationFolder) throws IOException {
      if (!destinationFolder.exists()) {
         destinationFolder.mkdirs();
      }

      String[] sourceFiles = sourceFolder.list();

      for (String sourceFile : sourceFiles) {
         File scrFile = new File(sourceFolder, sourceFile);
         File destFile = new File(destinationFolder, sourceFile);
         if (scrFile.isDirectory()) {
            this.copyFolder(scrFile, destFile);
         } else {
            FileInputStream fis = null;

            try {
               fis = new FileInputStream(scrFile);
               this.writeFile(fis, destFile.getCanonicalPath());
            } finally {
               if (fis != null) {
                  fis.close();
               }
            }
         }
      }
   }

   private void writeFile(InputStream in, String path) {
      try {
         int BUFFER = 10240;
         byte[] data = new byte[10240];
         File f = new File(path);
         if (!f.exists()) {
            CommonUtil.createAllSubDirectories(path);
         }

         int count;
         try (
            FileOutputStream fos = new FileOutputStream(f);
            BufferedInputStream bis = new BufferedInputStream(in, 10240);
         ) {
            while ((count = bis.read(data, 0, 10240)) != -1) {
               fos.write(data, 0, count);
            }
         }

         if (!FileUtil.isFileExists(f, f.getName())) {
            for (File existingFile : f.getParentFile().listFiles()) {
               if (existingFile.isFile() && existingFile.getName().equalsIgnoreCase(f.getName())) {
                  existingFile.renameTo(f);
               }
            }
         }
      } catch (Exception var38) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while writing file."), (Throwable)var38);
      }
   }

   private void showStatus(String status, String msg, int percentage) {
      if (this.GUI) {
         UpdateManagerUtil.updateRevertUIProgress(percentage, msg, status);
      } else {
         UpdateManagerUtil.updateProgress(percentage, msg, status);
      }
   }

   private void updateFailureProgress(String fileName, long fileSize, String status) {
      if (!this.GUI) {
         UpdateManagerUtil.updateFailureProgress(fileName, status);
      }
   }

   private void displayError(String errorMessage) {
      UpdateManagerUtil.setExitStatus(1);
      if (this.GUI) {
         UpdateManagerUtil.setRevertState(2);
         String newerrMsg = UpdateManagerUtil.getNewText(CommonUtil.getString(errorMessage), 4, "red");
         UpdateManagerUtil.setRevertCorruptMainLabelMessage(newerrMsg, " ");
      } else {
         ConsoleOut.println("\n" + CommonUtil.getString(errorMessage));
      }
   }

   public void setFileGrpVector(Vector vec) {
      this.fileGrpVector = vec;
   }

   protected void setDeletedFiles(Set<String> deletedFiles) {
      this.deletedFiles = deletedFiles;
   }

   private void cleanUpTempDirectory() {
      try {
         FileUtil.deleteFiles(Paths.get(this.installDir, "patchtemp").toString());
      } catch (IOException | RuntimeException var2) {
         out.log(Level.SEVERE, "Ignoring the problem, while deleting the patchtemp directory.", (Throwable)var2);
      }
   }
}
