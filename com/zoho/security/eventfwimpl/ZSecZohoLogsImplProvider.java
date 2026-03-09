package com.zoho.security.eventfwimpl;

import com.zoho.security.eventfw.CalleeInfo;
import com.zoho.security.eventfw.logImpl.ZohoLogsImplProvider;
import java.util.Map;

public class ZSecZohoLogsImplProvider extends ZohoLogsImplProvider {
   private static boolean isAppSenseEnabled = false;

   public void doLog(Map<String, Object> eventObject, CalleeInfo calleeInfo) {
      if (isAppSenseEnabled) {
         super.doLog(eventObject, calleeInfo);
      }
   }

   public static void setAppSenseEnabledStatus(boolean appSenseEnabled) {
      isAppSenseEnabled = appSenseEnabled;
   }
}
