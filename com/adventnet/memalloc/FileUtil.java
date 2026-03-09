package com.adventnet.memalloc;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FileUtil {
   private static Logger logger = Logger.getLogger("StartLog");

   public static boolean isEveryThingOk(File file) {
      if (!file.exists()) {
         logger.log(Level.INFO, "The File: " + file + " does not exist");
         return false;
      } else if (!file.isFile() && !file.isDirectory()) {
         logger.log(Level.INFO, file + " : is not a file / directory");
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
}
