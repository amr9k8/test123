package com.manageengine.ads.fw.onpremise.db;

import com.adventnet.customview.CustomViewManager;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.manageengine.ads.fw.common.db.ADSRelationalAPI;
import com.manageengine.ads.fw.common.db.DBAdapter;
import java.util.logging.Level;
import java.util.logging.Logger;

public class OnPremDBImpl implements DBAdapter {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static Persistence persistence = null;
   private static Persistence persistenceLite = null;
   private static Persistence dbSyncPersistence = null;
   private static CustomViewManager customViewManager = null;
   private static ReadOnlyPersistence cachedPersistence = null;
   private static ADSRelationalAPI relationalAPI = null;

   @Override
   public Persistence getPersistenceObject(boolean... flags) {
      return flags.length > 0 && flags[0] ? this.getPersistence("DBSyncPersistence") : this.getPersistence();
   }

   @Override
   public Persistence getPersistence(String... params) {
      if (params.length > 0 && params[0].equalsIgnoreCase("DBSyncPersistence")) {
         if (dbSyncPersistence != null) {
            return dbSyncPersistence;
         }

         try {
            dbSyncPersistence = (Persistence)BeanUtil.lookup("DBSyncPersistence");
            return dbSyncPersistence;
         } catch (Exception var4) {
            out.log(Level.INFO, " ", (Throwable)var4);
         }
      }

      if (persistence != null) {
         return persistence;
      } else {
         try {
            persistence = (Persistence)BeanUtil.lookup("Persistence");
            return persistence;
         } catch (Exception var3) {
            out.log(Level.INFO, "Exception in getPersistence", (Throwable)var3);
            return null;
         }
      }
   }

   @Override
   public Persistence getPersistenceLiteObject(String... params) {
      if (persistenceLite != null) {
         return persistenceLite;
      } else {
         try {
            persistenceLite = (Persistence)BeanUtil.lookup("PurePersistenceLite");
            return persistenceLite;
         } catch (Exception var3) {
            out.log(Level.SEVERE, "Exception in getPersistenceLiteObject", (Throwable)var3);
            return null;
         }
      }
   }

   @Override
   public CustomViewManager getCustomViewManager(String... params) {
      if (customViewManager != null) {
         return customViewManager;
      } else {
         try {
            customViewManager = (CustomViewManager)BeanUtil.lookup("TableViewManager");
            return customViewManager;
         } catch (Exception var3) {
            out.log(Level.SEVERE, "Exception in getCustomViewManager", (Throwable)var3);
            return null;
         }
      }
   }

   @Override
   public ReadOnlyPersistence getCachedReadPersistence(String... params) {
      if (cachedPersistence != null) {
         return cachedPersistence;
      } else {
         try {
            cachedPersistence = (ReadOnlyPersistence)BeanUtil.lookup("PureCachedPersistence");
            return cachedPersistence;
         } catch (Exception var3) {
            out.log(Level.SEVERE, "Exception while getting cached persistence", (Throwable)var3);
            return null;
         }
      }
   }

   @Override
   public Persistence getCachedWritePersistence(String... params) {
      return this.getPersistence();
   }

   @Override
   public RelationalAPI getRelationalApi(String... params) {
      if (relationalAPI != null) {
         return relationalAPI.getContextualApi();
      } else {
         try {
            relationalAPI = (ADSRelationalAPI)BeanUtil.lookup("ADSRelationalAPI");
            return relationalAPI.getContextualApi();
         } catch (Exception var3) {
            out.log(Level.INFO, "Exception in fetching ADSRelationalAPI");
            out.log(Level.FINE, "Exception in getRelationalApi", (Throwable)var3);
            return RelationalAPI.getInstance();
         }
      }
   }
}
