package com.manageengine.ads.fw.onpremise.wrapper;

import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.tanukisoftware.wrapper.WrapperManager;

public class WrapperHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static final String WRAPPER_PREPROCESSOR_CLASS = "WRAPPER_PREPROCESSOR_CLASS";

   private static WrapperPreProcessor getWrapperPreprocessor() {
      try {
         String preProcessorClass = CommonUtil.getProductParamValue("WRAPPER_PREPROCESSOR_CLASS");
         return (WrapperPreProcessor)(preProcessorClass == null
            ? new DefaultWrapperPreProcessor()
            : (WrapperPreProcessor)Class.forName(preProcessorClass).newInstance());
      } catch (Exception var1) {
         out.log(Level.INFO, "Exception in WrapperHandler.getWrapperPreprocessor():" + var1.getMessage());
         return new DefaultWrapperPreProcessor();
      }
   }

   public static void restartAndReturn() {
      out.log(Level.INFO, "Inside WrapperHandler.restartAndReturn");
      WrapperPreProcessor preProcessor = getWrapperPreprocessor();
      if (preProcessor.canRestart()) {
         preProcessor.preRestart();
         out.log(Level.INFO, "Restarting Server");
         WrapperManager.restartAndReturn();
      }
   }

   public static void skipNotificationAndRestart() {
      System.setProperty("skipSingleShutdown", "true");
      System.setProperty("skipDownTimeAlarm", "true");
      CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "SKIP_SERVER_UP_ALARM", "true");
      restartAndReturn();
   }

   public static void restart() {
      out.log(Level.INFO, "Inside WrapperHandler.restart");
      WrapperPreProcessor preProcessor = getWrapperPreprocessor();
      if (preProcessor.canRestart()) {
         preProcessor.preRestart();
         out.log(Level.INFO, "Restarting Server");
         WrapperManager.restart();
      }
   }

   public static void stop() {
      out.log(Level.INFO, "Inside WrapperHandler.stop");
      WrapperPreProcessor preProcessor = getWrapperPreprocessor();
      if (preProcessor.canStop()) {
         preProcessor.preStop();
         out.log(Level.INFO, "Stopping Server");
         WrapperManager.stop(1);
      }
   }
}
