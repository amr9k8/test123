package com.zoho.security.api.wrapper;

import java.io.File;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FileAccessVerify {
   private static final Logger LOGGER = Logger.getLogger(FileAccessVerify.class.getName());
   private static final List<String> DEFAULT_ALLOW_DIRECTORIES = new ArrayList<>();
   private static FileAccessVerify tempDirAccessVerifier;
   private String allowDirectory;
   private List<String> blockDirectories;

   public FileAccessVerify(String allowDirectory) throws NullPointerException, IOException, RuntimeException {
      if (allowDirectory == null) {
         throw new NullPointerException("Allow directory value should not be null");
      } else {
         this.allowDirectory = new File(allowDirectory).getCanonicalPath();
         this.validateConfiguration();
      }
   }

   public static FileAccessVerify getTempDirAccessVerifier() throws IOException {
      if (tempDirAccessVerifier == null) {
         tempDirAccessVerifier = new FileAccessVerify(new File(System.getProperty("java.io.tmpdir")).getCanonicalPath());
      }

      return tempDirAccessVerifier;
   }

   private void validateConfiguration() throws RuntimeException {
      if (DEFAULT_ALLOW_DIRECTORIES.isEmpty()) {
         throw new RuntimeException("Default allow directories are not loaded");
      } else {
         for (String defaultAllowDirectory : DEFAULT_ALLOW_DIRECTORIES) {
            if (this.allowDirectory.equals(defaultAllowDirectory) || this.allowDirectory.startsWith(defaultAllowDirectory + File.separator)) {
               return;
            }
         }

         LOGGER.log(
            Level.SEVERE,
            "The allow directory \"{0}\" should be the sub directory of any one of default allow directories: {1}",
            new Object[]{this.allowDirectory, DEFAULT_ALLOW_DIRECTORIES}
         );
         throw new RuntimeException("The allow directory should be the sub directory of any one of default allow directories");
      }
   }

   public void addBlockDirectory(String blockDirectory) throws IOException {
      if (blockDirectory != null) {
         if (this.blockDirectories == null) {
            this.blockDirectories = new ArrayList<>();
         }

         this.blockDirectories.add(blockDirectory);
      }
   }

   public String getAccessVerifiedPath(String userFilePath) throws IOException, AccessDeniedException {
      return this.getAccessVerifiedFile(userFilePath).getCanonicalPath();
   }

   public String getAccessVerifiedPath(File file) throws IOException, AccessDeniedException {
      return this.getAccessVerifiedFile(file).getCanonicalPath();
   }

   public File getAccessVerifiedFile(String userFilePath) throws IOException, AccessDeniedException {
      return this.getAccessVerifiedFile(new File(userFilePath));
   }

   public File getAccessVerifiedFile(File userFile) throws IOException, AccessDeniedException {
      File userCanonicalFile = userFile.getCanonicalFile();
      String userFileCanonicalPath = userCanonicalFile.getCanonicalPath();
      if (!this.allowDirectory.equals(userFileCanonicalPath) && !userFileCanonicalPath.startsWith(this.allowDirectory + File.separator)) {
         LOGGER.log(Level.INFO, "The given path {0} is not matched with the allow directory: {1}", new String[]{userFileCanonicalPath, this.allowDirectory});
         throw new AccessDeniedException("NOT_MATCHED_WITH_ALLOW_DIRECTORIES");
      } else {
         if (this.blockDirectories != null) {
            for (String blockDirectory : this.blockDirectories) {
               if (blockDirectory.equals(userFileCanonicalPath) || userFileCanonicalPath.startsWith(blockDirectory + File.separator)) {
                  LOGGER.log(Level.INFO, "The given path {0} is matched with the block directory: {1}", new String[]{userFileCanonicalPath, blockDirectory});
                  throw new AccessDeniedException("MATCHED_WITH_BLOCK_DIRECTORIES");
               }
            }
         }

         return userCanonicalFile;
      }
   }

   public String getAllowDirectory() {
      return this.allowDirectory;
   }

   public List<String> getBlockDirectories() {
      return this.blockDirectories;
   }

   public static List<String> getDefaultAllowDirectories() {
      return DEFAULT_ALLOW_DIRECTORIES;
   }

   static {
      try {
         DEFAULT_ALLOW_DIRECTORIES.add(new File(System.getProperty("user.home")).getCanonicalPath());
         DEFAULT_ALLOW_DIRECTORIES.add(new File(System.getProperty("java.io.tmpdir")).getCanonicalPath());
      } catch (IOException var1) {
         LOGGER.log(Level.SEVERE, "IOException occurred while loading default allow directories. Error Msg: {0}", new String[]{var1.getMessage()});
      }
   }
}
