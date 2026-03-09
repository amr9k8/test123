package com.manageengine.adssp.server.util.file;

import com.manageengine.adssp.server.support.utils.LogsUploadUtil;
import com.zoho.framework.utils.FileNameFilter;
import java.io.File;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;

public class FileFilter {
   public static class DateFileFilter extends FileNameFilter {
      private long startDate = 0L;
      private long endDate = 0L;
      private boolean ignoreDateFilter = true;
      private ArrayList<String> endsWith = null;

      public DateFileFilter(List<Pattern> includePatterns, List<Pattern> excludePatterns) {
         super(includePatterns, excludePatterns);
      }

      public DateFileFilter(String startsWith, String endsWith, long startDate, long endDate, boolean ignoreDateFilter) {
         super(startsWith, endsWith);
         this.startDate = startDate;
         this.endDate = endDate;
         this.ignoreDateFilter = ignoreDateFilter;
      }

      public DateFileFilter(String startsWith, String endsWith) {
         super(startsWith, endsWith);
      }

      public DateFileFilter(String startsWith, ArrayList<String> endsWith, long startDate, long endDate, boolean ignoreDateFilter) {
         super(startsWith, null);
         this.endsWith = endsWith;
         this.startDate = startDate;
         this.endDate = endDate;
         this.ignoreDateFilter = ignoreDateFilter;
      }

      public DateFileFilter(boolean isDir) {
         super(isDir);
      }

      public String getExtension(String fileName) {
         return FilenameUtils.getExtension(fileName);
      }

      public boolean accept(File directory, String fileName) {
         boolean parentResult = (this.endsWith == null || this.endsWith.contains(this.getExtension(fileName)))
            && super.accept(directory, fileName)
            && new File(directory.toString() + File.separator + fileName).length() > 0L;
         return parentResult && !this.ignoreDateFilter && this.startDate != 0L && this.endDate != 0L
            ? LogsUploadUtil.isAllowedFromDateFilter(fileName, this.startDate, this.endDate)
            : parentResult;
      }
   }

   public static class ZipFileDateFilter {
      ZipFile zipFile;
      long startDate;
      long endDate;
      boolean ignoreDateFilter;
      private ArrayList<String> endsWith = null;

      public ZipFileDateFilter(ZipFile zipFile, ArrayList<String> endsWith, long startDate, long endDate, boolean ignoreDateFilter) {
         this.zipFile = zipFile;
         this.startDate = startDate;
         this.endDate = endDate;
         this.ignoreDateFilter = ignoreDateFilter;
         this.endsWith = endsWith;
      }

      public JSONArray getEntries() {
         JSONArray zipEntryArray = new JSONArray();
         Enumeration<? extends ZipEntry> enumeration = this.zipFile.entries();

         while (enumeration.hasMoreElements()) {
            ZipEntry zipEntry = enumeration.nextElement();
            if (this.isFileInZipToBeUploaded(zipEntry)) {
               zipEntryArray.put(zipEntry);
            }
         }

         return zipEntryArray;
      }

      public String getExtension(String fileName) {
         return FilenameUtils.getExtension(fileName);
      }

      private boolean isFileInZipToBeUploaded(ZipEntry zipEntry) {
         return zipEntry != null && zipEntry.getSize() > 0L && this.endsWith.contains(this.getExtension(zipEntry.getName()))
            ? !this.ignoreDateFilter && this.startDate == 0L
               || this.endDate == 0L
               || LogsUploadUtil.isAllowedFromDateFilter(zipEntry.getName(), this.startDate, this.endDate)
            : false;
      }
   }
}
