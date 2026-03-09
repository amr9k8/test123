package com.zoho.waf.api.jwt;

import org.json.JSONObject;

public class JwtHeader extends JwtClaims {
   public JwtHeader() {
   }

   public JwtHeader(JSONObject header) {
      super(header);
   }

   public String getType() {
      return this.getClaim(JwtConstants.HeaderClaims.TYPE.getValue());
   }

   public String getAlgorithm() {
      return this.getClaim(JwtConstants.HeaderClaims.ALGORITHM.getValue());
   }
}
