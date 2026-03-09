package com.adventnet.cache.memcache;

import com.adventnet.cache.BaseCache;
import com.adventnet.cache.dataobject.CASObject;
import com.adventnet.cache.exception.CacheException;
import com.adventnet.cache.util.CacheUtil;
import com.adventnet.persistence.PersistenceInitializer;
import com.danga.MemCached.ErrorHandler;
import com.danga.MemCached.MemCachedClient;
import com.schooner.MemCached.MemcachedItem;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MemcacheImpl extends BaseCache {
   private static final Logger LOG = Logger.getLogger(MemcacheImpl.class.getName());
   private final MemCachedClient mc;
   private static String memcacheErrorHandlerClass = PersistenceInitializer.getConfigurationValue("MemcacheErrorHandler");
   private static ErrorHandler handler;

   public MemcacheImpl(String poolName, boolean binary) {
      LOG.log(Level.INFO, "Creating cache instance for pool {0} with protocol {1}", new Object[]{poolName, binary});
      ErrorHandler handler = getErrorHandlerClass();
      if (handler != null) {
         this.mc = new MemCachedClient(poolName, true, binary, null, handler);
      } else {
         this.mc = new MemCachedClient(poolName, binary);
      }

      this.mc.setSanitizeKeys(false);
   }

   @Override
   public int getType() {
      return 2;
   }

   @Override
   public Object get(String key) throws CacheException {
      LOG.log(Level.FINE, "Inside get {0} ", key);
      this.validateKey(key);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      return this.mc.get(encodedKey);
   }

   @Override
   public Map<String, Object> getMulti(String[] keys) throws CacheException {
      String[] newKeys = new String[keys.length];
      Map<String, String> encodedActual = new HashMap<>();
      int i = 0;

      for (String key : keys) {
         String encodedKey = CacheUtil.encodeAndEncryptString(key);
         newKeys[i] = encodedKey;
         encodedActual.put(encodedKey, key);
         i++;
      }

      Map<String, Object> resultMap = this.mc.getMulti(newKeys);
      Map<String, Object> returnMap = new HashMap<>();

      for (Entry<String, Object> entry : resultMap.entrySet()) {
         returnMap.put(encodedActual.get(entry.getKey()), entry.getValue());
      }

      return returnMap;
   }

   @Override
   public void put(String key, Object value) throws CacheException {
      this.validateKey(key);
      this.validateValue(value);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      boolean bool = this.mc.set(encodedKey, value);
      if (bool) {
         LOG.log(Level.FINE, "Successfully stored in memcache server");
      } else {
         LOG.log(Level.FINE, "Not able to store in memcache server");
         throw new CacheException(100, "Unable to Store in Memcache");
      }
   }

   @Override
   public void put(String key, Object value, long duration) throws CacheException {
      this.validateKey(key);
      this.validateValue(value);
      this.validateDuration(duration);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      boolean bool = this.mc.set(encodedKey, value, new Date(System.currentTimeMillis() + duration));
      if (!bool) {
         LOG.log(Level.FINE, "Not able to store in memcache server");
         throw new CacheException(100, "Unable to Store in Memcache");
      }
   }

   @Override
   public void remove(String key) throws CacheException {
      this.validateKey(key);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      boolean bool = this.mc.delete(encodedKey);
      if (!bool) {
         LOG.log(Level.FINE, "Not able to remove from memcache server");
         throw new CacheException(102, "Unable to remove from Memcache");
      }
   }

   @Override
   public Map getStats() throws CacheException {
      return this.mc.stats();
   }

   @Override
   public void purgeCache() throws CacheException {
      boolean bool = this.mc.flushAll();
      if (!bool) {
         LOG.log(Level.FINE, "Not able to Purge memcache server");
         throw new CacheException(103, "Unable to Purge Memcache");
      }
   }

   @Override
   public CASObject getForSet(String key) throws CacheException {
      LOG.log(Level.FINE, "Inside getforset {0} ", key);
      this.validateKey(key);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      MemcachedItem cacheItem = this.mc.gets(encodedKey);
      return cacheItem != null ? new CASObject(cacheItem.getCasUnique(), cacheItem.getValue()) : null;
   }

   @Override
   public boolean checkAndSet(String key, long casUnique, Object value) throws CacheException {
      LOG.log(Level.FINE, "Inside cas1 {0} ", key);
      this.validateKey(key);
      this.validateValue(value);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      return this.mc.cas(encodedKey, value, casUnique);
   }

   @Override
   public boolean checkAndSet(String key, long casUnique, Object value, long duration) throws CacheException {
      LOG.log(Level.FINE, "Inside cas2 {0} ", key);
      this.validateKey(key);
      this.validateValue(value);
      this.validateDuration(duration);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      return this.mc.cas(encodedKey, value, new Date(System.currentTimeMillis() + duration), casUnique);
   }

   @Override
   public long addOrIncrement(String key, long value) throws CacheException {
      LOG.log(Level.FINE, "Inside addOrIncr {0} ", key);
      this.validateKey(key);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      return this.mc.addOrIncr(encodedKey, value);
   }

   @Override
   public long increment(String key) throws CacheException {
      LOG.log(Level.FINE, "Inside Incr1 {0} ", key);
      this.validateKey(key);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      return this.mc.incr(encodedKey);
   }

   @Override
   public long increment(String key, long value) throws CacheException {
      LOG.log(Level.FINE, "Inside Incr2 {0} ", key);
      this.validateKey(key);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      return this.mc.incr(encodedKey, value);
   }

   @Override
   public void append(String key, String value) throws CacheException {
      LOG.log(Level.FINE, "Inside cas1 {0} ", key);
      this.validateKey(key);
      this.validateValue(value);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      this.mc.append(encodedKey, value);
   }

   @Override
   public void prepend(String key, String value) throws CacheException {
      LOG.log(Level.FINE, "Inside cas1 {0} ", key);
      this.validateKey(key);
      this.validateValue(value);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      this.mc.prepend(encodedKey, value);
   }

   @Override
   public boolean add(String key, Object value) throws CacheException {
      this.validateKey(key);
      this.validateValue(value);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      boolean bool = this.mc.add(encodedKey, value);
      if (bool) {
         LOG.log(Level.FINE, "Successfully stored in memcache server");
      } else {
         LOG.log(Level.FINE, "Not able to store in memcache server");
      }

      return bool;
   }

   @Override
   public boolean add(String key, Object value, long duration) throws CacheException {
      this.validateKey(key);
      this.validateValue(value);
      String encodedKey = CacheUtil.encodeAndEncryptString(key);
      boolean bool = this.mc.add(encodedKey, value, new Date(System.currentTimeMillis() + duration));
      if (bool) {
         LOG.log(Level.FINE, "Successfully stored in memcache server");
      } else {
         LOG.log(Level.FINE, "Not able to store in memcache server");
      }

      return bool;
   }

   private void validateKey(String key) throws CacheException {
      if (key == null) {
         throw new CacheException(105, "Key cannot be null");
      }
   }

   private void validateValue(Object value) throws CacheException {
      if (value == null) {
         throw new CacheException(105, "Value Cannot be null");
      }
   }

   private void validateDuration(long duration) throws CacheException {
      if (duration == -1L) {
         throw new CacheException(105, "Duration Cannot be -1");
      }
   }

   private static ErrorHandler getErrorHandlerClass() {
      if (memcacheErrorHandlerClass == null) {
         return null;
      } else {
         try {
            if (handler == null) {
               handler = (ErrorHandler)Class.forName(memcacheErrorHandlerClass).newInstance();
            }

            return handler;
         } catch (Exception var1) {
            LOG.log(Level.INFO, "MemCache ErrorHandler class not created");
            return null;
         }
      }
   }
}
