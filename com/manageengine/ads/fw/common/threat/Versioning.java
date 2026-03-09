package com.manageengine.ads.fw.common.threat;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.threat.util.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class Versioning {
   private static final Logger LOGGER = Logger.getLogger(Versioning.class.getName());
   public static Long providerId = -1L;
   public static Long ipFullVersion = -1L;
   public static Long urlFullVersion = -1L;
   public static String commonSpaceRedisSuffix = "";
   private static Supplier<Persistence> persistenceSupplier;

   public static void init(Supplier<Persistence> persistenceSupplier) {
      init(persistenceSupplier, "");
   }

   public static void init(Supplier<Persistence> persistenceSupplier, String commonSpaceRedisSuffix) {
      Versioning.commonSpaceRedisSuffix = commonSpaceRedisSuffix;
      Versioning.persistenceSupplier = persistenceSupplier;
   }

   private static void fetchDataFromDB() {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSThreatAnalyticsServers"));
         selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsServers", "ANALYTICS_SERVER_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsServers", "ANALYTICS_SERVER_PROVIDER_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_TYPE"));
         selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_CURRENT_FULL_VERSION"));
         selectQuery.addJoin(
            new Join("ADSThreatAnalyticsServers", "ADSThreatAnalyticsFeeds", new String[]{"ANALYTICS_SERVER_ID"}, new String[]{"ANALYTICS_SERVER_ID"}, 1)
         );
         selectQuery.setRange(new Range(0, Configuration.ThreatFeedType.values().length - 1));
         DataObject dataObject = persistenceSupplier.get().get(selectQuery);
         if (dataObject.isEmpty()) {
            throw new Exception("Database is empty");
         }

         Row analyticsServersRow = dataObject.getFirstRow("ADSThreatAnalyticsServers");
         providerId = (Long)analyticsServersRow.get("ANALYTICS_SERVER_PROVIDER_ID");
         Row analyticsFeedsRow = dataObject.getRow(
            "ADSThreatAnalyticsFeeds",
            new Criteria(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_TYPE"), Configuration.ThreatFeedType.IP.name(), 0)
         );
         ipFullVersion = (Long)analyticsFeedsRow.get("ANALYTICS_FEED_CURRENT_FULL_VERSION");
         analyticsFeedsRow = dataObject.getRow(
            "ADSThreatAnalyticsFeeds",
            new Criteria(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_TYPE"), Configuration.ThreatFeedType.URL.name(), 0)
         );
         urlFullVersion = (Long)analyticsFeedsRow.get("ANALYTICS_FEED_CURRENT_FULL_VERSION");
         loadVersionDataToCache(providerId, ipFullVersion, urlFullVersion);
         LOGGER.log(
            Level.INFO,
            "providerId : {0}, ipFullVersion : {1}, urlFullVersion : {2}",
            new String[]{String.valueOf(providerId), String.valueOf(ipFullVersion), String.valueOf(urlFullVersion)}
         );
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Failed to load data from DB");
         providerId = 1L;
         ipFullVersion = -1L;
         urlFullVersion = -1L;
      }
   }

   public static void loadVersionDataToCache(Long providerId, Long ipFullVersion, Long urlFullVersion) {
      Versioning.providerId = providerId;
      Versioning.ipFullVersion = ipFullVersion;
      Versioning.urlFullVersion = urlFullVersion;

      try {
         JSONObject versionData = new JSONObject();
         versionData.put(Configuration.ThreatFeedType.IP.name(), ipFullVersion);
         versionData.put(Configuration.ThreatFeedType.URL.name(), urlFullVersion);
         LOGGER.log(
            Level.INFO, "Loading: {0} to VERSION_CACHE_KEY: ATA_{1}_VERSION_DATA", new String[]{String.valueOf(versionData), String.valueOf(providerId)}
         );
         CacheHandler.put("ATA_" + providerId + "_VERSION_DATA" + commonSpaceRedisSuffix, versionData.toString(), 5000L, false, false, true);
      } catch (JSONException var4) {
      }
   }

   public static Long getVersionFromCache(Configuration.ThreatFeedType feedType) {
      Long version = feedType == Configuration.ThreatFeedType.IP ? ipFullVersion : urlFullVersion;
      String versionDataString = (String)CacheHandler.get("ATA_" + providerId + "_VERSION_DATA" + commonSpaceRedisSuffix, false, false, true);
      if (versionDataString == null) {
         fetchDataFromDB();
         version = feedType == Configuration.ThreatFeedType.IP ? ipFullVersion : urlFullVersion;
      } else {
         try {
            JSONObject jsonObject = new JSONObject(versionDataString);
            if (jsonObject.has(feedType.name())) {
               version = jsonObject.getLong(feedType.name());
               if (feedType == Configuration.ThreatFeedType.IP) {
                  ipFullVersion = version;
               } else {
                  urlFullVersion = version;
               }
            }
         } catch (JSONException var4) {
         }
      }

      return version;
   }

   @Deprecated
   static String getCreatorTaxiiTreeName(Long serverId, String treeSetName) {
      return "THREAT_" + serverId + "___" + treeSetName;
   }

   public static String getCreatorTaxiiTreeName(Long serverId, Configuration.MapDBMapName treeSetName) {
      return "THREAT_" + serverId + "___" + treeSetName.toString();
   }

   public static String getThreatAnalyticsTreeName(Long firstFullVersion, Configuration.MapDBMapName treeName) {
      if (providerId == -1L || ipFullVersion == -1L || urlFullVersion == -1L) {
         fetchDataFromDB();
      }

      return "THREAT_TA_" + providerId + "_" + firstFullVersion + "___" + treeName.toString();
   }

   public static String getCreatorTaxiiTreeName(Long serverId, long version, Configuration.MapDBMapName treeSetName) {
      return "THREAT_" + serverId + "_" + version + "___" + treeSetName.toString();
   }
}
