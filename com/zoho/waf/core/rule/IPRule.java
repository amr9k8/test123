package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.def.IPDefinition;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.IPUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.net.InetAddress;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IPRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(IPRule.class.getName());
   private static final String IP = "IP";
   public static final String TO_IP = "TO_IP";
   public static final String SUBNET = "SUBNET";
   private static final String IP_GROUP_AUTO_ID = "IP_GROUP_AUTO_ID";
   private BooleanRule malicious;
   private BooleanRule tor;
   private BooleanRule proxy;
   private BooleanRule anonymous;
   private BooleanRule bot;
   private BooleanRule internal;
   private BooleanRule trusted;
   private boolean isMalicious;
   private boolean isTOR;
   private boolean isProxy;
   private boolean isAnonymous;
   private boolean isBot;
   private boolean isInternal;
   private long ip;
   private Long ipGroupID;

   public IPRule(RuleEngineManager ruleEngineManager) throws RuleException {
      super(ruleEngineManager);
   }

   public IPRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name, object);
   }

   public IPRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   @Override
   protected void initialize(DataFormat object) throws RuleException {
      super.initialize(object);
      this.malicious = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.MALICIOUS, object);
      this.proxy = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.PROXY, object);
      this.tor = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.TOR, object);
      this.anonymous = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.ANONYMOUS, object);
      this.internal = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.INTERNAL, object);
      this.bot = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.BOT, object);
      this.isMalicious = WAFCommonUtil.toBoolean(object.get(IPDefinition.IP_PROPERTY.MALICIOUS.toString()));
      this.isProxy = WAFCommonUtil.toBoolean(object.get(IPDefinition.IP_PROPERTY.PROXY.toString()));
      this.isTOR = WAFCommonUtil.toBoolean(object.get(IPDefinition.IP_PROPERTY.TOR.toString()));
      this.isAnonymous = WAFCommonUtil.toBoolean(object.get(IPDefinition.IP_PROPERTY.ANONYMOUS.toString()));
      this.isInternal = WAFCommonUtil.toBoolean(object.get(IPDefinition.IP_PROPERTY.INTERNAL.toString()));
      this.isBot = WAFCommonUtil.toBoolean(object.get(IPDefinition.IP_PROPERTY.BOT.toString()));
      this.ip = WAFCommonUtil.toLong(object.get("IP"));
      this.ipGroupID = WAFCommonUtil.toLong(object.get("IP_GROUP_AUTO_ID"));
   }

   @Override
   protected void initReferenceList(Object reference) throws RuleException {
      if (this.getReferenceFormat() == StringDefinition.STRING_REFERENCE_FORMAT.LIST) {
         long referenceAsLong = this.toLong(reference);
         if (referenceAsLong != -1L) {
            if (!this.getRuleEngineManager().hasIPGroup(referenceAsLong)) {
               LOGGER.log(Level.SEVERE, "No IP group assoicated to given ip group id. {0}", referenceAsLong);
               throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
            }

            this.reference = referenceAsLong;
            this.unResolvedReference = String.valueOf(referenceAsLong);
            return;
         }
      }

      super.initReferenceList(reference);
   }

   private long toLong(Object reference) {
      try {
         return WAFCommonUtil.toLong(reference);
      } catch (NumberFormatException var3) {
         return -1L;
      }
   }

   @Override
   protected void checkReferenceValue(String reference) throws RuleException {
      if (this.getOperator() != OPERATOR.EQUAL_TO && this.getOperator() != OPERATOR.IN) {
         if (this.getOperator() != OPERATOR.CONTAINS) {
            LOGGER.log(
               Level.SEVERE,
               "Invalid rule reference for given operator. Rule Name: {0}, Operator: {1}, Reference: {2}",
               new Object[]{this.getName(), this.getOperator(), reference}
            );
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
         }

         long dotCount = reference.chars().filter(ch -> {
            return ch == 46;
         }).count();
         if (dotCount != 3L) {
            LOGGER.log(
               Level.SEVERE,
               "IP reference configure with invalid octets counts for operator contains case. Rule Name: {0}, Octets Size: {1}",
               new Object[]{this.getName(), dotCount}
            );
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
         }
      } else {
         this.checkIPReferenceValue(reference);
      }
   }

   private void checkIPReferenceValue(String reference) throws RuleException {
      if (!IPUtil.isValidIPv4(reference)) {
         LOGGER.log(
            Level.SEVERE,
            "Reference value is not a valid IP4. Rule Name: {0}, Operator: {1}, Reference Format: {2}, Reference: {3}",
            new Object[]{this.getName(), this.getOperator(), this.getReferenceFormat(), reference}
         );
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
      } else {
         InetAddress address = IPUtil.parseAddress(reference);
         if (address == null) {
            LOGGER.log(
               Level.SEVERE,
               "Reference value cannot be parsed to IP. Rule Name: {0}, Operator: {1}, Reference Format: {2}, Reference: {3}",
               new Object[]{this.getName(), this.getOperator(), this.getReferenceFormat(), reference}
            );
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
         } else {
            switch (this.getValidationMode()) {
               case MONITOR:
                  if (IPUtil.isPrivateIP(address)) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Internal IP is not allowed to configure. Rule Name: {0}, Operator: {1}, Reference Format: {2}, Reference: {3}",
                        new Object[]{this.getName(), this.getOperator(), this.getReferenceFormat(), reference}
                     );
                     throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
                  }
               case BLOCK:
            }
         }
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.IP;
   }

   public BooleanRule internal() {
      return this.internal;
   }

   public BooleanRule trusted() {
      return this.trusted;
   }

   public BooleanRule bot() {
      return this.bot;
   }

   public BooleanRule tor() {
      return this.tor;
   }

   public BooleanRule malicious() {
      return this.malicious;
   }

   public BooleanRule proxy() {
      return this.proxy;
   }

   public long getIPGroupID() {
      return this.ipGroupID;
   }

   public long getIP() {
      return this.ip;
   }

   public boolean isMalicious() {
      return this.isMalicious;
   }

   public boolean isTOR() {
      return this.isTOR;
   }

   public boolean isProxy() {
      return this.isProxy;
   }

   public boolean isBot() {
      return this.isBot;
   }

   public boolean isInternal() {
      return this.isInternal;
   }

   public boolean isAnonymous() {
      return this.isAnonymous;
   }

   @Override
   public Rule getPropertyRule(Property property) {
      if (property instanceof IPDefinition.IP_PROPERTY) {
         IPDefinition.IP_PROPERTY ipProperty = (IPDefinition.IP_PROPERTY)property;
         switch (ipProperty) {
            case ANONYMOUS:
               return this.anonymous;
            case BOT:
               return this.bot;
            case INTERNAL:
               return this.internal;
            case MALICIOUS:
               return this.malicious;
            case PROXY:
               return this.proxy;
            case TOR:
               return this.tor;
            case TRUSTED:
               return this.trusted;
         }
      }

      return super.getPropertyRule(property);
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.malicious != null) {
         this.putBooleanProperty(IPDefinition.IP_PROPERTY.MALICIOUS, this.malicious, data);
      }

      if (this.proxy != null) {
         this.putBooleanProperty(IPDefinition.IP_PROPERTY.PROXY, this.proxy, data);
      }

      if (this.tor != null) {
         this.putBooleanProperty(IPDefinition.IP_PROPERTY.TOR, this.tor, data);
      }

      if (this.anonymous != null) {
         this.putBooleanProperty(IPDefinition.IP_PROPERTY.ANONYMOUS, this.anonymous, data);
      }

      if (this.internal != null) {
         this.putBooleanProperty(IPDefinition.IP_PROPERTY.INTERNAL, this.internal, data);
      }

      if (this.trusted != null) {
         this.putBooleanProperty(IPDefinition.IP_PROPERTY.TRUSTED, this.trusted, data);
      }

      if (this.bot != null) {
         this.putBooleanProperty(IPDefinition.IP_PROPERTY.BOT, this.bot, data);
      }

      if (this.ip != -1L) {
         data.put("IP", this.getIP());
      }

      if (this.ipGroupID != -1L) {
         data.put("IP_GROUP_AUTO_ID", this.getIPGroupID());
      }

      return data;
   }

   @Override
   public boolean isEmptyRule() {
      if (this.operator != null) {
         return false;
      } else if (this.ip != -1L) {
         return false;
      } else {
         return this.ipGroupID != -1L ? false : super.isEmptyRule();
      }
   }

   protected static class AbstractBuilder<R extends IPRule, B extends IPRule.AbstractBuilder<R, B>> extends ValueRule.AbstractBuilder<R, B> {
      protected AbstractBuilder(R rule) throws RuleException {
         super(rule);
      }

      public B malicious(boolean booleanValue) throws RuleException {
         this.getRule().malicious = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.MALICIOUS, booleanValue);
         return this.self();
      }

      public B tor(boolean booleanValue) throws RuleException {
         this.getRule().tor = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.TOR, booleanValue);
         return this.self();
      }

      public B proxy(boolean booleanValue) throws RuleException {
         this.getRule().proxy = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.PROXY, booleanValue);
         return this.self();
      }

      public B bot(boolean booleanValue) throws RuleException {
         this.getRule().bot = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.BOT, booleanValue);
         return this.self();
      }

      public B anonymous(boolean booleanValue) throws RuleException {
         this.getRule().anonymous = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.ANONYMOUS, booleanValue);
         return this.self();
      }

      public B trusted(boolean booleanValue) throws RuleException {
         this.getRule().trusted = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.TRUSTED, booleanValue);
         return this.self();
      }

      public B internal(boolean booleanValue) throws RuleException {
         this.getRule().internal = this.getBooleanPropertyRule(IPDefinition.IP_PROPERTY.INTERNAL, booleanValue);
         return this.self();
      }

      protected IPRule getRule() {
         return this.rule;
      }
   }

   public static final class Builder extends IPRule.AbstractBuilder<IPRule, IPRule.Builder> {
      public Builder(RuleEngineManager ruleEngineManager) throws RuleException {
         super(new IPRule(ruleEngineManager));
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public IPRule.AbstractBuilder internal(boolean var1) throws RuleException {
         return super.internal(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public IPRule.AbstractBuilder trusted(boolean var1) throws RuleException {
         return super.trusted(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public IPRule.AbstractBuilder anonymous(boolean var1) throws RuleException {
         return super.anonymous(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public IPRule.AbstractBuilder bot(boolean var1) throws RuleException {
         return super.bot(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public IPRule.AbstractBuilder proxy(boolean var1) throws RuleException {
         return super.proxy(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public IPRule.AbstractBuilder tor(boolean var1) throws RuleException {
         return super.tor(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public IPRule.AbstractBuilder malicious(boolean var1) throws RuleException {
         return super.malicious(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule build() {
         return super.build();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder action(Action var1) {
         return super.action(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1, Object var2, StringDefinition.STRING_REFERENCE_FORMAT var3) throws RuleException {
         return super.operator(var1, var2, var3);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1, Object var2) throws RuleException {
         return super.operator(var1, var2);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1) throws RuleException {
         return super.operator(var1);
      }
   }
}
