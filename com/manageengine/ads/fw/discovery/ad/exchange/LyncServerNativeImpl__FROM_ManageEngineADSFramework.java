package com.manageengine.ads.fw.discovery.ad.exchange;

import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.discovery.ad.ADDiscoveryHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LyncServerNativeImpl implements ADDiscoveryNativeInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void getDetails(Properties domainDetails, ADDiscoveryDBInterface domainDB, boolean deleteAndUpdate) throws Exception {
      if (deleteAndUpdate) {
         domainDB.deleteDetails(domainDetails);
      }

      ArrayList lyncPolicyDetails = (ArrayList)domainDetails.get("LYNC_POLICY_INFO_LIST");
      Long forestID = (Long)domainDetails.get("FOREST_ID");
      Properties resultProp = new Properties();
      resultProp.put("FOREST_ID", forestID);
      ArrayList dnsList = (ArrayList)domainDetails.get("LCS_DNS_NAMES_LIST");
      String serverName = "";
      String connectionUri = "";
      boolean isCrossForest = this.isCrossForest(domainDetails.getProperty("ROOT_DOMAIN_NAMING_CONTEXT"));
      int connectedServerIndex = 0;
      int serverIndex = 0;

      while (serverIndex < dnsList.size()) {
         String dnsName = (String)dnsList.get(serverIndex);
         int index = dnsName.indexOf(".");
         serverName = dnsName.substring(0, index);
         connectionUri = new String("https://" + dnsName + "/ocspowershell/");
         ArrayList poolNames = ADSNativeHandler.updatePoolsName(domainDetails, serverName, connectionUri, isCrossForest);
         if (!poolNames.isEmpty()) {
            Properties prop = (Properties)poolNames.get(0);
            String IsSuccess = prop.getProperty("IsSuccess");
            if (!IsSuccess.equals("true")) {
               serverIndex++;
               continue;
            }
         }

         logger.log(Level.FINE, "poolNames --- " + poolNames);
         if (!poolNames.isEmpty()) {
            resultProp.put("POOL_NAMES", poolNames);
         }

         connectedServerIndex = serverIndex;
         break;
      }

      serverIndex = connectedServerIndex;

      while (serverIndex < dnsList.size()) {
         String dnsNamex = (String)dnsList.get(serverIndex);
         int indexx = dnsNamex.indexOf(".");
         serverName = dnsNamex.substring(0, indexx);
         connectionUri = new String("https://" + dnsNamex + "/ocspowershell/");
         ArrayList policyList = ADSNativeHandler.updatePolicyName(lyncPolicyDetails, domainDetails, serverName, connectionUri, isCrossForest);
         if (!policyList.isEmpty()) {
            Properties prop = (Properties)policyList.get(0);
            String IsSuccess = prop.getProperty("IsSuccess");
            if (!IsSuccess.equals("true")) {
               serverIndex++;
               continue;
            }
         }

         logger.log(Level.FINE, "policyList --- " + policyList);
         if (!policyList.isEmpty()) {
            resultProp.put("POLICY_LIST", policyList);
         }
         break;
      }

      domainDB.addDetails(resultProp);
   }

   public boolean isCrossForest(String rootDomainNamingContext) {
      Boolean isCrossForest = true;

      try {
         logger.log(Level.FINE, "Getting LocalRootDomainNamingContext");
         String localRootDn = ADDiscoveryHandler.getLocalRootDomainNamingContext();
         if (localRootDn != null && rootDomainNamingContext.equalsIgnoreCase(localRootDn)) {
            isCrossForest = false;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return isCrossForest;
   }
}
