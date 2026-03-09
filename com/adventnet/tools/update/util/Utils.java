package com.adventnet.tools.update.util;

import java.io.File;
import java.util.ArrayList;

public class Utils {
   public static final String zip = "zip";
   public static final String ppm = "ppm";

   public static String getExtension(File f) {
      String ext = null;
      String s = f.getName();
      int i = s.lastIndexOf(46);
      if (i > 0 && i < s.length() - 1) {
         ext = s.substring(i + 1).toLowerCase();
      }

      return ext;
   }

   public static String getUnixFileName(String fileName) {
      if (fileName != null) {
         fileName = fileName.replace('\\', '/');
      }

      return fileName;
   }

   public static ArrayList recurseAndGetFiles(File directory) {
      ArrayList listToReturn = new ArrayList();
      if (directory.isDirectory()) {
         File[] fileList = directory.listFiles();

         for (int i = 0; i < fileList.length; i++) {
            File tempFile = fileList[i];
            if (tempFile.isDirectory()) {
               listToReturn.addAll(recurseAndGetFiles(tempFile));
            } else {
               listToReturn.add(getUnixFileName(tempFile.getPath()));
            }
         }
      } else {
         listToReturn.add(getUnixFileName(directory.getPath()));
      }

      return listToReturn;
   }

   public static String getRelativeFileName(String home, String absFileName) {
      home = getUnixFileName(home);
      if (!home.endsWith("/")) {
         home = home + "/";
      }

      absFileName = getUnixFileName(absFileName);
      return absFileName.startsWith(home) ? absFileName.substring(home.length()) : absFileName;
   }
}
