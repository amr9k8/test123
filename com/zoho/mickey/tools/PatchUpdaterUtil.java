package com.zoho.mickey.tools;

import com.adventnet.persistence.internal.AppResources;
import com.adventnet.tools.update.FileGroup;
import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.XmlParser;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Properties;
import java.util.Vector;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class PatchUpdaterUtil {
   public static boolean isHotswappable(File ppmFile) throws Exception {
      boolean var9;
      try (ZipFile zipFilePPM = new ZipFile(ppmFile)) {
         List<String> folderNameList = Arrays.asList("bin", "jre", "jre_new", "pgsql", "pgsql_patch");
         Predicate<String> folderNameCheckPred = zipentry -> {
            return folderNameList.stream().anyMatch(zipentry::startsWith);
         };
         List<String> zipEntryList = zipFilePPM.stream().map(ZipEntry::getName).collect(Collectors.toList());
         if (!zipEntryList.stream().noneMatch(folderNameCheckPred) || !zipEntryList.stream().filter(zipentry -> {
            return zipentry.startsWith("conf") && !zipentry.endsWith("/");
         }).allMatch(s -> {
            return s.endsWith("update_conf.xml");
         })) {
            return false;
         }

         List<String> classPathEntryList = readClassPathConf();
         Predicate<String> classPathEntryCheck = zipentry -> {
            return classPathEntryList.stream().anyMatch(s -> {
               return zipentry.startsWith(s) && !zipentry.endsWith("/");
            });
         };
         if (!zipEntryList.stream().filter(classPathEntryCheck).allMatch(zipentry -> {
            return zipentry.endsWith(".ujar");
         })) {
            return false;
         }

         Vector<?> fileGroupVector = readinfFile(ppmFile);
         if (!fileGroupVector.stream().map(filegrp -> {
            return ((FileGroup)filegrp).getDeletedFilesList();
         }).allMatch(list -> {
            return list.size() == 0;
         })) {
            return false;
         }

         var9 = true;
      }

      return var9;
   }

   private static Vector<?> readinfFile(File ppmFileDir) throws IOException {
      Vector var8;
      try (ZipFile zipFile = new ZipFile(ppmFileDir)) {
         ZipEntry zipentry = zipFile.getEntry("inf.xml");
         InputStream zipinput = zipFile.getInputStream(zipentry);
         XmlParser xmlparser = new XmlParser(zipinput);
         UpdateData upd = (UpdateData)xmlparser.getXmlData().getContextTable().get("SERVER");
         Vector<?> fileGroupVector = upd.getContextVector();
         var8 = fileGroupVector;
      }

      return var8;
   }

   private static List<String> readClassPathConf() throws IOException {
      Properties prop = new Properties();
      List<String> classPathEntries = new ArrayList<>();

      try (InputStream is = new FileInputStream(Paths.get(AppResources.SERVER_HOME, "conf", "classpath.conf").toString())) {
         prop.load(is);
         Enumeration<?> enumeration = prop.elements();

         while (enumeration.hasMoreElements()) {
            classPathEntries.add((String)enumeration.nextElement());
         }
      }

      return classPathEntries;
   }
}
