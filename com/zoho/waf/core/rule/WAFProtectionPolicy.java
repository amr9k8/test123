package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import com.zoho.waf.util.function.Predicate;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class WAFProtectionPolicy extends WAFPolicy {
   private static final Logger LOGGER = Logger.getLogger(WAFProtectionPolicy.TRAFFIC.class.getName());
   public static final String TRAFFIC_TYPE = "TRAFFIC";
   public static final String MODE = "MODE";
   private static final LinkedHashSet<Component> INGRESS_TRAFFIC_COMPONENT_ORDER = new LinkedHashSet<>(
      Arrays.asList(
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.REMOTE_IP,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.SCHEME,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.DOMAIN,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PORT,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.COOKIE,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_STRING,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.FILE,
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY
      )
   );
   private WAFProtectionPolicy.TRAFFIC trafficType;
   private Mode mode;

   public WAFProtectionPolicy(RuleEngineManager ruleEngineManager, DataFormat data) throws RuleException, PolicyException {
      super(ruleEngineManager);
      String trafficTypeAsString = data.getString("TRAFFIC");
      if (trafficTypeAsString == null) {
         LOGGER.log(Level.SEVERE, "Traffic type not provided");
         throw new PolicyException(PolicyErrorCode.INVALID_POLICY_TRAFFIC_TYPE);
      } else {
         try {
            this.trafficType = WAFProtectionPolicy.TRAFFIC.valueOf(StringUtil.toUpperCase(trafficTypeAsString));
         } catch (IllegalArgumentException var5) {
            LOGGER.log(Level.SEVERE, "Invalid traffic type: {0}", trafficTypeAsString);
            throw new PolicyException(PolicyErrorCode.INVALID_POLICY_TRAFFIC_TYPE, var5);
         }

         String modeAsString = data.getString("MODE");
         if (modeAsString != null) {
            this.mode = Mode.valueOf(modeAsString);
         }

         this.init(data);
      }
   }

   public WAFProtectionPolicy(RuleEngineManager ruleEngineManager, WAFProtectionPolicy.TRAFFIC traffic) {
      super(ruleEngineManager);
      this.trafficType = traffic;
   }

   @Override
   protected void setRules(Collection<Rule> rules) throws RuleException {
      this.rules = rules;
      Collection<Rule> enabledRules = rules.stream()
         .filter(Rule::isEnabled)
         .filter(Predicate.not(Rule::isExpired))
         .filter(Predicate.not(Rule::isEmptyRule))
         .collect(Collectors.toList());
      RuleComponentSet.Builder ruleComponentSetBuilder = this.getTrafficType() == WAFProtectionPolicy.TRAFFIC.INGRESS
         ? new RuleComponentSet.Builder(this.ruleEngineManager, INGRESS_TRAFFIC_COMPONENT_ORDER)
         : new RuleComponentSet.Builder(this.ruleEngineManager);
      this.ruleSet = ruleComponentSetBuilder.append(enabledRules).build();
   }

   public WAFProtectionPolicy.TRAFFIC getTrafficType() {
      return this.trafficType;
   }

   public Mode getMode() {
      return this.mode;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getTrafficType() != null) {
         data.put("TRAFFIC", this.trafficType.name());
      }

      if (this.getMode() != null) {
         data.put("MODE", this.getMode().name());
      }

      return data;
   }

   public static final class Builder extends WAFPolicy.AbstractBuilder<WAFProtectionPolicy, WAFProtectionPolicy.Builder> {
      private final WAFProtectionPolicy policy;

      public Builder(RuleEngineManager ruleEngineManager, WAFProtectionPolicy.TRAFFIC traffic) {
         this.policy = new WAFProtectionPolicy(ruleEngineManager, traffic);
      }

      public Builder(WAFProtectionPolicy policy) {
         this.policy = new WAFProtectionPolicy(policy.ruleEngineManager, policy.getTrafficType());
         this.from(policy);
      }

      protected void from(WAFProtectionPolicy policy) {
         super.from(policy);
         this.mode(policy.mode);
      }

      protected WAFProtectionPolicy getPolicy() {
         return this.policy;
      }

      public WAFProtectionPolicy.Builder mode(Mode mode) {
         this.policy.mode = mode;
         return this.self();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy build() {
         return super.build();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy.AbstractBuilder rules(RuleSet var1) {
         return super.rules(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy.AbstractBuilder rules(Collection var1) throws RuleException {
         return super.rules(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy.AbstractBuilder name(String var1) {
         return super.name(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy.AbstractBuilder id(long var1) {
         return super.id(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      protected WAFPolicy getPolicy() {
         return this.getPolicy();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      protected void from(WAFPolicy var1) {
         this.from((WAFProtectionPolicy)var1);
      }
   }

   public static enum TRAFFIC {
      INGRESS,
      EGRESS;

      // $VF: synthetic method
      private static WAFProtectionPolicy.TRAFFIC[] $values() {
         return new WAFProtectionPolicy.TRAFFIC[]{INGRESS, EGRESS};
      }
   }
}
