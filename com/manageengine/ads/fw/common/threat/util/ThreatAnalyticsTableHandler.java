package com.manageengine.ads.fw.common.threat.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.threat.Configuration;
import com.manageengine.ads.fw.common.threat.Versioning;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;

public class ThreatAnalyticsTableHandler {
   private static final Logger LOGGER = Logger.getLogger(ThreatAnalyticsTableHandler.class.getName());
   private boolean isReadOnly;
   private Row serverRow;
   private Row ipFeedRow;
   private Row urlFeedRow;
   private DataObject dataObject;
   private final Persistence persistence;

   public ThreatAnalyticsTableHandler(Persistence persistence) {
      this(persistence, false);
   }

   public ThreatAnalyticsTableHandler(Persistence persistence, boolean isReadOnly) {
      this.persistence = persistence;
      this.isReadOnly = isReadOnly;
   }

   public void init() throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSThreatAnalyticsServers"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsServers", "ANALYTICS_SERVER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsServers", "ANALYTICS_SERVER_PROVIDER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsServers", "ANALYTICS_SERVER_STATUS"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_TYPE"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_VERSION"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_CURRENT_FULL_VERSION"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_LOADED_PART_FILES"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_FILE_META"));
      selectQuery.addJoin(
         new Join("ADSThreatAnalyticsServers", "ADSThreatAnalyticsFeeds", new String[]{"ANALYTICS_SERVER_ID"}, new String[]{"ANALYTICS_SERVER_ID"}, 1)
      );
      selectQuery.setRange(new Range(0, Configuration.ThreatFeedType.values().length - 1));
      this.dataObject = this.persistence.get(selectQuery);
      if (!this.dataObject.isEmpty()) {
         this.serverRow = this.dataObject.getFirstRow("ADSThreatAnalyticsServers");
         this.ipFeedRow = this.dataObject
            .getRow(
               "ADSThreatAnalyticsFeeds",
               new Criteria(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_TYPE"), Configuration.ThreatFeedType.IP.name(), 0)
            );
         this.urlFeedRow = this.dataObject
            .getRow(
               "ADSThreatAnalyticsFeeds",
               new Criteria(Column.getColumn("ADSThreatAnalyticsFeeds", "ANALYTICS_FEED_TYPE"), Configuration.ThreatFeedType.URL.name(), 0)
            );
         LOGGER.log(
            Level.FINE,
            "Server provider ID: {0}, IP currentFullVersion: {1}, URL currentFullVersion: {2}",
            new String[]{
               String.valueOf(this.getServerProviderId()),
               String.valueOf(this.getFeedCurrentFullVersion(Configuration.ThreatFeedType.IP)),
               String.valueOf(this.getFeedCurrentFullVersion(Configuration.ThreatFeedType.URL))
            }
         );
         if (!this.isReadOnly) {
            this.serverRow.set("ANALYTICS_SERVER_STATUS", Configuration.ThreatServerStatus.POLLING.ordinal());
            this.dataObject.updateRow(this.serverRow);
            this.persistence.update(this.dataObject);
         }
      } else {
         throw new Exception("Database is empty");
      }
   }

   public Long getFeedVersion(Configuration.ThreatFeedType feedType) {
      Row row = feedType == Configuration.ThreatFeedType.IP ? this.ipFeedRow : this.urlFeedRow;
      return (Long)row.get("ANALYTICS_FEED_VERSION");
   }

   public int getFeedLoadedPartFiles(Configuration.ThreatFeedType feedType) {
      Row row = feedType == Configuration.ThreatFeedType.IP ? this.ipFeedRow : this.urlFeedRow;
      return (Integer)row.get("ANALYTICS_FEED_LOADED_PART_FILES");
   }

   public void updateLoadedPartFiles(Configuration.ThreatFeedType feedType, int partNumber) throws Exception {
      if (!this.isReadOnly) {
         Row feedRow = feedType == Configuration.ThreatFeedType.IP ? this.ipFeedRow : this.urlFeedRow;
         feedRow.set("ANALYTICS_FEED_LOADED_PART_FILES", partNumber);
         this.dataObject.updateRow(feedRow);
      }
   }

   public JSONArray getFileMetaData(Configuration.ThreatFeedType feedType) {
      Row row = feedType == Configuration.ThreatFeedType.IP ? this.ipFeedRow : this.urlFeedRow;
      String fileMetaData = (String)row.get("ANALYTICS_FEED_FILE_META");
      return fileMetaData != null ? new JSONArray(fileMetaData) : null;
   }

   public void updateFileMetaData(Configuration.ThreatFeedType feedType, JSONArray fileMetaData) throws DataAccessException {
      if (!this.isReadOnly) {
         Row feedRow = feedType == Configuration.ThreatFeedType.IP ? this.ipFeedRow : this.urlFeedRow;
         feedRow.set("ANALYTICS_FEED_FILE_META", fileMetaData != null ? fileMetaData.toString() : null);
         this.dataObject.updateRow(feedRow);
      }
   }

   public Long getFeedCurrentFullVersion(Configuration.ThreatFeedType feedType) {
      Row row = feedType == Configuration.ThreatFeedType.IP ? this.ipFeedRow : this.urlFeedRow;
      return (Long)row.get("ANALYTICS_FEED_CURRENT_FULL_VERSION");
   }

   public Long getServerProviderId() {
      return (Long)this.serverRow.get("ANALYTICS_SERVER_PROVIDER_ID");
   }

   public void updateMeta(Configuration.ThreatFeedType feedType, Long version, Long providerId, boolean isMajorUpdate) throws DataAccessException {
      if (!this.isReadOnly) {
         LOGGER.log(
            Level.INFO,
            "FEED_TYPE: {0}, version: {1}, providerId: {2}, isMajorUpdate: {3}",
            new String[]{feedType.name(), String.valueOf(version), String.valueOf(providerId), String.valueOf(isMajorUpdate)}
         );
         Row feedRow = feedType == Configuration.ThreatFeedType.IP ? this.ipFeedRow : this.urlFeedRow;
         feedRow.set("ANALYTICS_FEED_VERSION", version);
         if (isMajorUpdate) {
            feedRow.set("ANALYTICS_FEED_CURRENT_FULL_VERSION", version);
         }

         this.dataObject.updateRow(feedRow);
         this.serverRow.set("ANALYTICS_SERVER_STATUS", Configuration.ThreatServerStatus.IDLE.ordinal());
         if (isMajorUpdate && providerId != 0L) {
            this.serverRow.set("ANALYTICS_SERVER_PROVIDER_ID", providerId);
         }

         this.dataObject.updateRow(this.serverRow);
      }
   }

   public void updateMeta(Configuration.ThreatFeedType feedType, Configuration.ThreatServerStatus status, boolean activityStatus) throws Exception {
      if (!this.isReadOnly) {
         this.serverRow.set("ANALYTICS_SERVER_STATUS", status.ordinal());
         this.dataObject.updateRow(this.serverRow);
      }
   }

   public void updateMetaFinal() throws Exception {
      if (!this.isReadOnly) {
         if (this.serverRow.get("ANALYTICS_SERVER_STATUS").equals(Configuration.ThreatServerStatus.POLLING.ordinal())) {
            this.serverRow.set("ANALYTICS_SERVER_STATUS", Configuration.ThreatServerStatus.IDLE.ordinal());
            this.dataObject.updateRow(this.serverRow);
         }
      }
   }

   public void flush(Persistence persistence) throws DataAccessException {
      if (!this.isReadOnly) {
         Long ipVersion = this.getFeedCurrentFullVersion(Configuration.ThreatFeedType.IP);
         Long urlVersion = this.getFeedCurrentFullVersion(Configuration.ThreatFeedType.URL);
         LOGGER.log(Level.INFO, "IP version: {0}, URL version: {1}", new String[]{String.valueOf(ipVersion), String.valueOf(urlVersion)});
         Versioning.loadVersionDataToCache(this.getServerProviderId(), ipVersion, urlVersion);
         persistence.update(this.dataObject);
      }
   }
}
