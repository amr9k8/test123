package com.manageengine.ads.fw.common.executors.handler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ExecutorServiceHandler {
   private static final Logger LOGGER = Logger.getLogger(ExecutorServiceHandler.class.getName());
   private static final List<ExecutorService> EXECUTOR_LIST = Collections.synchronizedList(new ArrayList<>());

   public static void registerExecutorForShutdown(ExecutorService service) {
      EXECUTOR_LIST.add(service);
   }

   public static void removeExecutor(ExecutorService service) {
      EXECUTOR_LIST.remove(service);
   }

   static {
      Runtime.getRuntime().addShutdownHook(new Thread() {
         @Override
         public void run() {
            ExecutorServiceHandler.LOGGER.log(Level.INFO, "Shutting down {0} executors.", ExecutorServiceHandler.EXECUTOR_LIST.size());

            for (ExecutorService executorService : ExecutorServiceHandler.EXECUTOR_LIST) {
               try {
                  executorService.shutdown();
               } catch (Exception var4) {
                  ExecutorServiceHandler.LOGGER.log(Level.SEVERE, "Exception occurred during executor service shutdown {0}", new Object[]{var4});
               }
            }
         }
      });
   }
}
