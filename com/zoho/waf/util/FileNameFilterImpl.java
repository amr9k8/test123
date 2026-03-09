package com.zoho.waf.util;

import java.io.File;
import java.io.FilenameFilter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

public class FileNameFilterImpl implements FilenameFilter {
   private String type = null;
   private String fileName = null;
   private Pattern pattern = null;
   private boolean recursive = false;
   private List<File> childDirectoryFiles = null;

   public FileNameFilterImpl(String filterType, String field) {
      if (FileNameFilterImpl.FILTER_TYPE.NAME.name().equals(filterType)) {
         this.fileName = field;
      } else if (FileNameFilterImpl.FILTER_TYPE.REGEX.name().equals(filterType)) {
         this.pattern = Pattern.compile(field);
      } else if (FileNameFilterImpl.FILTER_TYPE.TYPE.name().equals(filterType) || FileNameFilterImpl.FILTER_TYPE.ALL.equals(filterType)) {
         this.type = field;
      }
   }

   public FileNameFilterImpl(String filterType, String field1, String field2) {
      this.fileName = field1;
      this.type = field2;
   }

   @Override
   public boolean accept(File dir, String name) {
      boolean fileCheck = false;
      if (this.fileName != null && this.fileName.equals(name)) {
         fileCheck = true;
      }

      if (this.pattern != null && this.pattern.matcher(name).matches()) {
         fileCheck = true;
      }

      if (this.type != null && name.endsWith(this.type)) {
         fileCheck = true;
      } else if (this.type != null) {
         fileCheck = false;
      }

      if (this.recursive) {
         File child = new File(dir, name);
         if (child.isDirectory()) {
            File[] list = child.listFiles(this);
            if (this.childDirectoryFiles == null) {
               this.childDirectoryFiles = new ArrayList<>();
            }

            this.childDirectoryFiles.addAll(Arrays.asList(list));
         }
      }

      return fileCheck;
   }

   public String getFileName() {
      return this.fileName;
   }

   public String getFileType() {
      return this.type;
   }

   public boolean isRecursive() {
      return this.recursive;
   }

   public void setRecursive() {
      this.recursive = true;
   }

   public List<File> getChildDirectoryFiles() {
      return this.childDirectoryFiles;
   }

   public static enum FILTER_TYPE {
      NAME,
      TYPE,
      ALL,
      REGEX;

      // $VF: synthetic method
      private static FileNameFilterImpl.FILTER_TYPE[] $values() {
         return new FileNameFilterImpl.FILTER_TYPE[]{NAME, TYPE, ALL, REGEX};
      }
   }
}
