package com.zoho.waf.agent.http;

import com.zoho.waf.api.http.WAFStatus;
import com.zoho.waf.core.attack.AttackMeta;
import java.util.Collection;

public interface WAFStatusTracker {
   void blocked();

   void blocked(AttackMeta var1);

   void suspected(AttackMeta var1);

   void allowed(AttackMeta var1);

   Collection<AttackMeta> getBlockedAttacks();

   Collection<AttackMeta> getSuspectedAttacks();

   Collection<AttackMeta> getAlloweddAttacks();

   WAFStatus getTrackedStatus();
}
