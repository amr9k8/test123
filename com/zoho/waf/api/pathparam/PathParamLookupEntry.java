package com.zoho.waf.api.pathparam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

public class PathParamLookupEntry {
   static final String ANY = "*Z*Z*";
   private Map<String, PathParamLookupEntry> childMap;
   private List<PathResource> pathResources;

   PathParamLookupEntry get(String entryName) {
      return this.childMap == null ? null : this.childMap.get(entryName);
   }

   boolean containsKey(String entryName) {
      return this.childMap != null ? this.childMap.containsKey(entryName) : false;
   }

   boolean containsPathResource(PathResource pathResource) {
      return this.pathResources == null ? this.pathResources.contains(pathResource) : false;
   }

   void put(String entryName, PathParamLookupEntry childEntry) {
      if (this.childMap == null) {
         this.childMap = new ConcurrentHashMap<>(4);
      }

      this.childMap.put(entryName, childEntry);
   }

   List<PathResource> getPathResources() {
      return this.pathResources;
   }

   public boolean add(PathResource pathResource) {
      boolean isExists = true;
      PathParamLookupEntry lookupMap = this;
      Map<Integer, Object> resourceMap = pathResource.getResourceMap();

      for (Object resource : resourceMap.values()) {
         String entry = null;
         if (resource instanceof String) {
            entry = (String)resource;
         } else {
            entry = "*Z*Z*";
         }

         PathParamLookupEntry childLookupEntry = lookupMap.get(entry);
         if (childLookupEntry == null) {
            childLookupEntry = new PathParamLookupEntry();
            lookupMap.put(entry, childLookupEntry);
            isExists = false;
         }

         lookupMap = childLookupEntry;
      }

      if (lookupMap.getPathResources() == null || lookupMap.containsPathResource(pathResource)) {
         isExists = false;
      }

      lookupMap.addPathResource(pathResource);
      return isExists;
   }

   void addPathResource(PathResource pathResource) {
      if (this.pathResources == null) {
         this.pathResources = Collections.synchronizedList(new ArrayList<>(1));
      }

      this.pathResources.add(pathResource);
   }

   void addPathResources(List<PathResource> pathResource) {
      this.pathResources = pathResource;
   }

   Set<Entry<String, PathParamLookupEntry>> entrySet() {
      return this.childMap.entrySet();
   }

   void clear() {
      this.childMap = null;
      this.pathResources = null;
   }

   boolean isEmpty() {
      return this.childMap != null && !this.childMap.isEmpty() ? false : this.pathResources == null || this.pathResources.isEmpty();
   }

   PathParamLookupEntry remove(String key) {
      return this.childMap.remove(key);
   }

   void removePathResource(PathResource pathResourceToBeRemoved) {
      this.removePathResource(this, pathResourceToBeRemoved, 0);
   }

   private boolean removePathResource(PathParamLookupEntry entry, PathResource pathResourceToBeRemoved, int currentIndex) {
      Map<Integer, Object> resourceToBeRemoved = pathResourceToBeRemoved.getResourceMap();
      if (currentIndex == resourceToBeRemoved.size()) {
         List<PathResource> pathResources = entry.getPathResources();
         if (pathResources.contains(pathResourceToBeRemoved)) {
            pathResources.remove(pathResourceToBeRemoved);
         }

         if (pathResources.size() > 0) {
            return false;
         }
      } else {
         Object resource = resourceToBeRemoved.get(currentIndex);
         String resourceStr = null;
         if (resource instanceof String) {
            resourceStr = resource.toString();
         } else {
            resourceStr = "*Z*Z*";
         }

         PathParamLookupEntry var9 = entry.get(resourceStr);
         if (var9 == null) {
            return false;
         }

         if (!this.removePathResource(var9, pathResourceToBeRemoved, ++currentIndex)) {
            return false;
         }

         if (entry.remove(resource.toString()) == null) {
            entry.remove("*Z*Z*");
         }

         if (!entry.isEmpty()) {
            return false;
         }
      }

      return true;
   }
}
