package com.zoho.waf.internal.util;

import com.zoho.logs.manager.agent.AgentConf;
import java.util.logging.Handler;
import java.util.logging.Logger;

public class ZohoLogsUtil {
   private static String logServiceName;
   private static boolean isZohoLogsUsed = false;

   public static String getLogServiceName() {
      if (logServiceName == null && isZohoLogsUsed) {
         logServiceName = AgentConf.globalConf.getServiceName();
      }

      return logServiceName;
   }

   public static boolean isZohoLogsUsed() {
      return isZohoLogsUsed;
   }

   static {
      Handler[] handlers = Logger.getLogger("").getHandlers();

      for (Handler handler : handlers) {
         if ("com.zoho.logs.logclient.logger.ApplicationLogHandler".equals(handler.getClass().getName())) {
            isZohoLogsUsed = true;
            break;
         }
      }
   }
}
