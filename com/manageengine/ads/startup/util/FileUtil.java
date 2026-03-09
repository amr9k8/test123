package com.manageengine.ads.startup.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.CRC32;

public class FileUtil {
   protected static Logger logger = Logger.getLogger("StartLog");

   public static boolean isEveryThingOk(File file) {
      if (!file.exists()) {
         logger.log(Level.INFO, "The File: " + file + " does not exist");
         return false;
      } else if (!file.isFile() && !file.isDirectory()) {
         logger.log(Level.INFO, file + " : is not a file");
         return false;
      } else if (!file.canRead()) {
         logger.log(Level.INFO, "The File: " + file + " does not have read permission");
         return false;
      } else if (!file.canWrite()) {
         logger.log(Level.INFO, "The File: " + file + " does not have write permission");
         return false;
      } else {
         return true;
      }
   }

   public static boolean copy(String fromFileName, String toFileName) {
      boolean ret = false;
      File fromFile = new File(fromFileName);
      File toFile = new File(toFileName);
      FileReader inputFileReader = null;
      FileWriter outFileWriter = null;
      if (isEveryThingOk(fromFile)) {
         try {
            if (toFile.isDirectory()) {
               toFile = new File(toFile, fromFile.getName());
            }

            inputFileReader = new FileReader(fromFile);
            BufferedReader bfre = new BufferedReader(inputFileReader);
            String Inline = null;
            String wholefile = "";

            while ((Inline = bfre.readLine()) != null) {
               wholefile = wholefile + Inline + "\r\n";
            }

            outFileWriter = new FileWriter(toFile);
            outFileWriter.write(wholefile);
            ret = true;
         } catch (Exception var18) {
            var18.printStackTrace();
         } finally {
            try {
               if (inputFileReader != null) {
                  inputFileReader.close();
               }

               if (outFileWriter != null) {
                  outFileWriter.close();
               }
            } catch (Exception var17) {
               var17.printStackTrace();
            }
         }
      }

      return ret;
   }

   public static long determineCRC(File file) {
      FileInputStream fis = null;
      if (file != null && file.exists()) {
         long var3;
         try {
            fis = new FileInputStream(file);
            return determineCRC(fis);
         } catch (Exception var15) {
            var15.printStackTrace();
            var3 = -1L;
         } finally {
            try {
               if (fis != null) {
                  fis.close();
               }
            } catch (Exception var14) {
               var14.printStackTrace();
            }
         }

         return var3;
      } else {
         return -1L;
      }
   }

   private static long determineCRC(InputStream in) throws IOException {
      CRC32 crc32 = new CRC32();
      byte[] newBytes = new byte[2048];

      int read;
      while ((read = in.read(newBytes)) != -1) {
         crc32.update(newBytes, 0, read);
      }

      return crc32.getValue();
   }

   public static String getFileContent(String filePath, String delimiter) {
      BufferedReader bufRead = null;
      String ret = null;

      try {
         StringBuffer outBuf = new StringBuffer();
         InputStreamReader is = new InputStreamReader(new FileInputStream(filePath), "UTF-8");
         bufRead = new BufferedReader(is);
         boolean startWrite = false;

         for (String line = bufRead.readLine(); line != null; line = bufRead.readLine()) {
            if (delimiter != null && !delimiter.equals("")) {
               if (line.contains(delimiter)) {
                  startWrite = true;
               }

               if (startWrite) {
                  outBuf.append(line);
               }

               if (line.contains("/" + delimiter)) {
                  startWrite = false;
               }
            } else {
               outBuf.append(line);
            }
         }

         ret = outBuf.toString();
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         try {
            if (bufRead != null) {
               bufRead.close();
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         }
      }

      return ret;
   }
}
