package com.manageengine.ads.fw.privacy;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class PrivacyHandler {
   static PrivacyHandler privacyConfigInstance = null;
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");
   JSONObject privacyConfig = new JSONObject();

   public static PrivacyHandler getInstance() {
      synchronized (PrivacyHandler.class) {
         if (privacyConfigInstance == null) {
            privacyConfigInstance = new PrivacyHandler();
            privacyConfigInstance.init();
         }
      }

      return privacyConfigInstance;
   }

   public void updatePrivacyDetails(JSONObject privacyConfig) throws Exception {
      DataObject dataObj = CommonUtil.getPersistence().get("ADSPrivacyConfiguration", (Criteria)null);
      Row row = new Row("ADSPrivacyConfiguration");
      boolean addNew = false;
      if (dataObj.isEmpty()) {
         dataObj = CommonUtil.getPersistence().constructDataObject();
         addNew = true;
      } else {
         row = dataObj.getFirstRow("ADSPrivacyConfiguration");
      }

      row.set("IS_PRIVACY_ENABLED", privacyConfig.optBoolean("IS_PRIVACY_ENABLED"));
      row.set("IS_EXPORT_AUDIT_ENABLED", privacyConfig.optBoolean("IS_EXPORT_AUDIT_ENABLED"));
      row.set("IS_ANONYMIZE_PII_ENABLED", privacyConfig.optBoolean("IS_ANONYMIZE_PII_ENABLED"));
      row.set("EXPORT_FILE_PASSWORD", privacyConfig.optString("EXPORT_FILE_PASSWORD"));
      row.set("BACKUP_ZIP_PASSWORD", privacyConfig.optString("BACKUP_ZIP_PASSWORD"));
      if (addNew) {
         dataObj.addRow(row);
         CommonUtil.getPersistence().add(dataObj);
      } else {
         dataObj.updateRow(row);
         CommonUtil.getPersistence().update(dataObj);
      }

      this.init();
   }

   private void init() {
      try {
         DataObject dataObj = DataAccess.get("ADSPrivacyConfiguration", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("ADSPrivacyConfiguration");
            this.privacyConfig.put("IS_PRIVACY_ENABLED", row.get("IS_PRIVACY_ENABLED"));
            this.privacyConfig.put("IS_EXPORT_AUDIT_ENABLED", row.get("IS_EXPORT_AUDIT_ENABLED"));
            this.privacyConfig.put("IS_ANONYMIZE_PII_ENABLED", row.get("IS_ANONYMIZE_PII_ENABLED"));
            this.privacyConfig.put("PROTECT_EXPORTED_FILES", Boolean.FALSE);
            this.privacyConfig.put("EXPORT_FILE_PASSWORD", "");
            this.privacyConfig.put("PROTECT_EXPORTED_BACKUPS", Boolean.FALSE);
            this.privacyConfig.put("BACKUP_ZIP_PASSWORD", "");
            String exportPassword = (String)row.get("EXPORT_FILE_PASSWORD");
            if (exportPassword != null && !exportPassword.equals("")) {
               this.privacyConfig.put("PROTECT_EXPORTED_FILES", Boolean.TRUE);
               this.privacyConfig.put("EXPORT_FILE_PASSWORD", exportPassword);
            }

            String zipPassword = (String)row.get("BACKUP_ZIP_PASSWORD");
            if (zipPassword != null && !zipPassword.equals("")) {
               this.privacyConfig.put("PROTECT_EXPORTED_BACKUPS", Boolean.TRUE);
               this.privacyConfig.put("BACKUP_ZIP_PASSWORD", zipPassword);
            }
         } else {
            this.privacyConfig.put("IS_PRIVACY_ENABLED", Boolean.FALSE);
            this.privacyConfig.put("IS_EXPORT_AUDIT_ENABLED", Boolean.FALSE);
            this.privacyConfig.put("IS_ANONYMIZE_PII_ENABLED", Boolean.FALSE);
            this.privacyConfig.put("PROTECT_EXPORTED_FILES", Boolean.FALSE);
            this.privacyConfig.put("EXPORT_FILE_PASSWORD", "");
            this.privacyConfig.put("PROTECT_EXPORTED_BACKUPS", Boolean.FALSE);
            this.privacyConfig.put("BACKUP_ZIP_PASSWORD", "");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "Exception while initializing PrivacyHandler..", (Throwable)var5);
      }
   }

   public JSONObject getPrivacyConfig() {
      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
         this.init();
      }

      return this.privacyConfig;
   }

   public Boolean isPrivacyEnabled() throws JSONException {
      return this.getPrivacyConfig().getBoolean("IS_PRIVACY_ENABLED");
   }

   public Boolean isExportAuditEnabled() throws JSONException {
      return this.getPrivacyConfig().getBoolean("IS_EXPORT_AUDIT_ENABLED");
   }

   public Boolean isAnonymizePIIEnabled() throws JSONException {
      return this.getPrivacyConfig().getBoolean("IS_ANONYMIZE_PII_ENABLED");
   }

   public Boolean isProtectExportFilesEnabled() throws JSONException {
      return this.getPrivacyConfig().getBoolean("PROTECT_EXPORTED_FILES");
   }

   public Boolean isProtectBackupsEnabled() throws JSONException {
      return this.getPrivacyConfig().getBoolean("PROTECT_EXPORTED_BACKUPS");
   }

   public String getExportFilePassword() throws JSONException {
      return this.getPrivacyConfig().optString("EXPORT_FILE_PASSWORD", null);
   }

   public String getBackupPassword() throws JSONException {
      return this.getPrivacyConfig().optString("BACKUP_ZIP_PASSWORD", null);
   }
}
