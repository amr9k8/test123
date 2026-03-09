package com.adventnet.tools.update.util;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

public class JarFileUtil {
   private static int BUFFER = 8192;

   public static void extractJarFile(String jarFile, ArrayList filesToExtract, File targetDir) throws Exception {
      new Hashtable();
      File tempFile = new File(jarFile);
      if (!tempFile.exists()) {
         throw new IOException("The specified Jar file [ " + tempFile + " ] does not exist");
      } else {
         JarFile jarToExtract = new JarFile(jarFile);
         if (!targetDir.exists()) {
            boolean status = targetDir.mkdirs();
         }

         Hashtable stdFileVsActFile = getStdFileVsActFile(jarToExtract, filesToExtract);
         ArrayList var20 = null;
         BufferedOutputStream boStream = null;
         BufferedInputStream biStream = null;

         try {
            Enumeration en = stdFileVsActFile.keys();

            while (en.hasMoreElements()) {
               String stdFile = (String)en.nextElement();
               String fileName = (String)stdFileVsActFile.get(stdFile);
               JarEntry zEntry = jarToExtract.getJarEntry(fileName);
               if (zEntry == null) {
                  error("The file [ " + fileName + " ] specified for extraction is not present in : " + jarFile);
               } else {
                  biStream = new BufferedInputStream(jarToExtract.getInputStream(zEntry));
                  tempFile = new File(targetDir, stdFile);
                  tempFile = tempFile.getParentFile();
                  if (tempFile != null && !tempFile.exists()) {
                     tempFile.mkdirs();
                  }

                  FileOutputStream foStream = new FileOutputStream(new File(targetDir, stdFile));
                  boStream = new BufferedOutputStream(foStream, BUFFER);
                  int count = 0;
                  byte[] data = new byte[BUFFER];

                  while ((count = biStream.read(data, 0, BUFFER)) != -1) {
                     boStream.write(data, 0, count);
                  }

                  boStream.flush();
                  foStream.close();
               }
            }
         } catch (Exception var18) {
            System.err.println("Exception while extracting the [ " + jarToExtract.getName() + " ] file.");
            var18.printStackTrace();
            throw var18;
         } finally {
            jarToExtract.close();
            if (boStream != null) {
               boStream.close();
            }

            if (biStream != null) {
               biStream.close();
            }
         }
      }
   }

   public static void createJarFile(String targetFileName, ArrayList filesToCompress, File directory) throws Exception {
      boolean addHome = true;
      if (!directory.exists()) {
         throw new IOException("The specified directory [ " + directory + " ] does not exist");
      } else {
         if (filesToCompress == null) {
            filesToCompress = Utils.recurseAndGetFiles(directory);
            addHome = false;
         }

         createEmptyFile(targetFileName);
         BufferedInputStream biStream = null;
         FileOutputStream foStream = null;
         JarOutputStream zoStream = null;

         try {
            foStream = new FileOutputStream(targetFileName);
            zoStream = new JarOutputStream(new BufferedOutputStream(foStream));
            zoStream.setMethod(8);
            byte[] data = new byte[BUFFER];

            for (int i = 0; i < filesToCompress.size(); i++) {
               String fileName = (String)filesToCompress.get(i);
               FileInputStream fiStream = null;
               if (addHome) {
                  fiStream = new FileInputStream(new File(directory, fileName));
               } else {
                  fiStream = new FileInputStream(fileName);
               }

               biStream = new BufferedInputStream(fiStream, BUFFER);
               JarEntry zEntry = new JarEntry(fileName);
               zoStream.putNextEntry(zEntry);
               int count = 0;

               while ((count = biStream.read(data, 0, BUFFER)) != -1) {
                  zoStream.write(data, 0, count);
               }

               zoStream.flush();
               fiStream.close();
            }
         } catch (Exception var16) {
            System.err.println("Unable to compress the directory [ " + directory + " ]");
            var16.printStackTrace();
            throw var16;
         } finally {
            if (biStream != null) {
               biStream.close();
            }

            if (zoStream != null) {
               zoStream.close();
            }

            if (foStream != null) {
               foStream.close();
            }
         }
      }
   }

   private static void createEmptyFile(String fileName) throws Exception {
      File file = new File(fileName);
      if (!file.exists()) {
         File parentFile = file.getParentFile();
         if (parentFile != null) {
            parentFile.mkdirs();
         }

         file.createNewFile();
      }
   }

   private static void log(String message) {
      System.out.println(message);
   }

   private static void error(String errorMessage) {
      System.err.println("[JarFileUtil] : " + errorMessage);
   }

   private static Hashtable getStdFileVsActFile(JarFile jarFile, ArrayList list) {
      Hashtable hTable = new Hashtable();
      if (list == null) {
         Enumeration en = jarFile.entries();

         while (en.hasMoreElements()) {
            JarEntry entry = (JarEntry)en.nextElement();
            if (!entry.isDirectory()) {
               String fileName = entry.getName();
               hTable.put(Utils.getUnixFileName(fileName), fileName);
            }
         }
      } else {
         list = replaceBackSlash(list);
         Enumeration en = jarFile.entries();

         while (en.hasMoreElements()) {
            JarEntry entry = (JarEntry)en.nextElement();
            if (!entry.isDirectory()) {
               String stdFileName = Utils.getUnixFileName(entry.getName());
               if (list.contains(stdFileName)) {
                  hTable.put(stdFileName, entry.getName());
               }
            }
         }
      }

      return hTable;
   }

   private static ArrayList replaceBackSlash(ArrayList list) {
      int size = list.size();

      for (int i = 0; i < size; i++) {
         String fileName = (String)list.get(i);
         list.set(i, Utils.getUnixFileName(fileName));
      }

      return list;
   }

   private static Manifest getManifest(File homeDir, ArrayList fileNames) throws IOException {
      Manifest manifest = new Manifest();
      int size = fileNames.size();

      for (int i = 0; i < size; i++) {
         String fileName = ((String)fileNames.get(i)).toUpperCase();
         if (fileName.equals("META-INF/MANIFEST.MF") || fileName.equals("META-INF\\MANIFEST.MF")) {
            fileNames.remove(i);
            FileInputStream fis = null;

            Manifest var7;
            try {
               fis = new FileInputStream(new File(homeDir, fileName));
               var7 = new Manifest(fis);
            } finally {
               try {
                  fis.close();
               } catch (Exception var14) {
               }
            }

            return var7;
         }
      }

      return manifest;
   }
}
