package com.manageengine.ads.fw.db.backup;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class BackupDBTask implements Task {
   private Logger logger = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      AutoBackupHandler.doBackup(new JSONObject().put("SCHEDULE_TASK", true));
   }

   public void stopTask() throws TaskExecutionException {
      this.logger.log(Level.INFO, "BackupDB task Stopped");
   }
}
