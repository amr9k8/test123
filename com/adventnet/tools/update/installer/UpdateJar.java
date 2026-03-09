package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.zoho.tools.util.FileUtil;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;

public class UpdateJar {
   private static final Logger OUT = Logger.getLogger(UpdateJar.class.getName());
   String updateDir;
   String jarPatchDir;
   String dirToZip;
   Manifest manifest;
   final int BUFFER = 10240;
   Set<String> skipJarEntriesSet;

   public void updateTheJarFile(String updateJarName, String originalJarName, String dirToUnzip) throws Exception {
      this.dirToZip = dirToUnzip;
      this.updateDir = this.dirToZip
         + File.separator
         + "patchtemp"
         + File.separator
         + "jarupdate"
         + File.separator
         + originalJarName.substring(0, originalJarName.length() - 4);
      this.jarPatchDir = this.dirToZip + File.separator + "patchtemp" + File.separator + "jarpatch";
      new File(this.updateDir).mkdir();
      this.extractJarFile(this.jarPatchDir + File.separator + updateJarName);
      this.extractJarFile(this.dirToZip + File.separator + originalJarName);
      this.mergeManifestFile(this.jarPatchDir + File.separator + updateJarName);
   }

   private void getManifestFile(String originalJarFileName) {
      try {
         JarFile jarFile = new JarFile(originalJarFileName);
         this.manifest = jarFile.getManifest();
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   private void mergeManifestFile(String updateJarFileName) throws IOException {
      if (new File(updateJarFileName).exists()) {
         JarFile jarFile = new JarFile(updateJarFileName);
         this.manifest = jarFile.getManifest();
         jarFile.close();
      }
   }

   private void writeManifestFile() {
      try {
         FileOutputStream unjarredFileWriter = new FileOutputStream(new File(this.updateDir + File.separator + "META-INF" + File.separator + "MANIFEST.MF"));
         this.manifest.write(unjarredFileWriter);
         unjarredFileWriter.close();
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void unzipTheRevertJarFile(String updateJarName, String originalJarName, String dirToUnzip) throws Exception {
      this.dirToZip = dirToUnzip;
      this.updateDir = this.dirToZip
         + File.separator
         + "patchtemp"
         + File.separator
         + "jarupdate"
         + File.separator
         + originalJarName.substring(0, originalJarName.length() - 4);
      new File(this.updateDir).mkdir();
      this.extractJarFile(updateJarName);
      this.extractJarFile(this.dirToZip + File.separator + originalJarName);
   }

   public void extractEEARFiles(String archiveName, String dirToUnzip) {
      JarExtractor jarext = new JarExtractor();
      File f = new File(archiveName);
      File dest = new File(dirToUnzip + File.separator + archiveName);

      try {
         JarExtractor.extract(f, dest);
      } catch (Exception var7) {
         ConsoleOut.println("Exception occured while extracting EEAR file : " + archiveName);
      }
   }

   public void revertEEARFiles(File srcDir, File dstDir) throws IOException {
      if (srcDir.isDirectory()) {
         if (!dstDir.exists()) {
            dstDir.mkdir();
         }

         String[] children = srcDir.list();

         for (int i = 0; i < children.length; i++) {
            this.revertEEARFiles(new File(srcDir, children[i]), new File(dstDir, children[i]));
         }
      } else {
         this.copyFile(srcDir, dstDir);
      }
   }

   void copyFile(File src, File dst) throws IOException {
      InputStream in = new FileInputStream(src);
      OutputStream out = new FileOutputStream(dst);
      byte[] buf = new byte[1024];

      int len;
      while ((len = in.read(buf)) > 0) {
         out.write(buf, 0, len);
      }

      in.close();
      out.close();
   }

   public void compressUpdatedEEARFiles(String archiveName, String dir) {
      JarCompressor jarcom = new JarCompressor();
      File f = new File(archiveName);
      File dest = new File(dir);

      try {
         JarCompressor.compress(f, dest);
      } catch (Exception var7) {
         ConsoleOut.println("Exception occured while compressing EEAR file : " + archiveName);
      }
   }

   private void extractJarFile(String currentJarFileName) throws Exception {
      if (new File(currentJarFileName).exists()) {
         try (JarFile jarFile = new JarFile(currentJarFileName)) {
            ZipEntry jarFileEntry = null;
            Enumeration entries = jarFile.entries();
            String jarFileEntryName = null;

            while (entries.hasMoreElements()) {
               jarFileEntry = (ZipEntry)entries.nextElement();
               jarFileEntryName = jarFileEntry.getName();
               if (!jarFileEntry.isDirectory()
                  && !jarFileEntryName.endsWith("\\")
                  && (this.skipJarEntriesSet == null || !this.skipJarEntriesSet.contains(jarFileEntryName))) {
                  jarFileEntryName = File.separator.equals("/") ? jarFileEntryName.replace('\\', '/') : jarFileEntryName.replace('/', '\\');
                  File f = new File(this.updateDir + File.separator + jarFileEntryName);
                  if (!f.getCanonicalPath().startsWith(new File(this.updateDir).getCanonicalPath() + File.separator)) {
                     throw new IOException("Entry is outside of the target dir: " + jarFileEntryName);
                  }

                  if (!f.exists()) {
                     CommonUtil.createAllSubDirectories(this.updateDir + File.separator + jarFileEntryName);
                     if (!f.isDirectory()) {
                        if (!f.exists()) {
                           OUT.log(Level.FINE, "File doesnot exist, creating new file :: {0}", f.getAbsolutePath());
                           if (f.createNewFile()) {
                              OUT.log(Level.FINE, "New File Created :: {0}", f.getAbsolutePath());
                           }
                        }

                        try (
                           InputStream unjarrer = jarFile.getInputStream(jarFileEntry);
                           FileOutputStream unjarredFileWriter = new FileOutputStream(f);
                           BufferedInputStream origin = new BufferedInputStream(unjarrer, 10240);
                        ) {
                           OUT.log(Level.FINE, "Inside try-with-resources block check {0}", f.getAbsolutePath());
                           byte[] data = new byte[10240];

                           int count;
                           while ((count = origin.read(data, 0, 10240)) != -1) {
                              unjarredFileWriter.write(data, 0, count);
                           }

                           OUT.log(Level.FINE, "End of try-with-resorces-end-block-check");
                        }

                        if (!FileUtil.isFileExists(f, f.getName())) {
                           for (File existingFile : f.getParentFile().listFiles()) {
                              if (existingFile.isFile() && existingFile.getName().equalsIgnoreCase(f.getName())) {
                                 existingFile.renameTo(f);
                              }
                           }
                        }
                     }
                  }
               }
            }
         } catch (Exception var98) {
            OUT.log(Level.SEVERE, "ERR From extractJarFile : ", (Throwable)var98);
            throw var98;
         }
      }
   }

   public void jarUpdatedJar(String fileName) throws Exception {
      File f = new File(this.dirToZip + File.separator + "patchtemp" + File.separator + fileName);
      List<String> filesToBeSkipped = new ArrayList<>();
      if (!f.getCanonicalPath().startsWith(new File(this.dirToZip + File.separator + "patchtemp" + File.separator).getCanonicalPath())) {
         throw new IOException("Entry is outside of the target dir: " + fileName);
      } else {
         Files.deleteIfExists(Paths.get(this.dirToZip, "patchtemp", fileName));
         Zipper jarCompresser = new Zipper();
         jarCompresser.intializeZipper(fileName, this.dirToZip);
         jarCompresser.makeFileList(this.updateDir, filesToBeSkipped);
         jarCompresser.startZipping();
         jarCompresser.stopZipping();
         Zipper var7 = null;

         try {
            CommonUtil.deleteFiles(this.updateDir);
         } catch (RuntimeException var6) {
            OUT.log(Level.SEVERE, "Some problem while clearing the temp directory. Will delete it later.", (Throwable)var6);
         }
      }
   }

   @Deprecated
   public void setEntriesToBeSkippedWhileFormingJar(Set<String> entriesToBeSkipped) {
      this.addSkipJarEntries(entriesToBeSkipped);
   }

   public void addSkipJarEntries(Set<String> entriesToBeSkipped) {
      this.skipJarEntriesSet = new TreeSet<>();
      if (entriesToBeSkipped != null && !entriesToBeSkipped.isEmpty()) {
         for (String entry : entriesToBeSkipped) {
            entry = entry.replace('\\', '/');
            this.skipJarEntriesSet.add(entry);
         }
      }
   }

   public void copyUpdatedJarFile(String fileName, String destFile) throws Exception {
      try {
         if (fileName.endsWith(".jar")) {
            if (File.separator.equals("/")) {
               int index = fileName.lastIndexOf(47);
               fileName = fileName.substring(index + 1);
            } else {
               int index = fileName.lastIndexOf(92);
               fileName = fileName.substring(index + 1);
            }
         }

         FileInputStream f = new FileInputStream(this.dirToZip + File.separator + "patchtemp" + File.separator + fileName);
         if (!new File(destFile).getCanonicalPath().startsWith(new File(this.dirToZip).getCanonicalPath())) {
            throw new IOException("Entry is outside of the target dir: " + new File(destFile).getName());
         } else {
            FileOutputStream w = new FileOutputStream(destFile);
            byte[] data = new byte[10240];
            BufferedInputStream origin = new BufferedInputStream(f, 10240);

            int count;
            while ((count = origin.read(data, 0, 10240)) != -1) {
               w.write(data, 0, count);
            }

            f.close();
            w.flush();
            w.close();
            origin.close();
         }
      } catch (Exception var8) {
         OUT.log(Level.SEVERE, "ERR from copyUpdatedJarFile : ", (Throwable)var8);
         throw var8;
      }
   }
}
