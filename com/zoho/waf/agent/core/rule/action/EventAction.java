package com.zoho.waf.agent.core.rule.action;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.http.HttpAPIAccessTracker;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import java.util.List;

public class EventAction extends com.zoho.waf.core.rule.action.EventAction {
   private final WAFAgentProxy wafAgentProxy;

   public EventAction(WAFAgentProxy wafAgentProxy, DataFormat data) {
      super(data);
      this.wafAgentProxy = wafAgentProxy;
   }

   @Override
   protected boolean pushEvent(WAFOrgEvent event) {
      WAFAPITransaction transaction = WAFAPITransaction.getInstance();
      HttpAPIAccessTracker httpAPIAccessTracker = transaction.getHttpAPIAccessTracker();
      if (httpAPIAccessTracker != null) {
         String attacksAsString = event.getAttack();
         if (attacksAsString != null) {
            List<String> attackNames = StringUtil.splitToList(",", attacksAsString);
            AttackMeta attackMeta = AttackMeta.valueOf(attackNames.get(0));
            httpAPIAccessTracker.suspected(attackMeta);
         }
      }

      return this.wafAgentProxy.getEventQueue() != null ? this.wafAgentProxy.getEventQueue().addEventToQueue(event) : false;
   }
}
