package com.zoho.waf.api.resourceaccess;

import com.github.benmanes.caffeine.cache.Cache;
import com.zoho.waf.agent.resource.AppResource;
import com.zoho.waf.util.cache.CacheManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map.Entry;

public class ResourceAccessCollection<R extends ResourceAccess<?, R>> {
   private static final String CACHE_NAME = "ResourceAccessCollection";
   private final Cache<AppResource, R> resourceAccesses;

   public ResourceAccessCollection(AppResource.RESOURCE_TYPE resourceType) {
      this.resourceAccesses = CacheManager.createCache("ResourceAccessCollection", "RESOURCE_TYPE", resourceType.name());
   }

   public void add(R resourceAccess) {
      AppResource resource = resourceAccess.getResource();
      R storedResourcedAccess = (R)this.resourceAccesses.get(resource, r -> {
         return resourceAccess;
      });
      if (storedResourcedAccess != resourceAccess) {
         storedResourcedAccess.update(resourceAccess);
      }
   }

   public Collection<R> clearAndGetStoredResourceAccesses(long fromLastAccessTime) {
      Collection<R> localResourceAccesses = new ArrayList<>();
      Iterator<Entry<AppResource, R>> resourceAccessesIterator = this.resourceAccesses.asMap().entrySet().iterator();

      while (resourceAccessesIterator.hasNext()) {
         Entry<AppResource, R> resourceAccessEntry = resourceAccessesIterator.next();
         R resourceAccess = resourceAccessEntry.getValue();
         if (resourceAccess.getAccessedTime() < fromLastAccessTime) {
            resourceAccessesIterator.remove();
         } else {
            localResourceAccesses.add(resourceAccess);
         }
      }

      return localResourceAccesses;
   }
}
