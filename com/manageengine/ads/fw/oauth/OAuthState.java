package com.manageengine.ads.fw.oauth;

import com.manageengine.ads.fw.common.util.AssertionUtil;
import com.manageengine.ads.fw.security.CipherUtil;
import java.security.PublicKey;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import org.apache.commons.codec.binary.Base64;

public class OAuthState {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private String param;
   private String replyUrl;

   public OAuthState() {
      this.param = null;
      this.replyUrl = null;
   }

   public OAuthState(String param) {
      this.param = param;
      this.replyUrl = null;
   }

   public OAuthState(String param, String replyUrl) {
      this.param = param;
      this.replyUrl = replyUrl;
   }

   public static OAuthState parse(String state) {
      return new OAuthState(state);
   }

   public String getParam() {
      return this.param;
   }

   public String toEncryptedState() throws Exception {
      AssertionUtil.isNotNull(this.replyUrl);
      String state = this.replyUrl + " " + this.param;
      PublicKey publicKey = CipherUtil.getPublicKey("modernMailServerOAuthPublicKey.crt");
      return encrypt(state, publicKey);
   }

   private static String encrypt(String plainText, PublicKey publicKey) {
      String cipherText = null;

      try {
         Cipher cipher = Cipher.getInstance("RSA");
         cipher.init(1, publicKey);
         cipherText = Base64.encodeBase64URLSafeString(cipher.doFinal(plainText.getBytes("UTF-8")));
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in RSA Encryption" + var4.getMessage(), (Throwable)var4);
      }

      return cipherText;
   }
}
