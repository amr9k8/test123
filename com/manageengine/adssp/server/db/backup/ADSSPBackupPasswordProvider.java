package com.manageengine.adssp.server.db.backup;

import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.RestoreDBParams;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.mickey.crypto.BackupPasswordProvider;
import com.zoho.mickey.exception.PasswordException;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSSPBackupPasswordProvider extends BackupPasswordProvider {
   private static final Logger LOGGER = Logger.getLogger(ADSSPBackupPasswordProvider.class.getName());
   private static final String BACKUP_RESTORE_PASSWORD_PARAM = "ADSBackupArchivePassword";
   public static final int BACKUP_RESTORE_PASSWORD_MIN_LENGTH = 8;
   public static final int BACKUP_RESTORE_PASSWORD_MAX_LENGTH = 16;

   public static String getPassword() {
      String cipherText = PersistenceInitializer.getConfigurationValue("ADSBackupArchivePassword");
      return cipherText != null && !cipherText.isEmpty() ? CryptoUtil.decrypt(cipherText) : null;
   }

   public static boolean setPassword(String plainText) throws Exception {
      boolean isSuccess = true;
      String cipherText = CryptoUtil.encrypt(plainText);

      try {
         HashMap<String, String> confNameVsValue = new HashMap<>();
         confNameVsValue.put("ADSBackupArchivePassword", cipherText);
         ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
         PersistenceInitializer.loadPersistenceConfigurations();
      } catch (Exception var4) {
         isSuccess = false;
         LOGGER.log(Level.SEVERE, "Exception while set DB Backup password ", (Throwable)var4);
      }

      return isSuccess;
   }

   public static void clearCustomPassword() {
      try {
         HashMap<String, String> confNameVsValue = new HashMap<>();
         confNameVsValue.put("ADSBackupArchivePassword", "");
         ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
         PersistenceInitializer.loadPersistenceConfigurations();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception while clearCustomPassword ", (Throwable)var1);
      }
   }

   public String getPassword(Object context) throws PasswordException {
      String password = getPassword();
      if (password == null || password.isEmpty()) {
         return super.getPassword(context);
      } else if (context instanceof BackupDBParams) {
         BackupDBParams backupDBParams = (BackupDBParams)context;
         return backupDBParams.archivePassword != null ? backupDBParams.archivePassword : password;
      } else if (context instanceof RestoreDBParams) {
         RestoreDBParams restoreDBParams = (RestoreDBParams)context;
         return restoreDBParams.getArchivePassword() != null ? restoreDBParams.getArchivePassword() : password;
      } else {
         return super.getPassword(context);
      }
   }
}
