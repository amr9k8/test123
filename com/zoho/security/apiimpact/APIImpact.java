package com.zoho.security.apiimpact;

import com.adventnet.iam.security.IAMSecurityException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class APIImpact {
   private static final Logger LOGGER = Logger.getLogger(APIImpact.class.getName());
   private int impactLevel;
   private APIImpact.ImpactScope impactScope;

   public APIImpact() {
   }

   public APIImpact(int impactLevel, APIImpact.ImpactScope impactScope) {
      this.setImpactLevel(impactLevel);
      this.setImpactScope(impactScope);
   }

   public void setImpactLevel(int impactLevel) {
      if (impactLevel > -1 && impactLevel < 10) {
         this.impactLevel = impactLevel;
      } else {
         LOGGER.log(
            Level.SEVERE, "Invalid Impact Level configuration :: Impact level should be in the range of [0 to 9]. Configured Value is : {0}", impactLevel
         );
         throw new IAMSecurityException("INVALID_CONFIGURATION");
      }
   }

   public int getImpactLevel() {
      return this.impactLevel;
   }

   public void setImpactScope(APIImpact.ImpactScope impactScope) {
      this.impactScope = impactScope;
   }

   public APIImpact.ImpactScope getImpactScope() {
      return this.impactScope;
   }

   public static enum ImpactScope {
      USER("User"),
      SELF("Self"),
      ORG("Org"),
      APP("App"),
      PLATFORM("Platform"),
      INFRASTRUCTURE("Infrastructure");

      private String value;

      private ImpactScope(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }
}
