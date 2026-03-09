package com.zoho.waf.api.jwt;

import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SignatureException;
import java.util.Map;
import java.util.Map.Entry;

public class JwtGenerator {
   private JwtHeader header;
   private JwtPayload payload;

   public JwtGenerator(JwtGenerator.Builder builder) {
      this.header = builder.header;
      this.payload = builder.payload;
   }

   public String sign(RSAAlgorithm alg) throws InvalidKeyException, NoSuchAlgorithmException, SignatureException {
      String encodedHeader = this.header.getEncodedString();
      String encodedPayload = this.payload.getEncodedString();
      String signature = alg.sign(encodedHeader + "." + encodedPayload, this.header.getAlgorithm());
      return encodedHeader + "." + encodedPayload + "." + signature;
   }

   public static JwtGenerator.Builder newBuilder() {
      return new JwtGenerator.Builder();
   }

   public static class Builder {
      private JwtHeader header = new JwtHeader();
      private JwtPayload payload = new JwtPayload();

      public Builder() {
         this.initDefaultClaims();
      }

      private JwtGenerator.Builder initDefaultClaims() {
         this.setAlgorithm(JwtConstants.Algorithm.RS256);
         this.setType("JWT");
         return this;
      }

      public JwtGenerator.Builder setAlgorithm(JwtConstants.Algorithm algorithm) {
         this.header.addClaim(JwtConstants.HeaderClaims.ALGORITHM.getValue(), algorithm.getValue());
         return this;
      }

      public JwtGenerator.Builder setType(String type) {
         this.header.addClaim(JwtConstants.HeaderClaims.TYPE.getValue(), type);
         return this;
      }

      public JwtGenerator.Builder setIssuer(String type) {
         this.payload.addClaim(JwtConstants.PayloadClaims.ISSUER.getValue(), type);
         return this;
      }

      public JwtGenerator.Builder setSubject(String type) {
         this.payload.addClaim(JwtConstants.PayloadClaims.SUBJECT.getValue(), type);
         return this;
      }

      public JwtGenerator.Builder setAudience(String type) {
         this.payload.addClaim(JwtConstants.PayloadClaims.AUDIENCE.getValue(), type);
         return this;
      }

      public JwtGenerator.Builder setExpirationTime(long time) {
         this.payload.addClaim(JwtConstants.PayloadClaims.EXPIRATION_TIME.getValue(), time);
         return this;
      }

      public JwtGenerator.Builder setNotBefore(long time) {
         this.payload.addClaim(JwtConstants.PayloadClaims.NOT_BEFORE.getValue(), time);
         return this;
      }

      public JwtGenerator.Builder setIssuedAt(long time) {
         this.payload.addClaim(JwtConstants.PayloadClaims.ISSUED_AT.getValue(), time);
         return this;
      }

      public JwtGenerator.Builder setClientId(String clientId) {
         this.payload.addClaim(JwtConstants.PayloadClaims.CLIENT_ID.getValue(), clientId);
         return this;
      }

      public JwtGenerator.Builder setDcName(String dcName) {
         this.payload.addClaim(JwtConstants.PayloadClaims.DC_NAME.getValue(), dcName);
         return this;
      }

      public JwtGenerator.Builder setHeaderClaims(Map<String, Object> headerClaims) {
         if (headerClaims == null) {
            return this;
         } else {
            for (Entry<String, Object> entry : headerClaims.entrySet()) {
               this.header.addClaim(entry.getKey(), entry.getValue());
            }

            return this;
         }
      }

      public JwtGenerator.Builder setPayloadClaims(Map<String, Object> payloadClaims) {
         if (payloadClaims == null) {
            return this;
         } else {
            for (Entry<String, Object> entry : payloadClaims.entrySet()) {
               this.payload.addClaim(entry.getKey(), entry.getValue());
            }

            return this;
         }
      }

      public JwtGenerator build() {
         return new JwtGenerator(this);
      }
   }
}
