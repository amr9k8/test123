package com.adventnet.iam.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

public class ResponsePayloadEncryptor {
   private String publicKeyStr;
   private byte[] key;
   private byte[] iv;
   public static final String ENCRYPTED_DATA = "Encrypted-Data";

   public ResponsePayloadEncryptor(String clientId, String type) {
      this.publicKeyStr = WAFPayloadEncryptionKeyManager.getPayloadEncryptionClientPublicKey(clientId);
      this.initKeyIv();
   }

   public ResponsePayloadEncryptor(String publicKeyStr) {
      this.publicKeyStr = publicKeyStr;
      this.initKeyIv();
   }

   private void initKeyIv() {
      this.key = EncryptUtil.getAESKey();
      this.iv = EncryptUtil.getAESGCMIV();
   }

   public String getEncryptionKey() throws Exception {
      byte[] keyIv = new byte[this.key.length + this.iv.length];
      ByteBuffer buffer = ByteBuffer.wrap(keyIv);
      buffer.put(this.key);
      buffer.put(this.iv);
      keyIv = buffer.array();
      return EncryptUtil.encryptEncryptionKey(keyIv, this.publicKeyStr);
   }

   public JSONObject getEncryptedPayloadWithKey(String data) throws Exception {
      JSONObject obj = new JSONObject();
      obj.put("Encrypted-Data", this.encryptPayload(data));
      obj.put("Waf-Encryption-Key", this.getEncryptionKey());
      return obj;
   }

   public String encryptPayload(String data) throws Exception {
      return this.encryptPayload(data.getBytes(StandardCharsets.UTF_8));
   }

   public String encryptPayload(byte[] data) throws Exception {
      byte[] encryptedData = EncryptUtil.encryptData(data, this.key, this.iv);
      return EncryptUtil.base64EncodeToString(encryptedData);
   }
}
