package com.manageengine.ads.fw.incident.imworkflow.actions;

import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;

public class IMTimeDelay extends IMBlockAction {
   @Override
   protected synchronized void execute(HashMap input, Properties status) {
      try {
         Long timeDelay = Long.parseLong((String)input.get("timeDelay"));
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.audit.time_delay_start", new String[]{timeDelay.toString()}));
         if (!timeDelay.equals(0L)) {
            this.wait(timeDelay * 1000L);
         }

         status.put("status", "true");
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.audit.time_delay_success"));
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
         status.put("status", "false");
         this.addExecutionAudit(3, var4.getMessage());
      }
   }
}
