package com.manageengine.ads.fw.logforward;

import com.manageengine.ads.fw.onpremise.logging.logforwarder.LogForwardInterface;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LogForwarderAPI implements Runnable {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static final ExecutorService THREADEXECUTOR = Executors.newFixedThreadPool(1);
   private static LogForwarderAPI instance = null;
   private LinkedBlockingQueue<MessageObject> messageQueue = new LinkedBlockingQueue<>();

   public static synchronized LogForwarderAPI getInstance() {
      if (instance == null) {
         instance = new LogForwarderAPI();
         THREADEXECUTOR.execute(instance);
      }

      return instance;
   }

   public static void ExecutorServiceShutdown() {
      THREADEXECUTOR.shutdown();
   }

   public void sendMessage(JSONObject msg, List profiles) {
      try {
         MessageObject obj = new MessageObject(msg, profiles);
         this.messageQueue.put(obj);
      } catch (InterruptedException var4) {
         logger.log(Level.INFO, "LogForwarderAPI.sendMessage", (Throwable)var4);
      }
   }

   public void sendMessage(JSONObject msg) {
      try {
         MessageObject obj = new MessageObject(msg, LogForwardHandler.getInstance().getDefaultProfiles());
         this.messageQueue.put(obj);
      } catch (InterruptedException var3) {
         logger.log(Level.INFO, "LogForwarderAPI.sendMessage", (Throwable)var3);
      }
   }

   public void sendMessage(JSONObject msg, Long time) {
      try {
         MessageObject obj = new MessageObject(msg, LogForwardHandler.getInstance().getDefaultProfiles(), time);
         this.messageQueue.put(obj);
      } catch (InterruptedException var4) {
         logger.log(Level.INFO, "LogForwarderAPI.sendMessage", (Throwable)var4);
      }
   }

   @Override
   public void run() {
      MessageObject obj = null;

      while (true) {
         while (this.messageQueue.isEmpty()) {
            try {
               Thread.sleep(300L);
            } catch (InterruptedException var7) {
               logger.log(Level.INFO, "LogForwarderAPI.run", (Throwable)var7);
            }
         }

         try {
            obj = this.messageQueue.take();

            for (String profile : obj.getProfiles()) {
               HashMap config = LogForwardHandler.getInstance().getLogForwarderConfig(profile);
               config.put("TIMEZONE", LogForwardHandler.getInstance().getTimeZone());
               if (config != null && Boolean.parseBoolean((String)config.get("IS_ENABLED"))) {
                  LogForwardInterface logForwardInterface = LogForwardHandler.getInstance().getLogForwarderInstance(config);
                  if (obj.getTime() == null) {
                     logForwardInterface.sendMessage(obj.getMessage(), config);
                  } else {
                     logForwardInterface.sendMessage(obj.getMessage(), config, obj.getTime());
                  }
               }
            }
         } catch (Exception var8) {
            logger.log(Level.INFO, "LogForwarderAPI.run", (Throwable)var8);
         }
      }
   }
}
