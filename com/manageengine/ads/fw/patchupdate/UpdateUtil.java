package com.manageengine.ads.fw.patchupdate;

import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;

public class UpdateUtil {
   static Logger out = Logger.getLogger("ADSLogger");

   protected static String getProductHome() {
      String productHome = System.getProperty("product.home");
      if (productHome == null) {
         productHome = System.getProperty("server.home");
      }

      return productHome;
   }

   protected static void deleteFiles(JSONArray files) {
      try {
         String productHome = getProductHome();

         for (int i = 0; i < files.length(); i++) {
            try {
               String path = files.optString(i, null);
               if (!path.startsWith(productHome)) {
                  path = productHome + File.separator + path;
               }

               out.log(Level.INFO, "File/folder path : " + path);
               File file = new File(path);
               FileUtils.forceDelete(file);
               out.log(Level.INFO, "File/folder has been deleted : " + file);
            } catch (Exception var5) {
               var5.printStackTrace();
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   protected static boolean copyFile(File srcFile, File destFile) {
      boolean result = true;

      try {
         FileUtils.copyFile(srcFile, destFile);
      } catch (Exception var4) {
         out.log(Level.INFO, "File not copied : " + srcFile.getName());
         result = false;
      }

      return result;
   }
}
