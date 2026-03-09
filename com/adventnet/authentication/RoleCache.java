package com.adventnet.authentication;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.persistence.DataAccessException;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RoleCache {
   private static Logger logger = Logger.getLogger(RoleCache.class.getName());
   private static HashMap roleCache = new HashMap();
   private static HashMap cachedTables = new HashMap();

   public static void clearAllCachedData() {
      logger.log(Level.FINER, " clearing all cachedData ");
      cachedTables = new HashMap();
      roleCache = new HashMap();
   }

   public static Object getRolesFromCache(Object refId) {
      Object roles = roleCache.get(refId);
      if (roles == null) {
         logger.log(Level.FINER, " No roles Cached for {0} ", refId);
         return null;
      } else {
         return roles;
      }
   }

   public static void populateRoleCache() {
      clearAllCachedData();

      try {
         List accList = AuthDBUtil.getAccountList();

         for (int i = 0; i < accList.size(); i++) {
            Long accountId = (Long)accList.get(i);
            List roleList = AuthDBUtil.getAuthorizedRolesList(accountId);
            roleCache.put(accountId, roleList);
         }
      } catch (DataAccessException var4) {
         logger.log(Level.FINER, " Exception while populating role cache} ", (Throwable)var4);
      }

      logger.log(Level.FINER, " Roles in cahce is {0} ", roleCache);
   }
}
