package com.manageengine.adssp.server.taskengine;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.process.DomainProcess;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADObjectsUpdateTask implements Task {
   private static Logger out = Logger.getLogger(ADObjectsUpdateTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      out.log(Level.INFO, "Scheduling ADObjectsUpdateTask Starts");

      try {
         Long scheduleId = taskContext.getScheduleID();
         SchedulerHandler.getInstance();
         SchedulerHandler.deleteScheduleDomainMapping(scheduleId);
         JSONObject domains = DomainHandler.getConfiguredDomains();
         if (DomainProcess.getInstance().isAnyDomainUpdateInProgress()) {
            out.log(Level.INFO, "Scheduling ADObjectsUpdateTask Ends.");
            return;
         }

         Iterator itr = domains.keys();

         while (itr.hasNext()) {
            int count = 0;
            String distinName = (String)itr.next();
            JSONObject p = (JSONObject)domains.get(distinName);
            String domainName = (String)p.get("DOMAIN_NAME");

            while (DomainProcess.getInstance().isAnyDomainUpdateInProgress()) {
               try {
                  if (count >= 120) {
                     out.log(Level.INFO, "ADObjectsUpdateTask Waiting for the Previous domain update completion to start the next domain...");
                  }

                  Thread.sleep(5000L);
                  count++;
               } catch (Exception var10) {
                  var10.printStackTrace();
               }
            }

            DomainHandler.scheduleUpdate(domainName, scheduleId);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      out.log(Level.INFO, "Scheduling ADObjectsUpdateTask Ends.");
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "ADObjectsUpdateTask";
   }
}
