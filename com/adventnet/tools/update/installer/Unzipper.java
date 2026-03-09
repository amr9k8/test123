package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.ClassLoaderUtil;
import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.FileGroup;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.ZipFileGroup;
import com.zoho.tools.util.FileUtil;
import java.awt.Toolkit;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.JDialog;

public class Unzipper {
   private static Logger out = Logger.getLogger(Unzipper.class.getName());
   private ZipFile zipFile = null;
   private ZipEntry zipFileEntry = null;
   private String dirToUnzip = null;
   private String contextDir = null;
   private Common installDetail = null;
   private int intForPost = 0;
   private int intForPre = 0;
   private UpdateJar jarUpdater = null;
   private Vector fileGrpVector = null;
   private ArrayList zipfg = null;
   private Object[] preInstallArray = null;
   private Object[] postInstallArray = null;
   private Hashtable<String, Set<String>> jarEntriesToBeDeleted = null;
   private Set<String> filesToBeDeleted = null;
   private String currentVersion = null;
   private String confProductName = null;
   private String confProductVersion = null;
   private boolean GUI = false;
   private LoggingUtil logg = null;
   private Backup backupFiles = null;
   private String corruptMessage = "The file may be corrupted.Download again.";
   private String unexpectedError = "Unexpected Error. Please click View Log>> for more details";
   private List<String> alreadyCompletedClasses = new ArrayList<>();
   private List<String> updatedShList = new ArrayList<>();

   public Unzipper(Common common, String contextDirectory, boolean GUI, LoggingUtil logg) {
      try {
         this.installDetail = common;
         File tempFile = new File(this.installDetail.getPatchFileNamePath());
         this.zipFile = new ZipFile(tempFile);
         this.jarUpdater = new UpdateJar();
         if (this.installDetail.getInstallationDirectory().equals("")) {
            this.dirToUnzip = System.getProperty("user.dir");
         } else {
            this.dirToUnzip = this.installDetail.getInstallationDirectory();
         }

         this.confProductName = this.installDetail.getConfProductName();
         this.confProductVersion = this.installDetail.getConfProductVersion();
         this.contextDir = contextDirectory;
         this.GUI = GUI;
         this.logg = logg;
      } catch (Exception var6) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while creating unzipper instance."), (Throwable)var6);
      }
   }

   public boolean invokePreInstallationClasses() {
      String header = "Pre Invocation in progress";
      out.info(CommonUtil.getString(header));
      int size = this.preInstallArray.length;
      if (size == 0) {
         out.info(CommonUtil.getString("No class files are present for pre invocation."));
         return true;
      } else {
         int prg = 0;
         this.updateMainLabelProgress(header, "");

         for (int i = 0; i < size; i += 4) {
            this.showStatus(header, "", prg);
            this.intForPre += 4;

            try {
               String zipFileName = "";
               String fileName = (String)this.preInstallArray[i];
               UpdateManager.getUpdateState().setCurrentPrePostClassInProgress(fileName, System.currentTimeMillis());
               ArrayList depenList = (ArrayList)this.preInstallArray[i + 1];
               ArrayList depenClassPath = (ArrayList)this.preInstallArray[i + 2];
               Properties prop = (Properties)this.preInstallArray[i + 3];
               if (!fileName.equals("inf.xml") && !this.alreadyCompletedClasses.contains(fileName)) {
                  out.info(CommonUtil.getString("Executing class:") + fileName);
                  String preInstall = "PreInstall";
                  String dir = this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion + File.separator;
                  if (!this.contextDir.equals("NoContext")) {
                     dir = dir + this.contextDir + File.separator;
                     if (fileName.startsWith(this.contextDir)) {
                        fileName = fileName.substring(this.contextDir.length() + 1);
                     }
                  }

                  dir = dir + preInstall + File.separator;
                  new File(dir).mkdir();
                  boolean preSuccess = this.contextPreInstallation(preInstall, fileName, dir, prop, depenList, depenClassPath, i + 4);
                  if (!preSuccess) {
                     UpdateManager.getUpdateState().setErrorCode(100);
                     out.info(CommonUtil.getString("ERROR CODE") + "     : " + 100);
                     out.info(CommonUtil.getString("ERROR IN") + "       : " + CommonUtil.getString("Pre install"));
                     out.info(CommonUtil.getString("ERROR IN CLASS") + " : " + fileName);
                     return false;
                  }

                  UpdateManager.getUpdateState().setCurrentClassStats(preSuccess, System.currentTimeMillis());
               }
            } catch (Exception var13) {
               out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Error in pre invocation"), (Throwable)var13);
               return false;
            }

            prg = 20 * this.intForPre / size;
            this.showStatus(header, "", prg);
         }

         return true;
      }
   }

   public boolean contextPreInstallation(
      String prePostDir, String zipFileName, String dir, Properties prop, ArrayList dependentClassesList, ArrayList classPathList, int classIndex
   ) {
      String backupDir = dir;
      String className = null;
      String depenFile = null;

      try {
         className = CommonUtil.convertfilenameToOsFilename(zipFileName);
         CommonUtil.createAllSubDirectories(backupDir + className);
         this.zipFileEntry = this.zipFile.getEntry(zipFileName);
         InputStream zipFileInputStream = null;
         if (this.zipFileEntry != null) {
            zipFileInputStream = this.zipFile.getInputStream(this.zipFileEntry);
            this.writeFile(zipFileInputStream, backupDir + className);
         }

         if (dependentClassesList != null) {
            int size = dependentClassesList.size();

            for (int i = 0; i < size; i++) {
               depenFile = (String)dependentClassesList.get(i);
               className = CommonUtil.convertfilenameToOsFilename(depenFile);
               CommonUtil.createAllSubDirectories(backupDir + className);
               this.zipFileEntry = this.zipFile.getEntry(depenFile);
               zipFileInputStream = this.zipFile.getInputStream(this.zipFileEntry);
               this.writeFile(zipFileInputStream, backupDir + className);
            }
         }

         zipFileInputStream.close();
      } catch (NullPointerException var61) {
         String depenError = CommonUtil.getString("Dependent File")
            + " "
            + depenFile
            + " "
            + CommonUtil.getString("Not found in pre invocation")
            + " "
            + zipFileName;
         this.displayError(depenError);
         this.logg.fail(depenError, var61);
         out.log(Level.SEVERE, "ERR:" + depenError + " ", (Throwable)var61);
         return false;
      } catch (Exception var62) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Error in pre invocation:") + zipFileName, (Throwable)var62);
         return false;
      }

      if (zipFileName.endsWith(".class")) {
         try {
            zipFileName = CommonUtil.convertfilenameToOsFilename(zipFileName);
            int index = zipFileName.lastIndexOf(".class");
            int lastIndex = zipFileName.lastIndexOf(File.separator);
            String backupDirName = zipFileName.substring(lastIndex + 1);
            zipFileName = zipFileName.substring(0, index);
            backupDirName = CommonUtil.convertfilenameToOsFilename(backupDirName);
            if (File.separator.equals("/")) {
               zipFileName = zipFileName.replace('/', '.');
            } else {
               zipFileName = zipFileName.replace('\\', '.');
            }

            List<URL> classPathUrls = new ArrayList<>();
            int s = dependentClassesList.size();

            for (int j = 0; j < s; j++) {
               String cp = (String)dependentClassesList.get(j);
               cp = CommonUtil.convertfilenameToOsFilename(cp);
               if (new File(backupDir + File.separator + cp).isDirectory()) {
                  UpdateManagerClassLoader.addAllJarFilesOfFolderToList(new File(backupDir + File.separator + cp), classPathUrls);
               }

               if (!new File(backupDir + File.separator + cp).getName().endsWith(".zip")) {
                  classPathUrls.add(new File(backupDir + File.separator + cp).toURI().toURL());
               }
            }

            boolean isJarsLoadedFromClasspathEntries = false;
            Path classPathConf_Path = Paths.get(this.dirToUnzip, "conf", "classpath.conf");
            if (classPathConf_Path.toFile().exists()) {
               Properties pathProperties = new Properties();

               try (InputStream is = new FileInputStream(classPathConf_Path.toFile())) {
                  pathProperties.load(is);
               }

               for (Object key : pathProperties.keySet()) {
                  String dirName = pathProperties.getProperty((String)key);
                  Path folderPath = Paths.get(this.dirToUnzip, dirName);
                  UpdateManagerClassLoader.addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
               }
            } else if (classPathList != null && !classPathList.isEmpty()) {
               isJarsLoadedFromClasspathEntries = true;

               for (Object classPathEntry : classPathList) {
                  if (!Paths.get(this.dirToUnzip, classPathEntry.toString()).toString().endsWith(".zip")) {
                     classPathUrls.add(Paths.get(this.dirToUnzip, (String)classPathEntry).toUri().toURL());
                  }
               }
            } else {
               Path folderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "lib");
               UpdateManagerClassLoader.addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
               folderPath = Paths.get(UpdateManagerUtil.getHomeDirectory(), "server", "default", "lib");
               UpdateManagerClassLoader.addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
            }

            if (!isJarsLoadedFromClasspathEntries) {
               Path binFolderPath = Paths.get(this.dirToUnzip, "bin");
               UpdateManagerClassLoader.addAllJarFilesOfFolderToList(binFolderPath.toFile(), classPathUrls);
            }

            File f = new File(backupDir);
            classPathUrls.add(f.toURI().toURL());
            URL[] urlarr = new URL[classPathUrls.size()];

            for (int i = 0; i < classPathUrls.size(); i++) {
               urlarr[i] = classPathUrls.get(i);
               URLConnection urlConn = urlarr[i].openConnection();
               urlConn.setDefaultUseCaches(false);
            }

            URLClassLoader urlclsldr = null;
            Object[] filesToModify = null;

            String errorMessage;
            int type;
            try {
               urlclsldr = new URLClassLoader(urlarr);
               Thread.currentThread().setContextClassLoader(urlclsldr);
               Class preClass = urlclsldr.loadClass(zipFileName);
               Object preObj = preClass.newInstance();
               Method isfbp = preClass.getMethod("isFilesToBeBackedUp", null);
               Boolean bol = (Boolean)isfbp.invoke(preObj, null);
               boolean isFilesToBeBackedUp = bol;
               if (isFilesToBeBackedUp) {
                  Method gftm = preClass.getMethod("getFilesToModify", null);
                  filesToModify = (Object[])gftm.invoke(preObj, null);
                  this.moveBackupFiles(filesToModify, backupDir + backupDirName);
               }

               Properties p = null;
               if (prop == null) {
                  p = new Properties();
               } else {
                  p = prop;
               }

               p.put("product", this.confProductName);
               p.put("version", this.confProductVersion);
               p.put("home", this.dirToUnzip);
               p.put("mode", String.valueOf(this.GUI));
               p.put("patchversion", this.installDetail.getPatchVersion());
               p.put("context", this.contextDir);
               JDialog jd = null;
               if ((jd = UpdateManagerUtil.getParent()) != null) {
                  p.put("parentDialog", jd);
               }

               Class[] constArgs = new Class[]{p.getClass()};
               Method init = preClass.getMethod("install", constArgs);
               Object[] constArgsVal = new Object[]{p};
               Integer returnValue = (Integer)init.invoke(preObj, constArgsVal);
               type = returnValue;
               Method gem = preClass.getMethod("getErrorMsg", null);
               errorMessage = (String)gem.invoke(preObj, null);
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
               return true;
            } else if (type == 2) {
               return this.failureRevertAll(this.preInstallArray, prePostDir, errorMessage, classIndex, filesToModify);
            } else if (type == 3) {
               return this.failureRevertContinue(prePostDir, filesToModify, backupDirName);
            } else if (type == 4) {
               return this.failureRevertAllContinue(this.preInstallArray, prePostDir, classIndex, filesToModify);
            } else if (type == 9) {
               return this.failureRevertAbsolute(this.preInstallArray, prePostDir, errorMessage, classIndex);
            } else {
               this.displayError(CommonUtil.getString(MessageConstants.PRE_INVOCATION_CONSTANT_UNDEFINED));
               return false;
            }
         } catch (ClassNotFoundException var59) {
            out.log(Level.SEVERE, "ERR" + this.unexpectedError, (Throwable)var59);
            this.logg.fail(CommonUtil.getString(this.unexpectedError), var59);
            this.displayError(this.unexpectedError);
            return false;
         } catch (Exception var60) {
            out.log(Level.SEVERE, "ERR" + this.unexpectedError, (Throwable)var60);
            this.logg.fail(CommonUtil.getString(this.unexpectedError), var60);
            this.displayError(this.unexpectedError);
            return false;
         }
      } else {
         return true;
      }
   }

   private boolean failureRevertAll(Object[] array, String dir, String error, int index, Object[] filesToModify) {
      System.setProperty("FAILURE_REVERT_ABSOLUTE", "false");
      boolean bool = this.revert(array, dir, index, filesToModify);
      Toolkit.getDefaultToolkit().beep();
      this.displayError(error);
      return false;
   }

   private boolean failureRevertContinue(String dir, Object[] filesToModify, String backupDirName) {
      System.setProperty("FAILURE_REVERT_ABSOLUTE", "false");
      return this.revertPreInstallClasses(dir, filesToModify, backupDirName);
   }

   private boolean failureRevertAllContinue(Object[] array, String dir, int index, Object[] filesToModify) {
      System.setProperty("FAILURE_REVERT_ABSOLUTE", "false");
      return this.revert(array, dir, index, filesToModify);
   }

   private boolean failureRevertComplete(Object[] array, String dir, String error, int index, Object[] filesToModify) {
      System.setProperty("FAILURE_REVERT_ABSOLUTE", "false");
      boolean bool = this.revert(array, dir, index, filesToModify);
      if (this.GUI) {
         UpdateManagerUtil.setErrorMessage(error);
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
         UpdateManagerUtil.startFailureCompletion();
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_IN_PROGRESS);
         UpdateManagerUtil.startInstallFailureAnimation();
      } else {
         ConsoleOut.println("\n" + error);
      }

      RevertPatch revertPatch = new RevertPatch(this.installDetail, this.GUI, true);
      String rversion = this.currentVersion;
      String name = null;
      LoggingUtil logg = new LoggingUtil();
      String dirName = this.dirToUnzip + File.separator + "Patch" + File.separator + "logs";
      File t = new File(dirName);
      if (!t.isDirectory()) {
         t.mkdir();
      }

      if (this.contextDir.equals("NoContext")) {
         name = rversion + "Rlog.txt";
      } else {
         name = rversion + this.contextDir + "Rlog.txt";
      }

      logg.init(dirName + File.separator + name);
      revertPatch.readInfoFile(rversion, this.contextDir, logg);
      UpdateManager.getUpdateState().setCurrentState(13, System.currentTimeMillis());
      revertPatch.startReverting();
      UpdateManager.getUpdateState().setCurrentState(15, System.currentTimeMillis());
      revertPatch.compressEEARAfterReverting();
      revertPatch.deleteBackupDir();
      String specsFile = this.dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      File specsInf = new File(specsFile);
      if (specsInf.isFile()) {
         VersionProfile vprofile = VersionProfile.getInstance();
         vprofile.readDocument(specsFile, false, false);
         String[] contextList = vprofile.getTheContext(rversion);
         if (contextList != null) {
            int conLength = contextList.length;

            for (int j = conLength; j > 0; j--) {
               String rcontext = contextList[j - 1];

               try {
                  String logName = null;
                  if (rcontext.equals("NoContext")) {
                     logName = rversion + "Rlog.txt";
                  } else {
                     logName = rversion + rcontext + "Rlog.txt";
                  }

                  logg.init(dirName + File.separator + logName);
               } catch (Exception var21) {
                  out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Error while reverting"), (Throwable)var21);
               }

               revertPatch.readInfoFile(rversion, rcontext, logg);
               UpdateManager.getUpdateState().setCurrentState(13, System.currentTimeMillis());
               revertPatch.startReverting();
               UpdateManager.getUpdateState().setCurrentState(15, System.currentTimeMillis());
               revertPatch.compressEEARAfterReverting();
               revertPatch.deleteBackupDir();
            }
         }

         String patchType = vprofile.getTheAdditionalDetail(rversion, "Type");
         if (patchType == null) {
            patchType = "SP";
         }

         vprofile.removeVersion(rversion, specsFile, patchType);
      }

      String patchFileName = this.installDetail.getPatchFileNamePath();
      patchFileName = patchFileName.substring(patchFileName.lastIndexOf(File.separator) + 1);
      File patchFile = new File(this.dirToUnzip + File.separator + "Patch" + File.separator + patchFileName);
      if (patchFile.exists()) {
         patchFile.delete();
      }

      UpdateManager.reset(false);
      if (this.GUI) {
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
         UpdateManagerUtil.startInstallFailureAnimationCompletion();
         UpdateManagerUtil.updateTheInstallUI();
      } else {
         UpdateManagerUtil.updateTheFailureInCMD();
      }

      return false;
   }

   private boolean failureRevertAbsolute(Object[] array, String dir, String error, int index) {
      System.setProperty("FAILURE_REVERT_ABSOLUTE", "true");
      if (this.GUI) {
         UpdateManagerUtil.setErrorMessage(error);
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
         UpdateManagerUtil.startFailureCompletion();
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_IN_PROGRESS);
         UpdateManagerUtil.startInstallFailureAnimation();
      } else {
         ConsoleOut.println("\n" + error);
      }

      RevertPatch revertPatch = new RevertPatch(this.installDetail, this.GUI, true);
      String rversion = this.currentVersion;
      String name = null;
      LoggingUtil logg = new LoggingUtil();
      String dirName = this.dirToUnzip + File.separator + "Patch" + File.separator + "logs";
      File t = new File(dirName);
      if (!t.isDirectory()) {
         t.mkdir();
      }

      if (this.contextDir.equals("NoContext")) {
         name = rversion + "Rlog.txt";
      } else {
         name = rversion + this.contextDir + "Rlog.txt";
      }

      logg.init(dirName + File.separator + name);
      revertPatch.readInfoFile(rversion, this.contextDir, logg);
      UpdateManager.getUpdateState().setCurrentState(14, System.currentTimeMillis());
      boolean isPostInvocationSuccess = revertPatch.revertPostInvocationClasses(this.intForPost);
      if (!isPostInvocationSuccess) {
         return false;
      } else {
         if (!dir.equals("PreInstall")) {
            UpdateManager.getUpdateState().setCurrentState(13, System.currentTimeMillis());
            revertPatch.startReverting();
         }

         UpdateManager.getUpdateState().setCurrentState(15, System.currentTimeMillis());
         revertPatch.compressEEARAfterReverting();
         UpdateManager.getUpdateState().setCurrentState(10, System.currentTimeMillis());
         boolean isPreInvocationSuccess = revertPatch.revertPreInvocationClasses(this.intForPre);
         if (!isPreInvocationSuccess) {
            return false;
         } else {
            revertPatch.deleteBackupDir();
            String specsFile = this.dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
            File specsInf = new File(specsFile);
            if (specsInf.isFile()) {
               VersionProfile vprofile = VersionProfile.getInstance();
               vprofile.readDocument(specsFile, false, false);
               String[] contextList = vprofile.getTheContext(rversion);
               if (contextList != null) {
                  int conLength = contextList.length;

                  for (int j = conLength; j > 0; j--) {
                     String rcontext = contextList[j - 1];

                     try {
                        String logName = null;
                        if (rcontext.equals("NoContext")) {
                           logName = rversion + "Rlog.txt";
                        } else {
                           logName = rversion + rcontext + "Rlog.txt";
                        }

                        logg.init(dirName + File.separator + logName);
                     } catch (Exception var21) {
                        out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Error while reverting"), (Throwable)var21);
                     }

                     revertPatch.readInfoFile(rversion, rcontext, logg);
                     UpdateManager.getUpdateState().setCurrentState(14, System.currentTimeMillis());
                     isPostInvocationSuccess = revertPatch.revertPostInvocationClasses(this.intForPost);
                     if (!isPostInvocationSuccess) {
                        return false;
                     }

                     if (!dir.equals("PreInstall")) {
                        UpdateManager.getUpdateState().setCurrentState(13, System.currentTimeMillis());
                        revertPatch.startReverting();
                     }

                     UpdateManager.getUpdateState().setCurrentState(15, System.currentTimeMillis());
                     revertPatch.compressEEARAfterReverting();
                     UpdateManager.getUpdateState().setCurrentState(10, System.currentTimeMillis());
                     isPreInvocationSuccess = revertPatch.revertPreInvocationClasses(this.intForPre);
                     if (!isPreInvocationSuccess) {
                        return false;
                     }

                     revertPatch.deleteBackupDir();
                  }
               }

               String patchType = vprofile.getTheAdditionalDetail(rversion, "Type");
               if (patchType == null) {
                  patchType = "SP";
               }

               vprofile.removeVersion(rversion, specsFile, patchType);
            }

            String patchFileName = this.installDetail.getPatchFileNamePath();
            patchFileName = patchFileName.substring(patchFileName.lastIndexOf(File.separator) + 1);
            File patchFile = new File(this.dirToUnzip + File.separator + "Patch" + File.separator + patchFileName);
            if (patchFile.exists()) {
               patchFile.delete();
            }

            UpdateManager.reset(false);
            if (this.GUI) {
               UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
               UpdateManagerUtil.startInstallFailureAnimationCompletion();
               UpdateManagerUtil.updateTheInstallUI();
            } else {
               UpdateManagerUtil.updateTheFailureInCMD();
            }

            return false;
         }
      }
   }

   private void moveBackupFiles(Object[] aList, String backupDir) {
      if (aList != null) {
         for (int i = 0; i < aList.length; i++) {
            try {
               String fileName = (String)aList[i];
               fileName = CommonUtil.convertfilenameToOsFilename(fileName);
               File file = null;
               file = new File(this.dirToUnzip + File.separator + fileName);
               int dataRead = 1;
               byte[] data = new byte[10240];
               if (file.exists()) {
                  FileInputStream input = new FileInputStream(file);
                  CommonUtil.createAllSubDirectories(backupDir + File.separator + fileName);
                  FileOutputStream output = new FileOutputStream(backupDir + File.separator + fileName);

                  while (dataRead != -1) {
                     dataRead = input.read(data);
                     if (dataRead == -1) {
                        break;
                     }

                     output.write(data, 0, dataRead);
                  }

                  input.close();
                  output.flush();
                  output.close();
                  FileInputStream var13 = null;
                  Object var14 = null;
               }
            } catch (Exception var10) {
               out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while taking backup for pre invokation classes"), (Throwable)var10);
            }
         }
      }
   }

   private boolean revert(Object[] array, String dir, int classIndex, Object[] filesToModify) {
      Object[] obj = array;
      int size = array.length;

      for (int i = 0; i < classIndex; i += 4) {
         try {
            String preFileName = null;
            preFileName = (String)obj[i];
            if (File.separator.equals("/")) {
               preFileName = preFileName.replace('\\', '/');
            } else {
               preFileName = preFileName.replace('/', '\\');
            }

            int lastIndex = preFileName.lastIndexOf(File.separator);
            String backupDirName = preFileName.substring(lastIndex + 1);
            this.revertPreInstallClasses(dir, filesToModify, backupDirName);
         } catch (Exception var11) {
            out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while reverting pre/post invokation classes"), (Throwable)var11);
            return false;
         }
      }

      return true;
   }

   public boolean revertPreInstallClasses(String dir, Object[] filesToModify, String backupDirName) {
      if (filesToModify == null) {
         return true;
      } else {
         String dirPath = null;
         String prePostDir = dir;

         for (int i = 0; i < filesToModify.length; i++) {
            try {
               if (this.contextDir.equals("NoContext")) {
                  dirPath = this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion + File.separator + prePostDir + File.separator;
               } else {
                  dirPath = this.dirToUnzip
                     + File.separator
                     + "Patch"
                     + File.separator
                     + this.currentVersion
                     + File.separator
                     + this.contextDir
                     + File.separator
                     + prePostDir
                     + File.separator;
               }

               String fileName = (String)filesToModify[i];
               File file = null;
               file = new File(dirPath + File.separator + backupDirName + File.separator + fileName);
               int dataRead = 1;
               byte[] data = new byte[10240];
               if (file.exists()) {
                  FileInputStream input = null;
                  FileOutputStream output = null;

                  try {
                     input = new FileInputStream(file);
                     output = new FileOutputStream(this.dirToUnzip + File.separator + fileName);

                     while (dataRead != -1) {
                        dataRead = input.read(data);
                        if (dataRead == -1) {
                           break;
                        }

                        output.write(data, 0, dataRead);
                     }
                  } finally {
                     if (input != null) {
                        input.close();
                     }

                     if (output != null) {
                        output.flush();
                        output.close();
                     }
                  }
               }
            } catch (Exception var17) {
               out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while reverting backup for pre invokation classes"), (Throwable)var17);
               return false;
            }
         }

         if (Paths.get(dirPath, backupDirName).toFile().exists()) {
            CommonUtil.deleteFiles(dirPath + File.separator + backupDirName);
         }

         return true;
      }
   }

   public boolean startUnzipping() {
      this.installEEARFiles();
      int size = this.fileGrpVector.size();
      if (this.GUI) {
      }

      for (int i = 0; i < size; i++) {
         FileGroup filgrp = (FileGroup)this.fileGrpVector.elementAt(i);
         Vector fgFileNames = filgrp.getFileNameVector();
         Vector jarFileNames = filgrp.getJarNameVector();
         List<String> tempWritableFiles = filgrp.getTempWritableFiles();

         try {
            if (jarFileNames.size() != 0) {
               String jarFileName = null;

               try {
                  for (int a = 0; a < jarFileNames.size(); a++) {
                     jarFileName = (String)jarFileNames.elementAt(a);
                     if (!this.contextDir.equals("NoContext") && jarFileName.startsWith(this.contextDir)) {
                        jarFileName = jarFileName.substring(this.contextDir.length() + 1);
                     }

                     jarFileName = CommonUtil.convertfilenameToOsFilename(jarFileName);
                     if (!new File(this.dirToUnzip + File.separator + jarFileName).exists()) {
                        String fgFileName = (String)fgFileNames.elementAt(0);
                        if (fgFileName.endsWith(".ujar")) {
                           FileNotFoundException fnfe = new FileNotFoundException(jarFileName);
                           String errMsg = CommonUtil.getString("ERR: File not found in the product ") + "\n";
                           out.log(Level.SEVERE, errMsg, (Throwable)fnfe);
                           return this.fileUpdateFailureHandler((Vector)this.fileGrpVector.clone(), i, true, jarFileName, null);
                        }
                     } else {
                        String message = "Going to update the " + jarFileName + " contents";
                        out.info(message);
                        this.logg.log(message);
                        String progressFileName = jarFileName.substring(jarFileName.lastIndexOf(File.separator) + 1);
                        int prg = 30 + 8 * (i + 1) / size * (a + 1) / jarFileNames.size();
                        this.showStatus("Applying File Changes", progressFileName, prg);
                        String fgFileName = (String)fgFileNames.elementAt(0);
                        label386:
                        if (fgFileName.endsWith(".ujar")) {
                           this.zipFileEntry = this.zipFile.getEntry(fgFileName);

                           boolean var66;
                           try (InputStream unzipper = this.zipFile.getInputStream(this.zipFileEntry)) {
                              Path filePath = Paths.get(this.dirToUnzip, "patchtemp", "jarpatch", fgFileName);
                              if (!filePath.toFile()
                                 .getCanonicalPath()
                                 .startsWith(Paths.get(this.dirToUnzip, "patchtemp", "jarpatch").toFile().getCanonicalPath())) {
                                 throw new IOException("Entry is outside of the target dir: " + filePath.toFile().getName());
                              }

                              CommonUtil.createAllSubDirectories(filePath.toString());
                              boolean res = this.writeFile(unzipper, filePath.toString());
                              if (res) {
                                 this.jarUpdater.addSkipJarEntries(filgrp.getDeletedFiles());
                                 this.jarUpdater.updateTheJarFile(fgFileName, jarFileName, this.dirToUnzip);
                                 break label386;
                              }

                              var66 = this.fileUpdateFailureHandler((Vector)this.fileGrpVector.clone(), i, true, jarFileName, null);
                           }

                           return var66;
                        }

                        this.jarUpdater.jarUpdatedJar(jarFileName);
                        this.jarUpdater.copyUpdatedJarFile(jarFileName, this.dirToUnzip + File.separator + jarFileName);
                     }
                  }
               } catch (Exception var39) {
                  out.log(Level.SEVERE, "ERR:" + this.corruptMessage, (Throwable)var39);
                  this.logg.fail(CommonUtil.getString(this.corruptMessage), var39);
                  if (this.GUI) {
                     UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
                     UpdateManagerUtil.setInstallCorruptMainLabelMessage(CommonUtil.getString(this.corruptMessage), " ");
                     UpdateManagerUtil.setDefaultCursor();
                  } else {
                     ConsoleOut.println(CommonUtil.getString(this.corruptMessage));
                  }

                  return this.fileUpdateFailureHandler((Vector)this.fileGrpVector.clone(), i, true, jarFileName, null);
               }
            } else {
               String zipFileName = "";

               for (int q = 0; q < fgFileNames.size(); q++) {
                  try {
                     String fileName = (String)fgFileNames.elementAt(q);
                     this.zipFileEntry = this.zipFile.getEntry(fileName);
                     if (!this.zipFileEntry.isDirectory()) {
                        zipFileName = this.zipFileEntry.getName();
                        if (!zipFileName.equals("inf.xml")) {
                           boolean containsTempWritableFiles = tempWritableFiles.contains(zipFileName);
                           zipFileName = CommonUtil.convertfilenameToOsFilename(zipFileName);
                           InputStream unzipper = this.zipFile.getInputStream(this.zipFileEntry);
                           if (!this.contextDir.equals("NoContext") && zipFileName.startsWith(this.contextDir)) {
                              zipFileName = zipFileName.substring(this.contextDir.length() + 1);
                           }

                           out.info(zipFileName);
                           this.logg.log(zipFileName);
                           String progressFileName = zipFileName.substring(zipFileName.lastIndexOf(File.separator) + 1);
                           int prg = 38 + 12 * (i + 1) / size * (q + 1) / fgFileNames.size();
                           this.showStatus("Applying File Changes", progressFileName, prg);
                           File f = Paths.get(this.dirToUnzip, zipFileName).toFile();
                           if (!f.getCanonicalPath().startsWith(new File(this.dirToUnzip).getCanonicalPath())) {
                              throw new IOException("Entry is outside of the target dir: " + f.getName());
                           }

                           CommonUtil.createAllSubDirectories(this.dirToUnzip + File.separator + zipFileName);
                           if (containsTempWritableFiles && !Files.isWritable(f.toPath())) {
                              FileUtil.modifyFilePermission(f.toPath().toString(), false);
                           }

                           boolean res = this.writeFile(unzipper, Paths.get(this.dirToUnzip, zipFileName).toFile().getCanonicalPath());
                           if (containsTempWritableFiles && Files.isWritable(f.toPath())) {
                              FileUtil.modifyFilePermission(f.toPath().toString(), true);
                           }

                           if (!res) {
                              return this.fileUpdateFailureHandler((Vector)this.fileGrpVector.clone(), i, false, this.zipFileEntry.getName(), null);
                           }

                           if (!FileUtil.isFileExists(f, f.getName())) {
                              for (File existingFile : f.getParentFile().listFiles()) {
                                 if (existingFile.isFile() && existingFile.getName().equalsIgnoreCase(f.getName())) {
                                    existingFile.renameTo(f);
                                 }
                              }
                           }

                           if ((System.getProperty("os.name").startsWith("Linux") || System.getProperty("os.name").startsWith("Sun"))
                              && (zipFileName.endsWith(".sh") || zipFileName.endsWith(".bin"))) {
                              FileUtil.setLinuxExecutablePermission(Paths.get(this.dirToUnzip, zipFileName).toString(), "777");
                              this.updatedShList.add(zipFileName);
                           }
                        }
                     }
                  } catch (Exception var40) {
                     out.log(Level.SEVERE, "ERR:" + this.corruptMessage, (Throwable)var40);
                     this.logg.fail(CommonUtil.getString(this.corruptMessage), var40);
                     if (this.GUI) {
                        UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
                        UpdateManagerUtil.setInstallCorruptMainLabelMessage(CommonUtil.getString(this.corruptMessage), " ");
                        UpdateManagerUtil.setDefaultCursor();
                     } else {
                        ConsoleOut.println(CommonUtil.getString(this.corruptMessage));
                     }

                     return this.fileUpdateFailureHandler((Vector)this.fileGrpVector.clone(), i, false, zipFileName, null);
                  }
               }
            }
         } catch (Exception var41) {
            out.log(Level.SEVERE, "ERR:" + this.corruptMessage, (Throwable)var41);
            this.logg.fail(CommonUtil.getString(this.corruptMessage), var41);
            if (this.GUI) {
               UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
               UpdateManagerUtil.setInstallCorruptMainLabelMessage(CommonUtil.getString(this.corruptMessage), " ");
               UpdateManagerUtil.setDefaultCursor();
            } else {
               ConsoleOut.println(CommonUtil.getString(this.corruptMessage));
            }

            UpdateManagerUtil.setExitStatus(1);
            return this.fileUpdateFailureHandler((Vector)this.fileGrpVector.clone(), i, false, null, null);
         }
      }

      Set<String> deletedFiles = new TreeSet<>();

      for (String jarName : this.jarEntriesToBeDeleted.keySet()) {
         try {
            String osSpecificjarName = CommonUtil.convertfilenameToOsFilename(jarName);
            String msg = "Deleting entries from jar file, " + jarName;
            out.info(msg);
            this.logg.log(msg);
            Path filePathx = Paths.get(this.dirToUnzip, "patchtemp", "jarpatch", jarName);
            if (!filePathx.toFile().getCanonicalPath().startsWith(Paths.get(this.dirToUnzip, "patchtemp", "jarpatch").toFile().getCanonicalPath())) {
               throw new IOException("Entry is outside of the target dir: " + filePathx.toFile().getName());
            }

            CommonUtil.createAllSubDirectories(this.dirToUnzip + File.separator + "patchtemp" + File.separator + "jarpatch" + File.separator + jarName);
            this.jarUpdater.addSkipJarEntries(this.jarEntriesToBeDeleted.get(jarName));
            this.jarUpdater.updateTheJarFile(jarName, osSpecificjarName, this.dirToUnzip);
            this.jarUpdater.jarUpdatedJar(osSpecificjarName);
            this.jarUpdater.copyUpdatedJarFile(osSpecificjarName, this.dirToUnzip + File.separator + osSpecificjarName);
         } catch (Exception var36) {
            out.log(Level.SEVERE, "ERR:" + var36.getMessage(), (Throwable)var36);
            this.logg.fail(CommonUtil.getString(var36.getMessage()), var36);
            if (this.GUI) {
               UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
               UpdateManagerUtil.setInstallCorruptMainLabelMessage(CommonUtil.getString(var36.getMessage()), " ");
               UpdateManagerUtil.setDefaultCursor();
            } else {
               ConsoleOut.println(CommonUtil.getString(var36.getMessage()));
            }

            UpdateManagerUtil.setExitStatus(1);
            return this.fileUpdateFailureHandler((Vector)this.fileGrpVector.clone(), -1, false, jarName, deletedFiles);
         }
      }

      int fileIndex = 0;

      for (String deletedFileName : this.filesToBeDeleted) {
         File fileToBeDeleted = new File(this.dirToUnzip + File.separator + deletedFileName);
         if (FileUtil.isFileExists(fileToBeDeleted, fileToBeDeleted.getName())) {
            try {
               this.showStatus("Removing", deletedFileName, 50 + 5 * (fileIndex + 1) / this.filesToBeDeleted.size());
               if (fileToBeDeleted.isDirectory()) {
                  this.deleteDir(fileToBeDeleted);
                  this.deleteEmptyDir(fileToBeDeleted.getParentFile());
               } else {
                  Files.deleteIfExists(Paths.get(this.dirToUnzip, deletedFileName));
                  out.info("Removed : " + deletedFileName);
                  this.logg.log("Removed : " + deletedFileName);
                  this.deleteEmptyDir(Paths.get(this.dirToUnzip, deletedFileName).getParent().toFile());
               }
            } catch (IOException var35) {
               out.log(Level.SEVERE, "ERR:" + var35.getMessage(), (Throwable)var35);
               this.logg.fail(CommonUtil.getString(var35.getMessage()), var35);
               if (this.GUI) {
                  UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
                  UpdateManagerUtil.setInstallCorruptMainLabelMessage(CommonUtil.getString(var35.getMessage()), " ");
                  UpdateManagerUtil.setDefaultCursor();
               } else {
                  ConsoleOut.println(CommonUtil.getString(var35.getMessage()));
               }

               UpdateManagerUtil.setExitStatus(1);
               return this.fileUpdateFailureHandler((Vector)this.fileGrpVector.clone(), -1, false, deletedFileName, deletedFiles);
            }

            deletedFiles.add(deletedFileName);
         }

         fileIndex++;
      }

      out.info("All file level changes applied sucessfully. Going to clean up temp directory.");

      try {
         FileUtil.deleteFiles(Paths.get(this.dirToUnzip, "patchtemp").toString());
      } catch (IOException | RuntimeException var34) {
      }

      return true;
   }

   private void deleteDir(File dir) {
      if (dir.exists()) {
         if (dir.isDirectory()) {
            for (File f : dir.listFiles()) {
               this.deleteDir(f);
            }
         }

         String name = dir.getName();

         try {
            name = dir.getCanonicalPath().substring(new File(this.dirToUnzip).getCanonicalPath().length() + 1);
            Files.delete(dir.toPath());
            out.info("Removed : " + name);
            this.logg.log("Removed : " + name);
         } catch (IOException var6) {
            out.info("Removing : " + name + "[FAILED]");
            this.logg.log("Removing : " + name + "[FAILED]");
            throw new IllegalArgumentException(var6);
         }
      }
   }

   private void deleteEmptyDir(File dirToDel) {
      if (dirToDel.exists()) {
         int len = dirToDel.listFiles().length;
         if (len == 0) {
            String name = dirToDel.getName();

            try {
               name = dirToDel.getCanonicalPath().substring(new File(this.dirToUnzip).getCanonicalPath().length() + 1);
               Files.delete(dirToDel.toPath());
               out.info("Removed : " + name);
               this.logg.log("Removed : " + name);
               this.deleteEmptyDir(dirToDel.getParentFile());
            } catch (IOException var5) {
               out.info("Removing : " + name + "[FAILED]");
               this.logg.log("Removing : " + name + "[FAILED]");
               throw new IllegalArgumentException(var5);
            }
         }
      }
   }

   public void extractBaseEEARFiles() {
      JarExtractor jarext = new JarExtractor();
      if (this.zipfg.size() != 0) {
         int s = this.zipfg.size();
         String archiveName = "";

         for (int a = 0; a < s; a++) {
            ZipFileGroup zip = null;
            zip = (ZipFileGroup)this.zipfg.get(a);
            archiveName = zip.getZipName();
            File f = new File(this.dirToUnzip + File.separator + archiveName);
            if (!f.exists()) {
               try {
                  f.createNewFile();
               } catch (IOException var10) {
                  throw new RuntimeException(var10);
               }
            }

            File dest = new File(this.dirToUnzip + File.separator + "eeartemp" + File.separator + archiveName);
            if (f.isDirectory()) {
               dest.mkdirs();
            }

            try {
               if (!f.isDirectory()) {
                  JarExtractor.extract(f, dest);
               } else {
                  this.jarUpdater.revertEEARFiles(f, dest);
               }
            } catch (Exception var9) {
               out.log(Level.SEVERE, "Exception occured while extracting EEAR file, \"" + archiveName + "\"", (Throwable)var9);
               throw new IllegalArgumentException(var9);
            }
         }
      }
   }

   public void compressUpdatedEEARFiles() {
      if (this.zipfg.size() != 0) {
         int s = this.zipfg.size();
         String archiveName = "";

         for (int a = 0; a < s; a++) {
            ZipFileGroup zip = null;
            zip = (ZipFileGroup)this.zipfg.get(a);
            archiveName = zip.getZipName();
            JarCompressor jarcom = new JarCompressor();
            File f = new File(this.dirToUnzip + File.separator + "eeartemp" + File.separator + archiveName);
            File dest = new File(this.dirToUnzip + File.separator + archiveName);
            if (f.isDirectory()) {
               dest.mkdirs();
            }

            try {
               if (!dest.isDirectory()) {
                  JarCompressor.compress(f, dest);
               } else {
                  this.jarUpdater.revertEEARFiles(f, dest);
               }
            } catch (Exception var9) {
               ConsoleOut.println("Exception occured while compressing EEAR file : " + archiveName);
               var9.printStackTrace();
            }
         }
      }
   }

   public void installEEARFiles() {
      if (this.zipfg.size() != 0) {
         int s = this.zipfg.size();

         for (int a = 0; a < s; a++) {
            String zipName = "";
            ZipFileGroup zip = null;
            zip = (ZipFileGroup)this.zipfg.get(a);
            String archiveName = zip.getZipName();
            String dir = this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion + File.separator + this.contextDir;
            File f = null;

            for (int b = 0; b < zip.getFilesList().size(); b++) {
               this.zipFileEntry = this.zipFile.getEntry((String)zip.getFilesList().get(b));
               if (!this.zipFileEntry.isDirectory()) {
                  zipName = this.zipFileEntry.getName();
                  long fileSize = this.zipFileEntry.getSize();
                  if (!zipName.equals("inf.xml")) {
                     zipName = CommonUtil.convertfilenameToOsFilename(zipName);

                     try {
                        InputStream unzipper = this.zipFile.getInputStream(this.zipFileEntry);
                        if (!this.contextDir.equals("NoContext") && zipName.startsWith(this.contextDir)) {
                           zipName = zipName.substring(this.contextDir.length() + 1);
                        }

                        Unzipper.out.info(zipName);
                        this.logg.log(zipName);
                        f = new File(this.dirToUnzip + File.separator + "eeartemp" + File.separator + zipName);
                        if (!f.getCanonicalPath().startsWith(new File(this.dirToUnzip).getCanonicalPath() + File.separator + "eeartemp")) {
                           throw new IOException("Entry is outside of the target dir: " + zipName);
                        }

                        if (!f.exists()) {
                           BufferedWriter out = new BufferedWriter(new FileWriter(dir + File.separator + "newFiles", true));
                           out.write(f.getCanonicalPath().substring(f.getCanonicalPath().indexOf("eeartemp")) + "\n");
                           out.close();
                        }

                        CommonUtil.createAllSubDirectories(this.dirToUnzip + File.separator + "eeartemp" + File.separator + zipName);
                        this.writeFile(unzipper, Paths.get(this.dirToUnzip, "eeartemp", zipName).toFile().getCanonicalPath());
                     } catch (Exception var13) {
                        UpdateManagerUtil.haltOnInstallFailure();
                        ConsoleOut.println("Exception occured while updating EEAR file : " + archiveName);
                     }
                  }
               }
            }
         }
      }
   }

   public boolean invokePostInstallationClasses() {
      String header = "Post invocation in progress";
      this.moveTempFiles();
      out.info(CommonUtil.getString(header));
      this.updateMainLabelProgress(CommonUtil.getString(header), " ");
      int size = this.postInstallArray.length;
      if (size == 0) {
         out.info(CommonUtil.getString("No post invocation classes are present."));
         out.info(CommonUtil.getString("Copying the ppm file under Patch directory."));
         this.defaultPostInvocation();
         return true;
      } else {
         int prg = 56;

         for (int i = 0; i < size; i += 4) {
            this.showStatus(header, "", prg);
            this.intForPost += 4;

            try {
               String zipFileName = "";
               String fileName = (String)this.postInstallArray[i];
               UpdateManager.getUpdateState().setCurrentPrePostClassInProgress(fileName, System.currentTimeMillis());
               ArrayList depenList = (ArrayList)this.postInstallArray[i + 1];
               ArrayList depenClassPath = (ArrayList)this.postInstallArray[i + 2];
               Properties prop = (Properties)this.postInstallArray[i + 3];
               if (!fileName.equals("inf.xml") && !this.alreadyCompletedClasses.contains(fileName)) {
                  out.info(CommonUtil.getString("Executing class:") + fileName);
                  String postInstall = "PostInstall";
                  String dir = this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion + File.separator;
                  if (!this.contextDir.equals("NoContext")) {
                     dir = dir + this.contextDir + File.separator;
                     if (fileName.startsWith(this.contextDir)) {
                        fileName = fileName.substring(this.contextDir.length() + 1);
                     }
                  }

                  dir = dir + postInstall + File.separator;
                  new File(dir).mkdir();
                  boolean postSuccess = this.contextPostInstallation(postInstall, fileName, dir, prop, depenList, depenClassPath, i + 4);
                  if (!postSuccess) {
                     UpdateManager.getUpdateState().setErrorCode(200);
                     out.info(CommonUtil.getString("ERROR CODE") + "     : " + 200);
                     out.info(CommonUtil.getString("ERROR IN") + "       : " + CommonUtil.getString("Post install"));
                     out.info(CommonUtil.getString("ERROR IN CLASS") + " : " + fileName);
                     return false;
                  }

                  UpdateManager.getUpdateState().setCurrentClassStats(postSuccess, System.currentTimeMillis());
               }
            } catch (Exception var13) {
               out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Error in post invocation"), (Throwable)var13);
               return false;
            }

            prg = 55 + 45 * this.intForPost / size;
            this.showStatus(header, "", prg);
         }

         this.defaultPostInvocation();
         return true;
      }
   }

   public void closeZipFile() {
      try {
         this.zipFile.close();
      } catch (Exception var2) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception in Zip closing."), (Throwable)var2);
      }
   }

   public boolean contextPostInstallation(
      String postInstall, String zipFileName, String dir, Properties prop, ArrayList dependentClassesList, ArrayList classPathList, int classIndex
   ) {
      String backupDir = dir;
      String className = null;
      String depenFile = null;

      try {
         className = CommonUtil.convertfilenameToOsFilename(zipFileName);
         CommonUtil.createAllSubDirectories(backupDir + className);
         this.zipFileEntry = this.zipFile.getEntry(zipFileName);
         InputStream unzipper = null;
         if (this.zipFileEntry != null) {
            unzipper = this.zipFile.getInputStream(this.zipFileEntry);
            this.writeFile(unzipper, backupDir + className);
         }

         if (dependentClassesList != null) {
            int size = dependentClassesList.size();

            for (int i = 0; i < size; i++) {
               depenFile = (String)dependentClassesList.get(i);
               className = CommonUtil.convertfilenameToOsFilename(depenFile);
               CommonUtil.createAllSubDirectories(backupDir + className);
               this.zipFileEntry = this.zipFile.getEntry(depenFile);
               unzipper = this.zipFile.getInputStream(this.zipFileEntry);
               this.writeFile(unzipper, backupDir + className);
            }
         }

         unzipper.close();
      } catch (NullPointerException var61) {
         String depenError = CommonUtil.getString("Dependent File")
            + " "
            + depenFile
            + " "
            + CommonUtil.getString("Not found in post invocation")
            + " "
            + zipFileName;
         this.displayError(depenError);
         this.logg.fail(depenError, var61);
         out.log(Level.SEVERE, "ERR:" + depenError + " ", (Throwable)var61);
      } catch (Exception var62) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception in post installation."), (Throwable)var62);
      }

      if (zipFileName.endsWith(".class")) {
         try {
            zipFileName = CommonUtil.convertfilenameToOsFilename(zipFileName);
            int index = zipFileName.lastIndexOf(".class");
            int lastIndex = zipFileName.lastIndexOf(File.separator);
            String backupDirName = zipFileName.substring(lastIndex + 1);
            zipFileName = zipFileName.substring(0, index);
            if (File.separator.equals("/")) {
               zipFileName = zipFileName.replace('/', '.');
            } else {
               zipFileName = zipFileName.replace('\\', '.');
            }

            List<URL> classPathUrls = new ArrayList<>();
            int s = dependentClassesList.size();

            for (int j = 0; j < s; j++) {
               String cp = (String)dependentClassesList.get(j);
               cp = CommonUtil.convertfilenameToOsFilename(cp);
               if (!new File(backupDir + File.separator + cp).getName().endsWith(".zip")) {
                  classPathUrls.add(new File(backupDir + File.separator + cp).toURI().toURL());
               }
            }

            boolean isJarsLoadedFromClasspathEntries = false;
            Path classPathConf_Path = Paths.get(this.dirToUnzip, "conf", "classpath.conf");
            if (classPathConf_Path.toFile().exists()) {
               Properties pathProperties = new Properties();

               try (InputStream is = new FileInputStream(classPathConf_Path.toFile())) {
                  pathProperties.load(is);
               }

               for (Object key : pathProperties.keySet()) {
                  String dirName = pathProperties.getProperty((String)key);
                  Path folderPath = Paths.get(this.dirToUnzip, dirName);
                  UpdateManagerClassLoader.addAllJarFilesOfFolderToList(folderPath.toFile(), classPathUrls);
               }
            } else if (classPathList != null && !classPathList.isEmpty()) {
               isJarsLoadedFromClasspathEntries = true;

               for (Object classPathEntry : classPathList) {
                  if (!classPathEntry.toString().endsWith(".zip")) {
                     classPathUrls.add(Paths.get(this.dirToUnzip, (String)classPathEntry).toUri().toURL());
                  }
               }
            }

            if (!isJarsLoadedFromClasspathEntries) {
               Path binFolderPath = Paths.get(this.dirToUnzip, "bin");
               UpdateManagerClassLoader.addAllJarFilesOfFolderToList(binFolderPath.toFile(), classPathUrls);
            }

            File f = new File(backupDir);
            classPathUrls.add(f.toURI().toURL());
            URL[] urlarr = new URL[classPathUrls.size()];

            for (int i = 0; i < classPathUrls.size(); i++) {
               urlarr[i] = classPathUrls.get(i);
               URLConnection urlConn = urlarr[i].openConnection();
               urlConn.setDefaultUseCaches(false);
            }

            URLClassLoader urlclsldr = null;
            Object[] filesToModify = null;

            String errorMessage;
            int type;
            try {
               urlclsldr = new URLClassLoader(urlarr);
               Thread.currentThread().setContextClassLoader(urlclsldr);
               Class postClass = urlclsldr.loadClass(zipFileName);
               Object preObj = postClass.newInstance();
               Method isfbp = postClass.getMethod("isFilesToBeBackedUp", null);
               Boolean bol = (Boolean)isfbp.invoke(preObj, null);
               boolean isFilesToBeBackedUp = bol;
               if (isFilesToBeBackedUp) {
                  Method gftm = postClass.getMethod("getFilesToModify", null);
                  filesToModify = (Object[])gftm.invoke(preObj, null);
                  this.moveBackupFiles(filesToModify, backupDir + backupDirName);
               }

               Properties p = null;
               if (prop == null) {
                  p = new Properties();
               } else {
                  p = prop;
               }

               p.put("product", this.confProductName);
               p.put("version", this.confProductVersion);
               p.put("home", this.dirToUnzip);
               p.put("mode", String.valueOf(this.GUI));
               p.put("patchversion", this.installDetail.getPatchVersion());
               p.put("context", this.contextDir);
               JDialog jd = null;
               if ((jd = UpdateManagerUtil.getParent()) != null) {
                  p.put("parentDialog", jd);
               }

               Class[] constArgs = new Class[]{p.getClass()};
               Method init = postClass.getMethod("install", constArgs);
               Object[] constArgsVal = new Object[]{p};
               Integer returnValue = (Integer)init.invoke(preObj, constArgsVal);
               type = returnValue;
               Method gem = postClass.getMethod("getErrorMsg", null);
               errorMessage = (String)gem.invoke(preObj, null);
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
               return true;
            } else if (type == 2) {
               return this.failureRevertAll(this.postInstallArray, postInstall, errorMessage, classIndex, filesToModify);
            } else if (type == 3) {
               return this.failureRevertContinue(postInstall, filesToModify, backupDirName);
            } else if (type == 4) {
               return this.failureRevertAllContinue(this.postInstallArray, postInstall, classIndex, filesToModify);
            } else if (type == 5) {
               return this.failureRevertComplete(this.postInstallArray, postInstall, errorMessage, classIndex, filesToModify);
            } else if (type == 9) {
               return this.failureRevertAbsolute(this.postInstallArray, postInstall, errorMessage, classIndex);
            } else {
               this.displayError(CommonUtil.getString(MessageConstants.POST_INVOCATION_CONSTANT_UNDEFINED));
               return false;
            }
         } catch (ClassNotFoundException var59) {
            out.log(Level.SEVERE, "ERR:" + this.unexpectedError, (Throwable)var59);
            this.logg.fail(CommonUtil.getString(this.unexpectedError), var59);
            this.displayError(this.unexpectedError);
            return false;
         } catch (Exception var60) {
            out.log(Level.SEVERE, "ERR:" + this.unexpectedError, (Throwable)var60);
            this.logg.fail(CommonUtil.getString(this.unexpectedError), var60);
            this.displayError(this.unexpectedError);
            return false;
         }
      } else {
         return true;
      }
   }

   private boolean writeFile(InputStream unzipper, String path) {
      FileOutputStream outs = null;
      BufferedInputStream origin = null;

      boolean data;
      try {
         int BUFFER = 10240;
         byte[] datax = new byte[10240];
         if (!new File(path).getCanonicalPath().startsWith(new File(this.dirToUnzip).getCanonicalPath())) {
            throw new IOException("Entry is outside of the target dir: " + new File(path).getName());
         }

         outs = new FileOutputStream(new File(path).getCanonicalPath());
         origin = new BufferedInputStream(unzipper, 10240);

         int count;
         while ((count = origin.read(datax, 0, 10240)) != -1) {
            outs.write(datax, 0, count);
         }

         outs.flush();
         return true;
      } catch (Exception var16) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while writing file."), (Throwable)var16);
         data = false;
      } finally {
         try {
            if (origin != null) {
               origin.close();
            }

            if (outs != null) {
               outs.close();
            }
         } catch (IOException var15) {
            throw new RuntimeException(var15);
         }
      }

      return data;
   }

   public boolean initializeUnzipper() {
      try {
         this.backupFiles = new Backup(this.dirToUnzip, this.contextDir, this.GUI, this.logg);
         this.backupFiles.readInfoInPatchFile();
         this.backupFiles.createInfoForLastVersion();
         this.fileGrpVector = this.backupFiles.getFileGroupVector();
         this.zipfg = this.backupFiles.getZipGroupVector();
         this.preInstallArray = this.backupFiles.getPreInstallArray();
         this.postInstallArray = this.backupFiles.getPostInstallArray();
         this.currentVersion = this.backupFiles.getCurrentVersion();
         this.filesToBeDeleted = this.backupFiles.getFilesToBeDeleted();
         this.jarEntriesToBeDeleted = this.backupFiles.getJarEntriesToBeDeleted();
         this.initializeAlreadyCompletedClassesList();
         FileUtil.deleteFiles(Paths.get(this.dirToUnzip, "patchtemp").toString(), Paths.get(this.dirToUnzip, "eeartemp").toString());
         return true;
      } catch (Exception var2) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while initializing unzipper."), (Throwable)var2);
         return false;
      }
   }

   private void initializeAlreadyCompletedClassesList() {
      String alreadyCompletedClassName = UpdateManager.getAlreadyCompletedPrePostClassName();
      if (alreadyCompletedClassName != null) {
         if (this.preInstallArray.length != 0) {
            for (int i = 0; i < this.preInstallArray.length; i += 4) {
               String className = (String)this.preInstallArray[i];
               this.alreadyCompletedClasses.add(className);
               if (className.equals(alreadyCompletedClassName)) {
                  return;
               }
            }
         }

         if (this.postInstallArray.length != 0) {
            for (int j = 0; j < this.postInstallArray.length; j += 4) {
               String className = (String)this.postInstallArray[j];
               this.alreadyCompletedClasses.add(className);
               if (className.equals(alreadyCompletedClassName)) {
                  return;
               }
            }
         }
      }
   }

   public boolean backupFiles() {
      try {
         this.backupFiles.moveFilesToDelete();
         String patchReadme = this.backupFiles.getPatchReadme();
         if (patchReadme != null) {
            this.moveReadme(patchReadme, this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion, patchReadme);
         }

         String contextReadme = this.backupFiles.getContextReadme();
         if (!this.contextDir.equals("NoContext")) {
            String readme = null;
            if (contextReadme.lastIndexOf("/") == -1 && contextReadme.lastIndexOf("\\") == -1) {
               readme = contextReadme;
            } else if (contextReadme.startsWith(this.contextDir)) {
               readme = contextReadme.substring(this.contextDir.length() + 1);
            }

            this.moveReadme(
               readme, this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion + File.separator + this.contextDir, contextReadme
            );
         }

         return true;
      } catch (Exception var4) {
         return this.fileUpdateFailureHandler(null, 0, false, "while taking backup", null);
      }
   }

   private void moveTempFiles() {
      int BUFFER = 2048;

      try {
         BufferedOutputStream dest = null;
         BufferedInputStream is = null;
         Enumeration e = this.zipFile.entries();

         while (e.hasMoreElements()) {
            ZipEntry entry = (ZipEntry)e.nextElement();
            is = new BufferedInputStream(this.zipFile.getInputStream(entry));
            byte[] data = new byte[2048];
            if (entry.getName().startsWith("tempDir")) {
               File destFile = new File(this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion, entry.getName());
               if (!destFile.getCanonicalPath()
                  .startsWith(new File(this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion).getCanonicalPath())) {
                  throw new IOException("Entry is outside of the target dir: " + entry.getName());
               }

               File destinationParent = destFile.getParentFile();
               destinationParent.mkdirs();
               if (!entry.isDirectory()) {
                  FileOutputStream fos = null;

                  try {
                     is = new BufferedInputStream(this.zipFile.getInputStream(entry));
                     fos = new FileOutputStream(destFile.getCanonicalPath());
                     dest = new BufferedOutputStream(fos, 2048);

                     int currentByte;
                     while ((currentByte = is.read(data, 0, 2048)) != -1) {
                        dest.write(data, 0, currentByte);
                     }

                     dest.flush();
                  } finally {
                     if (dest != null) {
                        dest.close();
                     }

                     if (fos != null) {
                        fos.close();
                     }

                     if (is != null) {
                        is.close();
                     }
                  }
               }
            }
         }
      } catch (Exception var16) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while moving temp files."), (Throwable)var16);
      }
   }

   private void moveReadme(String patchReadme, String dir, String entry) {
      try {
         this.zipFileEntry = this.zipFile.getEntry(entry);
         if (this.zipFileEntry == null) {
            return;
         }

         InputStream readmezipper = this.zipFile.getInputStream(this.zipFileEntry);
         CommonUtil.createAllSubDirectories(dir + File.separator + patchReadme);
         this.writeFile(readmezipper, dir + File.separator + patchReadme);
      } catch (Exception var6) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while moving readme file."), (Throwable)var6);
      }
   }

   public boolean defaultPostInvocation() {
      return this.copyPPMFile();
   }

   public boolean copyPPMFile() {
      String ppmPath = this.installDetail.getPatchFileNamePath();
      FileInputStream inputStream = null;

      boolean input;
      try {
         File f = new File(ppmPath);
         if (!f.exists() || !ppmPath.endsWith(".ppm")) {
            return false;
         }

         Path destFilePath = Paths.get(this.dirToUnzip, "Patch", f.getName());
         if (!destFilePath.toFile().exists()) {
            FileInputStream inputx = new FileInputStream(ppmPath);
            this.writeFile(inputx, destFilePath.toString());
            return true;
         }

         input = true;
      } catch (Exception var18) {
         out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Exception while copying ppm file."), (Throwable)var18);
         return false;
      } finally {
         if (inputStream != null) {
            try {
               inputStream.close();
            } catch (IOException var17) {
               Logger.getLogger(Unzipper.class.getName()).log(Level.SEVERE, null, var17);
            }
         }
      }

      return input;
   }

   private void showStatus(String status, String msg, int percentage) {
      if (this.GUI) {
         UpdateManagerUtil.updateInstallUIProgress(percentage, msg, status);
      } else {
         UpdateManagerUtil.updateProgress(percentage, msg, status);
      }
   }

   private void updateMainLabelProgress(String mainName, String subName) {
      if (this.GUI) {
         UpdateManagerUtil.setInstallMainLabelMessage(mainName, subName);
      }
   }

   private void displayError(String errorMessage) {
      UpdateManagerUtil.setExitStatus(1);
      if (this.GUI) {
         String newerrMsg = UpdateManagerUtil.getNewText(CommonUtil.getString(errorMessage), 4, "red");
         UpdateManagerUtil.showErrorMessage(newerrMsg, true);
      } else {
         ConsoleOut.println("\n\n" + CommonUtil.getString(errorMessage) + "\n\n");
      }
   }

   public boolean fileUpdateFailureHandler(Vector completeVec, int exitIndex, boolean isUjar, String exitFileName, Set<String> alreadyDeletedFiles) {
      try {
         String errMsg = CommonUtil.getString("Error while updating files");
         if (exitFileName != null) {
            out.log(Level.INFO, CommonUtil.getString("Error while updating the file ") + exitFileName);
         }

         Vector revertVetor;
         if (alreadyDeletedFiles != null) {
            revertVetor = completeVec;
         } else if (exitIndex > 0) {
            revertVetor = this.abnormalRevert(completeVec, exitIndex, isUjar, exitFileName);
         } else {
            revertVetor = null;
         }

         this.failureRevertAbnormal(errMsg, revertVetor, alreadyDeletedFiles);
      } catch (Exception var11) {
         out.log(Level.SEVERE, "ERR:" + this.corruptMessage, (Throwable)var11);
      } finally {
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
         UpdateManagerUtil.setDefaultCursor();
      }

      UpdateManagerUtil.haltOnInstallFailure();
      return false;
   }

   public Vector abnormalRevert(Vector completeVec, int exitIndex, boolean isUjar, String fileName) {
      Vector revertVetor = new Vector();

      for (int i = 0; i < exitIndex; i++) {
         revertVetor.addElement(completeVec.elementAt(i));
      }

      if (!isUjar) {
         FileGroup fg = (FileGroup)completeVec.elementAt(exitIndex);
         int size = fg.getFileNameVector().size();
         int index = fg.getFileNameVector().lastIndexOf(fileName);

         for (int j = size - 1; j >= index; j--) {
            fg.getFileNameVector().remove(j);
         }

         revertVetor.addElement(fg);
      }

      return revertVetor;
   }

   private boolean failureRevertAbnormal(String error, Vector vec, Set<String> alreadyDeletedFiles) {
      out.log(Level.INFO, CommonUtil.getString("Error while updating files start to revert from the error point"));
      String dir = "PostInstall";
      if (this.GUI) {
         UpdateManagerUtil.setErrorMessage(error);
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
         UpdateManagerUtil.startFailureCompletion();
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_IN_PROGRESS);
         UpdateManagerUtil.startInstallFailureAnimation();
      } else {
         ConsoleOut.println("\n" + error);
      }

      RevertPatch revertPatch = new RevertPatch(this.installDetail, this.GUI, true);
      String rversion = this.currentVersion;
      String name = null;
      LoggingUtil logg = new LoggingUtil();
      String dirName = this.dirToUnzip + File.separator + "Patch" + File.separator + "logs";
      File t = new File(dirName);
      if (!t.isDirectory()) {
         t.mkdir();
      }

      if (this.contextDir.equals("NoContext")) {
         name = rversion + "Rlog.txt";
      } else {
         name = rversion + this.contextDir + "Rlog.txt";
      }

      logg.init(dirName + File.separator + name);
      revertPatch.readInfoFile(rversion, this.contextDir, logg);
      if (vec != null) {
         revertPatch.setFileGrpVector(vec);
         if (alreadyDeletedFiles == null) {
            revertPatch.setDeletedFiles(new TreeSet<>());
         } else {
            revertPatch.setDeletedFiles(alreadyDeletedFiles);
         }

         UpdateManager.getUpdateState().setCurrentState(13, System.currentTimeMillis());
         revertPatch.startReverting();
      }

      UpdateManager.getUpdateState().setCurrentState(15, System.currentTimeMillis());
      revertPatch.compressEEARAfterReverting();
      UpdateManager.getUpdateState().setCurrentState(10, System.currentTimeMillis());
      revertPatch.revertPreInvocationClasses(this.preInstallArray.length);
      revertPatch.deleteBackupDir();
      String specsFile = this.dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      File specsInf = new File(specsFile);
      if (specsInf.isFile()) {
         VersionProfile vprofile = VersionProfile.getInstance();
         vprofile.readDocument(specsFile, false, false);
         String[] contextList = vprofile.getTheContext(rversion);
         if (contextList != null) {
            int conLength = contextList.length;

            for (int j = conLength; j > 0; j--) {
               String rcontext = contextList[j - 1];

               try {
                  String logName = null;
                  if (rcontext.equals("NoContext")) {
                     logName = rversion + "Rlog.txt";
                  } else {
                     logName = rversion + rcontext + "Rlog.txt";
                  }

                  logg.init(dirName + File.separator + logName);
               } catch (Exception var19) {
                  out.log(Level.SEVERE, "ERR:" + CommonUtil.getString("Error while reverting"), (Throwable)var19);
               }

               revertPatch.readInfoFile(rversion, rcontext, logg);
               UpdateManager.getUpdateState().setCurrentState(14, System.currentTimeMillis());
               revertPatch.revertPostInvocationClasses(this.intForPost);
               if (!dir.equals("PreInstall")) {
                  UpdateManager.getUpdateState().setCurrentState(13, System.currentTimeMillis());
                  revertPatch.startReverting();
               }

               UpdateManager.getUpdateState().setCurrentState(15, System.currentTimeMillis());
               revertPatch.compressEEARAfterReverting();
               UpdateManager.getUpdateState().setCurrentState(10, System.currentTimeMillis());
               revertPatch.revertPreInvocationClasses(this.intForPre);
               revertPatch.deleteBackupDir();
            }
         }

         String patchType = vprofile.getTheAdditionalDetail(rversion, "Type");
         if (patchType == null) {
            patchType = "SP";
         }

         vprofile.removeVersion(rversion, specsFile, patchType);
      }

      String patchFileName = this.installDetail.getPatchFileNamePath();
      patchFileName = patchFileName.substring(patchFileName.lastIndexOf(File.separator) + 1);
      File patchFile = new File(this.dirToUnzip + File.separator + "Patch" + File.separator + patchFileName);
      if (patchFile.exists()) {
         patchFile.delete();
      }

      UpdateManager.reset(false);
      if (this.GUI) {
         UpdateManagerUtil.setInstallState(UpdateManagerUtil.INSTALL_COMPLETED);
         UpdateManagerUtil.startInstallFailureAnimationCompletion();
         UpdateManagerUtil.updateTheInstallUI();
      } else {
         UpdateManagerUtil.updateTheFailureInCMD();
      }

      return false;
   }

   @Deprecated
   public void cleanUpTempDirectory() {
      if (new File(this.dirToUnzip + File.separator + "patchtemp").exists()) {
         CommonUtil.deleteFiles(this.dirToUnzip + File.separator + "patchtemp");
      }
   }

   public static void extractPatchesFromPatch(String patchFilePathInString, String homeDir) throws Exception {
      Path patchFilePath = Paths.get(patchFilePathInString);
      Path patchesFolderPath = Paths.get(homeDir, "patches");
      out.log(Level.INFO, "Going to extract patch file(s) from container of patches patch file : {0}", patchFilePathInString);

      try (ZipFile ppmZipFile = new ZipFile(new File(patchFilePathInString))) {
         Enumeration<? extends ZipEntry> zipEntries = ppmZipFile.entries();

         while (zipEntries.hasMoreElements()) {
            ZipEntry entry = zipEntries.nextElement();
            String fileName = entry.getName();
            if (fileName.endsWith(".ppm") || fileName.equals("patches.props")) {
               Path desinationPath = Paths.get(patchesFolderPath.toString(), fileName);
               if (!desinationPath.toFile().getCanonicalPath().startsWith(Paths.get(homeDir).toFile().getCanonicalPath())) {
                  throw new Exception("Entry is outside of the target dir: " + fileName);
               }

               File desinationFile = desinationPath.toFile();
               if (desinationFile.getParentFile().equals(patchesFolderPath.toFile())) {
                  try (InputStream inputStream = ppmZipFile.getInputStream(entry)) {
                     extractPatches(inputStream, desinationPath.toString());
                     out.log(Level.INFO, "Extracted \"{0}\" from container of patches.", desinationFile.getName());
                  }
               }
            }
         }
      }
   }

   public static void extractPatches(InputStream is, String filePath) throws IOException {
      new File(filePath).getParentFile().mkdirs();
      if (!new File(filePath).getCanonicalPath().startsWith(Paths.get(UpdateManagerUtil.getHomeDirectory()).toFile().getCanonicalPath())) {
         throw new RuntimeException("Entry is outside of the product home directory: " + filePath);
      } else {
         try (FileOutputStream fos = new FileOutputStream(filePath)) {
            int length = 0;
            byte[] dataRead = new byte[10240];

            while (length != -1) {
               length = is.read(dataRead);
               if (length == -1) {
                  break;
               }

               fos.write(dataRead, 0, length);
            }
         }
      }
   }

   List<String> getUpdatedShList() {
      return Collections.unmodifiableList(this.updatedShList);
   }
}
