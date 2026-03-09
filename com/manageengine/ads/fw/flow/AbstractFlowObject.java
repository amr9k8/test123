package com.manageengine.ads.fw.flow;

public abstract class AbstractFlowObject implements FlowObject {
   String name = null;
   int order;
   Long id;
   int type;

   @Override
   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   @Override
   public int getOrder() {
      return this.order;
   }

   @Override
   public void setOrder(int order) {
      this.order = order;
   }

   @Override
   public Long getId() {
      return this.id;
   }

   public void setId(Long id) {
      this.id = id;
   }

   @Override
   public int getType() {
      return this.type;
   }

   @Override
   public void setType(int type) {
      this.type = type;
   }
}
