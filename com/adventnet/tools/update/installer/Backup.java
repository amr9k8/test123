package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.FileGroup;
import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlParser;
import com.adventnet.tools.update.ZipFileGroup;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.Set;
import java.util.Vector;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;

public class Backup {
   private static Logger logOut = Logger.getLogger(Backup.class.getName());
   private String patchVersion = null;
   private String dirToUnzip = null;
   private String patchDir = null;
   private String currentVersion = null;
   private String patchReadme = null;
   private String contextReadme = null;
   private Vector fileGrpVector = null;
   private ArrayList zipfg = null;
   private Object[] preInstallArray = null;
   private Object[] postInstallArray = null;
   private Hashtable<String, Set<String>> jarEntriesToBeDeleted = null;
   private Set<String> filesToBeDeleted = null;
   private String contextDir = null;
   private boolean GUI;
   private LoggingUtil logg = null;

   public Backup(String dirName, String contextName, boolean GUI, LoggingUtil logg) {
      if (dirName.equals("")) {
         this.dirToUnzip = System.getProperty("user.dir");
      } else {
         this.dirToUnzip = dirName;
      }

      this.GUI = GUI;
      this.logg = logg;
      this.contextDir = contextName;
   }

   public void createInfoForLastVersion() {
      try {
         String patchDir = this.dirToUnzip + File.separator + "Patch" + File.separator + this.currentVersion + File.separator;
         new File(patchDir).mkdir();
         String temp = this.dirToUnzip + File.separator + "Patch" + File.separator + "inf.xml";
         this.copyFile(temp, patchDir + "inf.xml");
      } catch (Exception var3) {
         String errMsg = CommonUtil.getString("Exception while copying inf.xml file.");
         logOut.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var3);
      }
   }

   public void readInfoInPatchFile() {
      try {
         String temp = this.dirToUnzip + File.separator + "Patch" + File.separator + "inf.xml";
         XmlParser xmlParser = new XmlParser(temp);
         this.patchVersion = xmlParser.getXmlData().getPatchVersion();
         this.patchReadme = xmlParser.getXmlData()
            .getReadMe(
               UpdateManager.getReadmeVersion(),
               null,
               "language:" + (UpdateManager.getReadmeLanguage() != null ? UpdateManager.getLanguage() : ""),
               "edition:" + (UpdateManager.getReadmeEdition() != null ? UpdateManager.getReadmeEdition() : "")
            );
         createReadMeProps(UpdateManager.getReadmeVersion(), UpdateManager.getReadmeLanguage(), UpdateManager.getReadmeEdition());
         UpdateData updateData = (UpdateData)xmlParser.getXmlData().getContextTable().get(this.contextDir);
         this.fileGrpVector = updateData.getContextVector();
         this.zipfg = updateData.getZipFileGroup();
         this.preInstallArray = updateData.getPreInstallArray();
         this.postInstallArray = updateData.getPostInstallArray();
         this.contextReadme = updateData.getContextReadme();
         this.filesToBeDeleted = updateData.getFilesMarkedForDelete();
         this.jarEntriesToBeDeleted = updateData.getAllJarEntriesMarkedForDelete();
         this.currentVersion = xmlParser.getXmlData().getPatchVersion();
      } catch (Exception var4) {
         String errMsg = CommonUtil.getString("Exception occured in reading the xml file during backing up:");
         logOut.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var4);
      }
   }

   public void moveFilesToDelete() throws Exception {
      try {
         StringBuffer dir = new StringBuffer();
         dir.append(this.dirToUnzip);
         dir.append(File.separator);
         dir.append("Patch");
         dir.append(File.separator);
         dir.append(this.currentVersion);
         dir.append(File.separator);
         this.patchDir = dir.toString();
         String contextPatchDir = null;
         if (this.contextDir.equals("NoContext")) {
            contextPatchDir = this.patchDir;
         } else {
            contextPatchDir = this.patchDir + this.contextDir + File.separator;
         }

         new File(contextPatchDir).mkdir();
         this.remove(this.fileGrpVector, contextPatchDir, this.zipfg);
      } catch (Exception var3) {
         throw var3;
      }
   }

   private void remove(Vector fileGrpVector, String dirName, ArrayList ZipFileGrp) throws Exception {
      File destDir = new File(dirName);
      if (ZipFileGrp.size() != 0) {
         int s = ZipFileGrp.size();

         for (int a = 0; a < s; a++) {
            new ZipFileGroup();
            ZipFileGroup fileIndex = (ZipFileGroup)this.zipfg.get(a);

            for (int c = 0; c < fileIndex.getFilesList().size(); c++) {
               try {
                  String archiveName = (String)fileIndex.getFilesList().get(c);
                  archiveName = CommonUtil.convertfilenameToOsFilename(archiveName);
                  if (!this.contextDir.equals("NoContext") && archiveName.startsWith(this.contextDir)) {
                     archiveName = archiveName.substring(this.contextDir.length() + 1);
                  }

                  StringBuffer srcBuffer = new StringBuffer();
                  srcBuffer.append(this.dirToUnzip);
                  srcBuffer.append(File.separator);
                  srcBuffer.append("eeartemp");
                  srcBuffer.append(File.separator);
                  srcBuffer.append(archiveName);
                  StringBuffer destBuffer = new StringBuffer();
                  destBuffer.append(destDir);
                  destBuffer.append(File.separator);
                  destBuffer.append(archiveName);
                  this.copyFile(srcBuffer.toString(), destBuffer.toString());
               } catch (Exception var51) {
                  String errMsg = CommonUtil.getString("Exception while taking bakup of jar files");
                  logOut.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var51);
                  this.logg.fail(errMsg, var51);
                  throw var51;
               }
            }
         }
      }

      int size = fileGrpVector.size();

      for (int i = 0; i < size; i++) {
         FileGroup filgrp = (FileGroup)fileGrpVector.elementAt(i);
         Vector fgJarNames = filgrp.getJarNameVector();
         Vector fgFileNames = filgrp.getFileNameVector();
         int fgJarSize = fgJarNames.size();
         if (fgJarSize == 0) {
            int fgFileSize = fgFileNames.size();

            for (int j = 0; j < fgFileSize; j++) {
               try {
                  String fileName = (String)fgFileNames.elementAt(j);
                  String displayFileName = fileName.substring(fileName.lastIndexOf(File.separator) + 1);
                  int prg = 24 + 4 * (i + 1) / size * (j + 1) / fgFileSize;
                  this.showStatus("Backing up the files to get modified", displayFileName, prg);
                  fileName = CommonUtil.convertfilenameToOsFilename(fileName);
                  if (!this.contextDir.equals("NoContext") && fileName.startsWith(this.contextDir)) {
                     fileName = fileName.substring(this.contextDir.length() + 1);
                  }

                  File srcFile = Paths.get(this.dirToUnzip, fileName).toFile();
                  if (this.fileExistsCaseSensative(srcFile, srcFile.getName())) {
                     StringBuffer srcBuffer = new StringBuffer();
                     srcBuffer.append(this.dirToUnzip);
                     srcBuffer.append(File.separator);
                     srcBuffer.append(fileName);
                     StringBuffer destBuffer = new StringBuffer();
                     destBuffer.append(destDir);
                     destBuffer.append(File.separator);
                     destBuffer.append(fileName);
                     this.copyFile(srcBuffer.toString(), destBuffer.toString());
                  }
               } catch (Exception var48) {
                  String errMsg = CommonUtil.getString("Exception occured while moving the file:");
                  logOut.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var48);
                  throw var48;
               }
            }
         } else {
            int jarSize = fgJarNames.size();

            for (int k = 0; k < jarSize; k++) {
               try {
                  String jarName = (String)fgJarNames.elementAt(k);
                  String displayJarName = jarName.substring(jarName.lastIndexOf(File.separator) + 1);
                  int prgx = 20 + 4 * (i + 1) / size * (k + 1) / jarSize;
                  this.showStatus("Backing up the files to get modified", displayJarName, prgx);
                  if (!this.contextDir.equals("NoContext") && jarName.startsWith(this.contextDir)) {
                     jarName = jarName.substring(this.contextDir.length() + 1);
                  }

                  jarName = CommonUtil.convertfilenameToOsFilename(jarName);
                  File srcJarFile = Paths.get(this.dirToUnzip, jarName).toFile();
                  if (!this.fileExistsCaseSensative(srcJarFile, srcJarFile.getName())) {
                     String errMsg = CommonUtil.getString("The Jar File to be updated is not present");
                     logOut.severe("ERR:" + errMsg + jarName);
                     this.logg.log(errMsg + jarName);
                  } else {
                     JarFile jarZip = new JarFile(this.dirToUnzip + File.separator + jarName);
                     String destination = destDir + File.separator + jarName;
                     CommonUtil.createAllSubDirectories(destination);
                     JarOutputStream out = new JarOutputStream(new FileOutputStream(destination));
                     ZipEntry jarEntry = null;
                     int fsize = fgFileNames.size();

                     for (int l = 0; l < fsize; l++) {
                        String ujarFileName = (String)fgFileNames.elementAt(l);
                        if (!this.contextDir.equals("NoContext") && ujarFileName.startsWith(this.contextDir)) {
                           ujarFileName = ujarFileName.substring(this.contextDir.length() + 1);
                        }

                        String name = ujarFileName.replace('\\', '/');
                        jarEntry = jarZip.getEntry(name);
                        if (jarEntry != null) {
                           InputStream jarInputStream = jarZip.getInputStream(jarEntry);
                           int BUFFER = 10240;
                           byte[] data = new byte[10240];
                           BufferedInputStream origin = new BufferedInputStream(jarInputStream, 10240);
                           ZipEntry entry = new ZipEntry(name);
                           out.putNextEntry(entry);

                           int count;
                           while ((count = origin.read(data, 0, 10240)) != -1) {
                              out.write(data, 0, count);
                           }

                           origin.close();
                           jarInputStream.close();
                        }
                     }

                     for (String fileNamex : filgrp.getDeletedFiles()) {
                        String name = fileNamex.replace("\\", "/");
                        jarEntry = jarZip.getEntry(name);
                        if (jarEntry != null) {
                           InputStream jarInputStream = null;
                           BufferedInputStream origin = null;

                           try {
                              jarInputStream = jarZip.getInputStream(jarEntry);
                              int BUFFER = 10240;
                              byte[] data = new byte[10240];
                              origin = new BufferedInputStream(jarInputStream, 10240);
                              ZipEntry entry = new ZipEntry(name);
                              out.putNextEntry(entry);

                              int count;
                              while ((count = origin.read(data, 0, 10240)) != -1) {
                                 out.write(data, 0, count);
                              }
                           } finally {
                              if (origin != null) {
                                 origin.close();
                              }

                              if (jarInputStream != null) {
                                 jarInputStream.close();
                              }
                           }
                        }
                     }

                     out.close();
                  }
               } catch (Exception var50) {
                  String errMsg = CommonUtil.getString("Exception while taking bakup of jar files");
                  logOut.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var50);
                  this.logg.fail(errMsg, var50);
                  throw var50;
               }
            }
         }
      }

      for (String jarNamex : this.jarEntriesToBeDeleted.keySet()) {
         File srcJarFile = Paths.get(this.dirToUnzip, jarNamex).toFile();
         if (this.fileExistsCaseSensative(srcJarFile, srcJarFile.getName())) {
            JarFile jarZip = new JarFile(this.dirToUnzip + File.separator + jarNamex);
            String destination = destDir + File.separator + jarNamex;
            CommonUtil.createAllSubDirectories(destination);
            JarOutputStream out = new JarOutputStream(new FileOutputStream(destination));
            ZipEntry jarEntry = null;

            for (String fileNamexx : this.jarEntriesToBeDeleted.get(jarNamex)) {
               String name = fileNamexx.replace("\\", "/");
               jarEntry = jarZip.getEntry(name);
               if (jarEntry != null) {
                  InputStream jarInputStream = null;
                  BufferedInputStream origin = null;

                  try {
                     jarInputStream = jarZip.getInputStream(jarEntry);
                     int BUFFER = 10240;
                     byte[] data = new byte[10240];
                     origin = new BufferedInputStream(jarInputStream, 10240);
                     ZipEntry entry = new ZipEntry(name);
                     out.putNextEntry(entry);

                     int count;
                     while ((count = origin.read(data, 0, 10240)) != -1) {
                        out.write(data, 0, count);
                     }
                  } finally {
                     if (origin != null) {
                        origin.close();
                     }

                     if (jarInputStream != null) {
                        jarInputStream.close();
                     }
                  }
               }
            }

            out.close();
         }
      }

      int fileIndex = 0;

      for (String fileNamexxx : this.filesToBeDeleted) {
         try {
            fileNamexxx = CommonUtil.convertfilenameToOsFilename(fileNamexxx);
            if (!this.contextDir.equals("NoContext") && fileNamexxx.startsWith(this.contextDir)) {
               fileNamexxx = fileNamexxx.substring(this.contextDir.length() + 1);
            }

            File srcFile = Paths.get(this.dirToUnzip, fileNamexxx).toFile();
            if (!this.fileExistsCaseSensative(srcFile, srcFile.getName())) {
               continue;
            }

            int prgxx = 28 + 2 * (fileIndex + 1) / this.filesToBeDeleted.size();
            if (srcFile.isDirectory()) {
               this.showStatus("Backing up the folder to be removed", fileNamexxx, prgxx);
               File sourceFolder = Paths.get(this.dirToUnzip, fileNamexxx).toFile();
               File destinationFolder = Paths.get(destDir.getPath(), fileNamexxx).toFile();
               this.copyFolder(sourceFolder, destinationFolder);
            } else {
               String displayFileNamex = fileNamexxx.substring(fileNamexxx.lastIndexOf(File.separator) + 1);
               this.showStatus("Backing up the files to be removed", displayFileNamex, prgxx);
               StringBuilder srcBuffer = new StringBuilder();
               srcBuffer.append(this.dirToUnzip);
               srcBuffer.append(File.separator);
               srcBuffer.append(fileNamexxx);
               StringBuilder destBuffer = new StringBuilder();
               destBuffer.append(destDir);
               destBuffer.append(File.separator);
               destBuffer.append(fileNamexxx);
               this.copyFile(srcBuffer.toString(), destBuffer.toString());
            }
         } catch (Exception var46) {
            String errMsg = CommonUtil.getString("Exception occured while moving the file:");
            logOut.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var46);
            throw var46;
         }

         fileIndex++;
      }
   }

   private boolean fileExistsCaseSensative(File f, String fileNameInCaseSensitive) {
      if (f.exists()) {
         for (File f1 : f.getParentFile().listFiles()) {
            if (f1.getName().equals(fileNameInCaseSensitive)) {
               return true;
            }
         }
      }

      return false;
   }

   public String getCurrentVersion() {
      return this.currentVersion;
   }

   public String getPatchVersion() {
      return this.patchVersion;
   }

   public String getPatchReadme() {
      return this.patchReadme;
   }

   public String getContextReadme() {
      return this.contextReadme;
   }

   public Vector getFileGroupVector() {
      return this.fileGrpVector;
   }

   public ArrayList getZipGroupVector() {
      return this.zipfg;
   }

   public Object[] getPreInstallArray() {
      return this.preInstallArray;
   }

   public Object[] getPostInstallArray() {
      return this.postInstallArray;
   }

   public Set<String> getFilesToBeDeleted() {
      return this.filesToBeDeleted;
   }

   public Hashtable<String, Set<String>> getJarEntriesToBeDeleted() {
      return this.jarEntriesToBeDeleted;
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
            this.copyFile(scrFile.getCanonicalPath(), destFile.getCanonicalPath());
         }
      }
   }

   private void copyFile(String in, String out) throws IOException {
      try {
         int BUFFER = 10240;
         byte[] data = new byte[10240];
         File file = new File(in);
         if (file.exists()) {
            CommonUtil.createAllSubDirectories(out);

            int count;
            try (
               FileInputStream input = new FileInputStream(in);
               FileOutputStream output = new FileOutputStream(out);
               BufferedInputStream binput = new BufferedInputStream(input, 10240);
            ) {
               while ((count = binput.read(data, 0, 10240)) != -1) {
                  output.write(data, 0, count);
               }
            }
         }
      } catch (IOException var64) {
         String errMsg = CommonUtil.getString("Exception while taking backup of \"" + in + "\" file.");
         logOut.log(Level.SEVERE, "ERR:" + errMsg, (Throwable)var64);
         throw var64;
      }
   }

   private void showStatus(String status, String msg, int percentage) {
      if (this.GUI) {
         UpdateManagerUtil.updateInstallUIProgress(percentage, msg, status);
      } else {
         UpdateManagerUtil.updateProgress(percentage, msg, status);
      }
   }

   static void createReadMeProps(String productVersion, String language, String edition) {
      try {
         String homeDir = UpdateManagerUtil.getHomeDirectory();
         String patchVersion = UpdateManagerUtil.getXmlData().getPatchVersion();
         Path readMeVersionFile = Paths.get(homeDir, "Patch", patchVersion, "readMeVersion.props");
         if (!Files.exists(readMeVersionFile)) {
            logOut.log(Level.INFO, "Creating new readme.props directories if not present :: {0}", readMeVersionFile.getParent().toFile().mkdirs());

            try (FileOutputStream fos = new FileOutputStream(readMeVersionFile.toFile())) {
               Properties versionProp = new Properties();
               versionProp.put("productVersion", productVersion != null ? productVersion : "");
               versionProp.put("language", language != null ? language : "");
               versionProp.put("edition", edition != null ? edition : "");
               versionProp.store(fos, "ProductVersion");
            }
         }
      } catch (Exception var19) {
         logOut.log(Level.WARNING, "Some exception occurred while writing readme props file", (Throwable)var19);
      }
   }
}
