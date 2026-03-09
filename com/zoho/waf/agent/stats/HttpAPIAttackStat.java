package com.zoho.waf.agent.stats;

import com.zoho.waf.api.http.WAFStatus;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.stats.Measurement;
import com.zoho.waf.util.stats.StatsKeyBase;
import java.util.Objects;

public class HttpAPIAttackStat extends StatsKeyBase {
   public final String path;
   public final String method;
   public final String actionParam;
   public final long ruleAutoId;
   public final String attack;
   public final WAFStatus wafStatus;

   public HttpAPIAttackStat(String path, String method, String actinoParam, long ruleAutoId, AttackMeta attackMeta, WAFStatus wafStatus) {
      this.path = path;
      this.method = method;
      this.actionParam = actinoParam;
      this.ruleAutoId = ruleAutoId;
      this.attack = attackMeta.name();
      this.wafStatus = wafStatus;
   }

   public AgentStatMeasurement getMeasurement() {
      return AgentStatMeasurement.HTTP_API_ATTACK;
   }

   @Override
   public int hash() {
      return HashCodeUtil.hash(
         this.startTimestamp, this.path, this.method, this.actionParam, this.ruleAutoId, HashCodeUtil.hash(this.attack), HashCodeUtil.hash(this.wafStatus)
      );
   }

   @Override
   public boolean equal(Object o) {
      if (this == o) {
         return true;
      } else if (o != null && this.getClass() == o.getClass()) {
         HttpAPIAttackStat that = (HttpAPIAttackStat)o;
         if (this.startTimestamp != that.startTimestamp) {
            return false;
         } else if (!Objects.equals(this.path, that.path)) {
            return false;
         } else if (!Objects.equals(this.method, that.method)) {
            return false;
         } else if (!Objects.equals(this.actionParam, that.actionParam)) {
            return false;
         } else if (this.ruleAutoId != that.ruleAutoId) {
            return false;
         } else {
            return !Objects.equals(this.attack, that.attack) ? false : this.wafStatus == that.wafStatus;
         }
      } else {
         return false;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Measurement getMeasurement() {
      return this.getMeasurement();
   }
}
