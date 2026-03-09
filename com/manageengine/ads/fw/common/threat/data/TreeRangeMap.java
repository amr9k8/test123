package com.manageengine.ads.fw.common.threat.data;

import java.util.Map.Entry;

interface TreeRangeMap<K> extends TreeMap<K, K> {
   boolean isOverlapped(String var1, K var2);

   Entry<K, K> floorEntry(String var1, K var2);
}
