package com.adventnet.persistence.cache;

import com.adventnet.cp.MultiDSUtil;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.MetaDataChangeEvent;
import com.adventnet.db.persistence.metadata.MetaDataChangeListener;
import com.adventnet.db.persistence.metadata.MetaDataPreChangeEvent;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.zoho.conf.Configuration;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.util.Date;
import java.util.Iterator;
import java.util.Properties;
import java.util.Timer;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CacheService implements Service {
   private static Logger logger = Logger.getLogger(CacheService.class.getName());
   private boolean listen = true;
   private String dataModelTopicName = "DataModelTopic";
   private CacheRepository cacheRepository;
   private String cacheRepositoryClassName = "com.adventnet.persistence.cache.CacheRepositoryImpl";
   private Timer statsMonitor = null;
   private long statsMonitorPeriod = -1L;
   private static Logger statsLogger = Logger.getLogger("mickey.cache.monitor");

   public void create(DataObject dobj) throws Exception {
      logger.log(Level.FINER, "createService called");
      this.cacheRepositoryClassName = PersistenceInitializer.getConfigurationValue("CacheRepository");
      if (this.cacheRepositoryClassName == null) {
         this.cacheRepositoryClassName = "com.adventnet.persistence.cache.CacheRepositoryImpl";
      }

      logger.info("CacheRepository " + this.cacheRepositoryClassName);
      this.cacheRepository = (CacheRepository)this.createNewInstance(this.cacheRepositoryClassName);
      Properties properties = new Properties();
      Iterator<Row> propRows = dobj.getRows("ServiceProperties");

      while (propRows.hasNext()) {
         Row propRow = propRows.next();
         properties.put((String)propRow.get(3), (String)propRow.get(4));
      }

      boolean useSoftReference = Boolean.parseBoolean(properties.getProperty("SoftRef", "true"));
      int maxSize = Integer.parseInt(properties.getProperty("MaxSize", "-1"));
      this.cacheRepository.initialize(maxSize, useSoftReference);
      this.cacheRepository.setCloningStatus(false);
      this.cacheRepository.setCachingStatus(true);
      CacheManager.setCacheRepository(this.cacheRepository);
      this.statsMonitorPeriod = Long.parseLong(properties.getProperty("MonitorPeriod", "-1"));
      this.startStatsMonitor();
   }

   public void start() throws Exception {
      logger.log(Level.FINER, "startService called");
      Messenger.subscribe(this.dataModelTopicName, new CacheService.DataModelNotificationListener(), true, null);
      Messenger.subscribe("startupNotification", new CacheService.MultiWriteListener(), true, null);
      DataAccess.registerForMetaDataChanges(new CacheService.MetaDataListener());
      this.listen = true;
      logger.log(Level.INFO, "Listening for Deployment and DataModel notifications");
   }

   public void stop() throws Exception {
      logger.log(Level.FINER, "stopService called");
      this.listen = false;
   }

   public boolean isListeningForDataModelNotification() {
      return this.listen;
   }

   public void setListenForDataModelNotification(boolean listenFlag) {
      this.listen = listenFlag;
   }

   public String getDataModelTopicName() {
      return this.dataModelTopicName;
   }

   public void setDataModelTopicName(String dataModelTopicNameArg) {
      this.dataModelTopicName = dataModelTopicNameArg;
   }

   public void clearCache() throws Exception {
      this.cacheRepository.clearCachedData();
   }

   public String getCacheSummary(boolean includeTime, boolean includeCachedData) {
      return this.cacheRepository.getCacheSummary(includeTime, includeCachedData);
   }

   public String listRemovedTableSummary() {
      return this.cacheRepository.getRemovedTableSummary();
   }

   public void setCacheingStatus(boolean status) {
      if (this.cacheRepository != null) {
         this.cacheRepository.setCachingStatus(status);
      }
   }

   public boolean getCacheingStatus() {
      return this.cacheRepository.getCachingStatus();
   }

   public void setCloneingStatus(boolean status) {
      if (this.cacheRepository != null) {
         this.cacheRepository.setCloningStatus(status);
      }
   }

   public boolean getCloneingStatus() {
      return this.cacheRepository.getCloningStatus();
   }

   public void setUseSoftReference(boolean useSoftReferenceArg) {
      if (this.cacheRepository != null) {
         this.cacheRepository.setUseSoftReference(useSoftReferenceArg);
      }
   }

   public boolean isUseSoftReference() {
      return this.cacheRepository.isUseSoftReference();
   }

   public String printCacheSummaryToFile(boolean includeTime, boolean includeCachedData) throws Exception {
      String data = this.cacheRepository.getCacheSummary(includeTime, includeCachedData);
      File datFile = new File("SummaryFile" + new Date() + ".log");
      PrintWriter writer = null;

      try {
         writer = new PrintWriter(new FileOutputStream(datFile));
         writer.println(data);
      } finally {
         if (writer != null) {
            writer.close();
         }
      }

      return datFile.getAbsolutePath();
   }

   public void destroy() throws Exception {
      logger.log(Level.FINER, "destroyService called");
   }

   public void setCacheRepository(String cacheRepositoryClassName) {
      this.cacheRepositoryClassName = cacheRepositoryClassName;
   }

   private Object createNewInstance(String className) {
      Object obj = null;

      try {
         Class c = Thread.currentThread().getContextClassLoader().loadClass(className);
         obj = c.newInstance();
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return obj;
   }

   public String getCacheRepository() {
      return this.cacheRepositoryClassName;
   }

   private void startStatsMonitor() {
      if (this.statsMonitorPeriod != -1L) {
         this.statsMonitor = new Timer();
         this.statsMonitor.schedule(new CacheService.StatsMonitorTask(this.cacheRepository), this.statsMonitorPeriod, this.statsMonitorPeriod);
      }
   }

   private void stopStatsMonitor() {
      if (this.statsMonitor != null) {
         this.statsMonitor.cancel();
      }
   }

   public long getStatsMonitorPeriod() {
      return this.statsMonitorPeriod;
   }

   public void setStatsMonitorPeriod(long period) {
      this.stopStatsMonitor();
      this.statsMonitorPeriod = period;
      this.startStatsMonitor();
   }

   public class DataModelNotificationListener implements MessageListener {
      public void onMessage(Object msgArg) {
         if (CacheService.this.listen) {
            try {
               if (msgArg instanceof OperationInfo) {
                  OperationInfo notifiedDO = (OperationInfo)msgArg;
                  CacheService.this.cacheRepository.changeCacheForChangeInTables(notifiedDO);
               }
            } catch (Exception var3) {
               var3.printStackTrace();
            }
         }
      }
   }

   public class MetaDataListener implements MetaDataChangeListener {
      @Override
      public void metaDataChanged(MetaDataChangeEvent mdcEvent) {
         try {
            CacheService.this.cacheRepository.changeCacheForChangeInTables(mdcEvent);
         } catch (Exception var3) {
            CacheService.logger.log(Level.SEVERE, "Exception occured while clearing cache", (Throwable)var3);
         }
      }

      @Override
      public void preMetaDataChange(MetaDataPreChangeEvent preMDCEvent) {
      }
   }

   public class MultiWriteListener implements MessageListener {
      public void onMessage(Object msgArg) {
         if (PersistenceInitializer.getConfigurationValue("EnableMWSR") != null && PersistenceInitializer.getConfigurationValue("EnableMWSR").equals("true")) {
            if (Configuration.getBoolean("development.mode")) {
               try {
                  DBMigrationUtil.dbMigrationForMWSR();
               } catch (Exception var3) {
                  CacheService.logger.log(Level.SEVERE, "Exception occured while migrating tables", (Throwable)var3);
                  System.exit(-1);
               }

               MultiDSUtil.enableMWSR();
            } else {
               CacheService.logger.log(Level.SEVERE, "Development mode should be set while using MWSR");
               ConsoleOut.println("Development mode should be set while using MWSR");
               System.exit(1);
            }
         }
      }
   }

   public static class StatsMonitorTask extends TimerTask {
      CacheRepository cacheRep = null;

      public StatsMonitorTask(CacheRepository cacheRep) {
         this.cacheRep = cacheRep;
      }

      @Override
      public void run() {
         CacheService.statsLogger
            .log(
               Level.INFO,
               "{0}| {1}| {2}| {3}| {4} | {5}",
               new Object[]{
                  String.valueOf(this.cacheRep.getCount()),
                  String.valueOf(this.cacheRep.getMissCount()),
                  String.valueOf(this.cacheRep.putCount()),
                  String.valueOf(this.cacheRep.putMissCount()),
                  String.valueOf(this.cacheRep.currentSize()),
                  String.valueOf(this.cacheRep.evictionCount())
               }
            );
      }
   }
}
