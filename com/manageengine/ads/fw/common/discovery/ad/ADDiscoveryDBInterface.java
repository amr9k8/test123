package com.manageengine.ads.fw.common.discovery.ad;

import java.util.ArrayList;
import java.util.Properties;

public interface ADDiscoveryDBInterface {
   void addDetails(Properties var1) throws Exception;

   void deleteDetails(Properties var1) throws Exception;

   Properties getDetails(String var1) throws Exception;

   ArrayList getModuleValuesList(String var1) throws Exception;

   Properties getModuleValuesProp(String var1) throws Exception;
}
