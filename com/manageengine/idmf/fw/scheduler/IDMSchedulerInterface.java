package com.manageengine.idmf.fw.scheduler;

import org.json.JSONObject;

public interface IDMSchedulerInterface {
   void createOneTimeScheduler(JSONObject var1);

   void createCalendarScheduler(JSONObject var1);

   JSONObject getSchedulerConfiguration(Long var1);

   void updateScheduler(Long var1, JSONObject var2);

   boolean deleteScheduler(Long var1);

   boolean enableDisableScheduler(Long var1, boolean var2);
}
