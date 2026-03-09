package com.manageengine.ads.fw.common.delegation.role;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.Serializable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UserDelegationObject implements Serializable {
   private Set<Long> roleIds;
   private Set<Long> apiIds;
   private Set<Long> actionIds;
   private Set<Long> uiTableIds;
   private static final Logger LOGGER = Logger.getLogger(UserDelegationObject.class.getName());

   public static UserDelegationObject getUserDelegationObject(Long userId) {
      try {
         UserDelegationObject userStaticResource = collectFromCache(userId);
         if (userStaticResource == null) {
            userStaticResource = new UserDelegationObject(userId);
            addToCache(userId, userStaticResource);
         }

         return userStaticResource;
      } catch (Exception var2) {
         LOGGER.log(Level.FINER, "Unable to get ADSStaticResource for userId {0}", userId);
         return null;
      }
   }

   private static UserDelegationObject collectFromCache(Long userId) {
      Map<Long, UserDelegationObject> cache = (Map<Long, UserDelegationObject>)CacheHandler.get("USER_STATIC_RESOURCE_CACHE");
      if (cache != null) {
         UserDelegationObject resource = cache.get(userId);
         return resource != null ? resource : null;
      } else {
         return null;
      }
   }

   private static void addToCache(Long userId, UserDelegationObject userStaticResource) {
      Map<Long, UserDelegationObject> cache = (Map<Long, UserDelegationObject>)CacheHandler.get("USER_STATIC_RESOURCE_CACHE");
      if (cache == null) {
         cache = new HashMap<>();
      }

      cache.put(userId, userStaticResource);
      CacheHandler.put("USER_STATIC_RESOURCE_CACHE", cache);
   }

   public UserDelegationObject(Long userId) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTechnicianDelegatedRoles"));
      selectQuery.addJoin(new Join("ADSTechnicianDelegatedRoles", "ADSRoles", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
      selectQuery.addJoin(new Join("ADSRoles", "ADSRoleVsActions", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
      selectQuery.addJoin(new Join("ADSRoleVsActions", "ADSActions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2));
      selectQuery.addJoin(new Join("ADSActions", "ADSActionVsAPI", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 1));
      selectQuery.addJoin(new Join("ADSActions", "ADSActionVsUITable", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSTechnicianDelegatedRoles", "USER_ID"), userId, 0));
      SelectQuery finalizedSelectQuery = ObjectFactory.getInstance().getRoleAdapter().finalizeUserDelegationSelectQuery(selectQuery);
      DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(finalizedSelectQuery);
      Iterator<?> roles = dataObject.getRows("ADSRoles");
      this.roleIds = new HashSet<>();

      while (roles.hasNext()) {
         Row role = (Row)roles.next();
         this.roleIds.add((Long)role.get("ROLE_ID"));
      }

      Iterator<?> actions = dataObject.getRows("ADSActions");
      this.actionIds = new HashSet<>();

      while (actions.hasNext()) {
         Row action = (Row)actions.next();
         this.actionIds.add((Long)action.get("ACTION_ID"));
      }

      Iterator<?> apis = dataObject.getRows("ADSActionVsAPI");
      this.apiIds = new HashSet<>();

      while (apis.hasNext()) {
         Row api = (Row)apis.next();
         this.apiIds.add((Long)api.get("API_ID"));
      }

      Iterator<?> uiTables = dataObject.getRows("ADSActionVsUITable");
      this.uiTableIds = new HashSet<>();

      while (uiTables.hasNext()) {
         Row uiTable = (Row)uiTables.next();
         this.uiTableIds.add((Long)uiTable.get("TABLEID"));
      }
   }

   public boolean isAPIAccessible(Long apiId) {
      return this.apiIds.contains(apiId);
   }

   public boolean isUITableAccessible(Long tableId) {
      return this.uiTableIds.contains(tableId);
   }

   public boolean isActionAllowed(Long actionId) {
      return this.actionIds.contains(actionId);
   }

   public Set<Long> getAllowedActions() {
      return this.actionIds;
   }

   public boolean isUserInRole(Long roleId) {
      return this.roleIds.contains(roleId);
   }

   public static boolean removeDelegationObject(Long userId) {
      Map<Long, UserDelegationObject> cache = (Map<Long, UserDelegationObject>)CacheHandler.get("USER_STATIC_RESOURCE_CACHE");
      if (cache == null) {
         return true;
      } else {
         cache.remove(userId);
         CacheHandler.put("USER_STATIC_RESOURCE_CACHE", cache);
         return true;
      }
   }
}
