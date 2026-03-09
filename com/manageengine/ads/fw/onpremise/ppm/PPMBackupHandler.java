package com.manageengine.ads.fw.onpremise.ppm;

import com.manageengine.ads.fw.onpremise.util.SevenZipUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONObject;

public class PPMBackupHandler {
   private static Logger logger = Logger.getLogger(PPMBackupHandler.class.getName());

   public static JSONObject handleFileBackup(String sourceFolderPath, ArrayList<String> additionalFilesToZip, String zipFilePath, String sevenZipHome) throws Exception {
      logger.log(Level.INFO, "Source Folder Path: " + sourceFolderPath);
      ArrayList<String> additionalCmd = new ArrayList<>();
      additionalCmd.add("-mx=1");
      JSONObject result = null;
      logger.log(Level.INFO, "ZIP File Path: " + zipFilePath);
      result = SevenZipUtil.zip(
         new File(FilenameUtils.getFullPath(zipFilePath)),
         FilenameUtils.getName(zipFilePath),
         new File(sourceFolderPath),
         true,
         false,
         null,
         null,
         null,
         null,
         additionalCmd,
         sevenZipHome
      );
      if (result != null && result.getInt(SevenZipUtil.statusCode) == SevenZipUtil.success) {
         logger.log(Level.INFO, "Additional File Path: " + additionalFilesToZip.toString());
         result = SevenZipUtil.appendInZip(zipFilePath, additionalFilesToZip, additionalCmd, sevenZipHome);
      }

      return result;
   }
}
