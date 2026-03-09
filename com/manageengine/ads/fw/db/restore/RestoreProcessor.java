package com.manageengine.ads.fw.db.restore;

import org.json.JSONObject;

public interface RestoreProcessor {
   int STATUS_RESTORE_SUCCESS = 1;
   int STATUS_RESTORE_FAILED = 2;
   int STATUS_RESTORE_INITIATED = 3;

   void preRestore(JSONObject var1);

   void postRestore();

   boolean isEnabledForMultipleUsers();

   JSONObject checkBackupFileToRestore(JSONObject var1);
}
