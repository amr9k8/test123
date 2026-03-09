package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.struts.upload.MultipartRequestWrapper;
import org.json.JSONObject;

public class DirectoryUtil {
   private static String fileDir = System.getProperty("user.dir")
      + File.separator
      + ".."
      + File.separator
      + "webapps"
      + File.separator
      + "adssp"
      + File.separator;
   private static Logger logger = Logger.getLogger("DirectoryUtil");

   public static String setAttachments(JSONObject fileSettings, HttpServletRequest request) {
      String prodHome = "-NA-";

      try {
         String tableName = fileSettings.optString("TABLE_NAME", null);
         Column col = Column.getColumn(tableName, "SCHEDULE_ID");
         new Criteria(col, new Long(fileSettings.optString("SCHEDULE_ID", null)), 0);
         String path = "mail_attachments/scheduler/";
         String folderName = "-";
         String dirExistence = fileSettings.optString("DIR_EXIST", null);
         String FileNames = fileSettings.optString("STORE_FILES", null);
         String[] fileList = FileNames.split(";;;");
         if ("false".equalsIgnoreCase(dirExistence)) {
            folderName = Long.toString(System.nanoTime());
            prodHome = new File(System.getProperty("server.home")).getAbsolutePath();
            prodHome = prodHome.replaceFirst("\\\\bin\\\\..", "\\\\webapps\\\\adssp\\\\mail_attachments\\\\scheduler\\\\" + folderName);
            logger.log(Level.INFO, "Destination Folder: " + prodHome);
            if (prodHome != null && !prodHome.equals("")) {
               File f = new File(prodHome);
               if (!f.exists()) {
                  f.mkdirs();
               }

               prodHome = "mail_attachments\\\\scheduler\\\\" + folderName;
            }
         } else {
            folderName = fileSettings.optString("FOLDER_NAME", null);
         }

         path = path + folderName + "/";
         moveFiles(fileList, path, request, "MAIL_ATTACHMENTS_IN");
      } catch (Exception var12) {
         logger.log(Level.INFO, "Error in Folder Creation::" + var12);
         var12.printStackTrace();
      }

      return prodHome;
   }

   public static void moveFiles(String[] fileNames, String dirPath, HttpServletRequest request, String parameter) {
      try {
         request = (HttpServletRequest)((MultipartRequestWrapper)request).getRequest();
         ArrayList<String> fileName = new ArrayList<>();
         ArrayList<File> formFile = getFilesFromRequest(request, parameter);
         if (formFile.get(0) != null) {
            fileName = getUploadedFileNames(request, parameter);
         }

         for (int k = 0; k < fileNames.length; k++) {
            for (int i = 0; i < formFile.size(); i++) {
               if (formFile.get(i) != null && formFile.get(i).getName() != null && formFile.get(i).getName().length() > 0) {
                  logger.log(Level.FINE, "Filelist: " + fileNames[k] + " FileName Fetched:" + fileName.get(i));
                  if (StrUtil.decodeURIComponent(fileNames[k]).equals(fileName.get(i))) {
                     String filestore = storeFile(formFile.get(i), fileName.get(i), dirPath);
                     logger.log(Level.FINE, "Storage Path: " + filestore);
                     break;
                  }
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static String storeFile(File formFile, String... args) throws Exception {
      try {
         String fileLocation = fileDir;
         if (!"".equals(args[1])) {
            fileLocation = fileDir + args[1];
         }

         FileUtil.storeFile(formFile, fileLocation, fileLocation + args[0], WHITE_LISTED_FILE_PATHS.MAIL_ATTACHMENTS);
         logger.log(Level.INFO, "Stored location :: " + fileLocation + " :: " + args[0]);
         return args[1] + args[0];
      } catch (Exception var3) {
         throw var3;
      }
   }

   public static ArrayList<String> getUploadedFileNames(HttpServletRequest request, String paramName) {
      ArrayList<String> fileNames = new ArrayList<>();

      try {
         SecurityRequestWrapper secrequest = (SecurityRequestWrapper)request;
         List<UploadedFileItem> item = secrequest.getMultipartParameters(paramName);

         for (int i = 0; i < item.size(); i++) {
            if (item.get(i) != null) {
               fileNames.add(item.get(i).getFileName());
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return fileNames;
   }

   public static ArrayList<File> getFilesFromRequest(HttpServletRequest request, String paramName) {
      ArrayList<File> file = new ArrayList<>();

      try {
         SecurityRequestWrapper secrequest = (SecurityRequestWrapper)request;
         List<UploadedFileItem> item = secrequest.getMultipartParameters(paramName);

         for (int i = 0; i < item.size(); i++) {
            if (item.get(i) != null) {
               file.add(item.get(i).getUploadedFile());
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return file;
   }
}
