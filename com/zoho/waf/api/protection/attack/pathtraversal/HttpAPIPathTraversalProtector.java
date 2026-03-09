package com.zoho.waf.api.protection.attack.pathtraversal;

import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.protection.attack.HttpAPIAttack;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtector;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpAPIPathTraversalProtector extends HttpAPIAttackProtector {
   private static final Logger LOGGER = Logger.getLogger(HttpAPIPathTraversalProtector.class.getName());
   private PathTraversalProtection pathTraversalProtection;
   private HttpAPIAttack uriAttack;

   public HttpAPIPathTraversalProtector(PathTraversalProtection pathTraversalProtection, HttpAPIDefinition inputHttpAPI) throws AttackProtectionException {
      super(pathTraversalProtection.getAttackProtection(), inputHttpAPI);
      this.pathTraversalProtection = pathTraversalProtection;
   }

   @Override
   protected AttackMeta getAttackMeta() {
      return AttackMeta.PATH_TRAVERSAL;
   }

   @Override
   protected AttackProtectionErrorCode getAttackBlockErrorCode() {
      return AttackProtectionErrorCode.PATH_TRAVERSAL_ATTACK_BLOCKED;
   }

   public void protectBeforeAPIAccess() throws AttackProtectionException, RuleException, APIParseException {
      if (this.pathTraversalProtection.isUriInspectEnabled()) {
         ValidationResult result;
         try {
            result = Validator.validate(this.pathTraversalProtection.getURIAttackDetectionRule(), this.inputHttpAPI.getURI());
         } catch (ParseException var3) {
            LOGGER.log(
               Level.SEVERE,
               "URI Parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}",
               new Object[]{this.inputHttpAPI.getPath(), this.inputHttpAPI.getMethod(), this.inputHttpAPI.getRemoteAddr()}
            );
            throw new APIParseException(ParseErrorCode.REQUEST_PARSING_FAILED, var3);
         } catch (ValidationException var4) {
            LOGGER.log(
               Level.SEVERE,
               "URI Validation failed. Http API : {0}, Method : {1}, Remote IP : {2}",
               new Object[]{this.inputHttpAPI.getPath(), this.inputHttpAPI.getMethod(), this.inputHttpAPI.getRemoteAddr()}
            );
            throw new AttackProtectionException(AttackProtectionErrorCode.ATTACK_PROTECTION_FAILED, var4);
         }

         if (result.isMatched()) {
            this.uriAttack = new HttpAPIAttack(
               this.getAttackMeta(), this.inputHttpAPI.getURI(), this.inputHttpAPI, HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI
            );
            if (this.attackProtection.isBlockAttack()) {
               AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Path Traversal Attack", this.inputHttpAPI);
               apiAccessEvent.setSeverity(WAFOrgEvent.SEVERITY_TYPE.HIGH);
               this.pushBlockedEvent(apiAccessEvent, this.uriAttack);
               LOGGER.log(
                  Level.SEVERE,
                  "Path Traversal Attack on Http URI Blocked.. Http API : {0}, Method : {1}, Remote IP : {2}",
                  new Object[]{this.inputHttpAPI.getPath(), this.inputHttpAPI.getMethod(), this.inputHttpAPI.getRemoteAddr()}
               );
               throw new AttackProtectionException(AttackProtectionErrorCode.PATH_TRAVERSAL_ATTACK_BLOCKED);
            }
         }
      }
   }

   public void protectAfterAPIAccess(HttpResponseDefinition response) throws RuleException, APIParseException, APIValidationException {
      if (this.uriCarriesAttack()) {
         AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Path Traversal Attack", this.inputHttpAPI);
         if (response.getStatus() == 200) {
            apiAccessEvent.setSeverity(WAFOrgEvent.SEVERITY_TYPE.CRITICAL);
         } else {
            apiAccessEvent.setSeverity(WAFOrgEvent.SEVERITY_TYPE.HIGH);
         }

         this.pushSuspectedEvent(apiAccessEvent, this.uriAttack);
      }
   }

   private boolean uriCarriesAttack() {
      return this.uriAttack != null;
   }
}
