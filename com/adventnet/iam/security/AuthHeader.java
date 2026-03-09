package com.adventnet.iam.security;

import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthHeader {
   private static final Logger LOGGER = Logger.getLogger(AuthHeader.class.getName());
   public static final String SCHEME_CREDENTIAL_DELIMITER = "\\s";
   private String scheme = null;
   private String credential = null;

   public AuthHeader(String header) {
      header = header.trim();
      String[] authorizationValues = header.split("\\s");
      int length = authorizationValues.length;
      if (length == 2) {
         this.scheme = authorizationValues[0];
         this.credential = authorizationValues[1];
      } else {
         LOGGER.log(Level.SEVERE, "Authorization Header with invalid value passed. Length after split : {0}", length);
      }
   }

   public String getScheme() {
      return this.scheme;
   }

   public String getCredential() {
      return this.credential;
   }
}
