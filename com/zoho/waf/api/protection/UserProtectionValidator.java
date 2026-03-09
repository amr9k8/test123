package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFUserThreatActor;
import com.zoho.waf.api.auth.UserPrincipal;
import com.zoho.waf.api.auth.WAFPrincipal;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UserProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(UserProtectionValidator.class.getName());
   private static final String THREAT_USER_BLOCK_EVENT_NAME = "Access from highly threat user encountered. access blocked";
   private static final String THREAT_USER_EVENT_NAME = "Access from user with mild threat brackground";
   private final WAFAgentProxy agentProxy;
   private final HttpAPIDefinition inputHttpAPI;

   public UserProtectionValidator(WAFAgentProxy agentProxy, HttpAPIDefinition apiDefinition) {
      this.agentProxy = agentProxy;
      this.inputHttpAPI = apiDefinition;
   }

   public boolean checkProtection() throws APIParseException, APIValidationException, RuleException {
      WAFPrincipal remoteUserPrincipal = this.inputHttpAPI.getRemoteUserPrincipal();
      if (remoteUserPrincipal instanceof UserPrincipal) {
         UserPrincipal userPrincipal = (UserPrincipal)remoteUserPrincipal;
         long userID = WAFCommonUtil.toLong(userPrincipal.getUserID());
         WAFUserThreatActor userThreatActor = this.agentProxy.getUserThreatActor(userID);
         if (userThreatActor != null) {
            if (userThreatActor.getAction().equals("BLOCK")) {
               AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Access from highly threat user encountered. access blocked", this.inputHttpAPI);
               WAFAPITransaction.getInstance().trackBlockedEvent(apiAccessEvent);
               LOGGER.log(Level.SEVERE, "Threat user \"{0}\" encountered, so blocking the request", userID);
               throw new APIValidationException(APIValidationErrorCode.THREAT_USER_ACCESS_NOT_ALLOWED);
            }

            if (userThreatActor.getAction().equals("MONITOR")) {
               AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Access from user with mild threat brackground", this.inputHttpAPI);
               WAFAPITransaction.getInstance().trackSuspectedEvent(apiAccessEvent);
            }
         }
      }

      return true;
   }
}
