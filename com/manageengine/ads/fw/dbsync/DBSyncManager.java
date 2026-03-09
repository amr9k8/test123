package com.manageengine.ads.fw.dbsync;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.Synchronization;
import org.json.JSONObject;

public class DBSyncManager implements Synchronization {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   private JSONObject toBePublishedEvent = null;
   private String className;
   private String methodName;

   public DBSyncManager(String className, String methodName, JSONObject o) {
      this.toBePublishedEvent = o;
      this.className = className;
      this.methodName = methodName;
   }

   public void afterCompletion(int status) {
      try {
         if (status == 3 && this.toBePublishedEvent != null) {
            Class c = Class.forName(this.className);
            Object o = c.newInstance();
            Method m = c.getDeclaredMethod(this.methodName, this.toBePublishedEvent.getClass());
            m.setAccessible(true);
            m.invoke(o, this.toBePublishedEvent);
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public void beforeCompletion() {
   }
}
