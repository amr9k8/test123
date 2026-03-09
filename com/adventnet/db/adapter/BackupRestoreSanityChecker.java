package com.adventnet.db.adapter;

public interface BackupRestoreSanityChecker {
   boolean checkBackup(BackupResult var1);

   boolean checkRestore(RestoreResult var1);
}
