package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.GeoIP;
import com.zoho.waf.core.type.def.GeoIPDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GeoIPRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(GeoIPRule.class.getName());
   private static final String RESOURCE_NAME = "wgeoiprule";
   private Rule countryCodeRule;
   private Rule regionRule;
   private Rule cityRule;
   private Rule coordinateRule;

   public GeoIPRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
      this.countryCodeRule = this.initComponentRule(GeoIPDefinition.GEO_IP_COMPONENT.COUNTRY_CODE, object);
      this.regionRule = this.initComponentRule(GeoIPDefinition.GEO_IP_COMPONENT.REGION, object);
      this.cityRule = this.initComponentRule(GeoIPDefinition.GEO_IP_COMPONENT.CITY, object);
      this.coordinateRule = this.initComponentRule(GeoIPDefinition.GEO_IP_COMPONENT.COORDINATE, object);
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof GeoIPDefinition.GEO_IP_COMPONENT) {
         GeoIPDefinition.GEO_IP_COMPONENT locComponent = (GeoIPDefinition.GEO_IP_COMPONENT)component;
         switch (locComponent) {
            case COUNTRY_CODE:
               return this.countryCodeRule;
            case REGION:
               return this.regionRule;
            case CITY:
               return this.cityRule;
            case COORDINATE:
               return this.coordinateRule;
         }
      }

      return null;
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof GeoIPDefinition.GEO_IP_COMPONENT) {
         GeoIPDefinition.GEO_IP_COMPONENT locComponent = (GeoIPDefinition.GEO_IP_COMPONENT)component;
         switch (locComponent) {
            case COUNTRY_CODE:
               this.countryCodeRule = subComponentRule;
               break;
            case REGION:
               this.regionRule = subComponentRule;
            case CITY:
               this.cityRule = subComponentRule;
               break;
            case COORDINATE:
               this.coordinateRule = subComponentRule;
         }

         this.addComponentRule(locComponent, subComponentRule);
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.GEO_IP;
   }

   @Override
   void initReference(Object reference) throws RuleException {
      if (this.getOperator() != null && reference instanceof String) {
         String referenceStr = (String)reference;
         super.checkReferenceValue(referenceStr);
         String[] referenceValues = StringUtil.toLowerCase(referenceStr).split(":");
         if (referenceValues.length != 6) {
            LOGGER.log(Level.SEVERE, "Invalid geo ip referenced. Operator: {0}, Reference: {1}", new Object[]{this.getOperator(), this.getReference()});
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
         }

         this.setReference(
            new GeoIP(
               referenceValues[0],
               referenceValues[1],
               referenceValues[2],
               referenceValues[3],
               Double.parseDouble(referenceValues[4]),
               Double.parseDouble(referenceValues[5])
            )
         );
      } else {
         super.initReference(reference);
      }
   }

   public String getResourceName() {
      return "wgeoiprule";
   }

   public Rule getCountryCodeRule() {
      return this.countryCodeRule;
   }

   public Rule getRegionRule() {
      return this.regionRule;
   }

   public Rule getCityRule() {
      return this.cityRule;
   }

   public Rule getCoordinateRule() {
      return this.coordinateRule;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat object = super.getData(formatter);
      Object ref = this.getReference();
      if (ref != null && ref instanceof GeoIP) {
         GeoIP refLoc = (GeoIP)ref;
         object.put("REFERENCE", refLoc.toString());
      }

      for (GeoIPDefinition.GEO_IP_COMPONENT component : GeoIPDefinition.GEO_IP_COMPONENT.values()) {
         switch (component) {
            case COUNTRY_CODE:
               if (this.countryCodeRule != null) {
                  object.putChildViaFormat(GeoIPDefinition.GEO_IP_COMPONENT.COUNTRY_CODE.getName(), this.countryCodeRule.getData(formatter));
               }
               break;
            case REGION:
               if (this.regionRule != null) {
                  object.putChildViaFormat(GeoIPDefinition.GEO_IP_COMPONENT.REGION.getName(), this.regionRule.getData(formatter));
               }
               break;
            case CITY:
               if (this.cityRule != null) {
                  object.putChildViaFormat(GeoIPDefinition.GEO_IP_COMPONENT.CITY.getName(), this.cityRule.getData(formatter));
               }
               break;
            case COORDINATE:
               if (this.coordinateRule != null) {
                  object.putChildViaFormat(GeoIPDefinition.GEO_IP_COMPONENT.COORDINATE.getName(), this.coordinateRule.getData(formatter));
               }
         }
      }

      return object;
   }
}
