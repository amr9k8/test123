package com.manageengine.ads.fw.adsync;

import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.manageengine.ads.fw.onpremise.adsync.OnPremADSyncHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Logger;

public class ADSyncHandler {
   private static Logger logger = Logger.getLogger(ADSyncHandler.class.getName());
   public static Object obj = new Object();

   public static void synchronizeData(Properties prop) {
      synchronizeData(prop, null, false);
   }

   public static void synchronizeData(Properties prop, String[] objectClass) {
      synchronizeData(prop, objectClass, false, false, null);
   }

   public static void synchronizeData(Properties prop, String[] objectClass, boolean isForcefully) {
      synchronizeData(prop, objectClass, isForcefully, false, null);
   }

   public static void synchronizeData(Properties prop, ADSyncInterface adsync) {
      synchronizeData(prop, null, false, false, adsync);
   }

   public static void synchronizeData(Properties prop, String[] objectClass, boolean isForcefully, boolean isFullSync) {
      synchronizeData(prop, objectClass, isForcefully, isFullSync, null);
   }

   public static void synchronizeData(Properties prop, String[] objectClass, boolean isForcefully, boolean isFullSync, ADSyncInterface adsync) {
      synchronizeData(prop, objectClass, isForcefully, isFullSync, adsync, 0, null);
   }

   public static void synchronizeData(Properties prop, String[] objectClass, boolean isForcefully, boolean isFullSync, ADSyncInterface adsync, int dataSyncId) {
      synchronizeData(prop, objectClass, isForcefully, isFullSync, adsync, dataSyncId, null);
   }

   public static void synchronizeData(
      Properties prop,
      String[] objectClass,
      boolean isForcefully,
      boolean isFullSync,
      ADSyncInterface adsync,
      int dataSyncId,
      HashMap<String, Properties> objectTypesDomainDetail
   ) {
      synchronizeData(prop, objectClass, isForcefully, isFullSync, true, adsync, dataSyncId, objectTypesDomainDetail);
   }

   public static void synchronizeData(
      Properties prop,
      String[] objectClass,
      boolean isForcefully,
      boolean isFullSync,
      boolean areObjectsDomainSpecific,
      ADSyncInterface adsync,
      int dataSyncId,
      HashMap<String, Properties> objectTypesDomainDetail
   ) {
      com.manageengine.ads.fw.common.adsync.ADSyncHandler adSyncHandler = new OnPremADSyncHandler(
         prop, objectClass, isForcefully, isFullSync, areObjectsDomainSpecific, adsync, dataSyncId, objectTypesDomainDetail
      );
      adSyncHandler.synchronizeData();
   }

   public static String formCustomSearchString(String searchString, Long objectId) throws Exception {
      return com.manageengine.ads.fw.common.adsync.ADSyncHandler.formCustomSearchString(searchString, objectId);
   }

   public static boolean isOneOClock(Long currentTime) {
      return com.manageengine.ads.fw.common.adsync.ADSyncHandler.isOneOClock(currentTime);
   }

   public static boolean isOneOClockSkipped(Long lastTime, Long interval, Long currentTime) {
      return com.manageengine.ads.fw.common.adsync.ADSyncHandler.isOneOClockSkipped(lastTime, interval, currentTime);
   }

   public static Long getTimeIntervalInMillis(Long interval, String unit) {
      return com.manageengine.ads.fw.common.adsync.ADSyncHandler.getTimeIntervalInMillis(interval, unit);
   }

   public static Hashtable getADSyncResults(Long adSyncId, String objectType, String baseDN) throws Exception {
      return com.manageengine.ads.fw.common.adsync.ADSyncHandler.getADSyncResults(adSyncId, objectType, baseDN);
   }

   public static void deleteDomainData(String domainName) {
      com.manageengine.ads.fw.common.adsync.ADSyncHandler.deleteDomainData(domainName);
   }

   public static void checkCookieSupportable() {
      String osName = System.getProperty("os.name");
      String osVersion = System.getProperty("os.version");
      String osServicePack = System.getProperty("sun.os.patch.level");
      if (osName.equalsIgnoreCase("Windows XP") && osVersion.equalsIgnoreCase("5.1") && osServicePack.equalsIgnoreCase("Service Pack 3")) {
         try {
            UpdateQuery updateQuery = new UpdateQueryImpl("ADSADSyncSettings");
            updateQuery.setUpdateColumn("SYNC_RETRIEVAL_METHOD", "USN");
            CommonUtil.getPersistence(new boolean[0]).update(updateQuery);
         } catch (Exception var4) {
            var4.printStackTrace();
         }
      }
   }

   public static boolean isForestFuntionLevel2000(Properties prop) {
      return com.manageengine.ads.fw.common.adsync.ADSyncHandler.isForestFuntionLevel2000(prop);
   }

   static {
      try {
         checkCookieSupportable();
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
