package com.manageengine.ads.fw.onpremise.util;

import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.zoho.security.api.wrapper.ZipInputStreamWrapper;
import com.zoho.security.validator.zip.ZSecZipEntry;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.Charset;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class FileUtil {
   private static Pattern dynamicDateFilePatternRegex = Pattern.compile("\\$\\{([^\\{]*)\\}");
   private static Pattern dynamicKeywordFilePatternRegex = Pattern.compile("\\$\\{\\{([^\\{]*)\\}\\}");
   private static Logger out = Logger.getLogger("ADSLogger");
   private static String tempDir = System.getProperty("server.home") + File.separator + "temp" + File.separator + "image";

   public static BufferedReader getBufferedReaderWithCharset(InputStream inputStream) {
      BufferedInputStream bufferedInputStream = new BufferedInputStream(inputStream);
      Charset charset = Charset.forName("UTF8");

      try {
         byte[] buffer = new byte[32];
         bufferedInputStream.mark(32);
         bufferedInputStream.read(buffer);
         bufferedInputStream.reset();
         boolean isUTF16 = buffer[0] == -1 && buffer[1] == -2 || buffer[0] == -2 && buffer[1] == -1;
         if (isUTF16) {
            charset = Charset.forName("UTF-16");
         }
      } catch (IOException var5) {
         var5.printStackTrace();
      }

      return new BufferedReader(new InputStreamReader(bufferedInputStream, charset));
   }

   public static String generateNewFileName(String dynamicPattern, String oldName) throws Exception {
      if (dynamicPattern != null && dynamicPattern.length() != 0) {
         try {
            int count = 0;

            for (Matcher dateMatcher = dynamicDateFilePatternRegex.matcher(dynamicPattern); dateMatcher.find() && count < 100; count++) {
               String key = dateMatcher.group(1);
               SimpleDateFormat simpleDateFormat = new SimpleDateFormat(key);
               String param = simpleDateFormat.format(new Date());
               dynamicPattern = dynamicPattern.replaceAll("\\$\\{" + key + "\\}", param);
               dateMatcher = dateMatcher.reset(dynamicPattern);
            }

            if (count >= 100) {
               throw new Exception("Invalid Dynamic Pattern");
            } else {
               Matcher keywordMatcher = dynamicKeywordFilePatternRegex.matcher(dynamicPattern);
               int nextNumber = getNextNumber(dynamicPattern, oldName);

               for (count = 0; keywordMatcher.find() && count < 100; count++) {
                  String key = keywordMatcher.group(1).toUpperCase();
                  if (key.startsWith("NUMBER_")) {
                     int numberOfDigits = NumberUtils.toInt(key.substring(7), 0);
                     dynamicPattern = dynamicPattern.replaceAll("\\$\\{\\{" + key + "\\}\\}", String.format("%0" + numberOfDigits + "d", nextNumber));
                  }

                  keywordMatcher = keywordMatcher.reset(dynamicPattern);
               }

               if (count >= 100) {
                  throw new Exception("Invalid Dynamic Pattern");
               } else {
                  return dynamicPattern;
               }
            }
         } catch (Exception var8) {
            throw new Exception("Invalid Dynamic Pattern");
         }
      } else {
         return oldName;
      }
   }

   private static int getNextNumber(String dynamicPattern, String oldName) {
      int nextNumber = 0;
      if (oldName != null && StringUtils.difference(oldName, dynamicPattern).startsWith("$")) {
         int diffIndex = StringUtils.indexOfDifference(dynamicPattern, oldName);
         StringBuilder numberStringBuilder = new StringBuilder();

         for (int i = diffIndex; i < oldName.length() && StringUtils.isNumeric(String.valueOf(oldName.charAt(i))); i++) {
            numberStringBuilder.append(oldName.charAt(i));
         }

         nextNumber = NumberUtils.toInt(numberStringBuilder.toString(), 1);
      }

      return nextNumber + 1;
   }

   public static boolean matchPattern(String starPattern, String fileName) {
      boolean status = true;

      for (int i = 0; i < starPattern.toCharArray().length && status; i++) {
         if (starPattern.charAt(i) != '*') {
            status = starPattern.charAt(i) == fileName.charAt(i);
         }
      }

      return status;
   }

   public static String generateStartPattern(String dynamicPattern) throws Exception {
      if (dynamicPattern != null && dynamicPattern.length() != 0) {
         try {
            Matcher dateMatcher = dynamicDateFilePatternRegex.matcher(dynamicPattern);

            while (dateMatcher.find()) {
               String key = dateMatcher.group(1);
               SimpleDateFormat simpleDateFormat = new SimpleDateFormat(key);
               int param = simpleDateFormat.format(new Date()).length();
               StringBuilder stringBuilder = new StringBuilder();

               for (int i = 0; i < param; i++) {
                  stringBuilder.append("*");
               }

               dynamicPattern = dynamicPattern.replaceAll("\\$\\{" + key + "\\}", stringBuilder.toString());
               dateMatcher.reset(dynamicPattern);
            }

            for (Matcher keywordMatcher = dynamicKeywordFilePatternRegex.matcher(dynamicPattern); keywordMatcher.find(); keywordMatcher.reset(dynamicPattern)) {
               String key = keywordMatcher.group(1).toUpperCase();
               if (key.startsWith("NUMBER_")) {
                  int numberOfDigits = NumberUtils.toInt(key.substring(7), 0);
                  StringBuilder stringBuilder = new StringBuilder();

                  for (int i = 0; i < numberOfDigits; i++) {
                     stringBuilder.append("*");
                  }

                  dynamicPattern = dynamicPattern.replaceAll("\\$\\{\\{" + key + "\\}\\}", stringBuilder.toString());
               }
            }

            return dynamicPattern;
         } catch (Exception var7) {
            throw new Exception("Invalid Dynamic Pattern");
         }
      } else {
         return null;
      }
   }

   public static String getFileContent(String fileLoc, String delimiter) throws Exception {
      BufferedReader bufRead = null;
      String ret = null;
      String filePath = null;
      if (SecurityFileUtil.isFilePathMatched(fileLoc, System.getProperty("server.home"))) {
         filePath = fileLoc;

         try {
            StringBuffer outBuf = new StringBuffer();
            File file = new File(filePath);
            new FileReader(file);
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
         } catch (Exception var19) {
            out.log(Level.INFO, "", (Throwable)var19);
         } finally {
            try {
               if (bufRead != null) {
                  bufRead.close();
               }
            } catch (Exception var18) {
               out.log(Level.INFO, "Error : " + var18);
            }
         }

         return ret;
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static String storeFile(File formFile, String... args) throws Exception {
      try {
         String imageLocation = tempDir;
         if (!"".equals(args[1])) {
            imageLocation = args[1];
         }

         File saveDir = new File(imageLocation);
         if (!saveDir.exists()) {
            saveDir.mkdirs();
         }

         out.log(Level.INFO, "Stored location :: " + imageLocation + " :: " + args[0]);
         File writeFile = SecurityFileUtil.getFile(imageLocation + args[0], imageLocation);
         formFile.renameTo(writeFile);
         return args[1] + args[0];
      } catch (Exception var5) {
         throw var5;
      }
   }

   public static Long getFolderSize(String folderPath) {
      try {
         Path folder = new File(folderPath).toPath();
         final AtomicLong size = new AtomicLong(0L);
         Files.walkFileTree(folder, new SimpleFileVisitor<Path>() {
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
               size.addAndGet(attrs.size());
               return FileVisitResult.CONTINUE;
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public FileVisitResult visitFile(Object var1, BasicFileAttributes var2) throws IOException {
               return this.visitFile((Path)var1, var2);
            }
         });
         return size.longValue();
      } catch (NoSuchFileException var3) {
         out.log(Level.INFO, "Folder not found :: " + folderPath);
         return null;
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
         return null;
      }
   }

   public static void moveFile(String srcPath, String destPath) {
      try {
         if (Files.exists(Paths.get(srcPath))) {
            if (Files.move(Paths.get(srcPath), Paths.get(destPath)) == null) {
               out.log(Level.INFO, "File move operation failed for " + srcPath);
            }
         } else {
            out.log(Level.INFO, "Source file missing - " + srcPath);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Boolean deleteFile(String filename) {
      try {
         Files.deleteIfExists(Paths.get(filename));
      } catch (Exception var2) {
         out.log(Level.INFO, "File delete operation failed for " + filename);
         var2.printStackTrace();
         return false;
      }

      return true;
   }

   public static boolean deleteFiles(List<String> filesToBeDeleted) {
      boolean deleteFiles = true;

      for (String filePath : filesToBeDeleted) {
         File fileToDelete = new File(filePath);
         if (fileToDelete.isFile()) {
            deleteFiles = deleteFile(fileToDelete) && deleteFiles;
         } else {
            deleteFiles = deleteDir(fileToDelete) && deleteFiles;
         }
      }

      return deleteFiles;
   }

   public static boolean deleteFile(File fileToBeDeleted) {
      if (!fileToBeDeleted.exists()) {
         out.log(Level.FINE, "File :: [{0}], Type :: File, Exists? :: false", fileToBeDeleted);
         return true;
      } else {
         out.log(Level.FINE, "Attempting to Delete File :: [{0}]", fileToBeDeleted);
         if (fileToBeDeleted.isFile()) {
            boolean deleted = fileToBeDeleted.delete();
            if (!deleted) {
               out.log(Level.SEVERE, "Error occurred while deleting the file :: {0}", fileToBeDeleted.getName());
            } else {
               out.log(Level.FINE, "Cleaning up the File :: [{0}]", fileToBeDeleted.getAbsolutePath());
            }

            return deleted;
         } else {
            out.log(Level.WARNING, "File :: [{0}], Type :: Directory", fileToBeDeleted.getAbsolutePath());
            return false;
         }
      }
   }

   public static boolean deleteDir(File fileToDelete) {
      if (!fileToDelete.exists()) {
         out.log(Level.INFO, "File :: [{0}], Type :: Directory, Exists? :: false", fileToDelete);
         return true;
      } else {
         out.log(Level.INFO, "Attempting to Delete Directory :: [{0}]", fileToDelete);
         if (!fileToDelete.isDirectory()) {
            out.log(Level.WARNING, "File :: [{0}], Type :: File", fileToDelete.getAbsolutePath());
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
                     out.log(Level.SEVERE, "Error occurred while deleting the file :: {0}", file.getName());
                  } else {
                     out.log(Level.FINE, "Cleaning up the File :: [{0}]", file.getAbsolutePath());
                  }
               }
            }

            boolean deleteCurrentEntry = fileToDelete.delete();
            deleteDir = deleteDir && deleteCurrentEntry;
            if (!deleteCurrentEntry) {
               out.log(Level.SEVERE, "Error occurred while deleting the file :: {0}", fileToDelete.getName());
            } else {
               out.log(Level.FINE, "Cleaning up the File :: [{0}]", fileToDelete.getAbsolutePath());
            }

            return deleteDir;
         }
      }
   }

   public static void unZip(String zipFile, String outputFolder) {
      try {
         String homeDir = System.getProperty("server.home");
         if (zipFile.endsWith(".7z")) {
            String _7zaFilePath = get7zaPath();
            extract_7zip(homeDir, _7zaFilePath, zipFile, outputFolder);
            return;
         }

         if (!zipFile.endsWith(".zip")) {
            zipFile = zipFile.concat(".zip");
         }

         File file = new File(zipFile);
         if (!file.exists()) {
            String folder = "The provided zip file \"" + zipFile + "\" doesn't exist.";
         }

         File folder = new File(outputFolder);
         if (!folder.exists()) {
            folder.mkdir();
         }

         ZipInputStreamWrapper zis = null;
         InputStream is = null;

         try {
            is = new FileInputStream(zipFile);
            zis = new ZipInputStreamWrapper(is);
            byte[] buffer = new byte[1024];

            ZSecZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
               String fileName = ze.getName();
               String newFile = outputFolder + File.separator + fileName;
               out.log(Level.INFO, "file unzip : {0}", new String[]{newFile});
               if (ze.isDirectory()) {
                  new File(newFile).mkdirs();
               } else {
                  out.log(Level.INFO, "file unzip : {0}", new String[]{newFile});
                  FileOutputStream fos = null;

                  try {
                     fos = new FileOutputStream(newFile);

                     int len;
                     while ((len = zis.read(buffer, 0, buffer.length)) > 0) {
                        fos.write(buffer, 0, len);
                     }

                     out.log(Level.INFO, "file unzip : {0}", new String[]{newFile});
                  } catch (Exception var23) {
                     var23.printStackTrace();
                  } finally {
                     if (fos != null) {
                        fos.close();
                     }
                  }
               }
            }
         } finally {
            if (zis != null) {
               zis.close();
            }

            if (is != null) {
               is.close();
            }
         }
      } catch (Exception var26) {
         var26.printStackTrace();
      }
   }

   public static String get7zaPath() throws IOException {
      String osName = System.getProperty("os.name").trim().toLowerCase(Locale.ENGLISH);
      boolean is64Bit = System.getProperty("sun.arch.data.model").equals("64");
      String expected7zaPath = null;
      if (osName.contains("windows")) {
         expected7zaPath = System.getProperty("tools.7zip.win.path", File.separator + "tools" + File.separator + "archiver" + File.separator + "7za.exe");
      }

      String homeDir = System.getProperty("server.home");
      String backUpDir = homeDir + File.separator + "Patch" + File.separator + "Roboupdate" + File.separator + "temp";
      String _7zaFilePath = backUpDir + File.separator + expected7zaPath;
      File _7zaFile = new File(_7zaFilePath);
      out.log(Level.INFO, "_7zaFilePath : " + _7zaFilePath + " : " + expected7zaPath + ". Is file exists : " + _7zaFile.exists());
      if (!_7zaFile.exists()) {
         _7zaFilePath = homeDir + File.separator + expected7zaPath;
      }

      return _7zaFilePath;
   }

   public static void extract_7zip(String homeDir, String binaryFilePath, String zipFilePath, String destDirPath) throws IOException, InterruptedException, Exception {
      File _7zaFile = new File(binaryFilePath);
      File zipFile = new File(zipFilePath);
      File destDir = new File(destDirPath);
      out.log(Level.INFO, "7za binary file path :: " + _7zaFile.getCanonicalPath());
      out.log(Level.INFO, "7z file path :: " + zipFile.getCanonicalPath());
      out.log(Level.INFO, "To be extracted at :: " + destDir.getCanonicalPath());
      if (!_7zaFile.exists()) {
         throw new FileNotFoundException("7za binary file not exists.");
      } else if (!zipFile.exists()) {
         throw new FileNotFoundException("jre.7z file not exists.");
      } else {
         List<String> commands = new ArrayList<>();
         commands.add(_7zaFile.getCanonicalPath());
         commands.add("x");
         commands.add(zipFile.getCanonicalPath());
         commands.add("-o" + destDir.getCanonicalPath());
         ProcessBuilder builder = new ProcessBuilder(commands);
         Process p = builder.start();

         try {
            p.waitFor();
         } catch (Exception var14) {
            out.log(Level.INFO, " ", (Throwable)var14);
         } finally {
            p.destroy();
         }
      }
   }

   public static boolean checkFilesDiffer(File f1, File f2) {
      long crc1 = determineCRC(f1);
      long crc2 = determineCRC(f2);
      return crc1 != crc2;
   }

   private static long determineCRC(File file) {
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
               out.log(Level.INFO, "Exception has occured while closing the streams :" + var14);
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

   public static String getPgSQLPid(String postmasterFile) {
      String pId = null;
      BufferedReader bufRead = null;

      try {
         String line = null;
         File file = new File(postmasterFile);
         new FileReader(file);
         InputStreamReader is = new InputStreamReader(new FileInputStream(postmasterFile), "UTF-8");
         bufRead = new BufferedReader(is);
         line = bufRead.readLine();
         if (line != null) {
            pId = line;
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      } finally {
         try {
            if (bufRead != null) {
               bufRead.close();
            }
         } catch (Exception var14) {
            out.log(Level.INFO, "Error : " + var14);
         }
      }

      return pId;
   }

   public static JSONObject getJSONFileContent(String fileLocation) throws Exception {
      String str = getFileContent(fileLocation, null);
      JSONObject json = null;

      try {
         json = new JSONObject(str);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return json;
   }

   public static Properties readPropertyFile(File propertyFile) throws IOException {
      out.log(Level.INFO, "readPropertyFile :: {0}", propertyFile);
      InputStream is = null;
      Properties indexProps = new Properties();

      try {
         is = new FileInputStream(propertyFile);
         indexProps.load(is);
         out.log(Level.FINE, "readPropertyFile :: returning props :: {0}", indexProps);
      } finally {
         if (is != null) {
            is.close();
         }
      }

      return indexProps;
   }

   public static FileLock getLockForFile(FileChannel channel, String fileName) {
      return getLockForFile(channel, fileName, false, true, 60000L);
   }

   public static FileLock getLockForFile(FileChannel channel, String fileName, boolean onlyRead) {
      return getLockForFile(channel, fileName, onlyRead, true, 60000L);
   }

   public static FileLock getLockForFile(FileChannel channel, String fileName, boolean onlyRead, boolean waitIflocked, long fileLockTimeout) {
      FileLock fileLock = null;
      out.fine("tryLock for  " + fileName);
      long startTime = System.currentTimeMillis();

      try {
         do {
            fileLock = channel.tryLock(0L, Long.MAX_VALUE, onlyRead);
            if (fileLock == null) {
               try {
                  Thread.sleep(2000L);
               } catch (InterruptedException var10) {
                  out.log(Level.INFO, var10.getMessage(), (Throwable)var10);
               }
            }
         } while (fileLock == null && System.currentTimeMillis() - startTime < fileLockTimeout && waitIflocked);
      } catch (FileNotFoundException var11) {
         out.severe("FileNotFoundException for  " + fileName + " " + var11);
      } catch (IOException var12) {
         out.severe("IOException for  " + fileName + " " + var12);
      } catch (OverlappingFileLockException var13) {
         out.severe("OverlappingFileLockException for  " + fileName + " " + var13);
      }

      if (fileLock != null) {
         out.fine("Got the lock for  " + fileName);
      }

      return fileLock;
   }

   public static void releaseLock(FileLock lock, FileChannel channel, String filename) {
      if (lock != null) {
         try {
            lock.release();
            out.fine("Lock Released for  " + filename);
         } catch (IOException var5) {
            out.severe("Failed to release lock for " + filename + " " + var5);
         }
      }

      if (channel != null) {
         try {
            channel.close();
            out.fine("Channel Released for  " + filename);
         } catch (IOException var4) {
            out.severe("Failed to close channel " + filename + " " + var4);
         }
      }
   }

   public static JSONObject getFileFromRequest(HttpServletRequest httpServletRequest, String paramName) {
      return com.manageengine.ads.fw.common.util.FileUtil.getFileFromRequest(httpServletRequest, paramName);
   }

   public static JSONArray getFilesFromMultipartRequest(List multiparts, String params) {
      JSONArray files = new JSONArray();

      try {
         for (FileItem item : multiparts) {
            if (!item.isFormField() && item.getFieldName().equals(params) && item.getName() != null && item.getName() != "") {
               JSONObject file = new JSONObject();
               String fileName = FilenameUtils.getName(item.getName());
               String tempFileName = CommonUtil.getTempFileName();
               File storeFile = new File(CommonUtil.getTempDir() + File.separator + tempFileName);
               storeFile.deleteOnExit();
               item.write(storeFile);
               file.put("FILE", storeFile);
               file.put("FILE_NAME", fileName);
               file.put("FILE_SIZE", storeFile.length());
               files.put(file);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return files;
   }

   public static JSONObject getFileFromMultipartRequest(List multiparts, String params) {
      return com.manageengine.ads.fw.common.util.FileUtil.getFileFromMultipartRequest(multiparts, params);
   }

   public static JSONArray getFilesFromRequest(HttpServletRequest request, String paramName) {
      JSONArray files = new JSONArray();

      try {
         if (ServletRequestHandler.isInstanceOfSecurityWrapper(request)) {
            SecurityRequestWrapper secrequest = (SecurityRequestWrapper)request;
            List<UploadedFileItem> item = secrequest.getMultipartParameters(paramName);

            for (int i = 0; i < item.size(); i++) {
               UploadedFileItem uploadedFile = item.get(i);
               if (uploadedFile != null) {
                  JSONObject file = new JSONObject();
                  file.put("FILE", uploadedFile.getUploadedFile());
                  file.put("FILE_NAME", uploadedFile.getFileName());
                  file.put("FILE_SIZE", uploadedFile.getFileSize());
                  files.put(file);
               }
            }
         } else {
            List<FileItem> multiparts = new ServletFileUpload(new DiskFileItemFactory()).parseRequest(request);
            files = getFilesFromMultipartRequest(multiparts, paramName);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return files;
   }

   public static void writeToFile(String fullPath, byte[] fileContent) throws IOException, FileNotFoundException {
      File file = new File(fullPath);
      file.getParentFile().mkdirs();
      file.createNewFile();

      try (FileOutputStream fis = new FileOutputStream(file)) {
         fis.write(fileContent);
      } catch (Exception var16) {
         out.log(Level.INFO, "", (Throwable)var16);
      }
   }

   public static void writeLines(File file, Charset encoding, Collection<?> lines, String lineEnding, boolean append) throws IOException {
      FileOutputStream out = null;

      try {
         out = new FileOutputStream(file, append);
         writeLines(lines, lineEnding, out, encoding);
      } finally {
         CommonUtil.closeSilently(out);
      }
   }

   public static void writeLines(Collection<?> lines, String lineEnding, OutputStream output, Charset encoding) throws IOException {
      if (encoding == null) {
         writeLines(lines, lineEnding, output);
      } else {
         if (lines == null) {
            return;
         }

         if (lineEnding == null) {
            lineEnding = System.lineSeparator();
         }

         for (Object line : lines) {
            if (line != null) {
               output.write(line.toString().getBytes(encoding));
            }

            output.write(lineEnding.getBytes(encoding));
         }
      }
   }

   public static void writeLines(Collection<?> lines, String lineEnding, OutputStream output) throws IOException {
      if (lines != null) {
         if (lineEnding == null) {
            lineEnding = System.lineSeparator();
         }

         for (Object line : lines) {
            if (line != null) {
               output.write(line.toString().getBytes());
            }

            output.write(lineEnding.getBytes());
         }
      }
   }

   public static void removeLinesFromFile(File file, ArrayList<String> linesToRemove) throws Exception {
      List<String> lines = readLines(file, Charset.defaultCharset());
      List<String> updatesLines = new ArrayList<>();

      for (String line : lines) {
         if (!linesToRemove.contains(line.trim())) {
            updatesLines.add(line);
         }
      }

      writeLines(file, Charset.defaultCharset(), updatesLines, null, false);
   }

   public static List<String> readLines(File file, Charset encoding) throws IOException {
      FileInputStream in = null;

      List var3;
      try {
         in = new FileInputStream(file);
         var3 = readLines(in, encoding);
      } finally {
         CommonUtil.closeSilently(in);
      }

      return var3;
   }

   public static List<String> readLines(InputStream input, Charset encoding) throws IOException {
      if (encoding == null) {
         return readLines(input);
      } else {
         InputStreamReader reader = new InputStreamReader(input, encoding);
         return readLines(reader);
      }
   }

   public static List<String> readLines(InputStream input) throws IOException {
      InputStreamReader reader = new InputStreamReader(input);
      return readLines(reader);
   }

   public static List<String> readLines(Reader input) throws IOException {
      BufferedReader reader = toBufferedReader(input);
      List<String> list = new ArrayList<>();

      for (String line = reader.readLine(); line != null; line = reader.readLine()) {
         list.add(line);
      }

      return list;
   }

   public static BufferedReader toBufferedReader(Reader reader) {
      return reader instanceof BufferedReader ? (BufferedReader)reader : new BufferedReader(reader);
   }

   public static void deleteTempFiles(List<String> tempFiles) {
      try {
         out.log(Level.INFO, "going to clean temp folder");
         File fileUploadDir = new File(CommonUtil.getTempDir());
         if (fileUploadDir.exists() && tempFiles != null) {
            out.log(Level.INFO, "Deleting  files : \t" + Arrays.toString(tempFiles.toArray()));

            for (String fileName : tempFiles) {
               try {
                  if (fileName.startsWith("meonefw_upload_")) {
                     new File(CommonUtil.getTempDir() + File.separator + FilenameUtils.getName(fileName)).delete();
                  }
               } catch (Exception var5) {
                  var5.printStackTrace();
               }
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void setTempFileNameInRequest(HttpServletRequest request, String tempFileName) {
      try {
         ArrayList<String> tempFiles = request.getAttribute("TEMP_FILES") != null ? (ArrayList)request.getAttribute("TEMP_FILES") : new ArrayList<>();
         tempFiles.add(tempFileName);
         request.setAttribute("TEMP_FILES", tempFiles);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void backUpFile(String scrFileLocation, String destFileLocation) {
      SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
      Timestamp limit = new Timestamp(System.currentTimeMillis());
      destFileLocation = destFileLocation + "_" + sdf.format(limit);

      try {
         FileUtils.copyFile(new File(scrFileLocation), new File(destFileLocation));
         out.log(Level.INFO, "Backup file is store succesfully as " + destFileLocation);
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception while storing backup file ", (Throwable)var5);
      }
   }

   public static long getFileSizeInBytes(String fileName) throws Exception {
      long fileSize = 0L;

      try {
         File inputFile = new File(fileName);
         if (inputFile.exists()) {
            fileSize = inputFile.length();
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in getFileSizeInBytes()", (Throwable)var4);
      }

      return fileSize;
   }

   public static JSONObject getFormattedFileSize(String fileName) throws Exception {
      JSONObject fileSize = new JSONObject();

      try {
         long fileSizeInBytes = getFileSizeInBytes(fileName);
         fileSize.put("SIZE_IN_BYTES", fileSizeInBytes);
         if (fileSizeInBytes >= 1024L) {
            long sizeInKb = fileSizeInBytes / 1024L;
            fileSize.put("SIZE_IN_KB", sizeInKb);
            if (sizeInKb >= 1024L) {
               long sizeInMb = sizeInKb / 1024L;
               fileSize.put("SIZE_IN_MB", sizeInMb);
               if (sizeInMb >= 1024L) {
                  long sizeInGB = sizeInMb / 1024L;
                  fileSize.put("SIZE_IN_GB", sizeInGB);
               }
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception in getFormattedFileSize()", (Throwable)var10);
      }

      return fileSize;
   }
}
