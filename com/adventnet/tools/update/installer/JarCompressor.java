package com.adventnet.tools.update.installer;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class JarCompressor {
   public static void compress(File sourceDir, File destFile) throws Exception {
      if (sourceDir.isDirectory()) {
         if (!destFile.exists() || !destFile.isDirectory()) {
            compressFile(sourceDir, destFile);
         }
      }
   }

   public static void compressFile(File sourceDir, File destFile) throws Exception {
      destFile = destFile.getCanonicalFile();
      sourceDir = sourceDir.getCanonicalFile();
      File[] files = sourceDir.listFiles();
      FileOutputStream fos = new FileOutputStream(destFile);
      BufferedOutputStream bos = new BufferedOutputStream(fos);
      byte[] buffer = new byte[1024];
      ZipOutputStream zos = new ZipOutputStream(bos);

      for (File file : files) {
         if (!file.equals(destFile)) {
            String fileName = file.getName();
            if (file.isDirectory() && isJar(file.getName())) {
               ZipEntry entry = new ZipEntry(fileName);
               zos.putNextEntry(entry);
               String tempDir = System.getProperty("java.io.tmpdir");
               File tempDirFile = new File(tempDir);
               File tempFile = new File(tempDirFile, file.getName());
               compressFile(file, tempFile);
               FileInputStream in = new FileInputStream(tempFile);
               BufferedInputStream bis = new BufferedInputStream(in);

               int len;
               while ((len = bis.read(buffer, 0, buffer.length)) != -1) {
                  zos.write(buffer, 0, len);
               }

               in.close();
               bis.close();
               zos.closeEntry();
               tempFile.delete();
            } else if (file.isDirectory()) {
               ZipEntry entry = new ZipEntry(fileName + "/");
               zos.putNextEntry(entry);
               zos.closeEntry();
               processDirectory(zos, file, fileName);
            } else if (file.isFile()) {
               ZipEntry entry = new ZipEntry(file.getName());
               zos.putNextEntry(entry);
               FileInputStream in = new FileInputStream(file);
               BufferedInputStream bis = new BufferedInputStream(in);

               int len;
               while ((len = bis.read(buffer, 0, buffer.length)) != -1) {
                  zos.write(buffer, 0, len);
               }

               in.close();
               bis.close();
               zos.closeEntry();
            }
         }
      }

      zos.close();
      fos.close();
      bos.close();
   }

   private static void processDirectory(ZipOutputStream zos, File dir, String prefix) throws Exception {
      if (!prefix.endsWith("/")) {
         prefix = prefix + "/";
      }

      for (File file : dir.listFiles()) {
         String fileName = file.getName();
         if (file.isDirectory() && isJar(file.getName())) {
            byte[] buffer = new byte[1024];
            ZipEntry entry = new ZipEntry(prefix + fileName);
            zos.putNextEntry(entry);
            String tempDir = System.getProperty("java.io.tmpdir");
            File tempDirFile = new File(tempDir);
            File tempFile = new File(tempDirFile, file.getName());
            compressFile(file, tempFile);
            FileInputStream in = new FileInputStream(tempFile);
            BufferedInputStream bis = new BufferedInputStream(in);

            int len;
            while ((len = bis.read(buffer, 0, buffer.length)) != -1) {
               zos.write(buffer, 0, len);
            }

            in.close();
            bis.close();
            zos.closeEntry();
            tempFile.delete();
         } else if (file.isDirectory()) {
            ZipEntry entry = new ZipEntry(prefix + fileName + "/");
            zos.putNextEntry(entry);
            zos.closeEntry();
            processDirectory(zos, file, prefix + fileName);
         } else if (file.isFile()) {
            byte[] buffer = new byte[1024];
            ZipEntry entry = new ZipEntry(prefix + fileName);
            zos.putNextEntry(entry);
            FileInputStream in = new FileInputStream(file);
            BufferedInputStream bis = new BufferedInputStream(in);

            int len;
            while ((len = bis.read(buffer, 0, buffer.length)) != -1) {
               zos.write(buffer, 0, len);
            }

            in.close();
            bis.close();
            zos.closeEntry();
         }
      }
   }

   private static boolean isJar(String name) {
      return name.endsWith(".ear") || name.endsWith(".war") || name.endsWith(".jar") || name.endsWith(".sar") || name.endsWith(".rar");
   }

   public static void main(String[] args) throws Exception {
      if (args.length < 2) {
         ConsoleOut.println("Usage:java JarCompressor [directory to be compressed]  [EEAR file name]");
         System.exit(1);
      }

      File f = new File(args[0]);
      File dest = new File(args[1]);
      compress(f, dest);
   }
}
