package com.manageengine.ads.fw.roboupdate.process.preprocess;

import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.tools.update.util.JarFileUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdateFileUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdater;
import com.manageengine.ads.fw.roboupdate.process.ProcessorInterface;
import com.manageengine.ads.fw.roboupdate.process.RoboUpdateInfoParser;
import com.manageengine.ads.fw.roboupdate.process.RoboUpdateProcessUtil;
import com.manageengine.ads.fw.ssl.TrustStoreUtil;
import com.zoho.security.api.wrapper.ZipInputStreamWrapper;
import com.zoho.security.validator.zip.ZSecZipEntry;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;

public class JREUpdater implements ProcessorInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String userHome = System.getProperty("user.dir");
   private static String homeDir = "";

   @Override
   public Properties preInstall(String version, String buildNo, String ppmLocation) {
      logger.log(Level.INFO, "JREUpdater preInstall : " + version + " : " + buildNo + " : " + ppmLocation);
      RoboUpdateUtil.removePreLaunchEntriesInWrapper(true);
      return new Properties();
   }

   @Override
   public Properties install(JSONObject patchDetails, RoboUpdateInfoParser parser) {
      userHome = System.getProperty("user.dir");
      int m = userHome.lastIndexOf("\\");
      homeDir = userHome.substring(0, m);
      System.setProperty("server.home", homeDir);
      Properties returnProp = new Properties();
      Boolean isUpdated = false;
      String status = "FAILED";
      String productId = "0";
      String buildNo = "0";
      String version = "0";

      try {
         Properties prop = parser.getProcessProperties("JREUpdater");
         logger.log(Level.INFO, "JREUpdater properties : " + prop);
         if (prop != null && patchDetails != null) {
            productId = patchDetails.optString("productId", null);
            buildNo = patchDetails.optString("buildNo", null);
            version = patchDetails.optString("version", null);
            String patchLocation = homeDir + "/Patch/Roboupdate";
            String tempPPMDir = patchLocation + File.separator + "temp";
            String expectedVersion = (String)prop.get("expected_version");
            String existingVersion = System.getProperty("java.version");
            if (!isJREUpdated(expectedVersion, existingVersion)) {
               RoboUpdateProcessUtil.printMessage("\n\n");
               RoboUpdateProcessUtil.printMessage("===========================================================================");
               RoboUpdateProcessUtil.printMessage("UnZipping new jre folder...");
               boolean is64Bit = System.getProperty("sun.arch.data.model").equals("64");
               String osName = System.getProperty("os.name").trim().toLowerCase(Locale.ENGLISH);
               boolean isWindows = osName.toLowerCase(Locale.ENGLISH).indexOf("windows") >= 0;
               if (osName.contains("linux")) {
                  String var10000 = "lin";
               } else {
                  String var25 = isWindows ? "wind" : "mac";
               }

               ArrayList dependentClassList = parser.getDependentJarForProcess("JREUpdater");
               dependentClassList.add("tools/archiver/7za.exe");
               String bundledJREPath = getbundledJREPath(tempPPMDir);
               String ppmPatch = patchDetails.optString("patchFile", null);
               String ppmFileName = ppmPatch.substring(ppmPatch.lastIndexOf("/") + 1);
               logger.log(Level.INFO, "JREUpdater dependentClassList : " + dependentClassList);
               JarFileUtil.extractJarFile(patchLocation + File.separator + ppmFileName, dependentClassList, new File(tempPPMDir));
               this.unZip(bundledJREPath);
               this.unPackFiles();
               RoboUpdateProcessUtil.printMessage("Sucessfully unzipped jre_new");
               isUpdated = validateExtractedJREVersion(expectedVersion);
               status = isUpdated ? "SUCCESS" : "FAILED";
               if (!isUpdated) {
                  PersistenceInitializer.loadPersistenceConfigurations();
                  ADSResourceBundle rb = RoboUpdater.getRUBundle(parser.getProperty("resourceBundleName"));
                  RoboUpdater.sendMail(rb.getString("AD360 failed to update!"), rb.getString("AD360 failed to update to latest build at JREUpdater task"), rb);
               }
            } else {
               status = "ALREADY UPDATED";
            }
         }
      } catch (Exception var24) {
         var24.printStackTrace();
      }

      RoboUpdateFileUtil.updateProcessAuditToFile(
         productId, buildNo, version, String.valueOf(isUpdated), status, "JREUpdater", String.valueOf(new Date().getTime())
      );
      returnProp.put("STATUS_MESSAGE", status);
      return returnProp;
   }

   @Override
   public Properties revert(JSONObject patchDetails, RoboUpdateInfoParser parser, Long status) {
      try {
         logger.log(Level.INFO, "Going to delete jre_new");
         userHome = System.getProperty("user.dir");
         int m = userHome.lastIndexOf("\\");
         homeDir = userHome.substring(0, m);
         File tempDir = new File(homeDir + File.separator + "jre_new");
         FileUtils.deleteDirectory(tempDir);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return new Properties();
   }

   @Override
   public Properties postInstall(String version, String buildNo, String ppmLocation, boolean processStatus) {
      logger.log(Level.INFO, "JREUpdater postInstall : " + version + " : " + buildNo + " : " + ppmLocation + " : " + processStatus);
      return new Properties();
   }

   private static boolean isJREUpdated(String expectedVersion, String existingVersion) {
      boolean isupdated = true;
      if (!existingVersion.equals(expectedVersion)) {
         int existingMajorVersion = getMajorVersion(existingVersion);
         int existingMinorVersion = getMinorVersion(existingVersion);
         int expectedMajorVersion = getMajorVersion(expectedVersion);
         int expectedMinorVersion = getMinorVersion(expectedVersion);
         if (existingMajorVersion < expectedMajorVersion || existingMajorVersion == expectedMajorVersion && existingMinorVersion < expectedMinorVersion) {
            isupdated = false;
         }

         logger.log(
            Level.INFO,
            "Jre Version - existingMajorVersion : "
               + existingMajorVersion
               + ", existingMinorVersion : "
               + existingMinorVersion
               + ", expectedMajorVersion: "
               + expectedMajorVersion
               + ", expectedMinorVersion : "
               + expectedMinorVersion
         );
      }

      logger.log(Level.INFO, "isJREUpdated : " + isupdated + " : " + existingVersion + ", " + expectedVersion);
      return isupdated;
   }

   private static int getMajorVersion(String javaVersion) {
      String[] split = javaVersion.split("\\.");
      return Integer.parseInt(split[1]);
   }

   private static int getMinorVersion(String javaVersion) {
      String[] split = javaVersion.split("\\.");
      String minorVersion = split[2];
      return Integer.parseInt(minorVersion.indexOf("_") > 0 ? minorVersion.split("_")[1] : minorVersion);
   }

   private static String getbundledJREPath(String backUpDir) throws IOException {
      boolean is64Bit = System.getProperty("sun.arch.data.model").equals("64");
      String osName = System.getProperty("os.name").trim().toLowerCase(Locale.ENGLISH);
      boolean isWindows = osName.toLowerCase(Locale.ENGLISH).indexOf("windows") >= 0;
      String os = osName.contains("linux") ? "lin" : (isWindows ? "win" : "mac");
      String bundledJREPath = backUpDir + File.separator + "jre_new" + File.separator + "jre_" + os + "_" + (is64Bit ? "64" : "32") + ".7z";
      File bundledJRE = new File(bundledJREPath);
      if (!bundledJRE.exists()) {
         bundledJREPath = bundledJREPath.replace(".7z", ".zip");
         bundledJRE = new File(bundledJREPath);
      }

      return bundledJRE.getCanonicalPath();
   }

   private ZipSanitizerRule getZipSanitizerRule() {
      String name = "JreZipSanityRule";
      String action = "error";
      long max_extraction_size = 500000L;
      int max_level = 10;
      int max_files_count = 2000;
      return new ZipSanitizerRule(name, action, max_extraction_size, max_level, max_files_count, null, null, null, null);
   }

   private void unZip(String zipFile) throws Exception {
      String homeDir = System.getProperty("server.home");
      String outputFolder = homeDir + File.separator + "jre_new";
      File jreNewFolder = new File(outputFolder);
      if (jreNewFolder.exists()) {
         deleteDir(jreNewFolder);
         logger.log(Level.INFO, "{0} deleted :: [{1}]", new Object[]{jreNewFolder, !jreNewFolder.exists()});
      }

      if (zipFile.endsWith(".7z")) {
         String _7zaFilePath = this.get7zaPath();
         this.extract_7zip(homeDir, _7zaFilePath, zipFile, outputFolder);
      } else {
         if (!zipFile.endsWith(".zip")) {
            zipFile = zipFile.concat(".zip");
         }

         File file = new File(zipFile);
         if (!file.exists()) {
            String zipSanitizerRule = "The provided zip file \"" + zipFile + "\" doesn't exist.";
         }

         ZipSanitizerRule zipSanitizerRule = this.getZipSanitizerRule();
         ZipInputStreamWrapper zis = null;
         InputStream is = null;
         String initialFolderName = null;

         try {
            is = new FileInputStream(zipFile);
            zis = new ZipInputStreamWrapper(is, zipSanitizerRule);

            ZSecZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
               if (ze.isDirectory()) {
                  String var34 = ze.getName();
                  initialFolderName = var34.substring(0, var34.indexOf("/"));
                  logger.log(Level.INFO, "initialFolderName :: {0}", new String[]{initialFolderName});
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

         logger.log(Level.INFO, "zipFile Name : {0}", new String[]{file.getName()});
         boolean isRenameRequired = false;
         if (!initialFolderName.equals("bin")) {
            isRenameRequired = true;
            if (!initialFolderName.equals("jre")) {
               outputFolder = homeDir;
            }
         }

         File folder = new File(outputFolder);
         if (!folder.exists()) {
            folder.mkdir();
         }

         try {
            is = new FileInputStream(zipFile);
            zis = new ZipInputStreamWrapper(is, zipSanitizerRule);
            byte[] buffer = new byte[1024];

            ZSecZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
               String fileName = ze.getName();
               String newFile = outputFolder + File.separator + fileName;
               logger.log(Level.INFO, "file unzip : {0}", new String[]{newFile});
               if (ze.isDirectory()) {
                  new File(newFile).mkdirs();
               } else {
                  FileOutputStream fos = null;

                  try {
                     fos = new FileOutputStream(newFile);

                     int len;
                     while ((len = zis.read(buffer, 0, buffer.length)) > 0) {
                        fos.write(buffer, 0, len);
                     }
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

         if (isRenameRequired) {
            File existingFolder = SecurityFileUtil.getFile(outputFolder + File.separator + initialFolderName, new String[]{outputFolder});
            File newFolder = new File(homeDir + File.separator + "jre_new");
            logger.log(Level.INFO, "Going to rename \"{0}\" to \"{1}\".", new String[]{existingFolder.getCanonicalPath(), newFolder.getCanonicalPath()});
            renameDir(existingFolder, newFolder);
         }
      }
   }

   private static void renameDir(File srcDir, File destDir) throws Exception {
      copyDirectory(srcDir, destDir);
      deleteDir(srcDir);
      backUpAndCopyTrustStoreFile();
   }

   private static void copyDirectory(File sourceDir, File destDir) throws IOException {
      if (!destDir.exists()) {
         destDir.mkdir();
      }

      File[] children = sourceDir.listFiles();

      for (File sourceChild : children) {
         String name = sourceChild.getName();
         File destChild = new File(destDir, name);
         if (sourceChild.isDirectory()) {
            copyDirectory(sourceChild, destChild);
         } else {
            copyFile(sourceChild, destChild);
         }
      }
   }

   private static void copyFile(File source, File dest) throws IOException {
      if (!dest.exists()) {
         dest.createNewFile();
      }

      InputStream in = null;
      OutputStream out = null;

      try {
         in = new FileInputStream(source);
         out = new FileOutputStream(dest);
         byte[] buf = new byte[1024];

         int len;
         while ((len = in.read(buf)) > 0) {
            out.write(buf, 0, len);
         }
      } finally {
         in.close();
         out.close();
      }
   }

   private void dump(Process p) {
      JREUpdater.ProcessWriter pw1 = new JREUpdater.ProcessWriter(new BufferedReader(new InputStreamReader(p.getInputStream())));
      JREUpdater.ProcessWriter pw2 = new JREUpdater.ProcessWriter(new BufferedReader(new InputStreamReader(p.getErrorStream())));
      pw1.start();
      pw2.start();
   }

   private static boolean deleteDir(File fileToDelete) {
      logger.log(Level.INFO, "deleteDir :: {0}", fileToDelete);
      if (fileToDelete.isDirectory()) {
         for (File file : fileToDelete.listFiles()) {
            boolean deleteDir = deleteDir(file);
            if (!deleteDir) {
               logger.log(Level.WARNING, "Unable to delete file [{0}]", file.getAbsolutePath());
               return deleteDir;
            }
         }
      }

      logger.log(Level.INFO, "Deleted the file :: [{0}]", fileToDelete.getAbsoluteFile());
      return fileToDelete.delete();
   }

   private String get7zaPath() throws IOException {
      String osName = System.getProperty("os.name").trim().toLowerCase(Locale.ENGLISH);
      boolean is64Bit = System.getProperty("sun.arch.data.model").equals("64");
      String expected7zaPath = null;
      if (osName.contains("windows")) {
         expected7zaPath = System.getProperty("tools.7zip.win.path", "tools" + File.separator + "archiver" + File.separator + "7za.exe");
      }

      String homeDir = System.getProperty("server.home");
      String backUpDir = homeDir + "/Patch/Roboupdate" + File.separator + "temp";
      String _7zaFilePath = backUpDir + File.separator + expected7zaPath;
      File _7zaFile = new File(_7zaFilePath);
      if (!_7zaFile.exists()) {
         _7zaFilePath = homeDir + File.separator + expected7zaPath;
      }

      return _7zaFilePath;
   }

   private void extract_7zip(String homeDir, String binaryFilePath, String zipFilePath, String destDirPath) throws IOException, InterruptedException, Exception {
      File _7zaFile = new File(binaryFilePath);
      File zipFile = new File(zipFilePath);
      File destDir = new File(destDirPath);
      logger.log(Level.INFO, "7za binary file path :: " + _7zaFile.getCanonicalPath());
      logger.log(Level.INFO, "new_jre.7z file path :: " + zipFile.getCanonicalPath());
      logger.log(Level.INFO, "To be extracted at :: " + destDir.getCanonicalPath());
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
         logger.log(Level.INFO, "7 zip command : " + commands);
         ProcessBuilder builder = new ProcessBuilder(commands);
         Process p = builder.start();

         try {
            this.dump(p);
            p.waitFor();
         } finally {
            p.destroy();
         }

         boolean isJreBundledInsideSomeFolder = true;

         for (File content : destDir.listFiles()) {
            if (content.getName().equals("COPYRIGHT")) {
               isJreBundledInsideSomeFolder = false;
               break;
            }
         }

         if (isJreBundledInsideSomeFolder) {
            for (File contentx : destDir.listFiles()) {
               if (contentx.isDirectory()) {
                  for (File subContent : contentx.listFiles()) {
                     if (subContent.getName().equals("COPYRIGHT")) {
                        logger.log(Level.INFO, "Going to rename \"{0}\" to \"{1}\".", new String[]{contentx.getCanonicalPath(), destDir.getCanonicalPath()});
                        renameDir(contentx, destDir);
                        return;
                     }
                  }
                  break;
               }
            }
         }
      }
   }

   private void unPackFiles() throws IOException, InterruptedException {
      String serverHome = System.getProperty("server.home");
      String newJreHomeBinPath = serverHome + File.separator + "jre_new";
      newJreHomeBinPath = newJreHomeBinPath + File.separator + "bin";
      String unPackToolPath = newJreHomeBinPath + File.separator + "unpack200.exe";
      File unPackTool = new File(unPackToolPath);
      String newJrePath = serverHome + File.separator + "jre_new";
      File newJre = new File(newJrePath);
      List<File> packedFiles = new ArrayList<>();
      addPackedFile(packedFiles, newJre);
      if (!packedFiles.isEmpty()) {
         for (File packedFile : packedFiles) {
            this.unPackFile(unPackTool, packedFile);
         }
      }
   }

   private static void addPackedFile(List<File> packedFiles, File srcDir) {
      if (srcDir.exists() && srcDir.isDirectory()) {
         for (File file : srcDir.listFiles()) {
            if (file.isDirectory()) {
               addPackedFile(packedFiles, file);
            } else if (file.getName().endsWith(".pack.gz")) {
               packedFiles.add(file);
            }
         }
      }
   }

   private void unPackFile(File unPackTool, File unPackFile) throws IOException, InterruptedException {
      String jarName = unPackFile.getName();
      jarName = jarName.substring(0, jarName.indexOf(".")) + ".jar";
      File jarFile = new File(unPackFile.getParent() + File.separator + jarName);
      logger.log(Level.INFO, "Going to unpack :: " + unPackFile.getCanonicalPath());
      List<String> commands = new ArrayList<>();
      commands.add(unPackTool.getCanonicalPath());
      commands.add("-J-mx200M");
      commands.add("-r");
      commands.add(unPackFile.getCanonicalPath());
      commands.add(jarFile.getCanonicalPath());
      logger.log(Level.INFO, "Going to execute :: {0}", commands);
      ProcessBuilder processBuilder = new ProcessBuilder(commands);
      Process proc = processBuilder.start();

      try {
         this.dump(proc);
         proc.waitFor();
      } finally {
         proc.destroy();
         if (unPackFile.exists() && !unPackFile.delete()) {
            logger.log(Level.SEVERE, "Can't able to delete unPackFile :: " + unPackFile.getCanonicalPath());
         }
      }
   }

   protected static boolean validateExtractedJREVersion(String expectedVersion) throws Exception {
      String extractedJREVersion = getExtractedJREVersion();
      if (!isJREUpdated(expectedVersion, extractedJREVersion)) {
         StringBuilder builder = new StringBuilder("The exracted JRE version \"");
         builder.append(extractedJREVersion);
         builder.append("\" is not compatible to expected version \"");
         builder.append("\". Please provide proper link in inf.xml and re-apply the patch.");
         File extractedFolder = new File(System.getProperty("server.home") + File.separator + "jre_new");
         deleteDir(extractedFolder);
         return false;
      } else {
         return true;
      }
   }

   private static String getExtractedJREVersion() throws IOException, InterruptedException {
      List<String> commandList = new ArrayList<>();
      commandList.add(System.getProperty("server.home") + File.separator + "jre_new" + File.separator + "bin" + File.separator + "java");
      commandList.add("-version");
      logger.log(Level.INFO, "Going to execute :: {0}", commandList);
      ProcessBuilder processBuilder = new ProcessBuilder(commandList);
      Process proc = processBuilder.start();
      BufferedReader br = null;
      InputStreamReader isr = null;
      InputStream is = null;
      String version = null;

      try {
         proc.waitFor();
         is = proc.getErrorStream();
         isr = new InputStreamReader(is);
         br = new BufferedReader(isr);
         String line;
         if ((line = br.readLine()) != null) {
            version = line.split(" ")[2].split("\"")[1];
         }
      } finally {
         if (is != null) {
            is.close();
         }

         if (isr != null) {
            isr.close();
         }

         if (br != null) {
            br.close();
         }

         proc.destroy();
      }

      return version;
   }

   public static void backUpAndCopyTrustStoreFile() {
      String productHome = System.getProperty("server.home");
      String sourceFile = productHome + File.separator + "jre" + File.separator + "lib" + File.separator + "security" + File.separator + "cacerts";
      String destinationFile = productHome + File.separator + "jre_new" + File.separator + "lib" + File.separator + "security" + File.separator + "cacerts";
      String backupFileLocation = productHome + File.separator + "conf" + File.separator + "cacerts";
      String appendToAliasName = " [jdk]";
      FileUtil.backUpFile(sourceFile, backupFileLocation);
      TrustStoreUtil.copyCacertsCertificate(new File(sourceFile), new File(destinationFile), appendToAliasName);
   }

   private class ProcessWriter extends Thread {
      BufferedReader br;

      public ProcessWriter(BufferedReader br) {
         this.br = br;
      }

      @Override
      public void run() {
         String line;
         try {
            while ((line = this.br.readLine()) != null) {
               JREUpdater.logger.log(Level.INFO, "\r" + line);
            }
         } catch (IOException var2) {
            JREUpdater.logger.severe(var2.getMessage());
         }
      }
   }
}
