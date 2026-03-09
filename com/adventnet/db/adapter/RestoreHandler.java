package com.adventnet.db.adapter;

public interface RestoreHandler {
   RestoreResult restoreBackup(String var1, String var2) throws BackupRestoreException;
}
