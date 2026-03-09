package com.adventnet.ds.query.util;

public abstract class SASCachePlugin {
   private static SASCachePlugin plugin;

   public abstract Object get(Object var1) throws Exception;

   public abstract void put(Object var1, Object var2) throws Exception;

   public abstract void invalidate(Object var1) throws Exception;

   public static void setSASCachePluginImpl(SASCachePlugin plugin) {
      SASCachePlugin.plugin = plugin;
   }

   public static SASCachePlugin getSASCachePluginImpl() {
      return plugin;
   }
}
