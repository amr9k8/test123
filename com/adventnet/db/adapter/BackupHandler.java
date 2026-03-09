package com.adventnet.db.adapter;

import java.util.List;
import java.util.Properties;

public interface BackupHandler {
   BackupResult doBackup(BackupDBParams var1) throws BackupRestoreException;

   BackupResult doFileBackup(String var1, String var2, List<String> var3, String var4, Properties var5) throws BackupRestoreException;

   void doCleanup(List<String> var1);

   boolean abortBackup() throws BackupRestoreException;

   boolean isValid(Properties var1) throws BackupRestoreException;

   void enableIncrementalBackup() throws BackupRestoreException;

   void disableIncrementalBackup() throws BackupRestoreException;

   void cleanBackupConfigFiles() throws BackupRestoreException;

   boolean isIncrementalBackupValid() throws BackupRestoreException;
}
