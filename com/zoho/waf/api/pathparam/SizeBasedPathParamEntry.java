package com.zoho.waf.api.pathparam;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class SizeBasedPathParamEntry {
   private Map<Integer, PathParamLookupEntry> childMap;

   PathParamLookupEntry get(int resourceSize) {
      return this.childMap == null ? null : this.childMap.get(resourceSize);
   }

   boolean containsKey(int resourceSize) {
      return this.childMap.containsKey(resourceSize);
   }

   boolean add(PathResource pathResource) {
      Map<Integer, Object> resourceMap = pathResource.getResourceMap();
      int resourceSize = pathResource.getResourceCount();
      if (this.childMap == null) {
         this.childMap = new ConcurrentHashMap<>(5);
      }

      PathParamLookupEntry pathParamLookupEntries = this.childMap.get(resourceSize);
      if (pathParamLookupEntries == null) {
         pathParamLookupEntries = new PathParamLookupEntry();
         this.childMap.put(resourceSize, pathParamLookupEntries);
      }

      return pathParamLookupEntries.add(pathResource);
   }

   void put(int resourceSize, PathParamLookupEntry childEntry) {
      if (this.childMap == null) {
         this.childMap = new ConcurrentHashMap<>();
      }

      this.childMap.put(resourceSize, childEntry);
   }

   boolean isEmpty() {
      return this.childMap == null || this.childMap.isEmpty();
   }

   void remove(int resourceSize) {
      this.childMap.remove(resourceSize);
   }

   void removePathResource(PathResource wrongPathResource) {
      PathParamLookupEntry map = this.childMap.get(wrongPathResource.getResourceCount());
      map.removePathResource(wrongPathResource);
   }
}
