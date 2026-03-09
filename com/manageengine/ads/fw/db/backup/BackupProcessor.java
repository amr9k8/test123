package com.manageengine.ads.fw.db.backup;

import org.json.JSONObject;

public interface BackupProcessor {
   int STATUS_BACKUP_SUCCESS = 1;
   int STATUS_BACKUP_FAILED = 2;
   int STATUS_BACKUP_RUNNING = 3;
   int STATUS_BACKUP_HALTED = 4;
   int BACKUP_SCHEDULER_ENABLED = 3;
   int BACKUP_SCHEDULER_DISABLED = 4;
   int UNSUPPORTED_DB = 5;

   void preAutoBackup(JSONObject var1);

   void postAutoBackup(JSONObject var1);

   void backupRemoteLocationFail();
}
