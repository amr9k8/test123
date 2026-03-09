package com.manageengine.ads.fw.common.threat.data;

import java.util.NavigableMap;
import java.util.Set;

public interface ThreatStore<E, K, V> extends Store, TreeRangeMap<K>, TreeSet<E> {
   NavigableMap<K, V> getMap(String var1, boolean var2);

   Set<E> getSet(String var1, boolean var2);
}
