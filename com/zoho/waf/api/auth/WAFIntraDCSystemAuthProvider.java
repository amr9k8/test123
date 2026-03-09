package com.zoho.waf.api.auth;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFSystemAuthUtil;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.jwt.RSAAlgorithm;
import com.zoho.waf.api.protection.AuthenticationRule;
import com.zoho.waf.api.protection.AuthorizationRule;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import java.security.Principal;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Hex;

public class WAFIntraDCSystemAuthProvider implements AuthenticationProvider, AuthorizationProvider {
   private static final Logger LOGGER = Logger.getLogger(WAFIntraDCSystemAuthProvider.class.getName());
   private static final String WAF_SYSTEM = "waf_system";
   private static Hex hexCodec = new Hex();
   private static final long DEFAULT_TOKEN_EXPIRY_TIME = 600000L;
   private static final String AUTHORIZATION = "Authorization";
   private static final String SYSTEM_AUTHORIZATION = "ZS-SystemAuthorization";

   @Override
   public boolean authenticate(AuthenticationRule authenticationRule, AuthenticateAPI input) throws APIValidationException {
      if (input instanceof HttpRequestDefinition) {
         var request = (HttpRequestDefinition & AuthenticateAPI)input;
         String iscToken = this.getSystemAuthTokenFromInput(request);
         if (iscToken == null) {
            LOGGER.log(Level.SEVERE, "System auth token not found ");
            throw new APIValidationException(APIValidationErrorCode.SYSTEM_AUTH_TOKEN_NOT_FOUND);
         }

         SystemAuthToken token = new SystemAuthToken(iscToken);
         if (!token.isValid()) {
            LOGGER.log(Level.SEVERE, "System auth token is not valid ");
            throw new APIValidationException(APIValidationErrorCode.INVALID_SYSTEM_AUTH_TOKEN);
         }

         boolean isExpired = this.isExpiredToken(token);
         if (isExpired) {
            LOGGER.log(Level.SEVERE, "System auth token is expired ");
            throw new APIValidationException(APIValidationErrorCode.SYSTEM_AUTH_TOKEN_EXPIRED);
         }

         String pubKeyStr = this.getServicePublicKey(request, token);
         if (pubKeyStr == null) {
            LOGGER.log(Level.SEVERE, "System auth public key not found ");
            throw new APIValidationException(APIValidationErrorCode.SYSTEM_AUTH_PUBLIC_KEY_NOT_FOUND);
         }

         try {
            boolean check = this.verify(pubKeyStr, token);
            if (check) {
               SystemPrincipal systemPrincipal = new SystemPrincipal(token, token.getPayload().getClientId(), token.getIssuer());
               ((AuthenticateAPI)request).setUserPrincipal(systemPrincipal);
               return true;
            }
         } catch (Exception var10) {
            LOGGER.log(Level.SEVERE, "System auth token validation failed. Exception {0}", var10.getMessage());
            throw new APIValidationException(APIValidationErrorCode.SYSTEM_AUTH_VALIDATION_FAILED);
         }
      }

      LOGGER.log(Level.SEVERE, "System auth token validation failed");
      return false;
   }

   String getServicePublicKey(HttpRequestDefinition request, SystemAuthToken token) {
      return WAFSystemAuthUtil.getServicePublicKey(token.getIssuer(), null);
   }

   String getSystemAuthTokenFromInput(HttpRequestDefinition request) {
      String authorizationValue = request.getHeader("ZS-SystemAuthorization");
      if (authorizationValue == null) {
         authorizationValue = request.getHeader("Authorization");
      }

      if (WAFCommonUtil.isValid(authorizationValue)) {
         AuthHeader authHeader = new AuthHeader(authorizationValue);
         if ("SystemAuth".equals(authHeader.getScheme())) {
            return authHeader.getCredential();
         }
      }

      return null;
   }

   protected boolean verify(String pubKeyStr, SystemAuthToken token) throws Exception {
      byte[] pubKeyBytes = (byte[])hexCodec.decode(pubKeyStr);
      X509EncodedKeySpec pubKeySpec = new X509EncodedKeySpec(pubKeyBytes);
      PublicKey publicKey = WAFSystemAuthUtil.getKeyFactory().generatePublic(pubKeySpec);
      RSAAlgorithm alg = new RSAAlgorithm(publicKey);
      return alg.verify(token.getSignature(), token.getHeaderWithPayload(), WAFSystemAuthUtil.getTokenVerificationAlgorithm());
   }

   private boolean isExpiredToken(SystemAuthToken token) {
      long diffTime = Math.abs(System.currentTimeMillis() - token.getIssuedAt());
      if (diffTime > WAFSystemAuthUtil.getTokenExpiryTime()) {
         LOGGER.log(
            Level.WARNING,
            "System auth token generated time : {0}, expiry time : {1}, diff time : {2}",
            new Object[]{token.getIssuedAt(), WAFSystemAuthUtil.getTokenExpiryTime(), diffTime}
         );
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean authorize(AuthorizationRule authorizationRule, AuthenticateAPI input, WAFAppHttpAPI httpAP) {
      if (input instanceof HttpRequestDefinition) {
         Principal principal = input.getUserPrincipal();
         if (principal != null && PRINCIPAL_TYPE.SYSTEM.name().equals(authorizationRule.getPrincipal()) && principal instanceof SystemPrincipal) {
            if (!this.isAllowed(authorizationRule, principal)) {
               return false;
            }

            if (((HttpRequestDefinition)input).getRemoteAddr().equals(((SystemPrincipal)principal).getSystemID())) {
               return true;
            }
         }
      }

      return false;
   }

   boolean isAllowed(AuthorizationRule authorizationRule, Principal principal) {
      List<String> permissions = authorizationRule.getPermissions();
      if (!permissions.contains("all") && !permissions.contains(((SystemPrincipal)principal).getRemoteServiceName())) {
         return false;
      } else {
         Token token = ((WAFPrincipal)principal).getToken();
         String audience = ((SystemAuthToken)token).getPayload().getAudience();
         if (audience != null) {
            String appName = null;

            try {
               appName = WAFAgentProxy.getInstance().getWAFApp().getName();
            } catch (WAFAgentException var8) {
               return false;
            }

            return audience.equals(appName);
         } else {
            return true;
         }
      }
   }

   @Override
   public String getProviderName() {
      return "waf_system";
   }
}
