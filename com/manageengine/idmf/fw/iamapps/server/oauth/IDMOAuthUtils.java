package com.manageengine.idmf.fw.iamapps.server.oauth;

import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthTokenHandler;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.RandomStringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMOAuthUtils {
   private static final Logger LOGGER = Logger.getLogger(IDMOAuthUtils.class.getName());

   public static String generateClientID() {
      try {
         return RandomStringUtils.random(25, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789");
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateClientID :: ", (Throwable)var1);
         return null;
      }
   }

   public static String generateClientSecret() {
      try {
         return RandomStringUtils.random(40, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_");
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateClientSecret :: ", (Throwable)var1);
         return null;
      }
   }

   public static String generateKeyID() {
      try {
         return RandomStringUtils.random(25, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789");
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateKeyID :: ", (Throwable)var1);
         return null;
      }
   }

   public static KeyPair getKeyPair(String algorithm) {
      try {
         if (algorithm.startsWith("RS")) {
            int shaByte = Integer.parseInt(algorithm.replace("RS", ""));
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
            keyPairGenerator.initialize(shaByte * 8);
            return keyPairGenerator.genKeyPair();
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred at getKeyPair :: ", (Throwable)var4);
      }

      return null;
   }

   public static String getHash(String token) {
      String hashStr = null;

      try {
         MessageDigest md = MessageDigest.getInstance("SHA-256");
         byte[] msgDigestBytes = md.digest(token.getBytes(StandardCharsets.UTF_8));
         byte[] hash = new byte[msgDigestBytes.length / 2];

         for (int i = 0; i < msgDigestBytes.length / 2; i++) {
            hash[i] = msgDigestBytes[i];
         }

         hashStr = Base64.getUrlEncoder().encodeToString(hash);
         return hashStr.replace("=", "");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at getHash :: ", (Throwable)var6);
         return hashStr;
      }
   }

   public static String getIssuer(String configIdentifier) {
      String issuerValue = null;

      try {
         IDMAPIFactory.getInstance();
         issuerValue = IDMAPIFactory.getIdmApplicationsImpl().getProductAccessURL();
         issuerValue = issuerValue + "/sso/oauth/" + configIdentifier;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred at getIssuer :: ", (Throwable)var3);
      }

      return issuerValue;
   }

   public static Long getVersion() {
      return 1L;
   }

   public static JSONObject generateAuthCode() {
      JSONObject authCodeObj = new JSONObject();

      try {
         String authCode = RandomStringUtils.random(18, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_");
         String c_hash = getHash(authCode);
         authCodeObj.put("AUTH_CODE", authCode);
         authCodeObj.put("C_HASH", c_hash);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateAuthCode :: ", (Throwable)var3);
      }

      return authCodeObj;
   }

   public static JSONObject generateAccessToken(
      Long appConfigId, String clientId, Long accessTokenLifeTime, JSONObject userObj, String configIdentifier, JSONArray accessTokenClaims
   ) {
      JSONObject accessTokenObj = new JSONObject();

      try {
         JSONObject payLoad = new JSONObject();
         String jti = RandomStringUtils.random(25, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789");
         Long genTime = System.currentTimeMillis() / 1000L;
         payLoad.put("iat", genTime);
         payLoad.put("exp", genTime + accessTokenLifeTime);
         payLoad.put("iss", getIssuer(configIdentifier));
         payLoad.put("aud", getIssuer(configIdentifier));
         payLoad.put("ver", getVersion());
         payLoad.put("jti", jti);
         payLoad.put("cid", clientId);
         payLoad.put("uid", userObj.getLong("uid"));
         payLoad.put("sub", userObj.getString("sub"));
         if (!JSONUtil.isNullOrEmpty(accessTokenClaims)) {
            for (int i = 0; i < accessTokenClaims.length(); i++) {
               String claimName = accessTokenClaims.getString(i);
               if (userObj.has(claimName)) {
                  payLoad.put(claimName, userObj.get(claimName));
               }
            }
         }

         JSONArray scopeArray = new JSONArray();
         scopeArray.put("openid");
         payLoad.put("scp", scopeArray);
         String accessToken = IDMOAuthTokenHandler.signToken(payLoad, appConfigId);
         String at_hash = getHash(accessToken);
         accessTokenObj.put("ACCESS_TOKEN", accessToken);
         accessTokenObj.put("JTI", jti);
         accessTokenObj.put("AT_HASH", at_hash);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateAccessToken :: ", (Throwable)var13);
      }

      return accessTokenObj;
   }

   public static JSONObject generateIDToken(
      Long appConfigId,
      String clientId,
      String nonce,
      String c_hash,
      String at_hash,
      String authType,
      Long authTime,
      JSONObject userObj,
      String configIdentifier,
      JSONArray idTokenClaims,
      JSONArray customIdTokenClaims
   ) {
      JSONObject idTokenObj = new JSONObject();

      try {
         JSONObject payLoad = new JSONObject();
         Long genTime = System.currentTimeMillis() / 1000L;
         String jti = RandomStringUtils.random(25, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789");
         payLoad.put("iat", genTime);
         payLoad.put("exp", genTime + 3600L);
         payLoad.put("iss", getIssuer(configIdentifier));
         payLoad.put("aud", clientId);
         payLoad.put("ver", getVersion());
         payLoad.put("jti", jti);
         payLoad.put("amr", new JSONArray().put(authType));
         payLoad.put("auth_time", authTime);
         if (nonce != null) {
            payLoad.put("nonce", nonce);
         }

         if (c_hash != null) {
            payLoad.put("c_hash", c_hash);
         }

         if (at_hash != null) {
            payLoad.put("at_hash", at_hash);
         }

         payLoad.put("sub", userObj.getString("sub"));
         if (!JSONUtil.isNullOrEmpty(idTokenClaims)) {
            for (int i = 0; i < idTokenClaims.length(); i++) {
               String claimName = idTokenClaims.getString(i);
               if (userObj.has(claimName)) {
                  payLoad.put(claimName, userObj.get(claimName));
               }
            }
         }

         if (!JSONUtil.isNullOrEmpty(customIdTokenClaims)) {
            for (int ix = 0; ix < customIdTokenClaims.length(); ix++) {
               String claimName = customIdTokenClaims.getString(ix);
               if (userObj.has(claimName)) {
                  payLoad.put(claimName, userObj.get(claimName));
               }
            }
         }

         String idToken = IDMOAuthTokenHandler.signToken(payLoad, appConfigId);
         idTokenObj.put("ID_TOKEN", idToken);
         idTokenObj.put("JTI", jti);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateIDToken :: ", (Throwable)var17);
      }

      return idTokenObj;
   }

   public static JSONObject generateRefreshToken() {
      JSONObject refreshTokenObj = new JSONObject();

      try {
         String refreshToken = RandomStringUtils.random(50, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_");
         refreshTokenObj.put("REFRESH_TOKEN", refreshToken);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateRefreshToken :: ", (Throwable)var2);
      }

      return refreshTokenObj;
   }

   public static boolean verifyCodeChallenge(String codeVerifier, String algorithm, String oldCodeChallenge) {
      Boolean result = false;

      try {
         if (algorithm.equalsIgnoreCase("plain")) {
            result = codeVerifier.equals(oldCodeChallenge);
         } else if (algorithm.equalsIgnoreCase("S256")) {
            byte[] bytes = codeVerifier.getBytes();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(bytes, 0, bytes.length);
            byte[] digest = md.digest();
            String newCodeChallenge = org.apache.commons.codec.binary.Base64.encodeBase64URLSafeString(digest);
            result = newCodeChallenge.equals(oldCodeChallenge);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error occurred at verifyCodeChallenge :: ", (Throwable)var8);
      }

      return result;
   }
}
