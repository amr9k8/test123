package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.GPSCoordinate;
import com.zoho.waf.core.type.def.GPSCoordinateDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GPSCoordinateRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(GPSCoordinateRule.class.getName());
   private Rule latitudeRule;
   private Rule longitudeRule;

   public GPSCoordinateRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public GPSCoordinateRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object, OPERATOR operator) throws RuleException {
      super(ruleEngineManager, parent, object);
      if (operator != null) {
         this.setOperator(operator);
      }
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
      this.latitudeRule = this.initComponentRule(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LATITUDE, object);
      this.longitudeRule = this.initComponentRule(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LONGITUDE, object);
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT) {
         GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT coordCompoennt = (GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT)component;
         switch (coordCompoennt) {
            case LATITUDE:
               this.latitudeRule = subComponentRule;
               break;
            case LONGITUDE:
               this.longitudeRule = subComponentRule;
         }

         this.addComponentRule(coordCompoennt, subComponentRule);
      }
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT) {
         GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT coordCompoennt = (GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT)component;
         switch (coordCompoennt) {
            case LATITUDE:
               return this.latitudeRule;
            case LONGITUDE:
               return this.longitudeRule;
         }
      }

      return null;
   }

   @Override
   void initReference(Object reference) throws RuleException {
      if (this.getOperator() != null && reference instanceof String) {
         super.initReference(reference);
         String referenceAsString = (String)reference;
         super.checkReferenceValue(referenceAsString);
         String[] referenceComponentValues = referenceAsString.split(":");
         if (referenceComponentValues.length != 2) {
            LOGGER.log(Level.SEVERE, "Invalid gps coordinate referenced. Operator: {0}, Reference: {1}", new Object[]{this.getOperator(), this.getReference()});
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
         }

         this.setReference(new GPSCoordinate(Double.parseDouble(referenceComponentValues[0]), Double.parseDouble(referenceComponentValues[1])));
      } else {
         super.initReference(reference);
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.GPS_COORDINATE;
   }

   public Rule getLatitudeRule() {
      return this.latitudeRule;
   }

   public Rule getLongitudeRule() {
      return this.longitudeRule;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat representationObject = super.getData(formatter);
      Object ref = this.getReference();
      if (ref != null && ref instanceof GPSCoordinate) {
         GPSCoordinate coords = (GPSCoordinate)ref;
         representationObject.put("REFERENCE", coords.toString());
      }

      for (GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT component : GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.values()) {
         switch (component) {
            case LATITUDE:
               if (this.latitudeRule != null) {
                  representationObject.putChildViaFormat(
                     GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LATITUDE.getName(), this.latitudeRule.getData(formatter)
                  );
               }
               break;
            case LONGITUDE:
               if (this.longitudeRule != null) {
                  representationObject.putChildViaFormat(
                     GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LONGITUDE.getName(), this.longitudeRule.getData(formatter)
                  );
               }
         }
      }

      return representationObject;
   }
}
