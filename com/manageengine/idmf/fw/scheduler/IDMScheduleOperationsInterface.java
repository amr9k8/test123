package com.manageengine.idmf.fw.scheduler;

public interface IDMScheduleOperationsInterface {
   void onInit() throws Exception;

   void onSchedule();

   void onComplete();

   void executeSchedule() throws Exception;
}
