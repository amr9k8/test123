package com.zoho.mickey.server;

import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public interface ServerInfoDump {
   Logger LOG = Logger.getLogger(ServerInfoDump.class.getName());

   default void repeatDump(String... information) {
      for (int i = 0; i < 3; i++) {
         this.dump(information);

         try {
            Thread.sleep(TimeUnit.SECONDS.toMillis(3L));
         } catch (InterruptedException var4) {
            LOG.log(Level.INFO, "Exception while thread sleep, {0}", var4.getMessage());
         }
      }
   }

   void dump(String... var1);
}
