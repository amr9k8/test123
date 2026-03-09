package com.manageengine.ads.fw.db.backup;

import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.archive.SevenZipUtils;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BackupZipUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static Object sevenZipArchiverObj = null;

   static boolean isFileExistsInZip(String zipNameWithFullPath, String entryNameWithPackage, String archivePassword) throws NoSuchMethodException, InvocationTargetException, IllegalAccessException, IOException, InterruptedException {
      if (sevenZipArchiverObj != null) {
         Class<?> sevenZipArchiver = sevenZipArchiverObj.getClass();
         char[] chars = new char[0];
         Method method = sevenZipArchiver.getDeclaredMethod("isEntryExists", Path.class, String.class, chars.getClass());
         return (Boolean)method.invoke(sevenZipArchiverObj, Paths.get(zipNameWithFullPath), entryNameWithPackage, archivePassword.toCharArray());
      } else {
         return SevenZipUtils.isFileExistsInZip(zipNameWithFullPath, entryNameWithPackage);
      }
   }

   public static boolean isZipFileEncrypted(String zipNameWithFullPath) throws NoSuchMethodException, InvocationTargetException, IllegalAccessException, IOException, InterruptedException {
      return isZipFileEncrypted(zipNameWithFullPath, Collections.emptyList());
   }

   static boolean isZipFileEncrypted(String zipNameWithFullPath, String entriesNameWithPackage) throws NoSuchMethodException, InvocationTargetException, IllegalAccessException, IOException, InterruptedException {
      return isZipFileEncrypted(zipNameWithFullPath, Arrays.asList(entriesNameWithPackage));
   }

   static boolean isZipFileEncrypted(String zipNameWithFullPath, List<String> entriesNameWithPackage) throws NoSuchMethodException, InvocationTargetException, IllegalAccessException, IOException, InterruptedException {
      if (sevenZipArchiverObj != null) {
         Class<?> sevenZipArchiver = sevenZipArchiverObj.getClass();
         Method method = sevenZipArchiver.getDeclaredMethod("isEncrypted", Path.class, List.class);
         return (Boolean)method.invoke(sevenZipArchiverObj, Paths.get(zipNameWithFullPath), entriesNameWithPackage);
      } else {
         return SevenZipUtils.isZipFileEncrypted(zipNameWithFullPath);
      }
   }

   static Properties readProperty(String zipNameWithFullPath, String entryNameWithPackage, String archivePassword) throws Exception {
      Properties readEntry = null;
      if (sevenZipArchiverObj != null) {
         try {
            Function<Path, Properties> function = path -> {
               try {
                  return FileUtils.readPropertyFile(path.toFile());
               } catch (IOException var2x) {
                  throw new RuntimeException("Problem while reading file", var2x);
               }
            };
            Class<?> sevenZipArchiver = sevenZipArchiverObj.getClass();
            char[] chars = new char[0];
            Method method = sevenZipArchiver.getDeclaredMethod("readEntry", Path.class, String.class, chars.getClass(), Function.class);
            readEntry = (Properties)method.invoke(
               sevenZipArchiverObj, Paths.get(zipNameWithFullPath).toAbsolutePath(), entryNameWithPackage, archivePassword.toCharArray(), function
            );
         } catch (Exception var8) {
            throw new Exception("Problem while checking existance of file in zip.", var8);
         }
      } else {
         readEntry = SevenZipUtils.readProperty(zipNameWithFullPath, entryNameWithPackage, archivePassword);
      }

      return readEntry;
   }

   static {
      try {
         Class sevenZip = Class.forName("com.zoho.toolkit.commons.archive.SevenZip");
         Class sevenZipUtils = Class.forName("com.zoho.framework.utils.archive.SevenZipUtils");
         String archiver7zPath = (String)sevenZipUtils.getMethod("get7zPath").invoke(null);
         sevenZipArchiverObj = sevenZip.getMethod("archiverBinary", Path.class).invoke(null, Paths.get(archiver7zPath));
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while initialize sevenZip utils : " + var3.getMessage());
      }
   }
}
