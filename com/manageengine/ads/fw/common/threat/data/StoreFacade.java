package com.manageengine.ads.fw.common.threat.data;

import com.manageengine.ads.fw.common.threat.util.Optional;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StoreFacade {
   private static final Logger LOGGER = Logger.getLogger(StoreFacade.class.getName());
   private static final AtomicBoolean THREAT_STORE_CREATION_FAILED = new AtomicBoolean(false);
   private static volatile Optional<ThreatStore<String, Long, Long>> threatStore = Optional.empty();
   private static final AtomicBoolean DATA_STORE_CREATION_FAILED = new AtomicBoolean(false);
   private static volatile Optional<DataStore> dataStore = Optional.empty();

   public static Optional<ThreatStore<String, Long, Long>> getThreatStore() {
      if (!threatStore.isPresent() && !THREAT_STORE_CREATION_FAILED.get()) {
         synchronized (StoreFacade.class) {
            if (!threatStore.isPresent() && !THREAT_STORE_CREATION_FAILED.get()) {
               try {
                  threatStore = Optional.of((ThreatStore<String, Long, Long>)ObjectFactory.getInstance().getImpl("THREAT_STORE_IMPL_CLASS"));
               } catch (Exception var3) {
                  THREAT_STORE_CREATION_FAILED.set(true);
                  LOGGER.log(Level.SEVERE, "Failed to create ThreatStore", (Throwable)var3);
               }
            }
         }
      }

      return threatStore;
   }

   public static Optional<DataStore> getDataStore() {
      if (!dataStore.isPresent() && !THREAT_STORE_CREATION_FAILED.get()) {
         synchronized (StoreFacade.class) {
            if (!dataStore.isPresent() && !THREAT_STORE_CREATION_FAILED.get()) {
               try {
                  dataStore = Optional.of((DataStore)ObjectFactory.getInstance().getImpl("THREAT_DATA_STORE_IMPL_CLASS"));
               } catch (Exception var3) {
                  DATA_STORE_CREATION_FAILED.set(true);
                  LOGGER.log(Level.SEVERE, "Failed to create DataStore", (Throwable)var3);
               }
            }
         }
      }

      return dataStore;
   }
}
