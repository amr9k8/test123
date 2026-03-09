package com.adventnet.authentication.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.zoho.mickey.bean.BeanHelper;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DeleteUnusedRememberMeTokens implements Task {
   private static final int DAY_COUNT = PersistenceInitializer.getConfigurationValue("DaysToRemoveUnusedRememberMeTokens") != null
      ? Integer.parseInt(PersistenceInitializer.getConfigurationValue("DaysToRemoveUnusedRememberMeTokens"))
      : 3;
   private static final Logger LOGGER = Logger.getLogger(DeleteUnusedRememberMeTokens.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      DeleteQuery delQuery = new DeleteQueryImpl("AAARememberMeInfo");
      Criteria cri = new Criteria(Column.getColumn("AAARememberMeInfo", "UPDATEDTIME"), System.currentTimeMillis() - TimeUnit.DAYS.toSeconds(DAY_COUNT), 6);
      delQuery.setCriteria(cri);

      try {
         BeanHelper.getPersistenceBean().delete(delQuery);
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "Exception occured while deleting unused remember me tokens :: " + var5.getMessage());
         var5.printStackTrace();
         throw new TaskExecutionException("Exception occured while unused unused remember me tokens", var5);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
