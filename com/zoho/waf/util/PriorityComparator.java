package com.zoho.waf.util;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PriorityComparator<V> implements Comparator<V> {
   private final Map<V, Integer> priorityMap = new HashMap<>();

   public PriorityComparator(List<V> priorityOrder) {
      for (int i = 0; i < priorityOrder.size(); i++) {
         this.priorityMap.put(priorityOrder.get(i), i);
      }
   }

   @Override
   public int compare(V s1, V s2) {
      int order1 = this.priorityMap.getOrDefault(s1, Integer.MAX_VALUE);
      int order2 = this.priorityMap.getOrDefault(s2, Integer.MAX_VALUE);
      return Integer.compare(order1, order2);
   }
}
