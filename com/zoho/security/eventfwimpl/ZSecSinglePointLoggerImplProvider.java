package com.zoho.security.eventfwimpl;

import com.adventnet.iam.security.SecurityUtil;
import com.zoho.security.eventfw.CalleeInfo;
import com.zoho.security.eventfw.EventDataProcessor;
import com.zoho.security.eventfw.logImpl.ZohoLogsImplProvider;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class ZSecSinglePointLoggerImplProvider extends ZohoLogsImplProvider {
   public static final Logger LOGGER = Logger.getLogger(ZSecSinglePointLoggerImplProvider.class.getName());
   public static final String TRANSFER_API_NAME = "SinglePointLogger";

   public void doLog(Map<String, Object> eventObject, CalleeInfo calleeInfo) {
      SecurityUtil.getEventObjectList().add(eventObject);
   }

   private void doPush() {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      if (request != null) {
         List<Object> eventList = SecurityUtil.getEventObjectList();
         if (eventList.size() > 0) {
            for (Object eventObj : eventList) {
               if (eventObj instanceof Map) {
                  Map<String, Object> eo = (Map<String, Object>)eventObj;
                  super.doLog(eo, null);
               }
            }
         }
      }
   }

   public static void pushEvents() {
      ZSecSinglePointLoggerImplProvider singlePointLogger = (ZSecSinglePointLoggerImplProvider)EventDataProcessor.getParser()
         .getLogAPIImplProviderConfigMap()
         .get("SinglePointLogger");
      if (singlePointLogger != null) {
         singlePointLogger.doPush();
      }
   }
}
