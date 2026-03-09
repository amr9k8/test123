package com.manageengine.ads.fw.discovery.ad.exchange;

import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LCSServerNativeImpl implements ADDiscoveryNativeInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void getDetails(Properties domainDetails, ADDiscoveryDBInterface domainDB, boolean deleteAndUpdate) throws Exception {
      if (deleteAndUpdate) {
         domainDB.deleteDetails(domainDetails);
      }

      ArrayList lcsServerList = new ArrayList();
      Long forestId = (Long)domainDetails.get("FOREST_ID");
      ArrayList lcsPoolAttributes = new ArrayList();
      lcsPoolAttributes.add("name");
      lcsPoolAttributes.add("distinguishedName");
      lcsPoolAttributes.add("msRTCSIP-PoolVersion");
      lcsPoolAttributes.add("dNSHostName");
      logger.log(Level.FINE, "Getting LCS pools...");
      String systemDNRoot = "CN=System," + domainDetails.getProperty("ROOT_DOMAIN_NAMING_CONTEXT");
      String systemDNChild = "CN=System," + domainDetails.getProperty("DEFAULT_NAMING_CONTEXT");
      String[] systemDN = new String[]{systemDNRoot, systemDNChild, domainDetails.getProperty("CONFIGURATION_NAMING_CONTEXT")};

      for (int n = 0; n < systemDN.length; n++) {
         ArrayList poolList = ADSNativeHandler.getObjectsWithOutListener(domainDetails, systemDN[n], lcsPoolAttributes, "(objectCategory=msRTCSIP-Pool)");
         logger.log(Level.FINE, "Pools in :" + systemDN[n] + " PoolList=" + poolList);

         for (int i = 0; i < poolList.size(); i++) {
            Properties p = (Properties)poolList.get(i);
            String poolName = StrUtil.getString(p, "name");
            String poolDN = StrUtil.getString(p, "distinguishedName");
            String poolVersion = StrUtil.getString(p, "msRTCSIP-PoolVersion");
            String dNSHostName = StrUtil.getString(p, "dNSHostName");
            ArrayList lcServiceAttributes = new ArrayList();
            lcServiceAttributes.add("name");
            lcServiceAttributes.add("distinguishedName");
            ArrayList lcServiceList = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, poolDN, lcServiceAttributes, "(objectCategory=msRTCSIP-PoolService)"
            );

            for (int k = 0; k < lcServiceList.size(); k++) {
               Properties p1 = (Properties)lcServiceList.get(k);
               String lcServiceName = StrUtil.getString(p1, "name");
               String lcServiceDN = StrUtil.getString(p1, "distinguishedName");
               Properties prop = new Properties();
               prop.put("FOREST_ID", forestId);
               prop.put("SERVER_NAME", poolName);
               prop.put("SERVER_DISTINGUISHED_NAME", lcServiceDN);
               prop.put("POOL_VERSION", poolVersion);
               prop.put("DNS_HOST_NAME", dNSHostName);
               lcsServerList.add(prop);
            }
         }
      }

      if (!lcsServerList.isEmpty()) {
         Properties prop1 = new Properties();
         prop1.put("LCS_SERVERS", lcsServerList);
         domainDB.addDetails(prop1);
      }
   }
}
