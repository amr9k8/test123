package com.manageengine.adssp.server.clustering;

import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterMessageListener;
import com.manageengine.ads.fw.util.FileUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.BackupHandler;
import com.manageengine.adssp.server.admin.IntegrationHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import java.io.File;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SSPClusterMessageListener implements ClusterMessageListener {
   private static Logger logger = Logger.getLogger(SSPClusterMessageListener.class.getName());
   public static final String APPLY_LICENSE = "APPLY_LICENSE";
   public static final String DELETE_PPE_DICTIONARY = "DELETE_PPE_DICTIONARY";
   public static final String MIRROR_STE_ATTACHMENTS = "MIRROR_STE_ATTACHMENTS";
   public static final String BACKUP_DB = "BACKUP_DB";
   public static final String CHECK_AUTO_ENROLL_FILE_PATH = "CHECK_AUTO_ENROLL_FILE_PATH";
   public static final String UPDATE_ACCESS_URL = "UPDATE_ACCESS_URL";
   public static final String INITIATE_LOG_FORWARDING = "INITIATE_LOG_FORWARDING";
   public static final String REMOVE_LOG_FORWARDING = "REMOVE_LOG_FORWARDING";

   public Object onMessage(String operation, Map<String, Object> data) {
      Object result = null;
      switch (operation) {
         case "APPLY_LICENSE":
            if (!Objects.equals(data.get("IS_EVAL_LICENSE"), true) || !LicenseManager.getInstance().isTrial()) {
               LicenseUtil.applyLicense(data);
            }
            break;
         case "DELETE_PPE_DICTIONARY":
            try {
               PPEHandler.deleteDict((String)data.get("FILE_NAME"));
            } catch (Exception var10) {
               logger.log(Level.SEVERE, "Exception while deleting dictionary  file " + var10.getMessage());
            }
            break;
         case "MIRROR_STE_ATTACHMENTS":
            this.mirrorSTEAttachments(data);
            break;
         case "BACKUP_DB":
            result = BackupHandler.executeDBBackupOperation();
            break;
         case "CHECK_AUTO_ENROLL_FILE_PATH":
            String path = (String)data.get("PATH");
            result = path != null && new File(path).exists();
            break;
         case "INITIATE_LOG_FORWARDING":
            IntegrationHandler.handleELALogForwardConfiguration();
            break;
         case "REMOVE_LOG_FORWARDING":
            try {
               IntegrationHandler.removeELASettings();
            } catch (Exception var9) {
               logger.log(Level.SEVERE, "Exception while removing log forwarding configuration: " + var9.getMessage());
            }
            break;
         case "UPDATE_ACCESS_URL":
            try {
               JSONObject props = AccessURLHandler.getAccessURLProperties();
               if (props != null) {
                  AccessURLHandler.updateConnector(props.optString("PROTOCOL"), props.optString("SERVER_NAME", null), props.getInt("PORT_NO"));
               }
            } catch (Exception var8) {
               var8.printStackTrace();
            }
      }

      return result;
   }

   private void mirrorSTEAttachments(Map<String, Object> data) {
      try {
         String folderPath = (String)data.get("FOLDER_PATH");
         File file = new File(System.getProperty("server.home") + folderPath);
         if (file.isDirectory()) {
            FileUtil.deleteDir(file);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
