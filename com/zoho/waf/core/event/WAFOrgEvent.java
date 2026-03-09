package com.zoho.waf.core.event;

import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import org.json.JSONObject;

public abstract class WAFOrgEvent {
   private String name;
   private WAFOrgEvent.EVENT_TYPE type;
   private long createdTime = -1L;
   private String hostIPAddress;
   private String attack;
   protected String attackPayload;
   protected String attackPayloadCarrier;
   protected boolean attackBlocked;
   private int score = -1;
   private WAFOrgEvent.SEVERITY_TYPE severity;

   public WAFOrgEvent(DataFormat representationObject) {
      this.name = representationObject.getString(EventConstant.EventField.NAME.getName());
      this.type = WAFOrgEvent.EVENT_TYPE.valueOf(representationObject.getString(EventConstant.EventField.TYPE.getName()));
      this.hostIPAddress = representationObject.getString(EventConstant.EventField.HOST_IP_ADDRESS.getName());
      Object score = representationObject.get(EventConstant.EventField.SCORE.getName());
      this.score = score != null ? (Integer)score : -1;
      Object severity = representationObject.get(EventConstant.EventField.SEVERITY.getName());
      if (severity != null) {
         this.severity = WAFOrgEvent.SEVERITY_TYPE.values()[severity instanceof Integer ? (Integer)severity : Integer.parseInt((String)severity)];
      }

      this.createdTime = (Long)representationObject.get(EventConstant.EventField.CREATED_TIME.getName());
      this.attack = representationObject.getString(EventConstant.EventField.ATTACK.getName());
      this.attackPayload = representationObject.getString(EventConstant.EventField.ATTACK_PAYLOAD.getName());
      this.attackPayloadCarrier = representationObject.getString(EventConstant.EventField.ATTACK_PAYLOAD_CARRIER.getName());
      this.attackBlocked = WAFCommonUtil.toBoolean(representationObject.get(EventConstant.EventField.ATTACK_BLOCKED.getName()));
   }

   public WAFOrgEvent(WAFOrgEvent.EVENT_TYPE type, String name) {
      this.name = name;
      this.type = type;
      this.setCreatedTime();
   }

   public WAFOrgEvent(JSONObject orgEventObj) {
      this.name = orgEventObj.getString(EventConstant.EventField.NAME.getName());
      this.type = WAFOrgEvent.EVENT_TYPE.valueOf(orgEventObj.getString(EventConstant.EventField.TYPE.getName()));
      this.hostIPAddress = orgEventObj.getString(EventConstant.EventField.HOST_IP_ADDRESS.getName());
      this.score = orgEventObj.getInt(EventConstant.EventField.SCORE.getName());
      this.createdTime = orgEventObj.getLong(EventConstant.EventField.CREATED_TIME.getName());
   }

   public final String getName() {
      return this.name;
   }

   public WAFOrgEvent.EVENT_TYPE getType() {
      return this.type;
   }

   public void setScore(int score) {
      this.score = score;
   }

   public int getScore() {
      return this.score;
   }

   public void setSeverity(WAFOrgEvent.SEVERITY_TYPE severity) {
      this.severity = severity;
   }

   public WAFOrgEvent.SEVERITY_TYPE getSeverity() {
      return this.severity;
   }

   public long getCreatedTime() {
      return this.createdTime;
   }

   public String getHostIPAddress() {
      return this.hostIPAddress;
   }

   public void setHostIPAddress(String hostIPAddress) {
      this.hostIPAddress = hostIPAddress;
   }

   public void setCreatedTime() {
      this.createdTime = System.currentTimeMillis();
   }

   public String getAttack() {
      return this.attack;
   }

   public void setAttack(String attack) {
      this.attack = attack;
   }

   public void setAttackPayload(String attackPayload) {
      this.attackPayload = attackPayload;
   }

   public String getAttackPayload() {
      return this.attackPayload;
   }

   public void setAttackPayloadCarrier(String attackPayloadCarrier) {
      this.attackPayloadCarrier = attackPayloadCarrier;
   }

   public String getAttackPayloadCarrier() {
      return this.attackPayloadCarrier;
   }

   public boolean isAttackBlocked() {
      return this.attackBlocked;
   }

   public void attack(AttackMeta attackMeta, String attackPayload, String attackPayloadCarrier) {
      this.attack(attackMeta, attackPayload, attackPayloadCarrier, false);
   }

   public void blocked(AttackMeta attackMeta, String attackPayload, String attackPayloadCarrier) {
      this.attack(attackMeta, attackPayload, attackPayloadCarrier, true);
   }

   public void attack(AttackMeta attackMeta, String attackPayload, String attackPayloadCarrier, boolean attackBlocked) {
      this.attack = attackMeta.name();
      this.attackPayload = attackPayload;
      this.attackPayloadCarrier = attackPayloadCarrier;
      this.attackBlocked = attackBlocked;
   }

   public abstract void resolveAttackType();

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put(EventConstant.EventField.NAME.getName(), this.getName());
      data.put(EventConstant.EventField.TYPE.getName(), this.getType().name());
      if (this.getCreatedTime() != -1L) {
         data.put(EventConstant.EventField.CREATED_TIME.getName(), this.getCreatedTime());
      }

      data.put(EventConstant.EventField.HOST_IP_ADDRESS.getName(), this.hostIPAddress);
      if (this.getScore() != -1) {
         data.put(EventConstant.EventField.SCORE.getName(), this.getScore());
      }

      if (this.getSeverity() != null) {
         data.put(EventConstant.EventField.SEVERITY.getName(), this.getSeverity().ordinal());
      }

      if (this.attack != null) {
         data.put(EventConstant.EventField.ATTACK.getName(), this.attack);
         data.put(EventConstant.EventField.ATTACK_BLOCKED.getName(), this.isAttackBlocked());
      }

      if (this.getAttackPayload() != null) {
         data.put(EventConstant.EventField.ATTACK_PAYLOAD.getName(), this.getAttackPayload());
      }

      if (this.getAttackPayloadCarrier() != null) {
         data.put(EventConstant.EventField.ATTACK_PAYLOAD_CARRIER.getName(), this.getAttackPayloadCarrier());
      }

      return data;
   }

   public static enum EVENT_TYPE {
      HTTP_REQUEST,
      API_ACCESS,
      API_RESOURCE_ACCESS,
      API_OS_COMMAND_EXECUTION,
      API_CODE_EXECUTION,
      COUNT,
      PHISHING,
      DNS_QUERY,
      FORTI_TRAFFIC,
      SQUID_PROXY,
      ML_DETECTION;

      // $VF: synthetic method
      private static WAFOrgEvent.EVENT_TYPE[] $values() {
         return new WAFOrgEvent.EVENT_TYPE[]{
            HTTP_REQUEST,
            API_ACCESS,
            API_RESOURCE_ACCESS,
            API_OS_COMMAND_EXECUTION,
            API_CODE_EXECUTION,
            COUNT,
            PHISHING,
            DNS_QUERY,
            FORTI_TRAFFIC,
            SQUID_PROXY,
            ML_DETECTION
         };
      }
   }

   public static enum SEVERITY_TYPE {
      INFORMATIVE(0),
      LOW(1),
      MEDIUM(2),
      HIGH(3),
      CRITICAL(4);

      private int index;

      private SEVERITY_TYPE(int index) {
         this.index = index;
      }

      public int getIndex() {
         return this.index;
      }

      public static WAFOrgEvent.SEVERITY_TYPE getSeverity(int index) {
         for (WAFOrgEvent.SEVERITY_TYPE severity : values()) {
            if (severity.getIndex() == index) {
               return severity;
            }
         }

         return null;
      }

      // $VF: synthetic method
      private static WAFOrgEvent.SEVERITY_TYPE[] $values() {
         return new WAFOrgEvent.SEVERITY_TYPE[]{INFORMATIVE, LOW, MEDIUM, HIGH, CRITICAL};
      }
   }
}
