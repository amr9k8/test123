package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.GPSCoordinate;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.error.ValidationException;

public class GPSCoordinateValidator extends ValueValidator {
   private GPSCoordinate gpsCoordinates;

   public GPSCoordinateValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   public void parse() throws ParseException {
      if (this.input instanceof GPSCoordinate) {
         this.gpsCoordinates = (GPSCoordinate)this.input;
      }
   }

   public GPSCoordinate getParsedObject() throws ParseException {
      if (this.gpsCoordinates == null) {
         this.parse();
      }

      return this.gpsCoordinates;
   }

   @Override
   public boolean compare() throws ValidationException, ParseException {
      OPERATOR operator = this.rule.getOperator();
      if (operator != null) {
         GPSCoordinate inputValue = this.gpsCoordinates;
         GPSCoordinate referenceValue = (GPSCoordinate)this.rule.getReference();
         switch (operator) {
            case EQUAL_TO:
               return inputValue.equals(referenceValue);
            case NOT_EQUAL:
               return !inputValue.equals(referenceValue);
            default:
               return true;
         }
      } else {
         return true;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
