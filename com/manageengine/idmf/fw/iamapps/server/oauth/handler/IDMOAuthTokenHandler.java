package com.manageengine.idmf.fw.iamapps.server.oauth.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.iamapps.server.oauth.IDMOAuthErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.lang3.EnumUtils;
import org.json.JSONObject;

public class IDMOAuthTokenHandler {
   private static final Logger LOGGER = Logger.getLogger(IDMOAuthTokenHandler.class.getName());

   public static void addTokenDetails(Long authorizationId, String token, String tokenType, String jti) {
      try {
         DataObject tokenManagerDO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row tokenManagerRow = new Row("IDMFOAuthTokenManager");
         tokenManagerRow.set("AUTHORIZATION_ID", authorizationId);
         tokenManagerRow.set("TOKEN", token);
         tokenManagerRow.set("TOKEN_TYPE", tokenType);
         tokenManagerRow.set("TOKEN_GEN_TIME", System.currentTimeMillis());
         tokenManagerRow.set("JTI", jti);
         tokenManagerDO.addRow(tokenManagerRow);
         CommonUtil.getPersistence(new boolean[0]).add(tokenManagerDO);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at addToken :: ", (Throwable)var6);
      }
   }

   public static JSONObject getTokenDetails(String token, String tokenType) throws Exception {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN"), token, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN_TYPE"), tokenType, 0));
         return getTokenDetails(crit);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred at getTokenDetails :: ", (Throwable)var3);
         return null;
      }
   }

   public static JSONObject getTokenDetails(Criteria crit) {
      JSONObject tokenDetails = new JSONObject();

      try {
         DataObject tokenDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthTokenManager", crit);
         if (!tokenDO.isEmpty()) {
            Row row = tokenDO.getFirstRow("IDMFOAuthTokenManager");
            tokenDetails.put("AUTHORIZATION_ID", (Long)row.get("AUTHORIZATION_ID"));
            tokenDetails.put("TOKEN_GEN_TIME", (Long)row.get("TOKEN_GEN_TIME"));
            tokenDetails.put("STATUS", (Boolean)row.get("STATUS"));
            tokenDetails.put("TOKEN", (String)row.get("TOKEN"));
            tokenDetails.put("TOKEN_TYPE", (String)row.get("TOKEN_TYPE"));
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred at getTokenDetails :: ", (Throwable)var4);
      }

      return tokenDetails;
   }

   public static Boolean deleteTokenDetails(String token, String tokenType) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN"), token, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN_TYPE"), tokenType, 0));
         CommonUtil.getPersistence(new boolean[0]).delete(crit);
         return true;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred at deleteTokenDetails :: ", (Throwable)var3);
         return false;
      }
   }

   public static Boolean disableTokenDetails(String token, String tokenType) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN"), token, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN_TYPE"), tokenType, 0));
         DataObject tokenDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthTokenManager", crit);
         if (!tokenDO.isEmpty()) {
            Row row = tokenDO.getFirstRow("IDMFOAuthTokenManager");
            row.set("STATUS", false);
            tokenDO.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(tokenDO);
         }

         return true;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred at deleteTokenDetails :: ", (Throwable)var5);
         return false;
      }
   }

   public static void addRefreshTokenDetails(Long authorizationId, String token) {
      try {
         DataObject authDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthAuthorizationReqBuffer", new Criteria(Column.getColumn("IDMFOAuthAuthorizationReqBuffer", "AUTHORIZATION_ID"), authorizationId, 0));
         DataObject refreshTokenDO = new WritableDataObject();
         if (authDO.containsTable("IDMFOAuthAuthorizationReqBuffer")) {
            Row authRow = authDO.getFirstRow("IDMFOAuthAuthorizationReqBuffer");
            Row refreshTokenRow = new Row("IDMFOAuthRefreshTokenManager");
            refreshTokenRow.set("TOKEN", token);
            refreshTokenRow.set("TOKEN_GEN_TIME", System.currentTimeMillis());
            refreshTokenRow.set("USER_ID", authRow.get("USER_ID"));
            refreshTokenRow.set("ENTITY_ID", authRow.get("ENTITY_ID"));
            refreshTokenRow.set("APP_CONFIG_ID", authRow.get("APP_CONFIG_ID"));
            refreshTokenRow.set("AUTHENTICATED_TIME", authRow.get("AUTHENTICATED_TIME"));
            refreshTokenRow.set("AUTHENTICATED_TYPE", authRow.get("AUTHENTICATED_TYPE"));
            refreshTokenRow.set("REQUEST_PARAMS", authRow.get("REQUEST_PARAMS"));
            refreshTokenDO.addRow(refreshTokenRow);
            CommonUtil.getPersistence(new boolean[0]).add(refreshTokenDO);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at addToken :: ", (Throwable)var6);
      }
   }

   public static JSONObject getRefreshTokenDetails(String token) {
      try {
         DataObject authDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthRefreshTokenManager", new Criteria(Column.getColumn("IDMFOAuthRefreshTokenManager", "TOKEN"), token, 0));
         new WritableDataObject();
         if (authDO.containsTable("IDMFOAuthRefreshTokenManager")) {
            Row refreshTokenRow = authDO.getFirstRow("IDMFOAuthRefreshTokenManager");
            JSONObject requestDetails = DBUtil.getRowAsJSON(refreshTokenRow);
            JSONObject requestParams = new JSONObject(requestDetails.getString("REQUEST_PARAMS"));
            if (requestParams.has("scope")) {
               requestDetails.put("SCOPE", requestParams.getString("scope"));
            }

            if (requestParams.has("response_type")) {
               requestDetails.put("RESPONSE_TYPE", requestParams.getString("response_type"));
            }

            if (requestParams.has("redirect_uri")) {
               requestDetails.put("REDIRECT_URI", requestParams.getString("redirect_uri"));
            }

            if (requestParams.has("nonce")) {
               requestDetails.put("nonce", requestParams.getString("nonce"));
            }

            return requestDetails;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at addToken :: ", (Throwable)var6);
      }

      return new JSONObject();
   }

   public static Boolean isValidRefreshToken(String token) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthRefreshTokenManager", "TOKEN"), token, 0);
         DataObject tokenDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthRefreshTokenManager", crit);
         return !tokenDO.isEmpty();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred at isValidToken :: ", (Throwable)var3);
         return false;
      }
   }

   public static Boolean isValidToken(String token, String tokenType, Long validityTime) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN"), token, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN_TYPE"), tokenType, 0));
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthTokenManager", "STATUS"), true, 0));
         if (validityTime != null) {
            Long tokenLifespan = System.currentTimeMillis() - validityTime;
            crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthTokenManager", "TOKEN_GEN_TIME"), tokenLifespan, 5));
         }

         DataObject tokenDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthTokenManager", crit);
         return !tokenDO.isEmpty();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred at isValidToken :: ", (Throwable)var5);
         return false;
      }
   }

   public static String signToken(JSONObject payLoad, Long appConfigId) {
      String tokenStr = null;

      try {
         JwtBuilder tokenBuilder = Jwts.builder();
         tokenBuilder.setPayload(payLoad.toString());
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps(appConfigId);
         String algorithm = oauthConfigProps.getString("ALGORITHM");
         if (algorithm.equals("HS256")) {
            String clientSecret = oauthConfigProps.getString("CLIENT_SECRET");
            tokenBuilder.setHeaderParam("alg", algorithm);
            tokenBuilder.setHeaderParam("type", "JWT");
            byte[] secretByte = clientSecret.getBytes();
            SecretKey secretKey = new SecretKeySpec(secretByte, 0, secretByte.length, SignatureAlgorithm.HS256.getJcaName());
            tokenBuilder.signWith(SignatureAlgorithm.HS256, secretKey);
         } else {
            JSONObject keyInfo = IDMOAuthHandler.getCurrentKeyInfo(appConfigId);
            algorithm = keyInfo.getString("ALGORITHM");
            if (algorithm.startsWith("RS")) {
               String privateKeyStr = keyInfo.getString("PRIVATE_KEY");
               byte[] data = Base64.getDecoder().decode(privateKeyStr.getBytes());
               KeyFactory keyFactory = KeyFactory.getInstance("RSA");
               PrivateKey privateKey = keyFactory.generatePrivate(new PKCS8EncodedKeySpec(data));
               tokenBuilder.setHeaderParam("alg", algorithm);
               tokenBuilder.setHeaderParam("kid", keyInfo.getString("KID"));
               tokenBuilder.setHeaderParam("type", "JWT");
               if (algorithm.equals("RS256")) {
                  tokenBuilder.signWith(SignatureAlgorithm.RS256, privateKey);
               } else if (algorithm.equals("RS384")) {
                  tokenBuilder.signWith(SignatureAlgorithm.RS384, privateKey);
               } else if (algorithm.equals("RS512")) {
                  tokenBuilder.signWith(SignatureAlgorithm.RS512, privateKey);
               }
            }
         }

         tokenStr = tokenBuilder.compact();
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Error occurred at signToken :: ", (Throwable)var11);
      }

      return tokenStr;
   }

   public static Claims verifyAndParseJWTToken(String tokenStr, JSONObject configProps) throws Exception {
      Claims claims = null;

      try {
         int index = tokenStr.indexOf(".");
         JSONObject headerObj = new JSONObject(new String(Base64.getDecoder().decode(tokenStr.substring(0, index))));
         String algorithm = headerObj.get("alg").toString();
         if (algorithm.startsWith("HS")) {
            String clientSecret = configProps.getString("CLIENT_SECRET");
            byte[] secretByte = clientSecret.getBytes();
            if (!EnumUtils.isValidEnum(SignatureAlgorithm.class, algorithm)) {
               throw new Exception(IDMOAuthErrorCode.INVALID_HS_KEY_ALGORITHM.getI18nMsg());
            }

            SecretKey secretKey = new SecretKeySpec(secretByte, 0, secretByte.length, SignatureAlgorithm.valueOf(algorithm).getJcaName());

            try {
               claims = (Claims)Jwts.parser().setSigningKey(secretKey).parseClaimsJws(tokenStr).getBody();
            } catch (Exception var13) {
               throw new Exception(IDMOAuthErrorCode.SIGNATURE_VERIFICATION_FAILED_CSJ.getI18nMsg());
            }
         } else if (algorithm.startsWith("RS")) {
            JSONObject keyInfo = IDMOAuthHandler.getOauthJWKSProps(configProps.getString("CLIENT_ID"));
            String publicKeyStr = keyInfo.getString("PUBLIC_KEY");
            byte[] data = Base64.getDecoder().decode(publicKeyStr.getBytes());
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            RSAPublicKey publicKey = (RSAPublicKey)keyFactory.generatePublic(new X509EncodedKeySpec(data));

            try {
               claims = (Claims)Jwts.parser().setSigningKey(publicKey).parseClaimsJws(tokenStr).getBody();
            } catch (Exception var12) {
               throw new Exception(IDMOAuthErrorCode.SIGNATURE_VERIFICATION_FAILED_PKJ.getI18nMsg());
            }
         }

         return claims;
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Error occurred at verifyAndParseJWTToken :: ", (Throwable)var14);
         throw new Exception(var14.getMessage());
      }
   }

   public static String validateIdToken(String oauthId, String idToken) {
      try {
         JSONObject oauthProps = IDMOAuthHandler.getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", oauthId);
         Claims claims = null;
         String errorMsg = "";

         try {
            int index = idToken.indexOf(".");
            JSONObject headerObj = new JSONObject(new String(Base64.getDecoder().decode(idToken.substring(0, index))));
            String algorithm = headerObj.get("alg").toString();
            if (algorithm.startsWith("HS")) {
               String clientSecret = oauthProps.getString("CLIENT_SECRET");
               byte[] secretByte = clientSecret.getBytes();
               if (EnumUtils.isValidEnum(SignatureAlgorithm.class, algorithm)) {
                  throw new Exception(IDMOAuthErrorCode.INVALID_HS_KEY_ALGORITHM.getI18nMsg());
               }

               SecretKey secretKey = new SecretKeySpec(secretByte, 0, secretByte.length, SignatureAlgorithm.valueOf(algorithm).getJcaName());

               try {
                  claims = (Claims)Jwts.parser().setSigningKey(secretKey).parseClaimsJws(idToken).getBody();
               } catch (Exception var15) {
                  throw new Exception(IDMOAuthErrorCode.SIGNATURE_VERIFICATION_FAILED_CSJ.getI18nMsg());
               }
            } else if (algorithm.startsWith("RS")) {
               JSONObject keyInfo = IDMOAuthHandler.getKeyInfo(oauthProps.getLong("APP_CONFIG_ID"), null, null);
               String publicKeyStr = keyInfo.getString("PUBLIC_KEY");
               byte[] data = Base64.getDecoder().decode(publicKeyStr.getBytes());
               KeyFactory keyFactory = KeyFactory.getInstance("RSA");
               RSAPublicKey publicKey = (RSAPublicKey)keyFactory.generatePublic(new X509EncodedKeySpec(data));

               try {
                  claims = (Claims)Jwts.parser().setSigningKey(publicKey).parseClaimsJws(idToken).getBody();
               } catch (Exception var14) {
                  throw new Exception(IDMOAuthErrorCode.SIGNATURE_VERIFICATION_FAILED_PKJ.getI18nMsg());
               }
            }
         } catch (Exception var16) {
            errorMsg = var16.getMessage();
            LOGGER.log(Level.SEVERE, "Error occurred at validateIdToken :: ", (Throwable)var16);
         }

         String result = "";
         if (claims != null) {
            JSONObject claim = new JSONObject();
            claim.put("aud", claims.getAudience());
            claim.put("iss", claims.getIssuer());
            claim.put("sub", claims.getSubject());
            claim.put("exp", claims.getExpiration());
            claim.put("isa", claims.getIssuedAt());
            result = claim.toString().replaceAll("\"", "");
         } else {
            result = errorMsg;
         }

         return result;
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Error occurred at validateIdToken :: ", (Throwable)var17);
         return null;
      }
   }
}
