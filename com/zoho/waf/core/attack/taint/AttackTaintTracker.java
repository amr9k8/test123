package com.zoho.waf.core.attack.taint;

import com.zoho.waf.core.attack.Attack;
import java.util.Collection;

public interface AttackTaintTracker {
   void tractAttack(Attack var1);

   Collection<AttackTaint> getTrackedAttackTaints(Object var1);
}
