package com.adventnet.mfw.service;

import com.adventnet.persistence.DataObject;
import java.util.HashMap;
import java.util.logging.Logger;

public class ServiceUtil {
   private static final Logger OUT = Logger.getLogger(ServiceUtil.class.getName());

   public static Service lookup(String serviceName) throws Exception {
      HashMap map = ServiceStarter.serviceMap;
      return (Service)map.get(serviceName);
   }

   public static void addServices(DataObject serviceDO) throws Exception {
      ServiceStarter.addServices(serviceDO);
   }
}
