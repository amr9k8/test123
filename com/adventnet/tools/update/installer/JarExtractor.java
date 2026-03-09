package com.adventnet.tools.update.installer;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class JarExtractor {
   public static File extract(URL u, File dest, boolean overwrite) throws Exception {
      String fileName = u.getFile();
      int lastSlash = fileName.lastIndexOf("/");
      fileName = fileName.substring(lastSlash + 1);
      File destAppFile = new File(dest, fileName);
      if (destAppFile.getCanonicalPath().startsWith(dest.getCanonicalPath())) {
         throw new IOException("URL is trying to reach outside of the target dir: " + fileName);
      } else {
         HttpURLConnection hurlc = (HttpURLConnection)u.openConnection();
         InputStream is = hurlc.getInputStream();
         BufferedInputStream bis = new BufferedInputStream(is);
         if (destAppFile.exists()) {
            if (overwrite) {
               extract(bis, destAppFile);
            }
         } else {
            extract(bis, destAppFile);
         }

         is.close();
         bis.close();
         hurlc.disconnect();
         return destAppFile;
      }
   }

   public static File extract(File source, File dest, boolean overwrite) throws Exception {
      File destAppFile = new File(dest, source.getName());
      if (destAppFile.exists()) {
         if (overwrite) {
            extract(source, destAppFile);
         }
      } else {
         extract(source, destAppFile);
      }

      return destAppFile;
   }

   public static void extract(File src, File dest) throws Exception {
      FileInputStream fis = new FileInputStream(src);
      BufferedInputStream bis = new BufferedInputStream(fis);
      extract(bis, dest);
      fis.close();
      bis.close();
   }

   public static void extract(InputStream is, File dest) throws Exception {
      byte[] buffer = new byte[10000];
      ZipInputStream zis = new ZipInputStream(is);

      for (ZipEntry entry = zis.getNextEntry(); entry != null; entry = zis.getNextEntry()) {
         String fileName = entry.getName();
         if (fileName.charAt(fileName.length() - 1) == '/') {
            fileName = fileName.substring(0, fileName.length() - 1);
         }

         if (fileName.charAt(0) == '/') {
            fileName = fileName.substring(1);
         }

         if (File.separatorChar != '/') {
            fileName = fileName.replace('/', File.separatorChar);
         }

         File file = new File(dest, fileName);
         if (!file.getCanonicalPath().startsWith(dest.getCanonicalPath() + File.separator)) {
            throw new IOException("Entry is outside of the target dir: " + entry.getName());
         }

         if (entry.isDirectory()) {
            file.mkdirs();
            long time = entry.getTime();
            file.setLastModified(time);
         } else if (isJar(fileName)) {
            extract(zis, file);
         } else {
            File destin = new File(dest, fileName);
            if (!destin.getCanonicalPath().startsWith(dest.getCanonicalPath() + File.separator)) {
               throw new IOException("Entry is outside of the target dir: " + entry.getName());
            }

            File parent = destin.getParentFile();
            if (!parent.exists()) {
               parent.mkdirs();
            }

            BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(file.getAbsolutePath()));
            int len = 0;

            while ((len = zis.read(buffer, 0, buffer.length)) != -1) {
               out.write(buffer, 0, len);
            }

            out.flush();
            out.close();
            long time = entry.getTime();
            destin.setLastModified(time);
            zis.closeEntry();
         }
      }
   }

   public static boolean isJar(String name) {
      return name.endsWith(".ear") || name.endsWith(".war") || name.endsWith(".jar") || name.endsWith(".sar") || name.endsWith(".rar");
   }

   public static File[] extract(File[] files, File dest, boolean overwrite) throws Exception {
      int length = files.length;
      File[] extractedLocations = new File[length];
      if (!dest.exists()) {
         dest.mkdirs();
      }

      for (int i = 0; i < length; i++) {
         File f = files[i];
         File destAppFile = new File(dest, f.getName());
         if (destAppFile.exists()) {
            if (overwrite) {
               extract(files[i], destAppFile);
            }
         } else {
            extract(files[i], destAppFile);
         }

         extractedLocations[i] = destAppFile;
      }

      return extractedLocations;
   }

   public static void main(String[] args) throws Exception {
      if (args.length < 2) {
         ConsoleOut.println("Usage:java JarExtractor [EEAR to be extracted]  [destination directory]");
         System.exit(1);
      }

      File f = new File(args[0]);
      File dest = new File(args[1]);
      extract(f, dest);
   }
}
