package com.manageengine.ads.fw.flow;

import java.util.HashMap;
import java.util.Map;

public enum FlowObjectType {
   FLOW_ACTION(1),
   FLOW_CONDITION(2),
   FLOW_TIMER(3),
   CUSTOM(4);

   private static final Map<Integer, FlowObjectType> LOOKUP = new HashMap<>();
   int type;

   private FlowObjectType(int type) {
      this.type = type;
   }

   public int getFlowObjectType() {
      return this.type;
   }

   static {
      for (FlowObjectType r : values()) {
         LOOKUP.put(r.getFlowObjectType(), r);
      }
   }
}
