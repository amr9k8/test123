package com.manageengine.ads.fw.onpremise.loadbalancing.balancer;

public interface Balancer {
   void init() throws Exception;

   void start() throws Exception;

   void stop() throws Exception;

   void reload() throws Exception;

   void restart() throws Exception;

   boolean isRunning();
}
