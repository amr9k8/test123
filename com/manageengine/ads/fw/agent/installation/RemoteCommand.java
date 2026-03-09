package com.manageengine.ads.fw.agent.installation;

import java.util.ArrayList;

public class RemoteCommand {
   public static final int COPY_TASK = 0;
   public static final int COMMAND_EXECUTE_TASK = 1;
   public static final int WRITE_REGISTRY_TASK = 2;
   public static final int COPY_THEN_EXECUTE_TASK = 3;
   private ArrayList<RemoteCommand.ExecutionTask> windowsExecutionTaskList = new ArrayList<>();
   private ArrayList<RemoteCommand.ExecutionTask> macExecutionTaskList = new ArrayList<>();

   public ArrayList getExecutionTasks(String os) {
      return InstallationUtil.isMac(os) ? this.macExecutionTaskList : this.windowsExecutionTaskList;
   }

   public boolean isToUseCustomizedCode() {
      return false;
   }

   public int executeCustomizedCode() {
      return 0;
   }

   public int addCopyFileTask(String filename, String locationInWorkstation, boolean stopExecutionOnFailure, String os) {
      RemoteCommand.ExecutionTask tempTask = new RemoteCommand.ExecutionTask();
      tempTask.setOperation(0);
      tempTask.setValue1(filename);
      tempTask.setValue2(locationInWorkstation);
      tempTask.setIsStopExecutionOnFailure(stopExecutionOnFailure);
      if (InstallationUtil.isMac(os)) {
         this.macExecutionTaskList.add(tempTask);
      } else {
         this.windowsExecutionTaskList.add(tempTask);
      }

      return 0;
   }

   public int addCommandExecuteTask(String command, boolean stopExecutionOnFailure, String os) {
      RemoteCommand.ExecutionTask tempTask = new RemoteCommand.ExecutionTask();
      tempTask.setOperation(1);
      tempTask.setValue1(command);
      tempTask.setIsStopExecutionOnFailure(stopExecutionOnFailure);
      if (InstallationUtil.isMac(os)) {
         this.macExecutionTaskList.add(tempTask);
      } else {
         this.windowsExecutionTaskList.add(tempTask);
      }

      return 0;
   }

   public int addWriteRegistryTask(String hKey, String registryPath, String key, String value, boolean stopExecutionOnFailure, String os) throws Exception {
      RemoteCommand.ExecutionTask tempTask = new RemoteCommand.ExecutionTask();
      tempTask.setOperation(2);
      tempTask.setValue1(hKey);
      tempTask.setValue2(registryPath);
      tempTask.setValue3(key);
      tempTask.setValue4(value);
      tempTask.setIsStopExecutionOnFailure(stopExecutionOnFailure);
      if (InstallationUtil.isMac(os)) {
         throw new Exception("WriteRegistryTask is not allowed for mac os");
      } else {
         this.windowsExecutionTaskList.add(tempTask);
         return 0;
      }
   }

   public int addCopyThenExecuteTask(String filename, boolean stopExecutionOnFailure, String os) {
      RemoteCommand.ExecutionTask tempTask = new RemoteCommand.ExecutionTask();
      tempTask.setOperation(3);
      tempTask.setValue1(filename);
      tempTask.setIsStopExecutionOnFailure(stopExecutionOnFailure);
      if (InstallationUtil.isMac(os)) {
         this.macExecutionTaskList.add(tempTask);
      } else {
         this.windowsExecutionTaskList.add(tempTask);
      }

      return 0;
   }

   class ExecutionTask {
      int operation;
      String value1 = null;
      String value2 = null;
      String value3 = null;
      String value4 = null;
      boolean isStopExecutionOnFailure = false;

      public void setOperation(int operation) {
         this.operation = operation;
      }

      public void setValue1(String value1) {
         this.value1 = value1;
      }

      public void setValue2(String value2) {
         this.value2 = value2;
      }

      public void setValue3(String value3) {
         this.value3 = value3;
      }

      public void setValue4(String value4) {
         this.value4 = value4;
      }

      public void setIsStopExecutionOnFailure(boolean val) {
         this.isStopExecutionOnFailure = val;
      }

      public int getOperation() {
         return this.operation;
      }

      public String getValue1() {
         return this.value1;
      }

      public String getValue2() {
         return this.value2;
      }

      public boolean getIsStopExecutionOnFailure() {
         return this.isStopExecutionOnFailure;
      }
   }
}
