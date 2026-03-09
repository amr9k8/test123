package com.manageengine.idmf.fw.scheduler.impl;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.idmf.fw.scheduler.IDMScheduleOperationsInterface;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class IDMAbstractScheduleOperationsImpl implements IDMScheduleOperationsInterface, Runnable {
   private static Logger logger = Logger.getLogger(IDMAbstractScheduleOperationsImpl.class.getName());
   protected Long scheduleConfigID;
   protected String jobTableName;
   protected String jobColumnName;
   protected DataObject jobDataObject;

   public IDMAbstractScheduleOperationsImpl() {
      this.scheduleConfigID = null;
      this.jobTableName = null;
      this.jobColumnName = null;
   }

   public IDMAbstractScheduleOperationsImpl(long jobID) {
      this.scheduleConfigID = jobID;
   }

   public IDMAbstractScheduleOperationsImpl(long jobID, String tableName) {
      this.scheduleConfigID = jobID;
      this.jobTableName = tableName;
   }

   public IDMAbstractScheduleOperationsImpl(long jobID, String tableName, String columnName) {
      this.scheduleConfigID = jobID;
      this.jobTableName = tableName;
      this.jobColumnName = columnName;
   }

   @Override
   public void onInit() throws Exception {
      logger.log(Level.SEVERE, "Schedule Started for :: {0}", this.scheduleConfigID);
      if (this.jobTableName != null) {
         this.jobColumnName = this.jobColumnName == null ? "SCHEDULER_CONFIG_ID" : this.jobColumnName;
         this.jobDataObject = DBUtil.getDataObject(this.jobTableName, this.jobColumnName, this.scheduleConfigID);
      }
   }

   @Override
   public void executeSchedule() throws Exception {
      this.onInit();
      this.onSchedule();
      this.onComplete();
   }

   @Override
   public void onComplete() {
      logger.log(Level.INFO, "Schedule completed for :: {0}", this.scheduleConfigID);
   }

   @Override
   public void run() {
      try {
         this.executeSchedule();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, " Exception in scheduleOperations :: ", (Throwable)var2);
      }
   }
}
