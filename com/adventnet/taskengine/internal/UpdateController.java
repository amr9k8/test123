package com.adventnet.taskengine.internal;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.taskengine.Scheduler;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UpdateController extends TimerTask {
   private static Logger logger = Logger.getLogger(UpdateController.class.getName());
   private static Scheduler executorBean;
   private static Hashtable mainIDMap = new Hashtable();
   private static Long toleranceLevel = new Long(2000L);

   public UpdateController() {
      try {
         executorBean = (Scheduler)BeanUtil.lookup("ScheduleExecutorWT");
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   @Override
   public void run() {
      try {
         this.batchUpdate();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "", (Throwable)var2);
      }
   }

   public void setToleranceLevel(long level) throws Exception {
      toleranceLevel = level;
   }

   public Hashtable getMap() throws Exception {
      return mainIDMap;
   }

   public void addToBatch(long schTime, Long instanceID) throws Exception {
      Hashtable mainIDMap = this.getMap();
      mainIDMap.put(instanceID, schTime);
      if (System.getProperty("updatecontroller.disable", "false").equalsIgnoreCase("true")) {
         this.run();
      }
   }

   private long getRoundedTime(long time) {
      double d = (double)time / toleranceLevel.longValue();
      long a = Math.round(d);
      return a * toleranceLevel;
   }

   private void updateInDB(HashMap timeMap) throws Exception {
      for (Long timeInBatch : timeMap.keySet()) {
         List IDList = (List)timeMap.get(timeInBatch);
         Long[] IDs = new Long[IDList.size()];
         IDs = IDList.toArray(new Long[0]);
         UpdateQuery updateQuery = new UpdateQueryImpl("Task_Input");
         Column col = Column.getColumn("Task_Input", "INSTANCE_ID");
         Criteria cri = new Criteria(col, IDs, 8);
         updateQuery.setCriteria(cri);
         updateQuery.setUpdateColumn("SCHEDULE_TIME", timeInBatch != 0L ? new Timestamp(timeInBatch) : null);
         updateQuery.setUpdateColumn("ACTUAL_SCHEDULED_TIME", timeInBatch != 0L ? new Timestamp(timeInBatch) : null);
         executorBean.updateNextScheduleTime(updateQuery);
      }
   }

   public void batchUpdate() throws Exception {
      HashMap timeMap = new HashMap();
      Map mainIDMap = this.getMap();
      HashMap idMap;
      synchronized (mainIDMap) {
         idMap = new HashMap(mainIDMap);
         mainIDMap.clear();
      }

      if (!idMap.isEmpty()) {
         for (Long instanceID : idMap.keySet()) {
            Long time = (Long)idMap.get(instanceID);
            Long roundedTime = this.getRoundedTime(time);
            putInMap(timeMap, roundedTime, instanceID);
         }

         this.updateInDB(timeMap);
      }
   }

   private static void putInMap(Map map, Long roundTime, Long id) {
      List idList = (List)map.get(roundTime);
      if (idList == null) {
         idList = new ArrayList();
         map.put(roundTime, idList);
      }

      idList.add(id);
   }
}
