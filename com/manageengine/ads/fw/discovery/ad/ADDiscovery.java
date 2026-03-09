package com.manageengine.ads.fw.discovery.ad;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.ADSCallBack;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADDiscovery {
   public static Logger logger = Logger.getLogger("ADSLogger");
   private static ArrayList<Properties> domains = null;
   private static ExecutorService pool = null;

   public static ArrayList<Properties> getAllDiscoveredDomains() {
      return domains;
   }

   public static synchronized void startDomainDiscovery(ADSCallBack callBack) {
      startDomainDiscovery();
      if (callBack != null) {
         callBack.callBackMethod();
      }
   }

   public static synchronized void startDomainDiscovery() {
      long waitTime = 0L;
      domains = new ArrayList<>();
      pool = Executors.newCachedThreadPool();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSDomainDiscovery", "IS_ENABLED"), true, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSDomainDiscovery", c);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSDomainDiscovery");
            String scope = (String)row.get("SEARCH_SCOPE");
            logger.log(Level.INFO, "ADDiscovery startDomainDiscovery got invoked, SearchScope set to " + scope);
            ADDiscovery.SearchScope searchScope = ADDiscovery.SearchScope.ALL;

            try {
               searchScope = ADDiscovery.SearchScope.valueOf(scope);
            } catch (Exception var8) {
               logger.log(Level.INFO, "Wrong scope configured in DB use [ALL/LOCAL/FOREST] Exception: " + var8.getMessage());
            }

            switch (searchScope) {
               case LOCAL:
                  waitTime = 60000L;
                  ADSNativeHandler.GetLocalDomain();
                  break;
               case FOREST:
                  waitTime = 120000L;
                  ADSNativeHandler.GetAllForestWideDomains();
                  break;
               default:
                  waitTime = 180000L;
                  ADSNativeHandler.GetAllValidDomains();
            }

            pool.shutdown();
            pool.awaitTermination(waitTime, TimeUnit.MILLISECONDS);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void addDomain(Properties domainDetails) {
      logger.log(Level.INFO, "addDomain method invoked properly ");
      if (domains == null) {
         domains = new ArrayList<>();
      }

      try {
         if (domainDetails.get("IS_AUTHENTICATION_REQUIRED") == null) {
            domainDetails.put("IS_AUTHENTICATION_REQUIRED", "false");
            domainDetails.put("USER_DISTINGUISHED_NAME", "");
            domainDetails.put("PASSWORD", "");
         }

         logger.log(Level.INFO, "Domain Details : " + domainDetails);
         domains.add(domainDetails);
         if (pool == null) {
            new Thread(new Discovery(domainDetails)).start();
         } else {
            pool.execute(new Discovery(domainDetails));
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static enum SearchScope {
      LOCAL,
      FOREST,
      ALL;
   }
}
