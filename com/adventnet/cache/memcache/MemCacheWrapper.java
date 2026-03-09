package com.adventnet.cache.memcache;

import com.adventnet.cache.Cache;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.AppResources;
import com.danga.MemCached.SockIOPool;
import java.io.FileInputStream;
import java.lang.reflect.Constructor;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MemCacheWrapper {
   private static boolean isInitialized = false;
   private static final Logger LOG = Logger.getLogger(MemCacheWrapper.class.getName());
   private static boolean binary = false;
   private static Map<String, Boolean> protocolPoolMap = new HashMap<>(10);
   private static String memcacheWrapperClass = PersistenceInitializer.getConfigurationValue("MemcacheWrapperImpl");
   private static Boolean memcache_instrument_disabled = Boolean.getBoolean("memcache.disableinstrument");
   private static final List<String> POOLNAMES = new ArrayList<>(10);

   public static Cache getCache(String poolName) {
      Boolean tempBinary = protocolPoolMap.get(poolName);
      return tempBinary != null ? createMemCacheImpl(poolName, tempBinary) : createMemCacheImpl(poolName, binary);
   }

   public static boolean isPoolAvailable(String poolName) {
      return POOLNAMES.contains(poolName);
   }

   public static void initialize() {
      if (!isInitialized) {
         isInitialized = true;
         Properties prop = null;
         DataSet poolObj = null;
         Connection conn = null;

         try {
            prop = new Properties();
            prop.load(new FileInputStream(AppResources.SERVER_HOME + "/conf/Cache/memcache/details.conf"));
            LOG.log(Level.FINE, "prop == " + prop);
            String isBinaryStr = prop.getProperty("binary");
            if (isBinaryStr != null) {
               binary = Boolean.parseBoolean(isBinaryStr);
            }

            SelectQuery sq1 = new SelectQueryImpl(new Table("ServerDetails"));
            sq1.addSelectColumn(new Column("ServerDetails", "POOLNAME"));
            sq1.setDistinct(true);
            conn = RelationalAPI.getInstance().getConnection();
            poolObj = RelationalAPI.getInstance().executeQuery(sq1, conn);
            LOG.log(Level.FINE, "poolObj" + poolObj);
            SelectQuery sq = QueryConstructor.get("ServerDetails", (Criteria)null);
            sq.addSortColumn(new SortColumn(new Column("ServerDetails", "POOLNAME"), true));
            sq.addSortColumn(new SortColumn(new Column("ServerDetails", "SERVERORDER"), true));
            DataObject dObj = DataAccess.get(sq);
            LOG.log(Level.FINE, "dObj" + dObj);
            String[] serverArr = null;
            Integer[] weightArr = null;
            String poolName = null;
            Iterator<Row> rowIter = null;
            List<String> serverList = null;
            List<Integer> weightList = null;
            Row row = null;

            while (poolObj.next()) {
               poolName = (String)poolObj.getValue("POOLNAME");
               LOG.log(Level.FINE, "poolName : " + poolName);
               List<String> var35 = new ArrayList();
               List<Integer> var36 = new ArrayList();
               rowIter = dObj.getRows("ServerDetails", new Criteria(new Column("ServerDetails", "POOLNAME"), poolName, 0));

               while (rowIter.hasNext()) {
                  row = rowIter.next();
                  var35.add((String)row.get("SERVERNAME"));
                  var36.add((Integer)row.get("WEIGHT"));
               }

               serverArr = new String[var35.size()];
               serverArr = var35.toArray(serverArr);
               weightArr = new Integer[var36.size()];
               weightArr = var36.toArray(weightArr);
               initializePool(poolName, serverArr, weightArr, prop);
            }
         } catch (Exception var26) {
            LOG.log(Level.SEVERE, "Exception while initialize", (Throwable)var26);
         } finally {
            try {
               if (poolObj != null) {
                  poolObj.close();
               }
            } catch (Exception var25) {
               LOG.log(Level.SEVERE, "Exception while initialize", (Throwable)var25);
            }

            try {
               if (conn != null) {
                  conn.close();
               }
            } catch (Exception var24) {
               LOG.log(Level.SEVERE, "Exception while initialize", (Throwable)var24);
            }
         }
      }
   }

   public static void initialize(Properties prop) {
      if (prop != null) {
         String isBinaryStr = prop.getProperty("binary");
         if (isBinaryStr != null) {
            binary = Boolean.parseBoolean(isBinaryStr);
         }

         String poolNames = prop.getProperty("pools");
         if (poolNames != null) {
            String[] pools = poolNames.split(",");
            String[] serverArr = null;
            Integer[] weightArr = null;
            String[] weightStrArr = null;
            String serversStr = null;
            String weightStr = null;

            for (String poolName : pools) {
               serversStr = prop.getProperty(poolName + ".servers");
               if (serversStr != null) {
                  serverArr = serversStr.split(",");
                  weightArr = new Integer[serverArr.length];
                  weightStr = prop.getProperty(poolName + ".weights");
                  if (weightStr != null) {
                     weightStrArr = weightStr.split(",");
                     if (weightStrArr.length != serverArr.length) {
                        throw new IllegalArgumentException("weights should be equal to servers");
                     }

                     for (int i = 0; i < serverArr.length; i++) {
                        weightArr[i] = Integer.parseInt(weightStrArr[i]);
                        LOG.log(Level.INFO, "weight == {0}", weightArr[i]);
                     }
                  } else {
                     for (int i = 0; i < serverArr.length; i++) {
                        weightArr[i] = 1;
                     }
                  }

                  initializePool(poolName, serverArr, weightArr, prop);
               }
            }
         }
      }
   }

   private static void initializePool(String poolName, String[] serverArr, Integer[] weightArr, Properties prop) {
      if (!POOLNAMES.contains(poolName)) {
         POOLNAMES.add(poolName);
         String tempStr = null;
         String tempStr1 = null;
         SockIOPool pool = SockIOPool.getInstance(poolName);
         pool.setServers(serverArr);
         pool.setWeights(weightArr);
         tempStr = poolName + ".binary";
         String isBinaryStr = prop.getProperty(tempStr);
         if (isBinaryStr != null) {
            protocolPoolMap.put(poolName, Boolean.valueOf(isBinaryStr));
         }

         tempStr = poolName + ".initConn";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("initConn");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting initConn    " + tempStr1);
            pool.setInitConn(Integer.parseInt(tempStr1));
         }

         tempStr = poolName + ".minConn";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("minConn");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting minConn" + tempStr1);
            pool.setMinConn(Integer.parseInt(tempStr1));
         }

         tempStr = poolName + ".maxConn";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("maxConn");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting maxConn" + tempStr1);
            pool.setMaxConn(Integer.parseInt(tempStr1));
         }

         tempStr = poolName + ".maxIdle";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("maxIdle");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting maxIdle" + tempStr1);
            pool.setMaxIdle(Integer.parseInt(tempStr1));
         }

         tempStr = poolName + ".maxBusyTime";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("maxBusyTime");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting maxBusyTime" + tempStr1);
            pool.setMaxBusyTime(Integer.parseInt(tempStr1));
         }

         tempStr = poolName + ".maintSleep";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("maintSleep");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting maintSleep" + tempStr1);
            pool.setMaintSleep(Integer.parseInt(tempStr1));
         }

         tempStr = poolName + ".socketTO";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("socketTO");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting socketTO" + tempStr1);
            pool.setSocketTO(Integer.parseInt(tempStr1));
         }

         tempStr = poolName + ".socketConnectTO";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("socketConnectTO");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting socketConnectTO" + tempStr1);
            pool.setSocketConnectTO(Integer.parseInt(tempStr1));
         }

         tempStr = poolName + ".aliveCheck";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("aliveCheck");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting aliveCheck" + tempStr1);
            pool.setAliveCheck(Boolean.parseBoolean(tempStr1));
         }

         tempStr = poolName + ".failover";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("failover");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting failover" + tempStr1);
            pool.setFailover(Boolean.parseBoolean(tempStr1));
         }

         tempStr = poolName + ".failback";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("failback");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting failback" + tempStr1);
            pool.setFailback(Boolean.parseBoolean(tempStr1));
         }

         tempStr = poolName + ".nagle";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("nagle");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting nagle" + tempStr1);
            pool.setNagle(Boolean.parseBoolean(tempStr1));
         }

         tempStr = poolName + ".hashingAlg";
         tempStr1 = prop.getProperty(tempStr) != null ? prop.getProperty(tempStr) : prop.getProperty("hashingAlg");
         if (tempStr1 != null) {
            LOG.log(Level.FINE, "setting hashingAlg" + tempStr1);
            if (tempStr1.equals("CONSISTENT_HASH")) {
               pool.setHashingAlg(3);
            } else if (tempStr1.equals("OLD_COMPAT_HASH")) {
               pool.setHashingAlg(1);
            } else if (tempStr1.equals("NEW_COMPAT_HASH")) {
               pool.setHashingAlg(2);
            } else {
               pool.setHashingAlg(0);
            }
         }

         pool.initialize();
         LOG.log(Level.INFO, "Successfully Initialized {0}", poolName);
      }
   }

   private static Cache createMemCacheImpl(String poolName, boolean binary) {
      Cache wrappedCache = null;
      if (memcacheWrapperClass != null && !memcache_instrument_disabled.equals(true)) {
         try {
            Constructor cons = Class.forName(memcacheWrapperClass).getConstructor(String.class, Boolean.class);
            wrappedCache = (Cache)cons.newInstance(poolName, binary);
            LOG.log(Level.INFO, "MemCache interface wrapped with instrument impl");
            return wrappedCache;
         } catch (Throwable var4) {
            LOG.log(Level.INFO, "Exception while wrapping instrument cache", var4);
            return new MemcacheImpl(poolName, binary);
         }
      } else {
         return new MemcacheImpl(poolName, binary);
      }
   }

   static {
      LOG.log(Level.FINE, "Inside Static block of MemcacheWrapper");
   }
}
