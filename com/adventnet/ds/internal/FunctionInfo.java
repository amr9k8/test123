package com.adventnet.ds.internal;

public class FunctionInfo {
   private String name = null;
   private String handlerClass = null;

   public void setName(String name) {
      this.name = name;
   }

   public void setHandlerClass(String handlerClass) {
      this.handlerClass = handlerClass;
   }

   public String getName() {
      return this.name;
   }

   public String getHandlerClass() {
      return this.handlerClass;
   }
}
