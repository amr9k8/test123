package com.zoho.waf.agent;

import java.util.HashMap;
import java.util.Map;

public final class WAFAgentPackageRegistry {
   private final Map<String, WAFPackage> registry = new HashMap<>();

   public void addPackage(WAFPackage pkg) {
      this.registry.put(pkg.getName(), pkg);
   }

   public WAFPackage getPackage(String name) {
      return this.registry.get(name);
   }

   public boolean removePackage(String name) {
      if (this.registry.containsKey(name)) {
         this.registry.remove(name);
         return true;
      } else {
         return false;
      }
   }

   public boolean hasPackage(String name) {
      return this.registry.containsKey(name);
   }
}
