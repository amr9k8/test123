package com.manageengine.adssp.server.util;

import com.manageengine.ads.fw.util.FileUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ZipUtility {
   private static final Logger LOGGER = Logger.getLogger(ZipUtility.class.getName());
   ZipOutputStream cpZipOutputStream = null;
   String strSource = "";
   String strTarget = "";
   String strSubstring = "";

   public static void addtoZip(String dir, String fName, boolean isDeleteFiles) {
      File directory = new File(dir);
      File[] files = directory.listFiles();
      ZipUtility udZipUtility = new ZipUtility();
      udZipUtility.strSource = dir;
      udZipUtility.strTarget = dir + File.separator + fName;
      udZipUtility.zip();
      if (files != null && isDeleteFiles) {
         for (File file : files) {
            try {
               FileUtil.deleteFile(file);
            } catch (Exception var11) {
               LOGGER.log(Level.SEVERE, " :: Exception in deleting files :: " + var11.getMessage(), (Throwable)var11);
            }
         }
      }
   }

   private void zip() {
      try {
         File cpFile = new File(this.strSource);
         if (!cpFile.isFile() && !cpFile.isDirectory()) {
            LOGGER.log(Level.INFO, "\nSource file/directory Not Found!");
            return;
         }

         if (cpFile.isDirectory()) {
            this.strSubstring = this.strSource;
         }

         this.cpZipOutputStream = new ZipOutputStream(new FileOutputStream(this.strTarget));
         this.cpZipOutputStream.setLevel(9);
         this.zipFiles(cpFile);
         this.cpZipOutputStream.finish();
         this.cpZipOutputStream.close();
         LOGGER.log(Level.INFO, "\n Finished creating zip file " + this.strTarget + " from source " + this.strSource);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in zip method :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   private void zipFiles(File cpFile) {
      if (cpFile.isDirectory()) {
         File[] fList = cpFile.listFiles();

         for (int i = 0; i < fList.length; i++) {
            this.zipFiles(fList[i]);
         }
      } else {
         FileInputStream cpFileInputStream = null;

         try {
            String strAbsPath = cpFile.getAbsolutePath();
            String strZipEntryName = "";
            if (!this.strSubstring.equals("")) {
               strZipEntryName = strAbsPath.substring(new File(this.strSource).getAbsolutePath().length() + 1, strAbsPath.length());
            } else {
               strZipEntryName = cpFile.getName();
            }

            checkForZipSlip(new File(this.strSource), strZipEntryName);
            if (!this.strTarget.endsWith(strZipEntryName)) {
               byte[] b = new byte[(int)cpFile.length()];
               cpFileInputStream = new FileInputStream(cpFile);
               int i = cpFileInputStream.read(b, 0, (int)cpFile.length());
               ZipEntry cpZipEntry = new ZipEntry(strZipEntryName);
               this.cpZipOutputStream.putNextEntry(cpZipEntry);
               this.cpZipOutputStream.write(b, 0, (int)cpFile.length());
               this.cpZipOutputStream.closeEntry();
            }
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception in zipFiles method :: " + var11.getMessage(), (Throwable)var11);
         } finally {
            CommonUtil.closeResources(cpFileInputStream);
         }
      }
   }

   public static void compressFiles(String currentDir, ZipOutputStream zout, File[] files) throws Exception {
      FileInputStream fin = null;

      try {
         byte[] buffer = new byte[4096];

         for (File fi : files) {
            if (fi.isDirectory()) {
               compressFiles(currentDir + "/" + fi.getName(), zout, fi.listFiles());
            } else {
               ZipEntry ze = new ZipEntry(currentDir + "/" + fi.getName());
               fin = new FileInputStream(fi.getPath());
               zout.putNextEntry(ze);

               int length;
               while ((length = fin.read(buffer)) > 0) {
                  zout.write(buffer, 0, length);
               }

               zout.flush();
               zout.closeEntry();
               fin.close();
            }
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "\n ZipUtiltiy::compressFiles - Exception  ", (Throwable)var14);
      } finally {
         if (fin != null) {
            fin.close();
         }
      }
   }

   public static File checkForZipSlip(File targetDir, String entryName) throws IOException {
      File file = new File(targetDir, entryName);
      if (!com.manageengine.adssp.server.util.file.FileUtil.isSafeFilePath(file, targetDir)) {
         LOGGER.log(Level.SEVERE, "ZIP Slip attempt restricted for entry: " + entryName);
         throw new IOException("Blocked Zip Slip attempt: " + entryName);
      } else {
         return file.getCanonicalFile();
      }
   }
}
