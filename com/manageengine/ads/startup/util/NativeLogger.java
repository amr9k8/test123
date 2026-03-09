package com.manageengine.ads.startup.util;

import java.util.logging.Level;
import java.util.logging.Logger;

public class NativeLogger {
   private static Logger nativeLogger = Logger.getLogger("ADSLogger");

   public static void log(int level, String message) {
      Level l = null;
      if (level == 1) {
         l = Level.INFO;
      } else if (level == 2) {
         l = Level.WARNING;
      } else if (level == 3) {
         l = Level.FINE;
      }

      nativeLogger.log(l, message);
   }
}
