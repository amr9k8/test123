package com.manageengine.ads.fw.flow;

import java.util.ArrayList;
import org.json.JSONObject;

public interface FlowObject {
   Object execute(Object var1, FlowState var2);

   Long getId();

   String getName();

   int getOrder();

   void setOrder(int var1);

   void build(Object var1) throws Exception;

   void bindNode(FlowObject var1, String var2);

   void setType(int var1);

   int getType();

   ArrayList<FlowObject> getNodeObjects();

   void initialize(Flow var1, FlowObject var2, Long var3, JSONObject var4) throws Exception;
}
