package com.manageengine.ads.fw.agent.installation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;

public class ExecutorSet {
   public static final int EXECUTION_NOT_STARTED = 0;
   public static final int EXECUTION_RUNNING = 1;
   public static final int EXECUTION_COMPLETED = 2;
   private Hashtable<String, Properties> machineDetails = new Hashtable<>();
   private LinkedHashMap<String, Integer> executionStatus = new LinkedHashMap<>();
   private Hashtable<String, Hashtable> resultantStatus = new Hashtable<>();
   private String installAction = "";
   private Properties agentProperties = null;
   private int generationID;
   private boolean isParallel = false;
   private boolean isTaskAvailable = false;
   RemoteCommand preActions = null;
   RemoteCommand postActions = null;
   HashMap additionalParameters = null;
   boolean restartNeeded = false;

   ExecutorSet(ArrayList workstations, String agentName, String installAction, int generationID) {
      this.generationID = generationID;
      this.isParallel = this.isParallel;
      this.installAction = installAction;
      this.agentProperties = InstallationUtil.getAgentDetails(agentName);

      for (int i = 0; i < workstations.size(); i++) {
         Properties workstationProp = (Properties)workstations.get(i);
         String objectGUID = workstationProp.getProperty("OBJECT_GUID");
         this.machineDetails.put(objectGUID, workstationProp);
         this.executionStatus.put(objectGUID, 0);
      }

      if (workstations.size() > 0) {
         this.isTaskAvailable = true;
      }
   }

   public AgentTask getNextTask() {
      synchronized (this) {
         if (this.isParallel) {
            for (Entry<String, Integer> entry : this.executionStatus.entrySet()) {
               String objectGUID = entry.getKey();
               Integer exeStatus = entry.getValue();
               if (exeStatus == 0) {
                  Properties workstationProp = this.machineDetails.get(objectGUID);
                  AgentTask task = null;
                  if (this.installAction.equalsIgnoreCase("install")) {
                     task = new InstallationTask(workstationProp, this.agentProperties);
                  } else if (this.installAction.equalsIgnoreCase("uninstall")) {
                     task = new UninstallationTask(workstationProp, this.agentProperties);
                  } else if (this.installAction.equalsIgnoreCase("upgrade")) {
                     task = new UpgradationTask(workstationProp, this.agentProperties);
                  }

                  task.setGenerationID(this.generationID);
                  task.setPreActions(this.preActions);
                  task.setPostActions(this.postActions);
                  task.setAdditionalParameters(this.additionalParameters);
                  task.setIsRestartNeeded(this.restartNeeded);
                  this.executionStatus.put(objectGUID, 1);
                  return task;
               }
            }

            this.isTaskAvailable = false;
         } else {
            for (Entry<String, Integer> entryx : this.executionStatus.entrySet()) {
               Integer exeStatus = entryx.getValue();
               if (exeStatus == 0) {
                  String objectGUID = entryx.getKey();
                  Properties workstationProp = this.machineDetails.get(objectGUID);
                  AgentTask task = null;
                  if (this.installAction.equalsIgnoreCase("install")) {
                     task = new InstallationTask(workstationProp, this.agentProperties);
                  } else if (this.installAction.equalsIgnoreCase("uninstall")) {
                     task = new UninstallationTask(workstationProp, this.agentProperties);
                  } else if (this.installAction.equalsIgnoreCase("upgrade")) {
                     task = new UpgradationTask(workstationProp, this.agentProperties);
                  }

                  task.setGenerationID(this.generationID);
                  task.setPreActions(this.preActions);
                  task.setPostActions(this.postActions);
                  task.setAdditionalParameters(this.additionalParameters);
                  task.setIsRestartNeeded(this.restartNeeded);
                  this.executionStatus.put(objectGUID, 1);
                  return task;
               }

               if (exeStatus != 2 && exeStatus == 1) {
                  return null;
               }
            }

            this.isTaskAvailable = false;
         }

         return null;
      }
   }

   public boolean updateExecutionStatus(String workstationGUID, Hashtable exeStatus) {
      synchronized (this) {
         this.executionStatus.put(workstationGUID, 2);
         this.resultantStatus.put(workstationGUID, exeStatus);
         return true;
      }
   }

   public Map getExecutionStatus() {
      return (Map)this.executionStatus.clone();
   }

   public Map getDetailedExecutionStatus() {
      return (Map)this.resultantStatus.clone();
   }

   public void setParallelExecution(boolean isParallel) {
      this.isParallel = isParallel;
   }

   public boolean isParallel() {
      return this.isParallel;
   }

   public String getActionName() {
      return this.installAction;
   }

   public void setPreActions(RemoteCommand preActions) {
      this.preActions = preActions;
   }

   public void setPostActions(RemoteCommand postActions) {
      this.postActions = postActions;
   }

   public void setAdditionalParameters(HashMap additionalParameters) {
      this.additionalParameters = additionalParameters;
   }

   public void setIsRestartNeeded(boolean restartNeeded) {
      this.restartNeeded = restartNeeded;
   }

   public Integer getGenerationID() {
      return this.generationID;
   }

   public boolean isTaskAvailable() {
      return this.isTaskAvailable;
   }
}
