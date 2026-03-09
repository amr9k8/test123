package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.parser.geoip.ZohoGeoIPParser;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.GeoIP;
import com.zoho.waf.core.type.def.GeoIPDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GeoIPValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(GeoIPValidator.class.getName());
   private GeoIPDefinition geoIp;

   public GeoIPValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof GeoIPDefinition) {
         this.geoIp = (GeoIPDefinition)this.input;
      } else if (this.input instanceof String) {
         String key = (String)this.input;

         try {
            this.geoIp = ((ZohoGeoIPParser)this.valueRule.getRuleEngineManager().getParserInstance(TypeDefinition.TYPE.GEO_IP, key).parse()).getGeoIP();
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception while parsing the ip : {0}, message : {1}", new Object[]{key, var3.getMessage()});
            throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED, var3);
         }
      }
   }

   public GeoIPDefinition getParsedObject() throws ParseException {
      if (this.geoIp == null) {
         this.parse();
      }

      return this.geoIp;
   }

   @Override
   protected boolean compare() throws ValidationException, ParseException {
      OPERATOR operator = this.rule.getOperator();
      if (operator != null) {
         GeoIP inputValue = (GeoIP)this.geoIp;
         GeoIP referenceValue = (GeoIP)this.rule.getReference();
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
