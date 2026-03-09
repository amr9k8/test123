package com.manageengine.adssp.server.util.file;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.adssp.server.support.logsupload.LogsUploadHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.HashUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.xml.parsers.DocumentBuilder;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

public class FileUtil {
   private static Logger logger = Logger.getLogger(FileUtil.class.getName());
   public static final String PRODUCT_HOME = System.getProperty("user.dir") + File.separator + "..";
   public static final String WEBAPP_HOME = System.getProperty("user.dir") + File.separator + ".." + File.separator + "webapps" + File.separator + "adssp";
   private static final HashMap<String, String> COMMON_FILE_ACCESS_PATHS = new HashMap<>();

   public static boolean isWritePermitted(String filePath, FileUtil.WHITE_LISTED_FILE_PATHS module) {
      boolean isPermitted = false;

      try {
         if (filePath != null && module != null) {
            for (String whiteListedPath : module.getAccessiblePaths()) {
               if (COMMON_FILE_ACCESS_PATHS.containsKey(whiteListedPath) && filePath.startsWith(COMMON_FILE_ACCESS_PATHS.get(whiteListedPath))) {
                  isPermitted = true;
                  break;
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.WARNING, "FileUtil :: isWritePermitted - Exception ", (Throwable)var5);
         isPermitted = false;
      }

      return isPermitted;
   }

   public static boolean findAndReplaceInFile(File modifiedFile, String containsWord, String targetWord, String replaceWord) {
      boolean isFileModified = false;
      List<String> lines = new ArrayList<>();
      BufferedReader bufferedReader = null;
      BufferedWriter bufferedWriter = null;

      try {
         bufferedReader = new BufferedReader(new FileReader(modifiedFile));

         String line;
         while ((line = bufferedReader.readLine()) != null) {
            if (line.contains(containsWord)) {
               line = line.replace(targetWord, replaceWord);
            }

            lines.add(line);
         }

         bufferedReader.close();
         bufferedWriter = new BufferedWriter(new FileWriter(modifiedFile));

         for (String cLine : lines) {
            bufferedWriter.write(cLine);
            bufferedWriter.newLine();
         }

         bufferedWriter.flush();
         bufferedWriter.close();
         isFileModified = true;
      } catch (Exception var14) {
         logger.log(Level.WARNING, "FileUtil :: findAndReplaceInFile - Exception ", (Throwable)var14);
      } finally {
         CommonUtil.closeResources(bufferedReader, bufferedWriter);
      }

      return isFileModified;
   }

   public static void writePropertyToFile(String fileName, String key, String value, boolean overWrite, FileUtil.WHITE_LISTED_FILE_PATHS module) throws Exception {
      Properties props = new Properties();
      props.setProperty(key, value);
      writePropertiesToFile(fileName, props, overWrite, module);
   }

   public static void writePropertiesToFile(String fileName, Properties props, boolean overWrite, FileUtil.WHITE_LISTED_FILE_PATHS module) throws Exception {
      logger.log(Level.INFO, "FileUtil - writeToFile : fileName : " + fileName + "\t Props : " + props);
      OutputStream out = null;

      try {
         File file = new File(fileName);
         if (file.exists()) {
            if (!isWritePermitted(file.getCanonicalPath(), module)) {
               throw new Exception("Permission denied");
            }

            out = new FileOutputStream(fileName, !overWrite);
            Enumeration e = props.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String configLine = "\n" + key + "=" + props.getProperty(key);
               out.write(configLine.getBytes());
            }

            return;
         }

         logger.log(Level.INFO, "FileUtil - writeToFile : File not found : " + fileName);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage());
         return;
      } finally {
         CommonUtil.closeResources(out);
      }
   }

   public static String storeFile(File formFile, String directory, String fileName, FileUtil.WHITE_LISTED_FILE_PATHS module) throws Exception {
      FileOutputStream fOut = null;
      InputStream fileInput = null;

      String var10;
      try {
         String destFilePath = directory + File.separator + fileName;
         File saveFile = new File(destFilePath);
         if (!isWritePermitted(saveFile.getCanonicalPath(), module)) {
            throw new Exception("adssp.login.common.error.permission_denied");
         }

         fileInput = new FileInputStream(formFile);
         byte[] file = new byte[fileInput.available()];
         fileInput.read(file);
         File saveDir = new File(directory);
         if (!saveDir.exists()) {
            saveDir.mkdirs();
         }

         if (saveFile.exists()) {
            saveFile.delete();
         }

         fOut = new FileOutputStream(saveFile);
         fOut.write(file);
         fOut.flush();
         var10 = saveFile.getAbsolutePath();
      } catch (FileNotFoundException var16) {
         throw new Exception("adssp.personalize.logo.file_not_found");
      } catch (IOException var17) {
         throw new Exception("adssp.personalize.logo.io_excep");
      } catch (Exception var18) {
         throw var18;
      } finally {
         CommonUtil.closeResources(fOut, fileInput);
      }

      return var10;
   }

   public static String getFileContent(String filePath, String tagDelimiter) {
      return getFileContent(filePath, tagDelimiter, null);
   }

   public static String getFileContent(String filePath, String tagDelimiter, String lineEndAppendText) {
      String fileContent = null;
      BufferedReader bufRead = null;

      try {
         bufRead = new BufferedReader(new InputStreamReader(new FileInputStream(filePath), "UTF-8"));
         StringBuilder outBuf = new StringBuilder();
         boolean startWrite = false;

         for (String line = bufRead.readLine(); line != null; line = bufRead.readLine()) {
            if (tagDelimiter != null && !tagDelimiter.equals("")) {
               if (line.contains(tagDelimiter)) {
                  startWrite = true;
               }

               if (startWrite) {
                  outBuf.append(line);
               }

               if (line.contains("/" + tagDelimiter)) {
                  startWrite = false;
               }
            } else {
               outBuf.append(line);
            }

            if (lineEndAppendText != null) {
               outBuf.append(lineEndAppendText);
            }
         }

         fileContent = outBuf.toString();
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage());
      } finally {
         CommonUtil.closeResources(bufRead);
      }

      return fileContent;
   }

   public static byte[] getFileContentAsBytes(String filePath, FileUtil.WHITE_LISTED_FILE_PATHS module) throws Exception {
      boolean isPermitted = false;

      try {
         if (filePath != null && module != null) {
            for (String whiteListedPath : module.getAccessiblePaths()) {
               if (COMMON_FILE_ACCESS_PATHS.containsKey(whiteListedPath) && filePath.startsWith(COMMON_FILE_ACCESS_PATHS.get(whiteListedPath))) {
                  isPermitted = true;
                  break;
               }
            }
         }

         if (isPermitted) {
            try (FileInputStream fileInputStream = new FileInputStream(filePath)) {
               byte[] contentAsBytes = new byte[fileInputStream.available()];
               fileInputStream.read(contentAsBytes);
               return contentAsBytes;
            } catch (Exception var19) {
               logger.log(Level.SEVERE, "Error occurred while getting bytes of the file :: ", (Throwable)var19);
               throw new Exception("Error occurred while getting bytes of the file");
            }
         }

         logger.log(Level.WARNING, "FileUtil :: isReadPermitted - Unauthorized Path");
      } catch (Exception var20) {
         logger.log(Level.WARNING, "FileUtil :: isReadPermitted - Exception ", (Throwable)var20);
         isPermitted = false;
      }

      return new byte[0];
   }

   public static void deleteDirectory(String directoryPath) {
      try {
         File directory = new File(directoryPath);
         File[] files = directory.listFiles();

         for (int i = 0; i < files.length; i++) {
            if (files[i].isFile()) {
               boolean isDeleteSuccess = files[i].delete();
               if (!isDeleteSuccess) {
                  logger.log(Level.INFO, "Error occurred while deleting the file :: " + files[i].getName());
               }
            }
         }

         directory.delete();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage());
      }
   }

   public static String getFolderPath(String folderName) {
      String folderPath = null;

      try {
         if (folderName != null) {
            folderPath = new File(System.getProperty("server.home")).getAbsolutePath();
            folderPath = folderPath.replaceFirst("\\\\bin\\\\..", "\\\\" + folderName + "");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage());
      }

      return folderPath;
   }

   public static File getFileFromRequest(HttpServletRequest request, String paramName) throws IAMSecurityException {
      File file = null;

      try {
         Properties statusProps = (Properties)request.getAttribute("statusProps");
         if (statusProps != null) {
            throw new IAMSecurityException((String)statusProps.get("STATUS_MESSAGE"));
         }

         UploadedFileItem uploadedFileItem = ((SecurityRequestWrapper)request).getMultipartParameter(paramName);
         if (uploadedFileItem != null) {
            file = uploadedFileItem.getUploadedFile();
         }
      } catch (IAMSecurityException var5) {
         throw var5;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage());
      }

      return file;
   }

   public static String getFileExtension(String fileName) {
      String extension = "";

      try {
         int i = fileName.lastIndexOf(46);
         if (i > 0) {
            extension = fileName.substring(i + 1);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage());
      }

      return extension;
   }

   public static boolean isUNCFilePath(String filePath) {
      return !StringUtil.isEmpty(filePath) && filePath.startsWith("\\\\");
   }

   public static String unmaskInstallationDir(String path) {
      try {
         if (StringUtil.isEmpty(path)) {
            return path;
         }

         String homeDire = getHomePath();
         if (path.startsWith("INSTALLATION_DIRECTORY")) {
            path = path.replace("INSTALLATION_DIRECTORY", homeDire);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in unmaskInstallationDir " + var2.getMessage());
      }

      return path;
   }

   public static String maskInstallationDirectory(String path) {
      try {
         if (StringUtil.isEmpty(path)) {
            return path;
         }

         String homeDire = getHomePath();
         if (isStartsWithHomeDirectory(path)) {
            path = path.replace(homeDire, "INSTALLATION_DIRECTORY");
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in maskInstallationDirectory " + var2.getMessage());
      }

      return path;
   }

   public static boolean isStartsWithHomeDirectory(String filePath) {
      try {
         if (StringUtil.isEmpty(filePath)) {
            return false;
         } else {
            String homeDire = getHomePath();
            Path path = Paths.get(filePath);
            Path homePath = Paths.get(homeDire);
            return path.startsWith(homePath);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in  isParentPath:: " + var4.getMessage());
         return false;
      }
   }

   public static String getHomePath() {
      String homeDire = "";

      try {
         File productDir = new File(PRODUCT_HOME);
         homeDire = productDir.getCanonicalPath();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, ":: Exception in  getHomePath:: " + var2.getMessage());
      }

      return homeDire;
   }

   public static void downloadFile(String downloadUrl, String outputPath) {
      HttpURLConnection connection = null;

      try {
         URL url = new URL(downloadUrl);
         connection = ADSURLConnection.openADSURLGetConnection(url);
         connection.setRequestMethod("GET");

         try (InputStream in = connection.getInputStream()) {
            File file = new File(outputPath);
            file.getParentFile().mkdirs();
            file.createNewFile();

            try (FileOutputStream out = new FileOutputStream(file)) {
               byte[] buf = new byte[1024];

               int len;
               while ((len = in.read(buf)) > 0) {
                  out.write(buf, 0, len);
               }
            }
         }
      } catch (Exception var51) {
         logger.log(Level.SEVERE, "FileUtil :: sendHttpDownloadRequest : Exception - ", var51.getMessage());
      } finally {
         if (connection != null) {
            connection.disconnect();
         }
      }
   }

   public static boolean isValidChecksum(String filePath, String checkSum, String algorithm) {
      File file = new File(filePath);
      if (!file.exists()) {
         logger.log(Level.INFO, ":: isValidChecksum :: INVALID_FILE_PATH ::");
         return false;
      } else {
         try (BufferedInputStream inputStream = new BufferedInputStream(new FileInputStream(file))) {
            return HashUtil.getHashValue(inputStream, algorithm).equalsIgnoreCase(checkSum);
         } catch (Exception var18) {
            logger.log(Level.SEVERE, ":: Exception in isValidChecksum" + var18.getMessage(), (Throwable)var18);
            return false;
         }
      }
   }

   public static void moveSourceToDestDirectory(String source, String dest, FileUtil.WHITE_LISTED_FILE_PATHS module, Boolean deleteSourceDir) {
      String serverHome = System.getProperty("user.dir");
      String sourcePath = serverHome + File.separator + ".." + File.separator + "webapps" + File.separator + "adssp" + File.separator + source;
      String destPath = serverHome + File.separator + ".." + File.separator + "webapps" + File.separator + "adssp" + File.separator + dest;

      try {
         File file = new File(sourcePath);
         File[] fList = file.listFiles();
         if (fList != null) {
            for (int i = 0; i < fList.length; i++) {
               String fName = fList[i].getName();
               File tempFiles = new File(file + File.separator + fName);
               if (!isWritePermitted(tempFiles.getCanonicalPath(), module)) {
                  throw new Exception("adssp.login.common.error.permission_denied");
               }

               storeFile(tempFiles, destPath, fName, module);
            }
         }

         if (deleteSourceDir) {
            deleteDirectory(sourcePath);
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in moveSourceToDestDirectory method :: " + var12.getMessage(), (Throwable)var12);
      }
   }

   public static String getFileNameFromPath(String filePath) {
      Path path = Paths.get(filePath);
      return path.getFileName().toString();
   }

   public static JSONObject getCustomLogoDetails(String fileName) {
      JSONObject imageDetails = new JSONObject();
      String filePath = WEBAPP_HOME + fileName.replace("/", "\\");
      imageDetails.put("LOGO_FULL_PATH", filePath);
      imageDetails.put("LOGO_EXTENSION", getFileExtension(fileName));
      imageDetails.put("LOGO_FILE_NAME", getFileNameFromPath(filePath));
      return imageDetails;
   }

   public static void copyFileToZip(ZipOutputStream zipOutputStream, BufferedInputStream bufferedInputStream, String fileName) {
      try {
         if (bufferedInputStream != null) {
            ZipEntry zipEntry = new ZipEntry(fileName);
            zipOutputStream.putNextEntry(zipEntry);
            byte[] bytes = new byte[1024];

            int length;
            while ((length = bufferedInputStream.read(bytes)) >= 0) {
               zipOutputStream.write(bytes, 0, length);
            }
         }
      } catch (IOException var9) {
         logger.log(Level.SEVERE, "Exception in copyFileToZp method :: " + var9.getMessage(), (Throwable)var9);
      } finally {
         CommonUtil.closeResources(bufferedInputStream);
      }
   }

   public static void setDistinctLogFiles(List<String> listOfFiles) {
      File[] logFiles = new File(LogsUploadHandler.LOG_DIR).listFiles();
      if (logFiles != null) {
         Arrays.sort(logFiles, Comparator.comparing(File::getName));

         for (File logFile : logFiles) {
            if (logFile.isFile() && containsExtension(logFile.getName(), LogsUploadHandler.SELECTED_EXTENSIONS)) {
               boolean isExist = false;

               for (String file : listOfFiles) {
                  if (logFile.getName().toLowerCase().startsWith(file)) {
                     isExist = true;
                     break;
                  }
               }

               if (!isExist) {
                  String filex = logFile.getName().substring(0, logFile.getName().lastIndexOf(".")).split("_")[0];
                  if (filex.matches(".+\\d+")) {
                     listOfFiles.add(filex.replaceAll("\\d+", "").toLowerCase());
                  } else {
                     listOfFiles.add(filex.toLowerCase());
                  }
               }
            }
         }
      }
   }

   public static boolean containsExtension(String fileName, ArrayList<String> extensions) {
      return extensions.contains(FilenameUtils.getExtension(fileName));
   }

   public static void replaceFile(Path sourcePath, Path destinationPath, Boolean isDeleteSourceFile) {
      try {
         Files.copy(sourcePath, destinationPath, StandardCopyOption.REPLACE_EXISTING);
         if (isDeleteSourceFile) {
            Files.delete(sourcePath);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in replaceFile method :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static boolean isValidFilePath(String pathStr) {
      String regex = "^(?:[A-Za-z]:|\\\\|INSTALLATION_DIRECTORY)(\\\\[^\"*\\\\/:|<>?]*?[^\"*\\\\/:|<>?]*)*[\\\\]?$";
      Pattern pattern = Pattern.compile(regex);
      Matcher matcher = pattern.matcher(pathStr);
      return matcher.matches();
   }

   public static NodeList getNodeListFromXml(String xmlFilePath, String nodeName) {
      Document document = null;

      try {
         if (!new File(xmlFilePath).exists()) {
            return null;
         }

         DocumentBuilder documentBuilder = com.manageengine.ads.fw.common.util.CommonUtil.getSecurityDocumentBuilder();
         document = documentBuilder.parse(xmlFilePath);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in getXMLDocument method :: " + var4.getMessage(), (Throwable)var4);
      }

      return document != null ? document.getElementsByTagName(nodeName) : null;
   }

   public static boolean isSafeFilePath(File fileToCheck, File baseDirectory) {
      try {
         File canonicalBase = baseDirectory.getCanonicalFile();
         File canonicalTarget = fileToCheck.getCanonicalFile();
         return canonicalTarget.toPath().startsWith(canonicalBase.toPath());
      } catch (IOException var4) {
         return false;
      }
   }

   static {
      try {
         COMMON_FILE_ACCESS_PATHS.put("BIN", new File(PRODUCT_HOME + File.separator + "bin" + File.separator + "ADSelfService_Enroll.hta").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put("CONF", new File(PRODUCT_HOME + File.separator + "conf").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put("IMAGES", new File(WEBAPP_HOME + File.separator + "images").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put("TEMP", new File(WEBAPP_HOME + File.separator + "temp").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put(
            "RESOURCES_DICTIONARY", new File(WEBAPP_HOME + File.separator + "resources" + File.separator + "dictionaries").getCanonicalPath()
         );
         COMMON_FILE_ACCESS_PATHS.put("RESOURCES_CHART", new File(WEBAPP_HOME + File.separator + "resources" + File.separator + "charts").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put("MAIL_ATTACHMENTS", new File(WEBAPP_HOME + File.separator + "mail_attachments").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put("IMAGE_LINKS", new File(WEBAPP_HOME + File.separator + "image_links").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put("HTML", new File(WEBAPP_HOME + File.separator + "html").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put("STYLES", new File(WEBAPP_HOME + File.separator + "styles").getCanonicalPath());
         COMMON_FILE_ACCESS_PATHS.put(
            "RSA_SDK", new File(PRODUCT_HOME + File.separator + "bin" + File.separator + "rsa" + File.separator + "sdk").getCanonicalPath()
         );
      } catch (IOException var1) {
         logger.log(Level.SEVERE, var1.getMessage());
      }
   }

   public static enum WHITE_LISTED_FILE_PATHS {
      PASSWORD_POLICY_ENFORCER("RESOURCES_DICTIONARY"),
      PERSONALIZE_PORTAL("STYLES", "IMAGES"),
      MAIL_ATTACHMENTS("MAIL_ATTACHMENTS", "IMAGE_LINKS", "TEMP"),
      MOBILE_MFA("TEMP"),
      ENROLLMENT_REPORT("HTML"),
      EXPORT_REPORT("IMAGES"),
      LOGON_SCRIPT("BIN"),
      GRAPH_GENERATOR("RESOURCES_CHART"),
      LOGON_LAYOUT("IMAGES", "TEMP"),
      AUTHENTICATOR_LOGO("IMAGES"),
      AGENT_CUSTOMIZATION("IMAGES"),
      LOGON_SETTINGS("IMAGES", "TEMP"),
      PRODUCT_LICENSE("CONF"),
      DEFAULT_PATHS("BIN", "CONF", "IMAGES", "TEMP", "RESOURCES_DICTIONARY", "MAIL_ATTACHMENTS", "IMAGE_LINKS", "HTML", "STYLES"),
      RSA_SDK("RSA_SDK");

      private final ArrayList<String> accessiblePaths;

      private WHITE_LISTED_FILE_PATHS(String... listPaths) {
         this.accessiblePaths = new ArrayList<>(Arrays.asList(listPaths));
      }

      public ArrayList<String> getAccessiblePaths() {
         return this.accessiblePaths;
      }
   }
}
