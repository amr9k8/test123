package com.manageengine.ads.fw.db.restore;

import com.adventnet.iam.security.IAMSecurityException;
import com.manageengine.ads.fw.common.delegation.role.RoleHandler;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.db.backup.BackUpRestoreHandler;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.db.backup.BackupZipUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.zoho.security.validator.zip.ZSecZipSanitizer;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import java.io.File;
import java.lang.reflect.Method;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DefaultRestoreProcessorImpl implements RestoreProcessor {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static ZipSanitizerRule zipValidateRule = null;

   @Override
   public void preRestore(JSONObject configuration) {
      RestoreDBHandler.setAuditTable(configuration);
      RestoreDBHandler.backupAuditDataAsJSON();
   }

   @Override
   public void postRestore() {
      try {
         RestoreDBHandler.updateLastRestoreStatus(2, true);
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   @Override
   public boolean isEnabledForMultipleUsers() {
      try {
         JSONArray delegatedRoleAccounts = RoleHandler.getDelegatedRoleAccounts("DB_RESTORE_SETTINGS");
         return delegatedRoleAccounts.length() > 1;
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
         return false;
      }
   }

   @Override
   public JSONObject checkBackupFileToRestore(JSONObject params) {
      JSONObject result = new JSONObject();

      try {
         String backupFile = params.optString("BACKUP_LOCATION");
         String backupPassword = params.optString("BACKUP_PASSWORD", null);
         String defaultPassword = null;
         String currentPassword = null;
         boolean isPasswordProtected = backupPassword != null;
         new Properties();
         if (zipValidateRule == null) {
            zipValidateRule = new ZipSanitizerRule();
            zipValidateRule.setName("BACKUP_FILE_CHECK");
            JSONObject zipValidateParams = FileUtil.getZipValidateParams("BACKUP_FILE");
            if (zipValidateParams.has("maxSize")) {
               zipValidateRule.setMax_extraction_size(zipValidateParams.optLong("maxSize"));
            }

            if (zipValidateParams.has("maxLevel")) {
               zipValidateRule.setMax_level(zipValidateParams.optInt("maxLevel"));
            }

            zipValidateRule.setMax_files_count(zipValidateParams.optInt("maxCount", 20000));
         }

         if (backupPassword == null && BackupZipUtil.isZipFileEncrypted(backupFile)) {
            String passwordProvider = BackUpRestoreHandler.getPasswordProvider();
            Class aClass = Class.forName(passwordProvider);
            Object obj = aClass.newInstance();

            try {
               Method method = aClass.getMethod("getDefaultPassword");
               defaultPassword = (String)method.invoke(obj, null);
            } catch (NoSuchMethodException var15) {
               logger.info("No Such Method :" + var15.getMessage());
            }

            try {
               ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
               currentPassword = dataProvider.getDBBackupPassword(new File(backupFile).getName(), "RESTORE");
            } catch (NoSuchMethodException var14) {
               logger.info("No Such Method :" + var14.getMessage());
            }

            try {
               ZSecZipSanitizer.validateArchive(zipValidateRule, new File(backupFile), defaultPassword);
               backupPassword = defaultPassword;
            } catch (IAMSecurityException var18) {
               if (!var18.getErrorCode().equals("ZIPSANITIZER_INVALID_ZIP")) {
                  result.put("eSTATUS", "ads.admin.dbrestore.status.incompatible");
                  return result;
               }

               try {
                  ZSecZipSanitizer.validateArchive(zipValidateRule, new File(backupFile), currentPassword);
                  backupPassword = currentPassword;
               } catch (IAMSecurityException var17) {
                  if (var17.getErrorCode().equals("ZIPSANITIZER_INVALID_ZIP")) {
                     result.put("eSTATUS", "PASSWORD_REQUIRED");
                  } else {
                     result.put("eSTATUS", "ads.admin.dbrestore.status.incompatible");
                  }

                  return result;
               }
            }

            isPasswordProtected = true;
         } else {
            try {
               ZSecZipSanitizer.validateArchive(zipValidateRule, new File(backupFile), backupPassword);
            } catch (IAMSecurityException var16) {
               if (var16.getErrorCode().equals("ZIPSANITIZER_INVALID_ZIP") && backupPassword != null) {
                  result.put("eSTATUS", "ads.admin.dbrestore.status.invalid_pwd");
               } else {
                  result.put("eSTATUS", "ads.admin.dbrestore.status.incompatible");
               }

               return result;
            }
         }

         if (!BackupDBUtil.isValidDBBackupFile(backupFile, backupPassword)) {
            result.put("eSTATUS", "ads.admin.dbrestore.status.incompatible_db");
            return result;
         }

         Properties props;
         if (isPasswordProtected) {
            props = BackupDBUtil.getProperties(backupFile, backupPassword);
         } else {
            props = BackupDBUtil.getProperties(backupFile);
         }

         JSONObject productDetails = new JSONObject(props.getProperty("version"));
         if (!new BackUpRestoreHandler().isCompatible(productDetails.toString())) {
            String zipProductName = productDetails.optString("productName", null);
            String confProductName = new JSONObject(new BackUpRestoreHandler().getCurrentVersion()).optString("productName", null);
            if (!zipProductName.equalsIgnoreCase(confProductName)) {
               result.put("eSTATUS", "ads.admin.dbrestore.status.incompatible_product");
            } else {
               result.put("eSTATUS", "ads.admin.dbrestore.status.incompatible_version");
            }

            return result;
         }

         result.put("BACKUP_PASSWORD", backupPassword);
      } catch (Exception var19) {
         logger.log(Level.INFO, " ", (Throwable)var19);
      }

      return result;
   }
}
