package com.manageengine.ads.fw.common.util;

import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadFileRule;
import com.adventnet.iam.security.UploadedFileItem;
import com.zoho.framework.utils.OSCheckUtil;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

public class FileUtil {
   private static final Logger LOGGER = Logger.getLogger(FileUtil.class.getName());
   public static final String[] DEFAULT_IMAGE_EXTENSION = new String[]{
      "jpg", "png", "gif", "jpeg", "tiff", "pjp", "pjpeg", "jfif", "tif", "svg", "bmp", "svgz", "webp", "ico", "xbm", "dib"
   };
   public static final String[] DEFAULT_ZIP_EXTENSION = new String[]{"zip"};
   public static final String[] DEFAULT_ICON_EXTENSION = new String[]{"ico"};
   public static final String DEFAULT_FILE_NAME_REGEX = "^[a-zA-Z0-9._ -]+$";
   private static JSONObject zipParams = new JSONObject();

   public static JSONObject getFileFromRequest(HttpServletRequest httpServletRequest, String paramName) {
      JSONObject json = new JSONObject();
      File file = null;
      String fileName = null;
      Long fileSize = null;

      try {
         if (ServletRequestHandler.isInstanceOfSecurityWrapper(httpServletRequest)) {
            SecurityRequestWrapper secrequest = (SecurityRequestWrapper)httpServletRequest;
            UploadedFileItem item = secrequest.getMultipartParameter(paramName);
            if (item != null) {
               file = item.getUploadedFile();
               fileName = item.getFileName();
               fileSize = item.getFileSize();
            }

            json.put("FILE", file);
            json.put("FILE_NAME", fileName);
            json.put("FILE_SIZE", fileSize);
         } else {
            List<FileItem> multiparts = new ServletFileUpload(new DiskFileItemFactory()).parseRequest(httpServletRequest);
            json = getFileFromMultipartRequest(multiparts, paramName);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error in getting the file from request ");
      }

      return json;
   }

   public static String getFileContent(File file, String delimiter) {
      BufferedReader bufRead = null;
      String ret = null;

      try {
         StringBuffer outBuf = new StringBuffer();
         InputStreamReader is = new InputStreamReader(new FileInputStream(file), "UTF-8");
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
         LOGGER.log(Level.SEVERE, "Error while getting file content", (Throwable)var16);
      } finally {
         try {
            if (bufRead != null) {
               bufRead.close();
            }
         } catch (Exception var15) {
            LOGGER.log(Level.SEVERE, "Error while closing buffer reader", (Throwable)var15);
         }
      }

      return ret;
   }

   public static JSONObject getFileFromMultipartRequest(List multiparts, String paramName) {
      JSONObject file = new JSONObject();

      try {
         for (FileItem item : multiparts) {
            if (!item.isFormField() && item.getFieldName().equals(paramName)) {
               String fileName = FilenameUtils.getName(item.getName());
               String tempFileName = CommonUtil.getTempFileName();
               File storeFile = new File(CommonUtil.getTempDir() + File.separator + tempFileName);
               storeFile.deleteOnExit();
               item.write(storeFile);
               file.put("FILE", storeFile);
               file.put("FILE_NAME", fileName);
               file.put("FILE_SIZE", item.getSize());
               break;
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting File From MultiPart Request", (Throwable)var8);
      }

      return file;
   }

   public static boolean validateFileExtension(
      String fileName, String fieldName, String allowedContentTypeName, long maxSizeInKB, String[] allowedExtensions, String xssPattern, String fileNameRegex
   ) {
      if (fileName != null) {
         UploadFileRule uploadFileRule = new UploadFileRule(fieldName, allowedContentTypeName, maxSizeInKB, allowedExtensions, xssPattern, fileNameRegex);
         return uploadFileRule.validateExtension(fileName);
      } else {
         return false;
      }
   }

   public static boolean validateFileExtension(String fileName, String fieldName, String allowedContentTypeName, long maxSizeInKB, String[] allowedExtensions) {
      return validateFileExtension(fileName, fieldName, allowedContentTypeName, maxSizeInKB, allowedExtensions, null, "^[a-zA-Z0-9._ -]+$");
   }

   public static boolean validateImageFileExtension(String fileName, long maxfileSizeInKB) {
      return validateFileExtension(fileName, "IMAGE_FILE", "image", maxfileSizeInKB, DEFAULT_IMAGE_EXTENSION, null, "^[a-zA-Z0-9._ -]+$");
   }

   public static boolean validateZipFileExtension(String fileName, long maxfileSizeInKB) {
      return validateFileExtension(fileName, "ZIP_FILE", "zip", maxfileSizeInKB, DEFAULT_ZIP_EXTENSION, null, "^[a-zA-Z0-9._ -]+$");
   }

   public static boolean validateIconFileExtension(String fileName, long maxfileSizeInKB) {
      return validateFileExtension(fileName, "ICON_FILE", "icon", maxfileSizeInKB, DEFAULT_ICON_EXTENSION, null, "^[a-zA-Z0-9._ -]+$");
   }

   public static boolean validateImageDimension(File fileName, int maxHeightInPixel, int maxWidthInPixel) {
      BufferedImage bimg = null;

      try {
         bimg = ImageIO.read(fileName);
         int width = bimg.getWidth();
         int height = bimg.getHeight();
         if (height <= maxHeightInPixel && width <= maxWidthInPixel) {
            return true;
         }
      } catch (IOException var6) {
         LOGGER.log(Level.SEVERE, "Exception while validating image dimension", (Throwable)var6);
      }

      return false;
   }

   public static boolean isValidFilePath(String filePath) {
      String customNamePattern;
      if (OSCheckUtil.isWindows(OSCheckUtil.getOS())) {
         customNamePattern = "^(?:[A-Za-z]\\:|\\\\)(\\\\[^\"*\\/:|<>\\\\.\\x00-\\x20]([^\"*\\/:|<>\\\\\\x00-\\x1F]*?[^\"*\\/:|<>\\\\.\\x00-\\x20])??)*?[\\\\\\/]?$";
      } else {
         customNamePattern = "^(\\/[^\"*\\/:|<>\\\\.\\x00-\\x20]([^\"*\\/:|<>\\\\\\x00-\\x1F]*?[^\"*\\/:|<>\\\\.\\x00-\\x20])??)*?\\/?$";
      }

      return Pattern.matches(customNamePattern, filePath);
   }

   public static String fileToString(File file, boolean ignoreSlashComment) throws IOException {
      StringBuilder stringBuilder = new StringBuilder();

      String readLine;
      try (
         FileReader fileReader = new FileReader(file);
         BufferedReader bufferedReader = new BufferedReader(fileReader);
      ) {
         while ((readLine = bufferedReader.readLine()) != null) {
            if (ignoreSlashComment || !readLine.startsWith("//")) {
               stringBuilder.append(readLine);
            }
         }
      }

      return stringBuilder.toString();
   }

   public static boolean deleteFile(File fileToBeDeleted) {
      if (!fileToBeDeleted.exists()) {
         LOGGER.log(Level.FINE, "File :: [{0}], Type :: File, Exists? :: false", fileToBeDeleted);
         return true;
      } else {
         LOGGER.log(Level.FINE, "Attempting to Delete File :: [{0}]", fileToBeDeleted);
         if (fileToBeDeleted.isFile()) {
            boolean deleted = fileToBeDeleted.delete();
            if (!deleted) {
               LOGGER.log(Level.SEVERE, "Error occurred while deleting the file :: {0}", fileToBeDeleted.getName());
            } else {
               LOGGER.log(Level.FINE, "Cleaning up the File :: [{0}]", fileToBeDeleted.getAbsolutePath());
            }

            return deleted;
         } else {
            LOGGER.log(Level.WARNING, "File :: [{0}], Type :: Directory", fileToBeDeleted.getAbsolutePath());
            return false;
         }
      }
   }

   public static boolean deleteDir(File fileToDelete) {
      if (!fileToDelete.exists()) {
         LOGGER.log(Level.INFO, "File :: [{0}], Type :: Directory, Exists? :: false", fileToDelete);
         return true;
      } else {
         LOGGER.log(Level.INFO, "Attempting to Delete Directory :: [{0}]", fileToDelete);
         if (!fileToDelete.isDirectory()) {
            LOGGER.log(Level.WARNING, "File :: [{0}], Type :: File", fileToDelete.getAbsolutePath());
            return false;
         } else {
            boolean deleteDir = true;
            File[] filesInDir = fileToDelete.listFiles();
            if (filesInDir != null && filesInDir.length != 0) {
               for (File file : filesInDir) {
                  boolean deleteSubEntry = false;
                  if (file.isFile()) {
                     deleteSubEntry = deleteFile(file);
                     deleteDir = deleteDir && deleteSubEntry;
                  } else {
                     deleteSubEntry = deleteDir(file);
                     deleteDir = deleteDir && deleteSubEntry;
                  }

                  if (!deleteSubEntry) {
                     LOGGER.log(Level.SEVERE, "Error occurred while deleting the file :: {0}", file.getName());
                  } else {
                     LOGGER.log(Level.FINE, "Cleaning up the File :: [{0}]", file.getAbsolutePath());
                  }
               }
            }

            boolean deleteCurrentEntry = fileToDelete.delete();
            deleteDir = deleteDir && deleteCurrentEntry;
            if (!deleteCurrentEntry) {
               LOGGER.log(Level.SEVERE, "Error occurred while deleting the file :: {0}", fileToDelete.getName());
            } else {
               LOGGER.log(Level.FINE, "Cleaning up the File :: [{0}]", fileToDelete.getAbsolutePath());
            }

            return deleteDir;
         }
      }
   }

   public static boolean isBOMEncoded(Path path) throws IOException {
      if (Files.notExists(path)) {
         throw new IllegalArgumentException("Path: " + path + " does not exists!");
      } else {
         boolean result = false;
         byte[] bom = new byte[3];

         try (InputStream is = new FileInputStream(path.toFile())) {
            is.read(bom);
            String content = new String(Hex.encodeHex(bom));
            if ("efbbbf".equalsIgnoreCase(content)) {
               result = true;
            }
         }

         return result;
      }
   }

   public static JSONObject getZipValidateParams(String ruleName) {
      if (zipParams.isEmpty()) {
         String params = CommonUtil.getProductParamValue(CommonUtil.getProductId(), "ZIP_RULE_PARAMS");
         if (params != null) {
            zipParams = new JSONObject(params);
         }
      }

      JSONObject ruleParams = new JSONObject();
      if (zipParams.has(ruleName)) {
         ruleParams = new JSONObject(zipParams.optString(ruleName));
      }

      return ruleParams;
   }

   public static void updateLinuxFolderUserPermission(String userName, List<String> foldersList) throws IOException {
      for (String folders : foldersList) {
         ProcessBuilder processBuilder = new ProcessBuilder();
         String[] bin = new String[]{"chown", "-R", userName, folders};
         processBuilder.command(bin);
         processBuilder.start();
         String[] permission = new String[]{"chmod", "-R", "700", folders};
         processBuilder.command(permission);
         processBuilder.start();
      }
   }

   public static boolean isFolderWritePermitted(String folderPath) {
      boolean isSafe = false;

      try {
         if (Files.isWritable(Paths.get(folderPath))) {
            isSafe = true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while checking isFolderWritePermitted : ", (Throwable)var3);
      }

      return isSafe;
   }

   public static JSONObject readAsJSONObject(String filePath) throws FileNotFoundException {
      File file = new File(filePath);
      if (!file.exists()) {
         throw new FileNotFoundException("File not found");
      } else {
         return new JSONObject(new JSONTokener(new FileInputStream(file)));
      }
   }

   public static JSONArray readAsJSONArray(String filePath) throws FileNotFoundException {
      File file = new File(filePath);
      if (!file.exists()) {
         throw new FileNotFoundException("File not found");
      } else {
         return new JSONArray(new JSONTokener(new FileInputStream(file)));
      }
   }
}
