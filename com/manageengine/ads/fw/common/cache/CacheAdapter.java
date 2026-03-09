package com.manageengine.ads.fw.common.cache;

import java.util.List;

public interface CacheAdapter {
   void put(String var1, Object var2);

   void put(String var1, Object var2, Long var3);

   void put(String var1, Object var2, Boolean var3);

   void put(String var1, Object var2, Long var3, boolean var4);

   void put(String var1, Object var2, Long var3, Boolean var4);

   void put(String var1, Object var2, Long var3, Boolean var4, boolean var5);

   void put(String var1, Object var2, Long var3, Boolean var4, boolean var5, boolean var6);

   boolean containsKey(String var1);

   boolean containsKey(String var1, Boolean var2);

   Object get(String var1);

   Object get(String var1, Boolean var2);

   Object get(String var1, Boolean var2, Boolean var3);

   Object get(String var1, Boolean var2, Boolean var3, boolean var4);

   List<Object> getBatch(String[] var1);

   void removeCache(String var1);

   void removeCache(String var1, Boolean var2);

   void removeCache(String var1, Boolean var2, boolean var3);

   void removeCache(String var1, Boolean var2, boolean var3, boolean var4);

   void removeCache(String[] var1, Boolean var2, boolean var3, boolean var4);

   Long putNx(String var1, Object var2, Boolean var3);

   Long putNx(String var1, Object var2, Long var3, Boolean var4, boolean var5, boolean var6);
}
