package com.adventnet.cache.memcache.admin;

import com.adventnet.cache.Cache;
import com.adventnet.cache.CacheFactory;
import com.adventnet.cache.memcache.MemCacheWrapper;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.zoho.conf.Configuration;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class MemcacheAdmin {
   private final List<String> poolNames;
   private final CacheFactory cFac;
   private static MemcacheAdmin memcacheAdmin;
   private static final Logger LOG = Logger.getLogger(MemcacheAdmin.class.getName());

   private MemcacheAdmin() {
      if ("/grid".equalsIgnoreCase(Configuration.getString("app.context"))) {
         MemCacheWrapper.initialize();
      }

      this.cFac = CacheFactory.getInstance();
      this.poolNames = new ArrayList<>();
      SelectQuery sq1 = new SelectQueryImpl(new Table("ServerDetails"));
      sq1.addSelectColumn(new Column("ServerDetails", "POOLNAME"));
      sq1.setDistinct(true);
      DataSet poolObj = null;
      Connection conn = null;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         poolObj = RelationalAPI.getInstance().executeQuery(sq1, conn);
         LOG.log(Level.FINE, "poolObj" + poolObj);
         String poolName = null;

         while (poolObj.next()) {
            poolName = (String)poolObj.getValue("POOLNAME");
            this.cFac.createCache(poolName, 2, poolName);
            this.poolNames.add(poolName);
         }
      } catch (Exception var17) {
         LOG.log(Level.SEVERE, null, var17);
      } finally {
         try {
            if (poolObj != null) {
               poolObj.close();
            }
         } catch (Exception var16) {
            LOG.log(Level.SEVERE, "Exception at constructor initialize", (Throwable)var16);
         }

         try {
            if (conn != null) {
               conn.close();
            }
         } catch (Exception var15) {
            LOG.log(Level.SEVERE, "Exception at constructor initialize", (Throwable)var15);
         }
      }
   }

   public static MemcacheAdmin getInstance() {
      if (memcacheAdmin == null) {
         memcacheAdmin = new MemcacheAdmin();
      }

      return memcacheAdmin;
   }

   public List<String> getPoolNames() {
      return this.poolNames;
   }

   public boolean purgeCache(String poolName) {
      LOG.info("purgeCache called......." + poolName);
      Cache ch = this.cFac.getCache(poolName);
      if (ch != null) {
         try {
            ch.purgeCache();
         } catch (Exception var4) {
            LOG.log(Level.SEVERE, "Exception at purgeCache", (Throwable)var4);
            return false;
         }
      }

      return true;
   }

   public boolean purgeAllCache() {
      LOG.info("purgeAllCache called.......");
      boolean retBool = true;
      boolean tempBool = true;
      if (this.poolNames != null) {
         int i = 0;

         for (int j = this.poolNames.size(); i < j; i++) {
            tempBool = this.purgeCache(this.poolNames.get(i));
            if (!tempBool) {
               retBool = tempBool;
            }
         }
      }

      return retBool;
   }

   public boolean deleteFromCache(String key, String poolName) {
      if (key == null) {
         return false;
      } else {
         if (poolName != null) {
            Cache ch = this.cFac.getCache(poolName);
            if (ch != null) {
               try {
                  ch.remove(key);
               } catch (Exception var5) {
                  LOG.log(Level.SEVERE, "Exception at deleteFromCache", (Throwable)var5);
                  return false;
               }
            }
         }

         return true;
      }
   }

   public boolean deleteFromCacheRepo(String key) {
      if (this.poolNames != null) {
         int i = 0;

         for (int j = this.poolNames.size(); i < j; i++) {
            if (this.deleteFromCache(key, this.poolNames.get(i))) {
               return true;
            }
         }
      }

      return false;
   }

   public Map fetchStats(String poolName) {
      if (poolName != null) {
         Cache ch = this.cFac.getCache(poolName);
         if (ch != null) {
            try {
               return ch.getStats();
            } catch (Exception var4) {
               LOG.log(Level.SEVERE, "Exception while Fetching stats", (Throwable)var4);
            }
         }
      }

      return null;
   }

   public Map<String, Map> fetchAllStats() {
      if (this.poolNames != null) {
         Map<String, Map> retMap = new HashMap<>();
         String tempPoolName = null;
         Map tempMap = null;
         int i = 0;

         for (int j = this.poolNames.size(); i < j; i++) {
            tempPoolName = this.poolNames.get(i);
            tempMap = this.fetchStats(tempPoolName);
            if (tempMap != null) {
               retMap.put(tempPoolName, tempMap);
            }
         }

         return retMap;
      } else {
         return null;
      }
   }

   public Map<String, Map> fetchStats(String[] poolNamesArr) {
      if (poolNamesArr != null) {
         Map<String, Map> retMap = new HashMap<>();
         String tempPoolName = null;
         Map tempMap = null;
         int i = 0;

         for (int j = poolNamesArr.length; i < j; i++) {
            tempPoolName = poolNamesArr[i];
            tempMap = this.fetchStats(tempPoolName);
            if (tempMap != null) {
               retMap.put(tempPoolName, tempMap);
            }
         }

         return retMap;
      } else {
         return null;
      }
   }

   public String getFormattedUpTime(long uptimeIn) {
      long sec = uptimeIn % 60L;
      long uptime = uptimeIn / 60L;
      long min = uptime % 60L;
      uptime /= 60L;
      long hr = uptime % 24L;
      uptime /= 24L;
      StringBuffer buff = new StringBuffer().append(uptime).append(":").append(hr).append(":").append(min).append(":").append(sec);
      LOG.info(buff.toString());
      return buff.toString();
   }

   public String getInMB(String bytesStrIn) {
      String bytesStr = bytesStrIn.trim();
      if (bytesStr == null) {
         return null;
      } else {
         long bytes = Long.parseLong(bytesStr);
         bytes /= 1024L;
         bytes /= 1024L;
         return String.valueOf(bytes);
      }
   }
}
