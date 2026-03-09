package com.adventnet.tools.update.installer;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Vector;
import java.util.jar.JarOutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;

public class Zipper {
   private static final Logger OUT = Logger.getLogger(Zipper.class.getName());
   private JarOutputStream zipEngine;
   private String zipFileName;
   private int lengthCurrentDirectoryPath;
   private int countOfAddFiles = 1;
   private String dirToZip;
   private Vector fileList;

   public void intializeZipper(String filename, String dirName) throws Exception {
      this.fileList = new Vector();
      this.dirToZip = dirName;
      this.lengthCurrentDirectoryPath = (dirName
               + File.separator
               + "patchtemp"
               + File.separator
               + "jarupdate"
               + File.separator
               + filename.substring(0, filename.length() - 4))
            .length()
         + 1;

      try {
         this.zipFileName = filename;
         if (filename.endsWith(".jar")) {
            int index = filename.lastIndexOf(File.separator);
            filename = filename.substring(index + 1);
         }

         File f = new File(this.dirToZip + File.separator + "patchtemp" + File.separator + filename);
         if (!f.getCanonicalPath().startsWith(new File(this.dirToZip + File.separator + "patchtemp" + File.separator + filename).getCanonicalPath())) {
            throw new IOException("Entry is outside of the target dir: " + filename);
         } else {
            this.zipEngine = new JarOutputStream(new FileOutputStream(f));
         }
      } catch (Exception var4) {
         OUT.log(Level.SEVERE, "ERR From intializeZipper: ", (Throwable)var4);
         throw var4;
      }
   }

   public void startZipping() throws Exception {
      try {
         int length = this.fileList.size();

         for (int i = 0; i < length; i++) {
            this.zipTheEntry((String)this.fileList.elementAt(i));
         }
      } catch (Exception var3) {
         OUT.log(Level.SEVERE, "ERR from startZipping :", (Throwable)var3);
         throw var3;
      }
   }

   public void makeFileList(String dirName, List<String> filesToBeSkipped) {
      File directoryToList = new File(dirName);
      if (directoryToList.isDirectory()) {
         String[] list = directoryToList.list();
         if (list.length > 0) {
            if (!dirName.equals(
               this.dirToZip
                  + File.separator
                  + "patchtemp"
                  + File.separator
                  + "jarupdate"
                  + File.separator
                  + this.zipFileName.substring(0, this.zipFileName.length() - 4)
            )) {
               String relativePath = dirName.substring(this.lengthCurrentDirectoryPath, dirName.length());
               relativePath = relativePath.replace('\\', '/');
               if (filesToBeSkipped.contains(relativePath)) {
                  OUT.info("Skipping entry \"" + relativePath + "\" from getting bundled inside the jar.");
               } else {
                  this.fileList.addElement(relativePath);
               }
            }

            for (int i = 0; i < list.length; i++) {
               this.makeFileList(dirName + File.separator + list[i], filesToBeSkipped);
            }
         }
      } else {
         this.countOfAddFiles++;
         String relativePath = dirName.substring(this.lengthCurrentDirectoryPath, dirName.length());
         if (!dirName.equals(System.getProperty("user.dir") + File.separator + this.zipFileName)) {
            relativePath = relativePath.replace('\\', '/');
            if (filesToBeSkipped.contains(relativePath)) {
               OUT.info("Skipping entry \"" + relativePath + "\" from getting bundled inside the jar.");
            } else {
               this.fileList.addElement(relativePath);
            }
         }
      }
   }

   protected void zipTheEntry(String files) throws Exception {
      try {
         int BUFFER = 2048;
         byte[] data = new byte[BUFFER];
         FileInputStream fi = null;
         BufferedInputStream origin = null;
         ZipEntry entry = null;
         String zipEntryPath = this.dirToZip
            + File.separator
            + "patchtemp"
            + File.separator
            + "jarupdate"
            + File.separator
            + this.zipFileName.substring(0, this.zipFileName.length() - 4)
            + File.separator
            + files;
         if (!new File(zipEntryPath).isDirectory()) {
            entry = new ZipEntry(files);
            this.zipEngine.putNextEntry(entry);
            fi = new FileInputStream(zipEntryPath);
            origin = new BufferedInputStream(fi, BUFFER);

            int count;
            while ((count = origin.read(data, 0, BUFFER)) != -1) {
               this.zipEngine.write(data, 0, count);
            }

            this.zipEngine.closeEntry();
            origin.close();
            fi.close();
         } else {
            entry = new ZipEntry(files + "/");
            this.zipEngine.putNextEntry(entry);
         }
      } catch (Exception var9) {
         OUT.log(Level.SEVERE, "ERR From zipTheEntry : ", (Throwable)var9);
         throw var9;
      }
   }

   public void stopZipping() throws IOException {
      try {
         this.zipEngine.close();
         this.zipEngine = null;
      } catch (IOException var2) {
         OUT.log(Level.SEVERE, "ERR From stopZipping :", (Throwable)var2);
         throw var2;
      }
   }
}
