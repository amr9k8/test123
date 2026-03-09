package com.manageengine.ads.fw.flow;

import java.util.ArrayList;
import org.json.JSONException;
import org.json.JSONObject;

public class FlowCondition extends AbstractFlowObject {
   FlowObject onSuccess = null;
   FlowObject onFailure = null;
   FlowObject defaultCondition = null;

   FlowCondition(Long id, String name) {
      this.id = id;
      this.name = name;
   }

   @Override
   public Object execute(Object o, FlowState flowState) {
      if (flowState.getState().equals(FlowState.State.SUCCESS) && this.onSuccess != null) {
         flowState.setNextFlowObject(this.onSuccess);
      } else if (flowState.getState().equals(FlowState.State.FAILURE) && this.onFailure != null) {
         flowState.setNextFlowObject(this.onFailure);
      } else {
         flowState.setNextFlowObject(this.defaultCondition);
      }

      return null;
   }

   @Override
   public void build(Object flowObject) throws JSONException, IllegalAccessException, InstantiationException, ClassNotFoundException {
   }

   @Override
   public void bindNode(FlowObject flowObject, String node) {
      if ("success".equalsIgnoreCase(node)) {
         this.onSuccess = flowObject;
      } else if ("failure".equalsIgnoreCase(node)) {
         this.onFailure = flowObject;
      } else if ("bottomDefault".equalsIgnoreCase(node)) {
         this.defaultCondition = flowObject;
      }
   }

   @Override
   public ArrayList<FlowObject> getNodeObjects() {
      ArrayList<FlowObject> nodes = new ArrayList<>();
      if (this.onSuccess != null) {
         nodes.add(this.onSuccess);
      }

      if (this.onFailure != null) {
         nodes.add(this.onFailure);
      }

      if (this.defaultCondition != null) {
         nodes.add(this.defaultCondition);
      }

      return nodes;
   }

   @Override
   public void initialize(Flow flow, FlowObject nodeObject, Long executionId, JSONObject jsonObject) {
   }

   public FlowObject getOnSuccess() {
      return this.onSuccess;
   }

   public void setOnSuccess(FlowObject onSuccess) {
      this.onSuccess = onSuccess;
   }

   public FlowObject getOnFailure() {
      return this.onFailure;
   }

   public void setOnFailure(FlowObject onFailure) {
      this.onFailure = onFailure;
   }

   public FlowObject getDefaultCondition() {
      return this.defaultCondition;
   }

   public void setDefaultCondition(FlowObject defaultCondition) {
      this.defaultCondition = defaultCondition;
   }
}
