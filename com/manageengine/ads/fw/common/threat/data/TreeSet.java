package com.manageengine.ads.fw.common.threat.data;

import java.util.List;
import java.util.Set;

interface TreeSet<E> {
   void add(String var1, E var2);

   void onAdd();

   void removeS(String var1, E var2);

   void onRemove();

   boolean contains(String var1, E var2);

   Set<E> contains(String var1, List<E> var2);
}
