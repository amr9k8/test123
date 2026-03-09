package com.manageengine.ads.fw.logparser.parser.file;

import com.manageengine.ads.fw.onpremise.util.FileUtil;
import java.io.File;
import java.io.FilenameFilter;
import java.util.HashMap;
import java.util.Set;
import jcifs.smb.SmbException;
import jcifs.smb.SmbFile;
import jcifs.smb.SmbFilenameFilter;

public class DynamicFileNameFilter implements SmbFilenameFilter, FilenameFilter {
   private final String oldName;
   private final Set<String> dynamicPatterns;
   private final HashMap<String, String> dynamicPatternToNewNameMap;
   private final HashMap<String, String> dynamicPatternToStarPatternMap = new HashMap<>();

   public DynamicFileNameFilter(String oldName, HashMap<String, String> dynamicPatternToNewNameMap) throws Exception {
      this.oldName = oldName;
      this.dynamicPatternToNewNameMap = dynamicPatternToNewNameMap;
      this.dynamicPatterns = dynamicPatternToNewNameMap.keySet();

      for (String dynamicPattern : this.dynamicPatterns) {
         String startPattern = FileUtil.generateStartPattern(dynamicPattern);
         this.dynamicPatternToStarPatternMap.put(dynamicPattern, startPattern);
      }
   }

   private boolean accept(String fileName) {
      for (String dynamicPattern : this.dynamicPatterns) {
         String newName = this.dynamicPatternToNewNameMap.get(dynamicPattern);
         String starPattern = this.dynamicPatternToStarPatternMap.get(dynamicPattern);
         if (fileName.compareTo(this.oldName) >= 0 && fileName.compareTo(newName) <= 0 && FileUtil.matchPattern(starPattern, fileName)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public boolean accept(File dir, String fileName) {
      return this.accept(fileName);
   }

   public boolean accept(SmbFile smbFile, String fileName) throws SmbException {
      return this.accept(fileName);
   }
}
