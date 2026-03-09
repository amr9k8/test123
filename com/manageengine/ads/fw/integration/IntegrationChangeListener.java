package com.manageengine.ads.fw.integration;

public interface IntegrationChangeListener {
   boolean preRemove();

   void postRemove();

   boolean preUpdate();

   void postUpdate();
}
