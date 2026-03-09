package com.adventnet.tools.update;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Set;

/** @deprecated */
public class DeletedFilesGroup {
   private static Hashtable<String, ArrayList<String>> deletedJarEntries = new Hashtable<>();
   private static ArrayList<String> deletedFiles = new ArrayList<>();

   public static void addDeletedFileEntry(String deletedFile) {
      if (!deletedFiles.contains(deletedFile)) {
         deletedFiles.add(deletedFile);
      }
   }

   public static ArrayList<String> getDeletedFiles() {
      return deletedFiles;
   }

   public static void setDeletedJarEntries(String jarName, ArrayList<String> deletedEntries) {
      deletedJarEntries.put(jarName, deletedEntries);
   }

   public static ArrayList<String> getDeletedJarEntries(String jarName) {
      return deletedJarEntries.get(jarName);
   }

   public static Set<String> getJarNamesContainingDeleteEntries() {
      return deletedJarEntries.keySet();
   }

   public static void removeDeletedJarEntries(String jarName) {
      deletedJarEntries.remove(jarName);
   }

   public static void clearEntries() {
      deletedFiles.clear();
      deletedJarEntries.clear();
   }
}
