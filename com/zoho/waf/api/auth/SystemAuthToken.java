package com.zoho.waf.api.auth;

import com.zoho.waf.api.jwt.JwtHeader;
import com.zoho.waf.api.jwt.JwtPayload;
import com.zoho.waf.util.EncodeUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SystemAuthToken implements Token {
   private static final Logger LOGGER = Logger.getLogger(SystemAuthToken.class.getName());
   private String iscToken;
   private JwtHeader header;
   private JwtPayload payload;
   private String signature;

   public SystemAuthToken(String iscToken) {
      this.iscToken = iscToken;
   }

   @Override
   public String getValue() {
      return this.iscToken;
   }

   public JwtHeader getHeader() {
      return this.header;
   }

   public JwtPayload getPayload() {
      return this.payload;
   }

   public String getSignature() {
      return this.signature;
   }

   String getIssuer() {
      return this.payload != null ? this.payload.getIssuer() : null;
   }

   long getIssuedAt() {
      return this.payload != null ? this.payload.getIssuedAt() : null;
   }

   String getHeaderWithPayload() {
      String[] parts = this.iscToken.split("\\.");
      return parts[0] + "." + parts[1];
   }

   @Override
   public boolean isValid() {
      try {
         String[] parts = this.iscToken.split("\\.");
         if (parts.length == 3) {
            this.header = new JwtHeader(new JSONObject(EncodeUtil.base64UrlDecodeAsString(parts[0])));
            this.payload = new JwtPayload(new JSONObject(EncodeUtil.base64UrlDecodeAsString(parts[1])));
            this.signature = parts[2].trim();
            return this.header.getType().equals("JWT");
         }
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, "ISC token is invalid : {0}", var2.getMessage());
      }

      return false;
   }
}
