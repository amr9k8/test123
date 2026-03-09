package com.zoho.waf.agent.core.type;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.tip.IndicatorCategory;
import com.zoho.waf.agent.tip.Indicators;
import com.zoho.waf.agent.tip.TIPAgent;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Domain extends com.zoho.waf.core.type.Domain {
   private static final Logger LOGGER = Logger.getLogger(Domain.class.getName());
   private Boolean isMalicious;

   public Domain(String domain, String tld, String sld, String lld) {
      super(domain, tld, sld, lld);
   }

   public Domain(String domain) {
      super(domain);
   }

   @Override
   public boolean isMalicious() {
      if (this.isMalicious == null) {
         try {
            if (WAFAgentProxy.getInstance().isTIPAgentEnable()
               && TIPAgent.isIndicatorPresentForCategory(this.domain, IndicatorCategory.MALICIOUS, Indicators.DOMAIN)) {
               this.isMalicious = true;
               return this.isMalicious;
            }
         } catch (Exception var2) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while checking IP is Malicious for Remote IP : {0} ,Error Message : {1}",
               new Object[]{this.domain, var2.getMessage()}
            );
         }

         this.isMalicious = false;
      }

      return this.isMalicious;
   }
}
