package com.adventnet.sym.adsm.common.server.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ZipUtility {
   private static Logger logger = Logger.getLogger(ZipUtility.class.getName());
   ZipOutputStream cpZipOutputStream = null;
   String strSource = "";
   String strTarget = "";
   String strSubstring = "";

   public static void addtoZip(String dir, String fName) {
      ZipUtility udZipUtility = new ZipUtility();
      udZipUtility.strSource = dir;
      udZipUtility.strTarget = dir + File.separator + fName;
      udZipUtility.zip();
   }

   private void zip() {
      try {
         File cpFile = new File(this.strSource);
         if (!cpFile.isFile() && !cpFile.isDirectory()) {
            logger.log(Level.INFO, "\nSource file/directory Not Found!");
            return;
         }

         if (cpFile.isDirectory()) {
            this.strSubstring = this.strSource;
         } else {
            this.strSubstring = "";
         }

         this.cpZipOutputStream = new ZipOutputStream(new FileOutputStream(this.strTarget));
         this.cpZipOutputStream.setLevel(9);
         this.zipFiles(cpFile);
         this.cpZipOutputStream.finish();
         this.cpZipOutputStream.close();
         logger.log(Level.INFO, "\n Finished creating zip file " + this.strTarget + " from source " + this.strSource);
      } catch (Exception var2) {
         var2.printStackTrace();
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
               strZipEntryName = strAbsPath.substring(this.strSource.length() + 1, strAbsPath.length());
            } else {
               strZipEntryName = cpFile.getName();
            }

            if (!this.strTarget.endsWith(strZipEntryName)) {
               byte[] b = new byte[(int)cpFile.length()];
               cpFileInputStream = new FileInputStream(cpFile);
               int i = cpFileInputStream.read(b, 0, (int)cpFile.length());
               ZipEntry cpZipEntry = new ZipEntry(strZipEntryName);
               this.cpZipOutputStream.putNextEntry(cpZipEntry);
               this.cpZipOutputStream.write(b, 0, (int)cpFile.length());
               this.cpZipOutputStream.closeEntry();
            }
         } catch (Exception var16) {
            var16.printStackTrace();
         } finally {
            if (cpFileInputStream != null) {
               try {
                  cpFileInputStream.close();
               } catch (Exception var15) {
                  var15.printStackTrace();
               }
            }
         }
      }
   }
}
