package com.zoho.waf.api.jwt;

public class JwtConstants {
   public static final String JWT_TYPE = "JWT";

   public static enum Algorithm {
      MD5("MD5withRSA"),
      RS256("SHA256withRSA"),
      MD5withRSA("MD5withRSA"),
      SHA256withRSA("SHA256withRSA");

      private String algorithm;

      private Algorithm(String algorithm) {
         this.algorithm = algorithm;
      }

      public String getValue() {
         return this.algorithm;
      }

      // $VF: synthetic method
      private static JwtConstants.Algorithm[] $values() {
         return new JwtConstants.Algorithm[]{MD5, RS256, MD5withRSA, SHA256withRSA};
      }
   }

   public static enum HeaderClaims {
      ALGORITHM("alg"),
      TYPE("typ");

      String value;

      private HeaderClaims(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static JwtConstants.HeaderClaims[] $values() {
         return new JwtConstants.HeaderClaims[]{ALGORITHM, TYPE};
      }
   }

   public static enum PayloadClaims {
      ISSUER("iss"),
      SUBJECT("sub"),
      AUDIENCE("aud"),
      EXPIRATION_TIME("exp"),
      NOT_BEFORE("nbf"),
      ISSUED_AT("iat"),
      JWT_ID("jti"),
      SCOPE("scope"),
      CLIENT_ID("client_id"),
      DC_NAME("dc_name");

      String value;

      private PayloadClaims(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static JwtConstants.PayloadClaims[] $values() {
         return new JwtConstants.PayloadClaims[]{ISSUER, SUBJECT, AUDIENCE, EXPIRATION_TIME, NOT_BEFORE, ISSUED_AT, JWT_ID, SCOPE, CLIENT_ID, DC_NAME};
      }
   }
}
