package com.manageengine.ads.fw.flow;

import java.util.ArrayList;
import java.util.HashMap;
import org.json.JSONException;
import org.json.JSONObject;

public class Flow {
   ArrayList<FlowObject> flowObjects = new ArrayList<>();
   HashMap<Long, FlowObject> flowMap = new HashMap<>();
   FlowObject start = null;
   String name = null;
   int success = 0;
   int future = 0;
   int error = 0;
   int executed = 0;
   private Long executionId;
   private Long flowId;

   Flow(Long id, String name) {
      this.flowId = id;
      this.name = name;
   }

   public void addFlowObject(FlowObject flowObject) {
      this.flowObjects.add(flowObject);
   }

   public void addFlowObjectInMap(FlowObject flowObject) {
      this.flowMap.put(flowObject.getId(), flowObject);
      if (flowObject.getOrder() == 0) {
         this.start = flowObject;
      }
   }

   public FlowObject getFlowObject(Long id) {
      return this.flowMap.get(id);
   }

   public FlowState execute(Object o) {
      FlowState flowState = new FlowState();
      flowState.setState(FlowState.State.START);
      this.start.execute(o, flowState);

      for (FlowObject next = flowState.getNextFlowObject(); next != null; next = flowState.getNextFlowObject()) {
         FlowState.State state = flowState.getState();
         if (state.equals(FlowState.State.FUTURE) || state.equals(FlowState.State.ERROR)) {
            break;
         }

         next.execute(o, flowState);
      }

      this.executed++;
      return flowState;
   }

   JSONObject toJSON() throws JSONException {
      JSONObject flow = new JSONObject();
      flow.put("FLOW_OBJECT_NAME", this.name);
      return flow;
   }

   public void initialize(JSONObject jsonObject) throws Exception {
      this.executionId = FlowUtil.getExecutionId(this);
      this.initNodes(this, this.start, this.executionId, jsonObject);
   }

   private void initNodes(Flow flow, FlowObject nodeObject, Long executionId, JSONObject jsonObject) throws Exception {
      ArrayList<FlowObject> nodes = nodeObject.getNodeObjects();
      if (!nodes.isEmpty()) {
         for (FlowObject node : nodes) {
            this.initNodes(this, node, executionId, jsonObject);
         }
      }

      nodeObject.initialize(this, nodeObject, executionId, jsonObject);
   }

   public Long getFlowId() {
      return this.flowId;
   }

   public Long getExecutionId() {
      return this.executionId;
   }
}
