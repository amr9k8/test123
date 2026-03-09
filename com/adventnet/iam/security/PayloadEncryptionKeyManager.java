package com.adventnet.iam.security;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public interface PayloadEncryptionKeyManager {
   String OPERATION_NOT_ALLOWED = "Operation Not Allowed";

   String getProviderName();

   String getServerPublicKey(HttpServletRequest var1, String var2, JSONObject var3) throws Exception;

   String getServerPrivateKey(HttpServletRequest var1, String var2, JSONObject var3) throws Exception;

   JSONArray getServerKeyMeta(HttpServletRequest var1) throws Exception;

   String storeClientPublicKey(HttpServletRequest var1, String var2, String var3, String var4, int var5, JSONObject var6) throws Exception;

   String getClientPublicKey(HttpServletRequest var1, String var2, JSONObject var3) throws Exception;

   default String getSymmetricKey(HttpServletRequest request, String serviceId, String keyId, JSONObject keyMetaData) throws Exception {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   default void storeSymmetricKey(HttpServletRequest request, String serviceId, String keyId, String sharedKey, int keyExpiry, JSONObject keyMetaData) throws Exception {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   default void deleteSymmetricKey(HttpServletRequest request, String serviceId, String keyId, JSONObject keyMetaData) throws Exception {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }
}
