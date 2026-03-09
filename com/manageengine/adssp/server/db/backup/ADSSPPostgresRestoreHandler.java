package com.manageengine.adssp.server.db.backup;

import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.RestoreResult;
import com.adventnet.db.adapter.postgres.PostgresRestoreHandler;
import com.zoho.framework.utils.archive.ZipUtils;
import org.apache.commons.io.FilenameUtils;

public class ADSSPPostgresRestoreHandler extends PostgresRestoreHandler {
   public RestoreResult restoreBackup(String backupZipFileName, String password) throws BackupRestoreException {
      if (password == null && ZipUtils.isZipFileEncrypted(backupZipFileName)) {
         password = ADSSPBackupPasswordProvider.getPassword();
         if (password == null) {
            password = new StringBuilder(FilenameUtils.getBaseName(backupZipFileName)).reverse().toString();
         }
      }

      return super.restoreBackup(backupZipFileName, password);
   }
}
