package com.zoho.waf.internal.taint;

import com.zoho.codesmellsniffer.TaintFlag;
import com.zoho.codesmellsniffer.TaintFlag.TaintedSourceInfo;
import com.zoho.codesmellsniffer.util.TaintHolder;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.taint.AttackTaint;
import com.zoho.waf.core.attack.taint.AttackTaintTracker;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Set;

public class HacksawIASTAttackTaintTracker implements AttackTaintTracker {
   @Override
   public void tractAttack(Attack attack) {
      String payload = attack.getPayload();
      TaintFlag taintFlag = new TaintFlag();
      taintFlag.addTaintedSourceInfo("()", new Object[]{attack.getData(FormatFactory.JSON).getOriginal().toString()}, null, null, -1, payload, false, -1);
      taintFlag.setRule(0);
      TaintHolder.TAINTFLAG_MAP.put(payload, taintFlag);
   }

   @Override
   public Collection<AttackTaint> getTrackedAttackTaints(Object obj) {
      TaintFlag taintFlag = (TaintFlag)TaintHolder.TAINTFLAG_MAP.get(obj);
      if (taintFlag == null) {
         return null;
      } else {
         Set<TaintedSourceInfo> sourceDatas = taintFlag.getSourceData().keySet();
         Collection<AttackTaint> attackTaints = new ArrayList<>();

         for (TaintedSourceInfo sourceinfo : sourceDatas) {
            attackTaints.add(new HacksawIASTAttackTaint(taintFlag, sourceinfo));
         }

         return attackTaints;
      }
   }
}
