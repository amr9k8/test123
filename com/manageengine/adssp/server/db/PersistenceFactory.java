package com.manageengine.adssp.server.db;

import com.adventnet.mfw.bean.BeanUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PersistenceFactory {
   private static final Logger LOGGER = Logger.getLogger(PersistenceFactory.class.getName());
   private static Object persistence = null;
   private static Object dbSyncPersistence = null;
   private static Object persistenceLite = null;
   private static Object cachedPersistence = null;
   private static String persistenceBeanName = "Persistence";
   private static String dbSyncPersistenceBeanName = "DBSyncPersistence";
   private static String persistenceLiteBeanName = "PersistenceLite";
   private static String cachedPersistenceBeanName = "PureCachedPersistence";

   public static Object getPersistence(PersistenceFactory.SSPPersistenceBean persistenceType) {
      if (persistenceType == null) {
         return null;
      } else if (persistenceType == PersistenceFactory.SSPPersistenceBean.Default) {
         if (persistence == null) {
            synchronized (PersistenceFactory.class) {
               if (persistence == null) {
                  persistence = lookupPersistenceBean(persistenceType.getBeanName());
               }
            }
         }

         return persistence;
      } else if (persistenceType == PersistenceFactory.SSPPersistenceBean.Lite) {
         if (persistenceLite == null) {
            synchronized (PersistenceFactory.class) {
               if (persistenceLite == null) {
                  persistenceLite = lookupPersistenceBean(persistenceType.getBeanName());
               }
            }
         }

         return persistenceLite;
      } else if (persistenceType == PersistenceFactory.SSPPersistenceBean.Cached) {
         if (cachedPersistence == null) {
            synchronized (PersistenceFactory.class) {
               if (cachedPersistence == null) {
                  cachedPersistence = lookupPersistenceBean(persistenceType.getBeanName());
               }
            }
         }

         return cachedPersistence;
      } else if (persistenceType == PersistenceFactory.SSPPersistenceBean.DBSync) {
         if (dbSyncPersistence == null) {
            synchronized (PersistenceFactory.class) {
               if (dbSyncPersistence == null) {
                  dbSyncPersistence = lookupPersistenceBean(persistenceType.getBeanName());
               }
            }
         }

         return dbSyncPersistence;
      } else {
         return null;
      }
   }

   private static Object lookupPersistenceBean(String beanName) {
      Object persistenceBean = null;

      try {
         persistenceBean = BeanUtil.lookup(beanName);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in lookupPersistenceBean", (Throwable)var3);
      }

      return persistenceBean;
   }

   public static enum SSPPersistenceBean {
      Default(PersistenceFactory.persistenceBeanName),
      DBSync(PersistenceFactory.dbSyncPersistenceBeanName),
      Lite(PersistenceFactory.persistenceLiteBeanName),
      Cached(PersistenceFactory.cachedPersistenceBeanName);

      private String beanName;

      private SSPPersistenceBean(String beanName) {
         this.beanName = beanName;
      }

      public String getBeanName() {
         return this.beanName;
      }
   }
}
