package com.zoho.waf.api.jwt;

import org.json.JSONObject;

public class JwtPayload extends JwtClaims {
   public JwtPayload() {
   }

   public JwtPayload(JSONObject payload) {
      super(payload);
   }

   public String getIssuer() {
      return this.getClaim(JwtConstants.PayloadClaims.ISSUER.getValue());
   }

   public String getSubject() {
      return this.getClaim(JwtConstants.PayloadClaims.SUBJECT.getValue());
   }

   public String getAudience() {
      return this.getClaim(JwtConstants.PayloadClaims.AUDIENCE.getValue());
   }

   public long getExpirationTime() {
      return this.getClaimAsLong(JwtConstants.PayloadClaims.EXPIRATION_TIME.getValue());
   }

   public long getNotBefore() {
      return this.getClaimAsLong(JwtConstants.PayloadClaims.NOT_BEFORE.getValue());
   }

   public long getIssuedAt() {
      return this.getClaimAsLong(JwtConstants.PayloadClaims.ISSUED_AT.getValue());
   }

   public String getClientId() {
      return this.getClaim(JwtConstants.PayloadClaims.CLIENT_ID.getValue());
   }

   public String getDcName() {
      return this.getClaim(JwtConstants.PayloadClaims.DC_NAME.getValue());
   }
}
