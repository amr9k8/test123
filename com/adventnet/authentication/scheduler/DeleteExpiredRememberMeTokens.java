package com.adventnet.authentication.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.zoho.mickey.bean.BeanHelper;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DeleteExpiredRememberMeTokens implements Task {
   private static final Logger LOGGER = Logger.getLogger(DeleteExpiredRememberMeTokens.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      DeleteQuery delQuery = new DeleteQueryImpl("AAARememberMeInfo");
      Criteria cri = new Criteria(Column.getColumn("AAARememberMeInfo", "EXPIRETIME"), System.currentTimeMillis(), 6);
      delQuery.setCriteria(cri);

      try {
         BeanHelper.getPersistenceBean().delete(delQuery);
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "Exception occured while deleting expired remember me tokens :: " + var5.getMessage());
         var5.printStackTrace();
         throw new TaskExecutionException("Exception occured while deleting expired remember me tokens", var5);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
