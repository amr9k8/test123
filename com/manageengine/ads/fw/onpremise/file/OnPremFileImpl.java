package com.manageengine.ads.fw.onpremise.file;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.file.FileAdapter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class OnPremFileImpl implements FileAdapter {
   @Override
   public OutputStream writeUserFile(String filePath) throws Exception {
      Long userID = AuthUtil.getUserCredential().getUserId();
      return this.writeFile(userID, filePath);
   }

   @Override
   public OutputStream writeCommonFile(String filePath) throws Exception {
      return this.writeFile(null, filePath);
   }

   @Override
   public OutputStream writeFile(Long userId, String filePath) throws Exception {
      File file = new File(buildFilePath(userId, filePath));
      this.checkAndMakeParentDir(file);
      return new FileOutputStream(file);
   }

   @Override
   public OutputStream overWriteUserFile(String filePath) throws Exception {
      return null;
   }

   @Override
   public OutputStream overWriteFile(Long userId, String filePath) throws Exception {
      return null;
   }

   @Override
   public OutputStream overWriteFile(Long userId, String filePath, String blockId) throws Exception {
      return null;
   }

   @Override
   public OutputStream overWriteFile(Long userId, String filePath, String blockId, String resourceId) throws Exception {
      return null;
   }

   private void checkAndMakeParentDir(File file) throws IOException {
      if (!file.getParentFile().exists()) {
         Files.createDirectories(file.getParentFile().toPath());
      }
   }

   @Override
   public InputStream readUserFile(String filePath) throws Exception {
      Long userID = AuthUtil.getUserCredential().getUserId();
      return this.readFile(userID, filePath);
   }

   @Override
   public InputStream readCommonFile(String filePath) throws Exception {
      return this.readFile(null, filePath);
   }

   @Override
   public InputStream readFile(Long userId, String filePath) throws Exception {
      File file = new File(buildFilePath(userId, filePath));
      if (!file.exists()) {
         file = new File(filePath);
         if (!file.exists()) {
            throw new IllegalArgumentException("No file in the specified path");
         }
      }

      return new FileInputStream(file);
   }

   @Override
   public boolean deleteUserFile(String filePath) throws Exception {
      Long userID = AuthUtil.getUserCredential().getUserId();
      return this.deleteFile(userID, filePath);
   }

   @Override
   public boolean deleteCommonFile(String filePath) throws Exception {
      return this.deleteFile(null, filePath);
   }

   @Override
   public boolean deleteFile(Long userId, String filePath) throws Exception {
      File file = new File(buildFilePath(userId, filePath));
      if (!file.exists()) {
         throw new IllegalArgumentException("No file in the specified path");
      } else {
         return file.delete();
      }
   }

   public static String buildFilePath(Long userId, String filePath) {
      if (new File(filePath).isAbsolute()) {
         return filePath;
      } else {
         StringBuilder filePathBuilder = new StringBuilder(System.getProperty("server.home"));
         String filepath = ObjectFactory.getServiceProperty("ads.files.path", null);
         if (filepath != null) {
            filePathBuilder.append(File.separator).append(filepath);
         }

         if (userId != null) {
            filePathBuilder.append(File.separator).append(userId);
         }

         filePathBuilder.append(File.separator).append(filePath);
         return filePathBuilder.toString();
      }
   }

   @Override
   public Boolean isCommonFileExists(String path) throws Exception {
      return this.isFileExists(null, path);
   }

   private Boolean isUserFileExists(String path) throws Exception {
      Long userID = AuthUtil.getUserCredential().getUserId();
      return this.isFileExists(userID, path);
   }

   private Boolean isFileExists(Long userId, String path) throws Exception {
      File file = new File(buildFilePath(userId, path));
      return file.exists();
   }

   @Override
   public List<String> getCommonFileNames(String parentPath, String filePrefix) throws Exception {
      return this.getFileNames(null, parentPath, filePrefix);
   }

   @Override
   public InputStream readUserFile(Long userId, String fileName) throws Exception {
      return this.readFile(userId, fileName);
   }

   private List<String> getUserFileNames(String parentPath, String filePrefix) throws Exception {
      Long userID = AuthUtil.getUserCredential().getUserId();
      return this.getFileNames(userID, parentPath, filePrefix);
   }

   private List<String> getFileNames(Long userId, String parentPath, String filePrefix) throws Exception {
      if (filePrefix == null) {
         throw new IllegalArgumentException("file prefix cannot be null");
      } else {
         List<String> fileLists = new ArrayList<>();
         File folder = new File(buildFilePath(userId, parentPath));

         for (File file : folder.listFiles()) {
            if (file.getName().startsWith(filePrefix)) {
               fileLists.add(file.getName());
            }
         }

         return fileLists;
      }
   }

   @Override
   public OutputStream encryptFile(String fileId, OutputStream out, boolean useGZIP, String refreshToken) throws Exception {
      return null;
   }

   @Override
   public InputStream decryptFile(String fileId, InputStream in, boolean useGZIP, String refreshToken) throws Exception {
      return null;
   }
}
