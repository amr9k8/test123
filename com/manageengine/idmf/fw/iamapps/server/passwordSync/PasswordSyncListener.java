package com.manageengine.idmf.fw.iamapps.server.passwordSync;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

class PasswordSyncListener implements Runnable {
   private Class handler;
   private Thread thread;
   private JSONObject details;
   private String methodtocall;
   private PasswordSynchronizer synchronizer;
   private static Logger logger = Logger.getLogger("IDMFLogger");

   public PasswordSyncListener(JSONObject details, String methodtocall) throws Exception {
      this.details = details;
      this.methodtocall = methodtocall;
      this.handler = Class.forName((String)details.get("PROVIDER_CLASS"));
      this.synchronizer = (PasswordSynchronizer)this.handler.getConstructor(null).newInstance(null);
      this.thread = new Thread(this);
      this.thread.start();
   }

   public Object getStatus() {
      return this.synchronizer.getStatus();
   }

   public void doAction() {
      try {
         this.thread.join();
      } catch (InterruptedException var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }
   }

   public Object getDetails(String key) {
      try {
         return this.details.get(key);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var3);
         return null;
      }
   }

   @Override
   public void run() {
      try {
         Method action = this.handler.getMethod(this.methodtocall, JSONObject.class);
         action.invoke(this.synchronizer, this.details);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }
   }
}
