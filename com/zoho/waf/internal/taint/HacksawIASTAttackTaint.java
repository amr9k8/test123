package com.zoho.waf.internal.taint;

import com.zoho.codesmellsniffer.TaintFlag;
import com.zoho.codesmellsniffer.TaintFlag.TaintedSourceInfo;
import com.zoho.waf.api.protection.attack.HttpAPIAttack;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.taint.AttackTaint;
import com.zoho.waf.util.format.JSONDataFormat;
import org.json.JSONObject;

public class HacksawIASTAttackTaint implements AttackTaint {
   private final Attack attack;

   public HacksawIASTAttackTaint(TaintFlag taintFlag, TaintedSourceInfo sourceInfo) {
      String attackAsString = sourceInfo.getArgs()[0];
      this.attack = new HttpAPIAttack(new JSONDataFormat(new JSONObject(attackAsString)));
   }

   @Override
   public Attack getAttack() {
      return this.attack;
   }
}
