package com.manageengine.ads.fw.patchupdate;

import com.zoho.security.api.wrapper.ZipInputStreamWrapper;
import com.zoho.security.validator.zip.ZSecZipEntry;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;

public class JREUpdater {
   public static final String EXPECTED_VERSION = "expected_version";
   public static final String ZIP_PATH_64 = "ZIP_PATH_64";
   public static final String ZIP_PATH_32 = "ZIP_PATH_32";
   public static final String COPY_SMARTCARD_CACERTS = "COPY_SMARTCARD_CACERTS";
   private static String productHome = UpdateUtil.getProductHome();
   private static String expectedVersion;
   private static String existingVersion;
   static Logger out = Logger.getLogger("ADSLogger");

   public static void migrateJRE(Properties prop) throws Exception {
      migrateJRE(prop, getZipSanitizerRule());
   }

   public static void migrateJRE(Properties prop, ZipSanitizerRule zipSanitizerRule) throws Exception {
      try {
         out.log(Level.INFO, "migrateJRE :: JRE Validation");
         existingVersion = System.getProperty("java.version");
         out.log(Level.INFO, "Existing JRE version : {0}", existingVersion);
         expectedVersion = prop.getProperty("expected_version", existingVersion);
         out.log(Level.INFO, "Expected JRE version : {0}", expectedVersion);
         if (!isJREUpdated(existingVersion)) {
            String processorArchitecture = System.getProperty("sun.arch.data.model");
            if (processorArchitecture.equals("64")) {
               String path = prop.getProperty("ZIP_PATH_64", productHome + File.separator + "jre_64.zip");
               unzipJREFolder(path, zipSanitizerRule);
               out.log(Level.INFO, "Unzipped jre_64.zip into jre_new folder");
            } else {
               String path = prop.getProperty("ZIP_PATH_32", productHome + File.separator + "jre_32.zip");
               unzipJREFolder(path, zipSanitizerRule);
               out.log(Level.INFO, "Unzipped jre_32.zip into jre_new folder");
            }

            unpackJREFiles();
            JSONArray folders = new JSONArray();
            folders.put(prop.getProperty("ZIP_PATH_32", productHome + File.separator + "jre_32.zip"));
            folders.put(prop.getProperty("ZIP_PATH_64", productHome + File.separator + "jre_64.zip"));
            UpdateUtil.deleteFiles(folders);
         }

         if ("true".equalsIgnoreCase(prop.getProperty("COPY_SMARTCARD_CACERTS", "false"))) {
            copySmartCardCertificates();
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception while upgrading jre", (Throwable)var5);
      }
   }

   private static boolean isJREUpdated(String existingVersion) {
      if (!existingVersion.equals(expectedVersion)) {
         int existingMajorVersion = getMajorVersion(existingVersion);
         int existingMinorVersion = getMinorVersion(existingVersion);
         int expectedMajorVersion = getMajorVersion(expectedVersion);
         int expectedMinorVersion = getMinorVersion(expectedVersion);
         if (existingMajorVersion < expectedMajorVersion || existingMajorVersion == expectedMajorVersion && existingMinorVersion < expectedMinorVersion) {
            return false;
         }
      }

      return true;
   }

   private static int getMajorVersion(String javaVersion) {
      String[] split = javaVersion.split("\\.");
      return Integer.parseInt(split[1]);
   }

   private static int getMinorVersion(String javaVersion) {
      String[] split = javaVersion.split("\\.");
      String minorVersion = split[2];
      return Integer.parseInt(minorVersion.split("_")[1]);
   }

   private static void unzipJREFolder(String jreZipFile, ZipSanitizerRule zipSanitizerRule) throws Exception {
      FileInputStream fis = null;
      ZipInputStreamWrapper zis = null;
      String jreNewDirectory = productHome + File.separator + "jre_new";
      if (!new File(jreNewDirectory).exists()) {
         new File(jreNewDirectory).mkdirs();
      }

      try {
         fis = new FileInputStream(jreZipFile);
         zis = new ZipInputStreamWrapper(fis, zipSanitizerRule);
         byte[] buffer = new byte[1024];

         ZSecZipEntry ze;
         while ((ze = zis.getNextEntry()) != null) {
            String fileName = ze.getName();
            String newFile = jreNewDirectory + File.separator + fileName;
            out.log(Level.INFO, "file unzip : {0}", new String[]{newFile});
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

         if (fis != null) {
            fis.close();
         }
      }

      FileUtils.copyDirectory(new File(jreNewDirectory + File.separator + "jre"), new File(jreNewDirectory));

      try {
         FileUtils.deleteDirectory(new File(jreNewDirectory + File.separator + "jre"));
      } catch (Exception var19) {
         out.log(Level.INFO, "Error occurred while deleting jre folder", (Throwable)var19);
      }
   }

   private static void unpackJREFiles() throws Exception {
      out.log(Level.INFO, "Extracting packed files from jre_new folder..");

      try {
         String libFolder = productHome + File.separator + "jre_new" + File.separator + "lib";
         String[] extensions = new String[]{"pack.gz"};
         File folderPath = new File(libFolder);
         Collection<File> files = FileUtils.listFiles(folderPath, extensions, true);
         out.log(Level.INFO, "Total files to unpack : " + files.size());

         for (File packedFile : files) {
            ArrayList<String> commandList = new ArrayList<>();
            String unpackCmd = "\"" + productHome + File.separator + "jre_new" + File.separator + "bin" + File.separator + "unpack200\"";
            String fileName = packedFile.getName();
            String parentFolder = packedFile.getParent();
            String jarFile = parentFolder + File.separator + fileName.substring(0, fileName.length() - 8) + ".jar";
            String inFile = packedFile.toString();
            commandList.add(unpackCmd);
            commandList.add("-J-mx200M");
            commandList.add("-r");
            commandList.add("\"" + inFile + "\"");
            commandList.add("\"" + jarFile + "\"");
            out.log(Level.INFO, "Going to execute : " + commandList);
            executeUnpackCommand(commandList);
         }

         ArrayList<String> dumpCommand = new ArrayList<>();
         dumpCommand.add("\"" + productHome + File.separator + "jre_new" + File.separator + "bin" + File.separator + "java\"");
         dumpCommand.add("-Xshare:dump");
         out.log(Level.INFO, "Going to execute : " + dumpCommand);
         executeUnpackCommand(dumpCommand);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   private static void executeUnpackCommand(ArrayList<String> commandList) throws IOException {
      ProcessBuilder processBuilder = new ProcessBuilder(commandList);
      processBuilder.redirectErrorStream(true);
      Process proc = processBuilder.start();

      try {
         proc.waitFor();
         BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream()));

         while (true) {
            String line = r.readLine();
            if (line == null) {
               break;
            }

            out.log(Level.INFO, line);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      } finally {
         proc.destroy();
      }
   }

   private static void copySmartCardCertificates() throws Exception {
      String sourceFileLocation = productHome + File.separator + "jre" + File.separator + "lib" + File.separator + "security" + File.separator + "cacerts";
      String destinationFileLocation = productHome
         + File.separator
         + "jre_new"
         + File.separator
         + "lib"
         + File.separator
         + "security"
         + File.separator
         + "cacerts";
      File sourceFile = new File(sourceFileLocation);
      File destinationFile = new File(destinationFileLocation);
      UpdateUtil.copyFile(sourceFile, destinationFile);
   }

   public static StringBuilder updateWrapper(StringBuilder contents) {
      try {
         out.log(Level.INFO, "Updating ADS JRE Migration Changes in wrapper");
         contents.append(System.getProperty("line.separator"));
         contents.append("JRE Migration");
         contents.append(System.getProperty("line.separator"));
         contents.append("wrapper.event.jvm_prelaunch.command.argv.1=..\\bin\\adsf\\ADSChangeJRE.bat");
         contents.append(System.getProperty("line.separator"));
         contents.append("wrapper.event.jvm_prelaunch.command.block=TRUE");
         contents.append(System.getProperty("line.separator"));
         contents.append("wrapper.event.jvm_prelaunch.command.block.timeout=20");
         contents.append(System.getProperty("line.separator"));
         contents.append("wrapper.event.jvm_prelaunch.command.on_exit.0=CONTINUE");
         contents.append(System.getProperty("line.separator"));
         contents.append("wrapper.event.jvm_prelaunch.command.on_exit.default=CONTINUE");
         contents.append(System.getProperty("line.separator"));
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return contents;
   }

   private static ZipSanitizerRule getZipSanitizerRule() {
      String name = "JreZipSanityRule";
      String action = "error";
      long max_extraction_size = 500000L;
      int max_level = 10;
      int max_files_count = 2000;
      return new ZipSanitizerRule(name, action, max_extraction_size, max_level, max_files_count, null, null, null, null);
   }
}
