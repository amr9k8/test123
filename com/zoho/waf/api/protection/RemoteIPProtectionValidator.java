package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.core.type.IP;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RemoteIPProtectionValidator extends APIProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(RemoteIPProtectionValidator.class.getName());
   private static final String TOR_IP_ACCESS_BLOCKED = "Tor IP Access Blocked";
   private static final String MALICIOUS_IP_ACCESS_BLOCKED = "Malicious IP Access Blocked";
   public static final String GREY_LISTED_REMOTE_IP_EVENT_NAME = "Grey Listed Remote IP";
   public static final String BLACK_LISTED_REMOTE_IP_EVENT_NAME = "Black Listed Remote IP";
   public static final String NON_WHITE_LISTED_REMOTE_IP_EVENT_NAME = "Non White Listed Remote IP";
   private RemoteIPProtectionRule config;
   WAFAgentProxy agentProxy;

   public RemoteIPProtectionValidator(WAFAgentProxy agentProxy, RemoteIPProtectionRule config, HttpAPIDefinition apiDefinition) {
      super(config, apiDefinition);
      this.agentProxy = agentProxy;
      this.config = config;
   }

   @Override
   public boolean checkProtection() throws APIParseException, APIValidationException, RuleException {
      String remoteIP = this.apiDefinition.getRemoteAddr();
      String uri = this.apiDefinition.getPath();
      String method = this.apiDefinition.getMethod();
      Rule remoteIpRule = this.config.getRemoteIPRule();
      IP ip = new IP(remoteIP, this.agentProxy);
      if (this.config.isBlockTorAccess() && ip.isTor()) {
         LOGGER.log(Level.SEVERE, "API via tor access is not allowed. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
         AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Tor IP Access Blocked", this.apiDefinition);
         WAFAPITransaction.getInstance().trackBlockedEvent(apiAccessEvent);
         throw new APIValidationException(APIValidationErrorCode.TOR_ACCESS_NOT_ALLOWED);
      } else if (this.config.isInternal() && !ip.isInternal()) {
         LOGGER.log(Level.SEVERE, "External Ips are not allowed ,Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
         throw new APIValidationException(APIValidationErrorCode.EXTERNAL_IP_NOT_ALLOWED);
      } else if (this.config.isBlockMalicious() && ip.isMalicious()) {
         LOGGER.log(Level.SEVERE, "Malicious Ip not allowed ,Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
         AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Malicious IP Access Blocked", this.apiDefinition);
         WAFAPITransaction.getInstance().trackBlockedEvent(apiAccessEvent);
         throw new APIValidationException(APIValidationErrorCode.MALICIOUS_IP_NOT_ALLOWED);
      } else if (remoteIpRule != null) {
         try {
            return Validator.validate(remoteIpRule, ip).isMatched();
         } catch (ParseException var7) {
            LOGGER.log(
               Level.SEVERE,
               "Remote IP parsing failed with exception. Http API : {0}, Method : {1}, Remote-IP: {2}, exception {3}",
               new Object[]{uri, method, remoteIP, var7}
            );
            throw new APIParseException(ParseErrorCode.REMOTE_IP_PARSING_FAILED, var7);
         } catch (ValidationException var8) {
            LOGGER.log(
               Level.SEVERE,
               "Remote IP validation failed with exception. Http API : {0}, Method : {1}, Remote-IP: {2}, exception {3}",
               new Object[]{uri, method, remoteIP, var8}
            );
            throw new APIValidationException(APIValidationErrorCode.REMOTE_IP_VALIDATION_FAILED);
         }
      } else {
         return true;
      }
   }
}
