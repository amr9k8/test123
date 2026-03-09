package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.IPParser;
import com.zoho.waf.core.parser.Parser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.IPRule;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.IP;
import com.zoho.waf.core.type.def.IPDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.IPUtil;
import com.zoho.waf.util.MapUtil;
import com.zoho.waf.util.WAFCommonUtil;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IPValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(IPValidator.class.getName());
   private Object rangeinput;
   private IPDefinition ip;
   private IPRule ipRule;

   public IPValidator(ValueRule rule, Object input) {
      super(rule, input);
      this.ipRule = (IPRule)rule;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof IP) {
         this.ip = (IP)this.input;
      } else {
         if (this.input == null) {
            LOGGER.log(Level.WARNING, "IP is null : {0}", this.input);
            throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED);
         }

         try {
            Parser ipParser = this.rule.getRuleEngineManager().getParserInstance(super.valueRule.getAssociatedType(), this.input.toString());
            this.ip = (IP)ipParser.parse();
         } catch (Exception var2) {
            throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED).setCause(var2);
         }
      }
   }

   public IPDefinition getParsedObject() throws ParseException {
      if (this.ip == null) {
         this.parse();
      }

      return this.ip;
   }

   @Override
   public boolean validateInput() throws ValidationException, ParseException, RuleException {
      Boolean isMatched = null;
      if (!MapUtil.isNotEmpty(this.valueRule.getPropertyRules()) && this.valueRule.getOperator() == null) {
         this.result = new ValidationResult(this, false);
      } else {
         isMatched = super.validateInput();
         if (!isMatched) {
            return isMatched;
         }
      }

      IP inputIPAsObj = (IP)this.getParsedObject();
      long inputIPAsLong = inputIPAsObj.getIPv4AsLong();
      if (this.ipRule.getIP() != -1L) {
         isMatched = this.ipRule.getIP() == inputIPAsLong;
      } else if (this.ipRule.getIPGroupID() != -1L) {
         isMatched = this.rule.getRuleEngineManager().ipGroupContains(this.ipRule.getIPGroupID(), inputIPAsObj);
      }

      if (isMatched == null) {
         LOGGER.log(Level.WARNING, "Invalid Ip Rule. Ip Rule:{0} ", this.valueRule);
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      } else {
         if (isMatched) {
            if (this.result.getValidatedObject() == null) {
               this.result.setValidatedObject(this.getParsedObject());
            }

            this.result.setMatched(true);
         }

         return isMatched;
      }
   }

   @Override
   protected Comparable getInputForRangeCheck() throws ParseException {
      if (this.getParsedObject() instanceof IP) {
         IP agentIP = (IP)this.getParsedObject();
         InetAddress inetAddress = agentIP.getInetAddress();
         if (inetAddress instanceof Inet4Address) {
            this.rangeinput = IPUtil.ipv4ToLong(inetAddress.getAddress());
            return (Comparable)this.rangeinput;
         }

         if (inetAddress instanceof Inet6Address) {
            this.rangeinput = IPUtil.ipv6ToBigint(inetAddress.getAddress());
            return (Comparable)this.rangeinput;
         }
      }

      return null;
   }

   @Override
   protected boolean valueInReferenceList(Object reference, String inputAsString) throws RuleException {
      if (reference instanceof List) {
         return super.valueInReferenceList(reference, inputAsString);
      } else {
         long refId = WAFCommonUtil.toLong(reference);

         try {
            IPParser parser = (IPParser)this.ipRule.getRuleEngineManager().getParserInstance(TypeDefinition.TYPE.IP, inputAsString);
            return this.rule.getRuleEngineManager().ipGroupContains(refId, (IP)parser.parse());
         } catch (Exception var6) {
            throw new RuleException(RuleErrorCode.PARSE_FAILED, var6);
         }
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
