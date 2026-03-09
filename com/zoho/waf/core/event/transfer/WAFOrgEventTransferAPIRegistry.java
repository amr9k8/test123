package com.zoho.waf.core.event.transfer;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFOrgEventTransferAPIRegistry {
   private static final Logger LOGGER = Logger.getLogger(WAFOrgEventTransferAPIRegistry.class.getName());
   private static Map<String, WAFOrgEventTransferAPI> wafOrgEventTransferAPIMap = new HashMap<>();

   public static void addOrgEventTransferAPI(WAFOrgEventTransferAPI wafOrgEventTransferAPI) {
      String name = wafOrgEventTransferAPI.getName();
      if (!wafOrgEventTransferAPIMap.containsKey(name)) {
         wafOrgEventTransferAPIMap.put(name, wafOrgEventTransferAPI);
      } else {
         LOGGER.log(Level.SEVERE, "Org event transfer api already exists : {0}", name);
      }
   }

   public static WAFOrgEventTransferAPI getOrgEventTransferAPI(String name) {
      return wafOrgEventTransferAPIMap.get(name);
   }

   static {
      addOrgEventTransferAPI(new JavaLogsTransferAPI());
   }
}
