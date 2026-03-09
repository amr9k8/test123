package com.adventnet.persistence.migration;

import com.zoho.conf.tree.ConfTree;
import com.zoho.conf.tree.ConfTreeBuilder;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class ExtendedDDAggregator {
   private static ConfTree newExtendedDDConfTree = null;
   private static ConfTree oldExtendedDDConfTree = null;
   private static String oldConfPath = null;
   private static String newConfPath = null;
   private static List<String> modifiedMaxSizeOfColsInDD = new ArrayList<>();
   private static List<String> modifiedDefaultValueOfColsInDD = new ArrayList<>();
   private static boolean isExtendedDDModified = false;

   public static void initialize(List<URL> oldConfFilePaths, List<URL> newConfFilePaths, String backUpDirPath, String homeDirPath) throws IOException {
      isExtendedDDModified = !oldConfFilePaths.equals(newConfFilePaths);
      if (isExtendedDDModified) {
         newExtendedDDConfTree = getConfTree(newConfFilePaths);
         oldExtendedDDConfTree = getConfTree(oldConfFilePaths);
         oldConfPath = backUpDirPath + File.separator + "conf" + File.separator + "ExtendedAttributes";
         newConfPath = homeDirPath + File.separator + "conf" + File.separator + "ExtendedAttributes";
      }
   }

   private static ConfTree getConfTree(List<URL> filePaths) throws IOException {
      return ((ConfTreeBuilder)ConfTreeBuilder.confTree().fromConfFile(filePaths.toArray(new URL[filePaths.size()]))).build();
   }

   public static Integer getNewExtendedMaxValue(String tableName, String columnName) {
      String key = tableName + "." + columnName + ".maxsize";
      return newExtendedDDConfTree != null && newExtendedDDConfTree.get(key) != null ? Integer.parseInt(newExtendedDDConfTree.get(key)) : null;
   }

   public static Integer getOldExtendedMaxValue(String tableName, String columnName) {
      String key = tableName + "." + columnName + ".maxsize";
      return oldExtendedDDConfTree != null && oldExtendedDDConfTree.get(key) != null ? Integer.parseInt(oldExtendedDDConfTree.get(key)) : null;
   }

   public static String getNewExtendedDefaultValue(String tableName, String columnName) {
      String key = tableName + "." + columnName + ".defaultvalue";
      return newExtendedDDConfTree != null ? newExtendedDDConfTree.get(key) : null;
   }

   public static String getOldExtendedDefaultValue(String tableName, String columnName) {
      String key = tableName + "." + columnName + ".defaultvalue";
      return oldExtendedDDConfTree != null ? oldExtendedDDConfTree.get(key) : null;
   }

   public static void setColsModifiedInDD(String type, String key) {
      if (type.equalsIgnoreCase("maxsize")) {
         modifiedMaxSizeOfColsInDD.add(key);
      } else {
         modifiedDefaultValueOfColsInDD.add(key);
      }
   }

   public static boolean isExtendedDDModified() {
      return isExtendedDDModified;
   }

   public static ExtendedDDDiff generateChanges(DDChangeListener.MigrationType operationType, boolean ignoreMaxSize) throws Exception {
      ExtendedDDDiff ddDiff = new ExtendedDDDiff(
         oldExtendedDDConfTree,
         newExtendedDDConfTree,
         operationType,
         ignoreMaxSize,
         oldConfPath,
         newConfPath,
         modifiedMaxSizeOfColsInDD,
         modifiedDefaultValueOfColsInDD
      );
      ddDiff.generateDiff();
      return ddDiff;
   }
}
