package com.zoho.mickey.crypto;

import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupRestoreConfigurations;
import com.adventnet.db.adapter.RestoreDBParams;
import com.zoho.mickey.exception.PasswordException;

public class BackupPasswordProvider implements PasswordProvider {
   @Override
   public String getPassword(Object context) throws PasswordException {
      if (context instanceof BackupDBParams) {
         BackupDBParams backupDBParams = (BackupDBParams)context;
         if (backupDBParams.archivePassword == null) {
            String password = backupDBParams.backupType == BackupRestoreConfigurations.BACKUP_TYPE.INCREMENTAL_BACKUP
               ? backupDBParams.fullbackup_zipname
               : backupDBParams.zipFileName;
            password = password.substring(0, password.indexOf(46));
            return new StringBuilder(password).reverse().toString();
         } else {
            return backupDBParams.archivePassword;
         }
      } else if (context instanceof RestoreDBParams) {
         RestoreDBParams restoreDBParams = (RestoreDBParams)context;
         return restoreDBParams.getArchivePassword();
      } else if (context == null) {
         throw new PasswordException("Context should not be empty");
      } else {
         throw new PasswordException("Unknown content [" + context.getClass() + "] provided");
      }
   }
}
