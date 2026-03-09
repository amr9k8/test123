package com.zoho.waf.agent.attack;

import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;

public class LiveAttack implements DataFormattable {
   private static final String ATTACK_META_ID = "ATTACK_META_ID";
   private static final String API_ID = "API_ID";
   private static final String RULE_ID = "RULE_ID";
   private static final String SOURCE_IP = "SOURCE_IP";
   private static final String START_TIME = "START_TIME";
   private final String attackMetaId;
   private final long apiId;
   private final long ruleId;
   private final String sourceIP;
   private final long startTime;

   public LiveAttack(AttackMeta attackMeta, long apiId, long ruleId, String sourceIP, long startTime) {
      this.attackMetaId = attackMeta.getId();
      this.apiId = apiId;
      this.ruleId = ruleId;
      this.sourceIP = sourceIP;
      this.startTime = startTime;
   }

   public String getAttackMetaId() {
      return this.attackMetaId;
   }

   public long getApiId() {
      return this.apiId;
   }

   public long getRuleId() {
      return this.ruleId;
   }

   public String getSourceIP() {
      return this.sourceIP;
   }

   public long getStartTime() {
      return this.startTime;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getAttackMetaId() != null) {
         data.put("ATTACK_META_ID", this.getAttackMetaId());
      }

      if (this.getApiId() != -1L) {
         data.put("API_ID", this.getApiId());
      }

      if (this.getRuleId() != -1L) {
         data.put("RULE_ID", this.getRuleId());
      }

      if (this.getSourceIP() != null) {
         data.put("SOURCE_IP", this.getSourceIP());
      }

      if (this.getStartTime() != -1L) {
         data.put("START_TIME", this.getStartTime());
      }

      return data;
   }
}
