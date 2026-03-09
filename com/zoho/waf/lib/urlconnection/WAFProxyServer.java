package com.zoho.waf.lib.urlconnection;

import java.net.Proxy;

public class WAFProxyServer {
   private int failCount = 0;
   private long failureTime = 0L;
   private Proxy proxy;
   private boolean isActive = true;
   private static final long MAX_REQUEST_TIME_INTERVAL = 60000L;

   public WAFProxyServer() {
   }

   public WAFProxyServer(Proxy proxy) {
      this.proxy = proxy;
   }

   public int getFailCount() {
      return this.failCount;
   }

   void setFailCount(int failCount) {
      this.failCount = failCount;
   }

   public long getFailureTime() {
      return this.failureTime;
   }

   void setFailureTime(long failureTime) {
      this.failureTime = failureTime;
   }

   public Proxy getProxy() {
      return this.proxy;
   }

   public boolean isActive() {
      return this.isActive;
   }

   void setActive(boolean isActive) {
      this.isActive = isActive;
   }

   void update() {
      if (System.currentTimeMillis() - this.failureTime < 60000L) {
         this.failCount++;
      } else {
         this.failCount = 1;
      }

      this.failureTime = System.currentTimeMillis();
   }

   void reset() {
      this.failCount = 0;
      this.failureTime = 0L;
      this.isActive = true;
   }

   void markAsInActive() {
      this.failCount = 0;
      this.failureTime = System.currentTimeMillis();
      this.isActive = false;
   }
}
