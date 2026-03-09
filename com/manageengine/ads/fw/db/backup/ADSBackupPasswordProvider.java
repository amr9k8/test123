package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.RestoreDBParams;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.mickey.crypto.BackupPasswordProvider;
import com.zoho.mickey.exception.PasswordException;
import java.io.File;
import java.util.HashMap;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSBackupPasswordProvider extends BackupPasswordProvider {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public String getPassword(Object context) throws PasswordException {
      if (context instanceof BackupDBParams) {
         BackupDBParams backupDBParams = (BackupDBParams)context;
         return backupDBParams.archivePassword != null ? backupDBParams.archivePassword : getPassword();
      } else if (context instanceof RestoreDBParams) {
         RestoreDBParams restoreDBParams = (RestoreDBParams)context;
         return restoreDBParams.getArchivePassword() != null ? restoreDBParams.getArchivePassword() : getPassword();
      } else if (context == null) {
         throw new PasswordException("Context should not be empty");
      } else {
         throw new PasswordException("Unknown context [" + context.getClass() + "] provided");
      }
   }

   public static String getPassword() {
      String cipherText = PersistenceInitializer.getConfigurationValue("ADSBackupArchivePassword");
      if (cipherText != null && !cipherText.isEmpty()) {
         String plainText = getPlainText(cipherText);
         if (!plainText.equals(cipherText)) {
            return plainText;
         } else {
            setPassword(plainText);
            return plainText;
         }
      } else {
         String plainText = getUniquePassword();
         setPassword(plainText);
         return plainText;
      }
   }

   public static String getDefaultPassword() {
      try {
         ConfigurationParser parser = new ConfigurationParser(
            System.getProperty("server.home") + File.separator + "conf" + File.separator + "product-config.xml"
         );
         String cipherText = parser.getConfigurationValue("ADSBackupArchivePassword");
         if (cipherText != null && !cipherText.isEmpty()) {
            return getPlainText(cipherText);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return null;
   }

   private static String getUniquePassword() {
      return UUID.randomUUID().toString();
   }

   public static String getPlainText(String cipherText) {
      return CryptoUtil.decrypt(cipherText);
   }

   public static boolean setPassword(String plainText) {
      boolean isSuccess = false;
      if (plainText != null && !plainText.isEmpty()) {
         isSuccess = true;
         String cipherText = CryptoUtil.encrypt(plainText);

         try {
            HashMap<String, String> confNameVsValue = new HashMap<>();
            confNameVsValue.put("ADSBackupArchivePassword", cipherText);
            ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
            PersistenceInitializer.loadPersistenceConfigurations();
         } catch (Exception var4) {
            isSuccess = false;
            logger.log(Level.INFO, "", (Throwable)var4);
         }
      }

      return isSuccess;
   }
}
