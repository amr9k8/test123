package com.manageengine.ads.fw.common.threat.data;

interface TreeMap<K, V> {
   void remove(String var1, K var2);

   void onRemove();

   void put(String var1, K var2, V var3);

   void onPut();
}
