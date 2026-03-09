package com.manageengine.ads.fw.authorization.authtoken;

import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSAuthScope {
   private Long id;
   private String name;
   private String description;
   private Set<Long> mappedAPIs;
   private Set<Long> mappedRoles = new HashSet<>();
   private static Logger logger = Logger.getLogger("ADSLogger");

   public Long getId() {
      return this.id;
   }

   public void setId(Long id) {
      this.id = id;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public String getDescription() {
      return this.description;
   }

   public void setDescription(String description) {
      this.description = description;
   }

   public Set<Long> getMappedAPIs() {
      return this.mappedAPIs;
   }

   public void setMappedAPIs(Set<Long> mappedAPIs) {
      this.mappedAPIs = mappedAPIs;
   }

   public Set<Long> getMappedRoles() {
      return this.mappedRoles;
   }

   public void setMappedRoles(Set<Long> mappedRoles) {
      this.mappedRoles = mappedRoles;
   }

   @Override
   public boolean equals(Object object) {
      if (this == object) {
         return true;
      } else if (!(object instanceof ADSAuthScope)) {
         return false;
      } else {
         ADSAuthScope scope = (ADSAuthScope)object;
         return this.id.equals(scope.id) && this.name.equals(scope.name);
      }
   }

   @Override
   public int hashCode() {
      return this.id.hashCode() + this.name.hashCode();
   }

   @Override
   public String toString() {
      JSONObject scopeDetails = new JSONObject();

      try {
         scopeDetails.put("name", this.name);
         scopeDetails.put("description", this.description);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return scopeDetails.toString();
   }
}
