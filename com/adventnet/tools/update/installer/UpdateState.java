package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerConts;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.logging.Logger;

public class UpdateState {
   private static Logger out = Logger.getLogger(UpdateState.class.getName());
   private LinkedHashMap<String, Long> timeTaken = null;
   private LinkedHashMap<String, Long> startTime = null;
   private LinkedHashMap<String, Integer> exeStatus = null;
   private ArrayList<String> preInstall = null;
   private ArrayList<String> postInstall = null;
   private int previousStateCode = 0;
   private int stateCode = 0;
   private int errorCode = 0;
   private long previousActionStartTime = 0L;
   private long currentActionStartTime = 0L;
   private String currentClassInExecution = null;
   private String previousClassExecuted = null;

   public UpdateState() {
      this.timeTaken = new LinkedHashMap<>();
      this.startTime = new LinkedHashMap<>();
      this.exeStatus = new LinkedHashMap<>();
      this.stateCode = 0;
      this.previousStateCode = 0;
      this.errorCode = 0;
      this.previousActionStartTime = 0L;
      this.currentActionStartTime = 0L;
      this.currentClassInExecution = null;
      this.previousClassExecuted = null;
      this.preInstall = new ArrayList<>();
      this.postInstall = new ArrayList<>();
   }

   public int getCurrentState() {
      return this.stateCode;
   }

   public void setCurrentState(int statecode, long start) {
      this.previousStateCode = this.stateCode;
      this.stateCode = statecode;
      this.previousActionStartTime = this.currentActionStartTime;
      this.currentActionStartTime = start;
      this.startTime.put(UpdateManagerConts.getType(statecode), start);
      if (this.previousActionStartTime != 0L) {
         this.timeTaken.put(UpdateManagerConts.getType(this.previousStateCode), this.currentActionStartTime - this.previousActionStartTime);
      }
   }

   public void setErrorCode(int errorCode) {
      this.errorCode = errorCode;
   }

   public int getErrorCode() {
      return this.errorCode;
   }

   public void setCurrentPrePostClassInProgress(String className, long startTime) {
      this.previousClassExecuted = this.currentClassInExecution;
      this.currentClassInExecution = className;
      this.startTime.put(className, startTime);
   }

   public String getCurrentPrePostClassInProgress() {
      return this.currentClassInExecution;
   }

   public String getPreviousClassExecuted() {
      return this.previousClassExecuted;
   }

   public void setCurrentClassStats(boolean errorCode, long endTime) {
      this.timeTaken.put(this.currentClassInExecution, endTime - this.startTime.get(this.currentClassInExecution));
      if (errorCode) {
         this.exeStatus.put(this.currentClassInExecution, 1);
      } else {
         this.exeStatus.put(this.currentClassInExecution, 0);
      }

      if (this.stateCode == 10) {
         this.preInstall.add(this.currentClassInExecution);
      } else {
         this.postInstall.add(this.currentClassInExecution);
      }
   }

   public long getTimeTakenToCompletion(String className) {
      return this.timeTaken.get(className);
   }

   public int getPrePostExecutionStatus(String className) {
      return this.exeStatus.get(className);
   }

   public ArrayList<String> getAllCompletedClasses() {
      new ArrayList();
      ArrayList<String> temp = (ArrayList)this.preInstall.clone();
      temp.addAll(this.postInstall);
      return temp;
   }

   public ArrayList<String> getCompletedPreClasses() {
      return this.preInstall;
   }

   public ArrayList<String> getCompletedPostClasses() {
      return this.postInstall;
   }

   public void printStates() {
      try {
         int longKey = 0;

         for (String tempKey : this.timeTaken.keySet()) {
            if (tempKey.length() > longKey) {
               longKey = tempKey.length();
            }
         }

         longKey += 10;
         out.info(
            String.format(
               "%s %" + (longKey - CommonUtil.getString("State").length()) + "s %10s",
               CommonUtil.getString("State"),
               CommonUtil.getString("Time taken"),
               CommonUtil.getString("Execution status") + "\n"
            )
         );

         for (String propsKey : this.timeTaken.keySet()) {
            String status = "-";
            if (this.exeStatus.get(propsKey) != null && this.exeStatus.get(propsKey) == 0) {
               status = "failed";
            } else if (this.exeStatus.get(propsKey) != null && this.exeStatus.get(propsKey) == 1) {
               status = "success";
            }

            String timeStr = Long.toString(this.timeTaken.get(propsKey));
            if (this.preInstall.indexOf(propsKey) >= 0) {
               propsKey = propsKey.substring(propsKey.lastIndexOf("/") + 1);
            } else if (this.postInstall.indexOf(propsKey) >= 0) {
               propsKey = propsKey.substring(propsKey.lastIndexOf("/") + 1);
            }

            out.info(String.format("%s %" + (longKey - propsKey.length()) + "s %10s", propsKey, timeStr, CommonUtil.getString(status) + "\n"));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
         out.info(CommonUtil.getString("Exception while printing stats") + " " + var6.getMessage());
      }
   }
}
