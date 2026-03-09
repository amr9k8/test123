package com.adventnet.tools.update.util;

import java.util.ArrayList;
import java.util.List;

public class HotSwapFileFilter {
   private List<String> filePaths = new ArrayList<>();
   private List<String> jarFilesWithAddedEntries = new ArrayList<>();
   private List<String> modifiedFiles = new ArrayList<>();

   public void addFilePath(String filePath) {
      if (!this.filePaths.contains(filePath)) {
         this.filePaths.add(filePath);
      }
   }

   public void removeFilePath(String filePath) {
      if (this.filePaths.contains(filePath)) {
         this.filePaths.remove(filePath);
      }
   }

   public boolean isHotSwapCriteriaMatched(ZipDiffUtil zdu, EnhancedFileFilter filter, List<String> filesInResourcesDir) {
      ArrayList newFiles = zdu.getNewFiles(null);
      ArrayList modFiles = zdu.getModifiedFiles(null);
      if (newFiles != null && !newFiles.isEmpty() && !this.isFiltered(newFiles)) {
         return false;
      } else if (filesInResourcesDir != null && !filesInResourcesDir.isEmpty() && !this.isFiltered(filesInResourcesDir)) {
         return false;
      } else {
         return modFiles != null && !modFiles.isEmpty() ? this.jarFilesWithAddedEntries.isEmpty() && this.isUJarOnlyPresent(modFiles, filter) : false;
      }
   }

   private boolean isUJarOnlyPresent(ArrayList modFiles, EnhancedFileFilter filter) {
      int count = 0;

      for (Object modFile : modFiles) {
         String file = (String)modFile;
         boolean condition = file.lastIndexOf(".jar") != -1;
         if (condition && filter.accept(file)) {
            count++;
         } else {
            this.modifiedFiles.add(file);
         }
      }

      return this.modifiedFiles.isEmpty() ? count > 0 : count > 0 && this.isFiltered(this.modifiedFiles);
   }

   private boolean isFiltered(List<String> files) {
      for (String file : files) {
         if (!this.filePaths.contains(file) && !this.isPatternMatched(file)) {
            return false;
         }
      }

      return true;
   }

   private boolean isPatternMatched(String fileName) {
      for (String fName : this.filePaths) {
         int index = fName.indexOf("*");
         if (index != -1 && fileName.startsWith(fName.substring(0, index)) && fileName.endsWith(fName.substring(index + 1))) {
            return true;
         }
      }

      return false;
   }

   public void setJarsWithAddedEntries(List<String> jarFilesWithAddedEntries) {
      this.jarFilesWithAddedEntries = jarFilesWithAddedEntries;
   }

   public void updatePaths(String relProductHome) {
      for (int i = 0; i < this.filePaths.size(); i++) {
         this.filePaths.set(i, relProductHome + "/" + this.filePaths.get(i));
      }
   }
}
