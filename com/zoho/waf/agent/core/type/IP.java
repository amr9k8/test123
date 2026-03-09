package com.zoho.waf.agent.core.type;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.tip.IndicatorCategory;
import com.zoho.waf.agent.tip.Indicators;
import com.zoho.waf.agent.tip.TIPAgent;
import com.zoho.waf.agent.tip.TIPAgentException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IP extends com.zoho.waf.core.type.IP {
   private static final Logger LOGGER = Logger.getLogger(IP.class.getName());
   private Boolean isMalicious = null;
   private Boolean isTor = null;
   private Boolean isProxy = null;
   private Boolean isBot = null;
   private Boolean isAnonymous = null;
   private WAFAgentProxy agentProxy;

   public IP(String ipValue, WAFAgentProxy agentProxy) {
      super(ipValue);
      this.agentProxy = agentProxy;
   }

   public IP(String ipValue) {
      super(ipValue);
   }

   @Override
   public boolean isMalicious() {
      if (this.isMalicious == null) {
         try {
            if (this.agentProxy == null) {
               this.agentProxy = WAFAgentProxy.getInstance();
            }

            if (this.agentProxy.isTIPAgentEnable() && TIPAgent.isIndicatorPresentForCategory(this.ipValue, IndicatorCategory.MALICIOUS, Indicators.IPV4)) {
               this.isMalicious = true;
               return this.isMalicious;
            }
         } catch (WAFAgentException | TIPAgentException var2) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while checking IP is Malicious for Remote IP : {0} ,Error Message : {1}",
               new Object[]{this.ipValue, var2.getMessage()}
            );
         }

         this.isMalicious = false;
      }

      return this.isMalicious;
   }

   @Override
   public boolean isTor() {
      if (this.isTor == null) {
         try {
            if (this.agentProxy == null) {
               this.agentProxy = WAFAgentProxy.getInstance();
            }

            if (this.agentProxy.isTIPAgentEnable() && TIPAgent.searchTorIP(this.ipValue)) {
               this.isTor = true;
               return this.isTor;
            }
         } catch (WAFAgentException | TIPAgentException var2) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while checking IP is TOR for Remote IP : {0} ,Error Message : {1}",
               new Object[]{this.ipValue, var2.getMessage()}
            );
         }

         this.isTor = false;
      }

      return this.isTor;
   }

   @Override
   public boolean isProxy() {
      if (this.isProxy == null) {
         try {
            if (this.agentProxy == null) {
               this.agentProxy = WAFAgentProxy.getInstance();
            }

            if (this.agentProxy.isTIPAgentEnable() && TIPAgent.isIndicatorPresentForCategory(this.ipValue, IndicatorCategory.PROXY, Indicators.IPV4)) {
               this.isProxy = true;
               return this.isProxy;
            }
         } catch (WAFAgentException | TIPAgentException var2) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while checking IP is PROXY for Remote IP : {0} ,Error Message : {1}",
               new Object[]{this.ipValue, var2.getMessage()}
            );
         }

         this.isProxy = false;
      }

      return this.isProxy;
   }

   @Override
   public boolean isBot() {
      if (this.isBot == null) {
         try {
            if (this.agentProxy == null) {
               this.agentProxy = WAFAgentProxy.getInstance();
            }

            if (this.agentProxy.isTIPAgentEnable() && TIPAgent.isIndicatorPresentForCategory(this.ipValue, IndicatorCategory.BOT, Indicators.IPV4)) {
               this.isBot = true;
               return this.isBot;
            }
         } catch (WAFAgentException | TIPAgentException var2) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while checking IP is BOT for Remote IP : {0} ,Error Message : {1}",
               new Object[]{this.ipValue, var2.getMessage()}
            );
         }

         this.isBot = false;
      }

      return this.isBot;
   }
}
