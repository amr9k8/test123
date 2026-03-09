package com.zoho.waf.api.jwt;

import com.zoho.waf.util.EncodeUtil;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;

public class RSAAlgorithm {
   private PrivateKey privateKey = null;
   private PublicKey publicKey = null;

   public RSAAlgorithm(PrivateKey privateKey) {
      this.privateKey = privateKey;
   }

   public RSAAlgorithm(PublicKey publicKey) {
      this.publicKey = publicKey;
   }

   public String sign(String data, String algorithm) throws NoSuchAlgorithmException, InvalidKeyException, SignatureException {
      if (this.privateKey == null) {
         throw new IllegalArgumentException("Given Private Key Value is null");
      } else {
         Signature sig = Signature.getInstance(algorithm);
         sig.initSign(this.privateKey);
         sig.update(data.getBytes(StandardCharsets.UTF_8));
         byte[] signatureBytes = sig.sign();
         return EncodeUtil.base64UrlEncode(signatureBytes);
      }
   }

   public boolean verify(String signature, String data, String algorithm) throws NoSuchAlgorithmException, InvalidKeyException, SignatureException {
      Signature sig = Signature.getInstance(algorithm);
      sig.initVerify(this.publicKey);
      sig.update(data.getBytes());
      byte[] sigToVerify = EncodeUtil.base64UrlDecode(signature);
      return sig.verify(sigToVerify);
   }
}
