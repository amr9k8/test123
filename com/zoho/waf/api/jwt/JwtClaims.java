package com.zoho.waf.api.jwt;

import com.zoho.waf.util.EncodeUtil;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

public class JwtClaims {
   protected JSONObject claims;

   public JwtClaims() {
      this.claims = new JSONObject();
   }

   public JwtClaims(JSONObject claims) {
      this.claims = claims;
   }

   public void addClaim(String key, Object value) {
      this.claims.put(key, value);
   }

   public String getClaim(String key) {
      return this.claims.has(key) ? this.claims.getString(key) : null;
   }

   public long getClaimAsLong(String key) {
      return this.claims.getLong(key);
   }

   public String getEncodedString() {
      String data = this.claims.toString();
      return EncodeUtil.base64UrlEncode(data.getBytes(StandardCharsets.UTF_8));
   }
}
