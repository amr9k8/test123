package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.core.type.IP;
import com.zoho.waf.agent.location.WAFCountryLocation;
import com.zoho.waf.agent.location.WAFLocation;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.geoip.ZohoGeoIPParser;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.IPStore;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GeoFenceProtectionValidator extends APIProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(GeoFenceProtectionValidator.class.getName());
   private static final String ANONYMOUS_IP_ACCESS_BLOCKED = "Anonymous IP Access Blocked";
   private static final String INTERNAL_IP_ACCESS_BLOCKED = "Internal IP Access Blocked";
   private static final String OUTER_GEO_FENCE_ACCESS_BLOCKED = "Outer Geo Fence Access Blocked";
   WAFAgentProxy agentProxy;
   GeoFenceProtectionRule geoFenceProtectionRule;
   Map<String, WAFLocation> portalLocation;

   public GeoFenceProtectionValidator(WAFAgentProxy agentProxy, GeoFenceProtectionRule rule, HttpAPIDefinition apiDefinition) {
      super(rule, apiDefinition);
      this.agentProxy = agentProxy;
      this.geoFenceProtectionRule = rule;
      this.portalLocation = agentProxy.getWAFPortal().getPortalLocation();
   }

   @Override
   public boolean checkProtection() throws APIValidationException, APIParseException, RuleException {
      String remoteIP = this.apiDefinition.getRemoteAddr();
      String uri = this.apiDefinition.getURI();
      String method = this.apiDefinition.getMethod();
      IP ip = new IP(remoteIP, this.agentProxy);
      if (ip.isInternal()) {
         if (this.geoFenceProtectionRule.getAllowLAN()) {
            return true;
         } else {
            LOGGER.log(
               Level.SEVERE,
               "API via Loacl Area Network access is not allowed. Http API : {0}, Method : {1}, Remote IP : {2}",
               new Object[]{uri, method, remoteIP}
            );
            AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Internal IP Access Blocked", this.apiDefinition);
            WAFAPITransaction.getInstance().trackBlockedEvent(apiAccessEvent);
            throw new APIValidationException(APIValidationErrorCode.INTERNAL_IP_NOT_ALLOWED);
         }
      } else if (this.isAnonymousIP(ip)) {
         LOGGER.log(Level.SEVERE, "API via Anonymous access is not allowed. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
         AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Anonymous IP Access Blocked", this.apiDefinition);
         WAFAPITransaction.getInstance().trackBlockedEvent(apiAccessEvent);
         throw new APIValidationException(APIValidationErrorCode.ANONYMOUS_ACCESS_NOT_ALLOWED);
      } else if (!this.checkGeoFence(ip)) {
         LOGGER.log(
            Level.SEVERE,
            "API via Outer Geo Fence access is not allowed. Http API : {0}, Method : {1}, Remote IP : {2}",
            new Object[]{this.apiDefinition.getURI(), this.apiDefinition.getMethod(), this.apiDefinition.getRemoteAddr()}
         );
         AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Outer Geo Fence Access Blocked", this.apiDefinition);
         WAFAPITransaction.getInstance().trackBlockedEvent(apiAccessEvent);
         throw new APIValidationException(APIValidationErrorCode.NON_GEO_FENCE_ACCESS_NOT_ALLOWED);
      } else {
         return true;
      }
   }

   private boolean isAnonymousIP(IP ip) {
      return ip.isTor() || ip.isProxy();
   }

   private boolean checkGeoFence(IP ip) throws APIParseException, APIValidationException {
      try {
         boolean isMatch = false;

         for (WAFLocation geoFenceLocation : this.geoFenceProtectionRule.getLocationList()) {
            WAFLocation location = this.portalLocation.get(geoFenceLocation.getName());
            if (isMatch) {
               break;
            }

            if (location instanceof WAFCountryLocation) {
               isMatch = this.countryGeoFence(ip, (WAFCountryLocation)location);
            } else {
               isMatch = this.locationGeoFence(ip, location);
            }
         }

         GeoFenceProtectionRule.ACTION_TYPE type = GeoFenceProtectionRule.ACTION_TYPE.values()[this.geoFenceProtectionRule.getAction()];
         switch (type) {
            case ALLOW:
               return isMatch;
            case BLOCK:
               return !isMatch;
            default:
               return false;
         }
      } catch (Exception var6) {
         LOGGER.log(
            Level.SEVERE,
            "Geo Fence Validation Failed with Exception occurs . Http API : {0}, Method : {1}, Remote IP : {2}, Exception : {3}",
            new Object[]{this.apiDefinition.getURI(), this.apiDefinition.getMethod(), this.apiDefinition.getRemoteAddr(), var6}
         );
         throw new APIParseException(ParseErrorCode.REMOTE_IP_PARSING_FAILED, var6);
      }
   }

   private boolean countryGeoFence(IP ip, WAFCountryLocation countryLocation) throws Exception {
      ZohoGeoIPParser ipParser = new ZohoGeoIPParser((String)ip.getValue());
      ipParser.parse();
      String countryCode = ipParser.getGeoIP().getCountryCode();
      if (countryCode.equals(countryLocation.getCountryCode())) {
         return true;
      } else if (!countryCode.contains("-") && !countryCode.contains("*") && !countryCode.contains(" ")) {
         return false;
      } else {
         LOGGER.log(
            Level.SEVERE,
            "API via Unknown IP Address access is not allowed. Http API : {0}, Method : {1}, Remote IP : {2}, Country Code For Request IP : {3}",
            new Object[]{this.apiDefinition.getURI(), this.apiDefinition.getMethod(), this.apiDefinition.getRemoteAddr(), countryCode}
         );
         AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Anonymous IP Access Blocked", this.apiDefinition);
         WAFAPITransaction.getInstance().trackBlockedEvent(apiAccessEvent);
         throw new APIValidationException(APIValidationErrorCode.ANONYMOUS_ACCESS_NOT_ALLOWED);
      }
   }

   private boolean locationGeoFence(IP ip, WAFLocation location) {
      IPStore ipStore = location.getIPStore();
      return ipStore != null ? ipStore.contains(ip) : false;
   }
}
