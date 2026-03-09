package com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.handlers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.util.PerfCounterUtil;
import java.util.Iterator;
import java.util.logging.Logger;

public class PerfCounterStoreScheduler implements Task {
   private static final Logger LOGGER = Logger.getLogger(PerfCounterStoreScheduler.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      LOGGER.info("PerfCounterStoreScheduler Invoked!");

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwPerfCounterAttributes"));
         selectQuery.addSelectColumn(Column.getColumn("FwPerfCounterAttributes", "*"));
         DataObject dObj = DBHandler.getPersistenceObject().get(selectQuery);
         if (!dObj.isEmpty()) {
            Iterator rows = dObj.getRows("FwPerfCounterAttributes");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               PerfCounterUtil.storePCMethodInvoker((String)row.get("ATTRIBUTE_NAME"));
            }
         }
      } catch (Exception var6) {
         LOGGER.warning("Exception occurred during PerfCounterStoreSchedulerTask: " + var6.getMessage());
      }
   }

   public void stopTask() {
   }
}
