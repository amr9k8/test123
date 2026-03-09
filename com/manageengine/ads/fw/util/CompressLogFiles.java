package com.manageengine.ads.fw.util;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.commons.io.FileUtils;

public class CompressLogFiles {
   private static Logger logger = Logger.getLogger("ADSLogger");

   private static String getCurrentDateTime() {
      SimpleDateFormat dateFormat = new SimpleDateFormat("dd_MM_yyyy_HH_mm");
      return dateFormat.format(new Date());
   }

   public static void main(String[] args) {
      try {
         compress(args[0], args[1]);
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   public static synchronized String compress(String homeDir, String zipDir) throws Exception {
      String productName = CommonUtil.getProductName();
      if (productName != null) {
         productName = productName.replaceAll(" ", "");
      } else {
         productName = getProductName(homeDir).replaceAll(" ", "");
      }

      String fileName = productName + "_Logs_" + getCurrentDateTime() + ".zip";
      File archiveDir = new File(zipDir);
      BufferedInputStream bis = null;
      ZipOutputStream zos = null;
      if (!archiveDir.exists()) {
         archiveDir.mkdir();
      }

      try {
         File mySqlErrDir = new File(homeDir + File.separator + "mysql" + File.separator + "data");
         if (mySqlErrDir.exists()) {
            String[] files = mySqlErrDir.list();

            for (String file : files) {
               if (file.endsWith(".err")) {
                  File mySqlErrFile = new File(homeDir + File.separator + "mysql" + File.separator + "data" + File.separator + file);
                  copyFile(mySqlErrFile, new File(zipDir, file));
               }
            }
         }

         File pgSqlErrDir = new File(homeDir + File.separator + "pgsql" + File.separator + "data");
         if (pgSqlErrDir.exists()) {
            String[] files = pgSqlErrDir.list();

            for (String filex : files) {
               if (filex.endsWith(".err")) {
                  File pgSqlErrFile = new File(homeDir + File.separator + "pgsql" + File.separator + "data" + File.separator + filex);
                  copyFile(pgSqlErrFile, new File(zipDir, filex));
               }
            }
         }

         File nativeLogDir = new File(homeDir + File.separator + "bin");
         if (nativeLogDir.exists()) {
            String[] files = nativeLogDir.list();

            for (String filexx : files) {
               if (filexx.endsWith(".log") && filexx.startsWith("hs_err")) {
                  File nativeLogFile = new File(homeDir + File.separator + "bin" + File.separator + filexx);
                  copyFile(nativeLogFile, new File(zipDir, filexx));
               }
            }
         }

         String directoriesToIncludeParam = ObjectFactory.getServiceProperty("ads.compress_logs.log_folders", null);
         if (directoriesToIncludeParam != null && !directoriesToIncludeParam.isEmpty()) {
            directoriesToIncludeParam = directoriesToIncludeParam + ",logs";
         } else {
            directoriesToIncludeParam = "logs";
         }

         String[] directoriesToInclude = directoriesToIncludeParam.split(",");
         String reg = ".*([.]txt[.0-9]*)$";

         for (String folder : directoriesToInclude) {
            String copyToDir = zipDir;
            if (!folder.equals("logs")) {
               copyToDir = zipDir + File.separator + folder;
               new File(copyToDir).mkdirs();
            }

            File logsLogDir = new File(homeDir + File.separator + folder);
            if (logsLogDir.exists() && logsLogDir.isDirectory()) {
               String[] files = logsLogDir.list();

               for (String filexxx : files) {
                  logger.log(Level.INFO, "File to add for zip : " + filexxx + " : " + filexxx.matches(reg));
                  if (filexxx.endsWith(".txt") || filexxx.endsWith(".log") || filexxx.matches(reg)) {
                     File logsLogFile = new File(homeDir + File.separator + folder + File.separator + filexxx);
                     copyFile(logsLogFile, new File(copyToDir, filexxx));
                  }
               }
            }
         }

         String[] files = archiveDir.list();
         zos = new ZipOutputStream(new FileOutputStream(zipDir + File.separator + File.separator + fileName));
         List<File> listFiles = new ArrayList<>();

         for (int i = 0; i < files.length; i++) {
            listFiles.add(new File(zipDir + File.separator + File.separator + files[i]));
         }

         for (File filexxxx : listFiles) {
            if (filexxxx.isDirectory()) {
               zipDirectory(filexxxx, filexxxx.getName(), zos);
            } else if (!filexxxx.getName().endsWith(".zip")) {
               zipFile(filexxxx, filexxxx.getName(), zos);
            }
         }
      } catch (Exception var28) {
         logger.log(Level.INFO, " ", (Throwable)var28);
         logger.log(Level.WARNING, "Error occurred in zipping logs files");
         fileName = null;
      } finally {
         if (zos != null) {
            zos.flush();
            zos.close();
         }
      }

      return fileName;
   }

   private static void zipDirectory(File folder, String parentFolder, ZipOutputStream zos) throws FileNotFoundException, IOException {
      for (File file : folder.listFiles()) {
         if (file.isDirectory()) {
            zipDirectory(file, parentFolder + File.separator + file.getName(), zos);
         } else {
            zipFile(file, parentFolder + File.separator + file.getName(), zos);
         }
      }

      FileUtils.deleteDirectory(folder);
   }

   private static void zipFile(File file, String fileName, ZipOutputStream zos) throws FileNotFoundException, IOException {
      BufferedInputStream bis = null;

      try {
         bis = new BufferedInputStream(new FileInputStream(file));
         ZipEntry zipEntry = new ZipEntry(fileName);
         zos.putNextEntry(zipEntry);
         byte[] bytes = new byte[1024];

         int length;
         while ((length = bis.read(bytes)) >= 0) {
            zos.write(bytes, 0, length);
         }
      } finally {
         if (bis != null) {
            bis.close();
         }

         file.delete();
         zos.closeEntry();
      }
   }

   private static void copyFile(File src, File dst) throws IOException {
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

   private static String getProductName(String homeDir) {
      FileInputStream productConf = null;
      Properties productDetails = new Properties();

      try {
         File productFile = new File(homeDir + File.separator + "conf" + File.separator + "product.conf");
         if (productFile.exists()) {
            productConf = new FileInputStream(productFile);
            productDetails.load(productConf);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
      } finally {
         if (productConf != null) {
            try {
               productConf.close();
            } catch (Exception var11) {
               logger.log(Level.INFO, " ", (Throwable)var11);
            }
         }
      }

      return productDetails.getProperty("product.name");
   }
}
