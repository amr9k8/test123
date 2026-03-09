package com.manageengine.ads.fw.db.backup;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.VersionHandler;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import org.json.JSONObject;

public class VersionHandlerImpl implements VersionHandler {
   public String getCurrentVersion() {
      String versionProperties = null;
      JSONObject productDetails = new JSONObject();

      try {
         productDetails.put("versionNo", CommonUtil.getBuildNumber());
         productDetails.put("backupTime", System.currentTimeMillis());
         productDetails.put("productName", CommonUtil.getProductName());
         productDetails.put("dbName", PersistenceInitializer.getConfigurationValue("DBName"));
         versionProperties = productDetails.toString();
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return versionProperties;
   }

   public boolean isCompatible(String buildNumberZip) {
      String buildNumberConf = this.getCurrentVersion();
      String dbNameConf = "";
      String dbNameZip = "";

      try {
         JSONObject buildNoConfFile = new JSONObject(buildNumberConf);
         buildNumberConf = buildNoConfFile.optString("versionNo", null);
         dbNameConf = buildNoConfFile.optString("dbName", null);
         JSONObject BuildNoZip = new JSONObject(buildNumberZip);
         buildNumberZip = BuildNoZip.optString("versionNo", null);
         dbNameZip = BuildNoZip.optString("dbName", null);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      boolean isCompatible = true;
      if (buildNumberConf != null && !buildNumberConf.equalsIgnoreCase(buildNumberZip)) {
         ConsoleOut.println("\n Cannot restore backup.\n Expected build number: " + buildNumberConf + "\tBuild Number found in backup: " + buildNumberZip);
         isCompatible = false;
      } else if (dbNameConf != null && !dbNameConf.equalsIgnoreCase(dbNameZip)) {
         ConsoleOut.println("\n Cannot restore backup.\n Expected Database: " + dbNameConf + "\tDatabase found in backup: " + dbNameZip);
         isCompatible = false;
      }

      if (!isCompatible) {
         try {
            String restoreFilePathName = System.getProperty("server.home") + File.separator + "bin" + File.separator + "restore_started";
            File restoreFile = new File(restoreFilePathName);
            restoreFile.delete();
         } catch (Exception var8) {
            var8.printStackTrace();
         }
      }

      return isCompatible;
   }

   public long getCurrentBuildNumber() {
      return Long.parseLong(CommonUtil.getBuildNumber());
   }
}
