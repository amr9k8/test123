package com.manageengine.ads.fw.flow;

import java.util.ArrayList;
import org.json.JSONException;
import org.json.JSONObject;

public class FlowTimer extends AbstractFlowObject {
   private Long waitInMillis = null;
   private Long waitThreshold = 300000L;
   FlowObject nextObject = null;
   String timerUnit;
   private Long timerValue;
   boolean isFutureTimer = false;

   FlowTimer(Long id, String name) {
      this.id = id;
      this.name = name;
   }

   @Override
   public Object execute(Object o, FlowState flowState) {
      try {
         if (this.isFutureTimer) {
            flowState.setState(FlowState.State.FUTURE);
         } else {
            Thread.sleep(this.waitInMillis);
            flowState.setState(FlowState.State.SUCCESS);
         }
      } catch (InterruptedException var4) {
         var4.printStackTrace();
      }

      flowState.setNextFlowObject(this.nextObject);
      return null;
   }

   @Override
   public void build(Object flowObject) throws JSONException, IllegalAccessException, InstantiationException, ClassNotFoundException {
   }

   @Override
   public void bindNode(FlowObject flowObject, String node) {
      this.nextObject = flowObject;
   }

   @Override
   public ArrayList<FlowObject> getNodeObjects() {
      ArrayList<FlowObject> nodes = new ArrayList<>();
      if (this.nextObject != null) {
         nodes.add(this.nextObject);
      }

      return nodes;
   }

   @Override
   public void initialize(Flow flow, FlowObject nodeObject, Long executionId, JSONObject jsonObject) throws Exception {
      this.waitInMillis = this.timerValue;
      if ("MINUTES".equalsIgnoreCase(this.timerUnit)) {
         this.waitInMillis = this.waitInMillis * 60L * 1000L;
      } else if ("HOURLY".equalsIgnoreCase(this.timerUnit)) {
         this.waitInMillis = this.waitInMillis * 60L * 60L * 1000L;
      } else if ("DAILY".equalsIgnoreCase(this.timerUnit)) {
         this.waitInMillis = this.waitInMillis * 24L * 60L * 60L * 1000L;
      } else if ("WEEKLY".equalsIgnoreCase(this.timerUnit)) {
         this.waitInMillis = this.waitInMillis * 7L * 24L * 60L * 60L * 1000L;
      } else if ("MONTHLY".equalsIgnoreCase(this.timerUnit)) {
         this.waitInMillis = this.waitInMillis * 30L * 24L * 60L * 60L * 1000L;
      } else if ("YEARLY".equalsIgnoreCase(this.timerUnit)) {
         this.waitInMillis = this.waitInMillis * 365L * 24L * 60L * 60L * 1000L;
      }

      if (this.waitInMillis != null && this.waitInMillis > this.waitThreshold) {
         FlowUtil.createTimer(executionId, flow, this);
         this.isFutureTimer = true;
      }
   }

   public Long getWaitThreshold() {
      return this.waitThreshold;
   }

   public void setWaitThreshold(Long waitThreshold) {
      this.waitThreshold = waitThreshold;
   }

   public void setTimerUnit(String timerUnit) {
      this.timerUnit = timerUnit;
   }

   public void setTimerValue(Long timerValue) {
      this.timerValue = timerValue;
   }

   public Long getWaitInMillis() {
      return this.waitInMillis;
   }

   public String getTimerUnit() {
      return this.timerUnit;
   }

   public Long getTimerValue() {
      return this.timerValue;
   }
}
