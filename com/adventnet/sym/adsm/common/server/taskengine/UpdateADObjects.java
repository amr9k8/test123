package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DomainProcess;
import com.adventnet.sym.adsm.common.server.admin.SchedulerHandler;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.license.LicenseUtil;
import java.lang.reflect.Method;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UpdateADObjects implements Task {
   private static Logger out = Logger.getLogger(UpdateADObjects.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         if (LicenseUtil.isFreeToolModule()) {
            String className = "com.manageengine.adssp.server.taskengine.ADObjectsUpdateTask";
            Class caller = Class.forName(className);
            Object getInstanceMethod = caller.newInstance();
            Class[] argTypes = new Class[]{TaskContext.class};
            Method executionMethod = caller.getMethod("executeTask", argTypes);
            executionMethod.invoke(getInstanceMethod, taskContext);
         } else {
            out.log(Level.INFO, "Scheduling UpdateADObjects Starts");
            Long scheduleId = taskContext.getScheduleID();
            SchedulerHandler.getInstance();
            SchedulerHandler.deleteScheduleDomainMapping(scheduleId);
            Hashtable domains = DomainHandler.getConfiguredDomains();
            if (DomainProcess.getInstance().isAnyDomainUpdateInProgress()) {
               out.log(Level.INFO, "Scheduling UpdateADObjects Ends.");
               return;
            }

            Enumeration enumer = domains.keys();

            while (enumer.hasMoreElements()) {
               int count = 0;
               String distinName = (String)enumer.nextElement();
               Properties p = (Properties)domains.get(distinName);
               String domainName = p.getProperty("DOMAIN_NAME");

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
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      out.log(Level.INFO, "Scheduling UpdateADObjects Ends.");
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "UpdateADObjects";
   }
}
