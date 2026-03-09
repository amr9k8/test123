package com.adventnet.tools.prevalent;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.logging.Logger;

public class RestoreBackUp {
   private static final Logger LOGGER = Logger.getLogger(RestoreBackUp.class.getName());
   private static ArrayList<Integer> restorationErrorCodes = null;

   public void licenseRestoreValidation(ThreadWorn ntw, String licenseBackUpDir, String licenseDir, String homeDir) {
      boolean returnValue = false;
      if (ntw != null) {
         returnValue = ntw.isBare();
      }

      if (!returnValue && licenseBackUpDir != null && this.isErrorCodeAllowedForRestoration(LUtil.getErrorDetails())) {
         LOGGER.info(" license restoration started ");
         this.startLicenseRestoration(licenseBackUpDir, licenseDir, homeDir);
      }
   }

   private void startLicenseRestoration(String licenseBackUpDir, String licenseDir, String homeDir) {
      try {
         if (this.isBackUpFilesExistence(licenseBackUpDir, homeDir)) {
            this.copyFile(
               homeDir + File.separator + licenseBackUpDir + File.separator + "product.dat",
               homeDir + File.separator + licenseDir + File.separator + "product.dat"
            );
            this.copyFile(
               homeDir + File.separator + licenseBackUpDir + File.separator + "petinfo.dat",
               homeDir + File.separator + licenseDir + File.separator + "petinfo.dat"
            );
            this.copyFile(
               homeDir + File.separator + licenseBackUpDir + File.separator + "AdventNetLicense.xml",
               homeDir + File.separator + licenseDir + File.separator + "AdventNetLicense.xml"
            );
            LOGGER.info("license restoration completed ");
            Wield.getInstance().validateInvoke("License Agreement", homeDir, false, licenseDir, true);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   private boolean isBackUpFilesExistence(String licenseBackUpDir, String homeDir) {
      File prdFile = new File(homeDir + File.separator + licenseBackUpDir + File.separator + "product.dat");
      File petFile = new File(homeDir + File.separator + licenseBackUpDir + File.separator + "petinfo.dat");
      File licenseFile = new File(homeDir + File.separator + licenseBackUpDir + File.separator + "AdventNetLicense.xml");
      return prdFile.exists() && petFile.exists() && licenseFile.exists();
   }

   public void copyFile(String fromloc, String toloc) throws IOException {
      FileOutputStream fos = null;
      FileInputStream fis = null;
      BufferedInputStream bis = null;

      try {
         int bufLength = 1024;
         int c = 0;
         int br = 0;
         fos = new FileOutputStream(toloc);
         fis = new FileInputStream(fromloc);
         bis = new BufferedInputStream(fis, bufLength);
         byte[] bufr = new byte[bufLength];

         while ((c = bis.read(bufr, 0, bufLength)) != -1) {
            fos.write(bufr, 0, c);
            br += c;
         }

         LOGGER.info("Copied back up files successfully ");
      } catch (Exception var13) {
         LOGGER.info("Error in copying file ");
         var13.printStackTrace();
      } finally {
         if (fos != null) {
            fos.close();
         }

         if (bis != null) {
            bis.close();
         }

         if (fis != null) {
            fis.close();
         }
      }
   }

   private boolean isErrorCodeAllowedForRestoration(ErrorDetails errorDet) {
      return restorationErrorCodes.contains(errorDet.getErrorCode());
   }

   public void backUpLicenseFiles(String homeDir, String licenseFileDir, String licenseBackUpDir) {
      try {
         if (licenseBackUpDir == null) {
            licenseBackUpDir = "keybkp";
         }

         File backUpDir = new File(homeDir + File.separator + licenseBackUpDir);
         if (!backUpDir.exists()) {
            backUpDir.mkdirs();
         }

         this.copyFile(
            homeDir + File.separator + licenseFileDir + File.separator + "product.dat",
            homeDir + File.separator + licenseBackUpDir + File.separator + "product.dat"
         );
         this.copyFile(
            homeDir + File.separator + licenseFileDir + File.separator + "petinfo.dat",
            homeDir + File.separator + licenseBackUpDir + File.separator + "petinfo.dat"
         );
         this.copyFile(
            homeDir + File.separator + licenseFileDir + File.separator + "AdventNetLicense.xml",
            homeDir + File.separator + licenseBackUpDir + File.separator + "AdventNetLicense.xml"
         );
         System.out.println("license back up completed ..");
      } catch (IOException var5) {
         var5.printStackTrace();
      }
   }

   static {
      restorationErrorCodes = new ArrayList<>();
      restorationErrorCodes.add(501);
      restorationErrorCodes.add(469);
      restorationErrorCodes.add(474);
      restorationErrorCodes.add(499);
      restorationErrorCodes.add(520);
      restorationErrorCodes.add(529);
      restorationErrorCodes.add(530);
      restorationErrorCodes.add(531);
      restorationErrorCodes.add(532);
      restorationErrorCodes.add(534);
      restorationErrorCodes.add(535);
      restorationErrorCodes.add(536);
   }
}
