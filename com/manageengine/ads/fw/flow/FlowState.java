package com.manageengine.ads.fw.flow;

import java.util.HashMap;

public class FlowState {
   FlowState.State state = null;
   String error = null;
   FlowObject nextFlowObject = null;
   HashMap resultMap = new HashMap();

   public void setResult(long id, Object result) {
      this.resultMap.put(id, result);
   }

   public HashMap getresultMap() {
      return this.resultMap;
   }

   public FlowObject getNextFlowObject() {
      return this.nextFlowObject;
   }

   public void setNextFlowObject(FlowObject nextFlowObject) {
      this.nextFlowObject = nextFlowObject;
   }

   public FlowState.State getState() {
      return this.state;
   }

   public void setState(FlowState.State state) {
      this.state = state;
   }

   public void setError(Exception e) {
      this.state = FlowState.State.ERROR;
      this.error = e.getMessage();
   }

   public String getError() {
      return this.error;
   }

   public static enum State {
      START,
      SUCCESS,
      FAILURE,
      ERROR,
      DEFAULT,
      FUTURE,
      TERMINATE,
      PAUSE,
      END;
   }
}
