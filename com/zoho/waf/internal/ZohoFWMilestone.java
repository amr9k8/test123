package com.zoho.waf.internal;

import com.zoho.waf.agent.WAFAgentMilestone;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ZohoFWMilestone extends WAFAgentMilestone {
   private static final Logger LOGGER = Logger.getLogger(ZohoFWMilestone.class.getName());

   protected ZohoFWMilestone() {
      try {
         Class<?> cls = Class.forName("com.adventnet.iam.security.SecurityFilter");
         this.version = cls.getPackage().getImplementationVersion();
      } catch (Throwable var2) {
         LOGGER.log(Level.WARNING, "Milestone initialization from \"com.adventnet.iam.security.SecurityFilter\" failed with exception: {0}", var2.getMessage());
      }
   }
}
