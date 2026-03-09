package com.manageengine.ads.fw.wrapper;

public class DefaultWrapperPreProcessor implements WrapperPreProcessor {
   @Override
   public boolean canRestart() {
      return true;
   }

   @Override
   public boolean canStop() {
      return true;
   }

   @Override
   public void preRestart() {
   }

   @Override
   public void preStop() {
   }
}
