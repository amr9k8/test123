package com.zoho.mickey.bean;

import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.ReadOnlyPersistence;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BeanHelper {
   private static final Logger LOGGER = Logger.getLogger(BeanHelper.class.getName());
   public static Persistence persistence;
   public static Persistence purePersistence;
   public static ReadOnlyPersistence cachedPersistence;
   public static final String READONLY_SERVER_BEAN_NAME = "ROServerBean";
   public static final String SERVER_BEAN_NAME = "ServerBean";
   public static final String READONLY_BEAN_NAME = "ROBean";
   public static final String WRITEONLY_BEAN_NAME = "WOBean";

   private static Object getBeanInstance(String beanName) {
      Object instance = null;

      try {
         instance = BeanUtil.lookup(beanName);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception caught while looking up Bean : {0}  : {1}", new Object[]{beanName, var3});
      }

      return instance;
   }

   public static Persistence getPersistenceBean() {
      if (persistence != null) {
         return persistence;
      } else {
         String persistenceBeanName = PersistenceInitializer.getConfigurationValue("WrappedPersistenceBean");
         if (persistenceBeanName == null || persistenceBeanName.isEmpty()) {
            persistenceBeanName = "WrappedPersistence";
         }

         persistence = (Persistence)getBeanInstance(persistenceBeanName);
         LOGGER.log(Level.FINE, "Wrapped Peristence Bean :: {0}", persistenceBeanName);
         return persistence;
      }
   }

   public static Persistence getPurePersistenceBean() {
      if (purePersistence != null) {
         return purePersistence;
      } else {
         String persistenceBeanName = PersistenceInitializer.getConfigurationValue("WrappedPurePersistenceBean");
         if (persistenceBeanName == null || persistenceBeanName.isEmpty()) {
            persistenceBeanName = "WrappedPurePersistence";
         }

         purePersistence = (Persistence)getBeanInstance(persistenceBeanName);
         LOGGER.log(Level.FINE, "Wrapped Pure Peristence Bean :: {0}", persistenceBeanName);
         return purePersistence;
      }
   }

   public static ReadOnlyPersistence getCachedPersistenceBean() {
      if (cachedPersistence != null) {
         return cachedPersistence;
      } else {
         cachedPersistence = (ReadOnlyPersistence)getBeanInstance("WrappedCachePersistence");
         return cachedPersistence;
      }
   }
}
