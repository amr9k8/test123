package com.manageengine.ads.fw.agent.installation;

import java.util.Hashtable;

public class AgentWorkerThread extends Thread {
   private boolean isStopped = false;

   @Override
   public void run() {
      Integer generationID = null;
      String workstationGUID = null;
      Hashtable resultantStatus = null;

      while (!this.isStopped()) {
         try {
            AgentTask currentTask = AgentExecutionHandler.getNextTask();
            if (currentTask == null) {
               Thread.sleep(10000L);
            } else {
               generationID = currentTask.getGenerationID();
               workstationGUID = currentTask.getWorkstationGUID();
               resultantStatus = currentTask.execute();
            }
         } catch (Exception var8) {
            var8.printStackTrace();
         } finally {
            if (generationID != null && workstationGUID != null) {
               AgentExecutionHandler.updateExecutionStatus(generationID, workstationGUID, resultantStatus);
               generationID = null;
               workstationGUID = null;
            }

            resultantStatus = null;
         }
      }
   }

   public synchronized boolean isStopped() {
      return this.isStopped;
   }
}
