package com.adventnet.tools.update.installer.log;

import java.io.File;

public class LogFileUtil {
   private File dir;

   public LogFileUtil(File dir) {
      this.dir = dir;
   }

   public LogFileUtil(String dir) {
      this.dir = new File(dir);
   }

   public String getFileMax(String fileName) {
      int max_index = -1;
      String filetype = this.getFileType(fileName);
      String lastpart = this.getLastPart(fileName);
      if (!filetype.equalsIgnoreCase("INVALID_FORMAT") && !lastpart.equalsIgnoreCase("INVAILD_FORMAT")) {
         String max_file = null;
         if (this.dirExists()) {
            String[] files = this.dir.list();

            for (int i = 0; i < files.length; i++) {
               String files_i_firstPart = this.getFileType(files[i]);
               String files_i_lastPart = this.getLastPart(files[i]);
               if (files_i_firstPart.equals(filetype) && files_i_lastPart.equals(lastpart) && max_index < this.getFileIndex(files[i])) {
                  max_index = this.getFileIndex(files[i]);
                  max_file = files[i];
               }
            }

            return max_index == -1 ? "NOT_PRESENT" : max_file;
         } else {
            return null;
         }
      } else {
         return "INVALID_FORMAT";
      }
   }

   public int getFileCount(String fileName) {
      int count = 0;
      String filetype = this.getFileType(fileName);
      if (!filetype.equalsIgnoreCase("INVALID_FORMAT")) {
         if (this.dirExists()) {
            String[] files = this.dir.list();

            for (int i = 0; i < files.length; i++) {
               if (files[i].startsWith(filetype)) {
                  count++;
               }
            }

            return count;
         } else {
            return -1;
         }
      } else {
         return -2;
      }
   }

   public String getFileType(String fileName) {
      String fp = this.getFirstPart(fileName);
      String np = new Integer(this.getIntPart(fileName)).toString();
      if (np.equals("-2")) {
         return "INVALID_FORMAT";
      } else {
         return np.equals("0") ? fp : fp.substring(0, fp.lastIndexOf(np));
      }
   }

   public int getFileIndex(String fileName) {
      return this.getIntPart(fileName);
   }

   public String getFileNext(String fileName) {
      int np = this.getIntPart(fileName);
      return np == -2 ? "INVALID_FORMAT" : this.getFileType(fileName) + new Integer(++np).toString() + "." + this.getLastPart(fileName);
   }

   private boolean dirExists() {
      return this.dir.exists() && this.dir.isDirectory();
   }

   private String getFirstPart(String fileName) {
      if (fileName.indexOf(".") <= -1) {
         return fileName;
      } else {
         return fileName.indexOf(".") == 0 ? "INVALID_FORMAT" : fileName.substring(0, fileName.lastIndexOf("."));
      }
   }

   private String getLastPart(String fileName) {
      if (fileName.indexOf(".") <= -1) {
         return "";
      } else if (fileName.charAt(0) == '.') {
         return "INVALID_FORMAT";
      } else {
         return fileName.lastIndexOf(".") == fileName.length() - 1 ? "" : fileName.substring(fileName.lastIndexOf(".") + 1, fileName.length());
      }
   }

   private int getIntPart(String fileName) {
      String firstPart = this.getFirstPart(fileName);
      if (firstPart.equals("INVALID_FORMAT")) {
         return -2;
      } else if (firstPart == "") {
         return 0;
      } else {
         String s = "";

         try {
            for (int i = firstPart.length() - 1; i >= 0; i--) {
               char c = firstPart.charAt(i);
               if (!Character.isDigit(c)) {
                  break;
               }

               s = s + c;
            }

            String stonum = "";
            if (s.length() <= 0) {
               return 0;
            } else {
               for (int i = s.length() - 1; i >= 0; i--) {
                  stonum = stonum + s.charAt(i);
               }

               return Integer.parseInt(stonum);
            }
         } catch (Exception var7) {
            System.out.println(var7.toString());
            return -2;
         }
      }
   }
}
