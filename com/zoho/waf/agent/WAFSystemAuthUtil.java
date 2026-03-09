package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.jwt.JwtConstants;
import com.zoho.waf.api.jwt.JwtGenerator;
import com.zoho.waf.api.jwt.RSAAlgorithm;
import com.zoho.waf.internal.util.SASConfigUtil;
import com.zoho.waf.util.AccountsImplUtil;
import com.zoho.waf.util.CommonUtil;
import com.zoho.waf.util.ConfigLocationUtil;
import com.zoho.waf.util.HashUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.XMLUtil;
import java.io.File;
import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.SignatureException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

public final class WAFSystemAuthUtil {
   private static final Logger LOGGER = Logger.getLogger(WAFSystemAuthUtil.class.getName());
   private static KeyFactory keyFactory = null;
   private static String dcName = null;
   private static PrivateKey systemAuthKey;
   private static PrivateKey dcAuthKey;
   private static long tokenExpiryTime = 600000L;
   private static String tokenVerificationAlg;
   static boolean jwtSystemAuthGenerationEnabled;

   public static String generateSystemAuthToken() throws WAFAgentException {
      return generateSystemAuthToken(null);
   }

   public static String generateSystemAuthToken(String remoteServiceName) throws WAFAgentException {
      return generateSystemAuthToken(WAFAgentProxy.getInstance().getWAFApp().getName(), remoteServiceName, "", JwtConstants.Algorithm.RS256, false);
   }

   public static String generateSystemAuthToken(
      String currentServiceName, String remoteServiceName, String data, JwtConstants.Algorithm algorithm, boolean isInterDC
   ) throws WAFAgentException {
      PrivateKey privateKey = isInterDC ? getDCAuthKey() : getSystemAuthKey();
      if (privateKey == null) {
         LOGGER.log(Level.WARNING, "System auth private key not configured");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.SYSTEM_AUTH_KEY_NOT_CONFIGURED);
      } else {
         JwtGenerator.Builder builder = JwtGenerator.newBuilder();
         builder.setAlgorithm(algorithm);
         builder.setIssuer(currentServiceName);
         if (data != null) {
            builder.setSubject(data);
         }

         if (remoteServiceName != null) {
            builder.setAudience(remoteServiceName);
         }

         long currentTime = System.currentTimeMillis();
         builder.setIssuedAt(currentTime);
         String clientId = CommonUtil.getCurrentAppServerIP();
         clientId = HashUtil.getHash(clientId, HashUtil.HashType.SHA256);
         builder.setClientId(clientId);
         if (isInterDC) {
            builder.setDcName(getCurrentDCLocation());
         }

         RSAAlgorithm alg = new RSAAlgorithm(privateKey);

         try {
            return builder.build().sign(alg);
         } catch (Exception var12) {
            LOGGER.log(Level.WARNING, "System auth token generation failed. Exception {0}", var12.getMessage());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.SYSTEM_AUTH_TOKEN_GENERATION_FAILED, var12);
         }
      }
   }

   public static String generateDCSystemAuthToken() throws WAFAgentException {
      String appName = WAFAgentProxy.getInstance().getWAFApp().getName();
      return generateSystemAuthToken(appName, appName, "", JwtConstants.Algorithm.RS256, true);
   }

   static String getSignature(String serviceName, PrivateKey privateKey) throws WAFAgentException {
      return jwtSystemAuthGenerationEnabled
         ? generateSystemAuthToken(serviceName, null, "", JwtConstants.Algorithm.MD5, false)
         : signOldFormat("", serviceName, privateKey, false);
   }

   private static String signOldFormat(String data, String serviceName, PrivateKey privateKey, boolean isDC) throws WAFAgentException {
      String currentTimeStr = String.valueOf(System.currentTimeMillis());
      String signStr = WAFCommonUtil.isValid(data) ? data + currentTimeStr : currentTimeStr;

      String sStr;
      try {
         Signature rsa = Signature.getInstance("MD5withRSA");
         rsa.initSign(privateKey);
         rsa.update(signStr.getBytes());
         byte[] realSig = rsa.sign();
         sStr = HashUtil.base16Encode(realSig);
      } catch (InvalidKeyException | SignatureException | NoSuchAlgorithmException var9) {
         LOGGER.log(Level.WARNING, "System auth signature generation failed. Exception {0}", var9.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.SYSTEM_AUTH_TOKEN_GENERATION_FAILED, var9);
      }

      return !isDC
         ? getISCSignatureHash(serviceName, data, currentTimeStr, sStr)
         : getCurrentDCLocation() + "." + serviceName + "-" + currentTimeStr + "-" + sStr;
   }

   private static String getISCSignatureHash(String serviceName, String data, String currentTimeStr, String sStr) {
      return WAFCommonUtil.isValid(data) ? serviceName + "-" + data + "-" + currentTimeStr + "-" + sStr : serviceName + "-" + currentTimeStr + "-" + sStr;
   }

   public static String getServicePublicKey(String serviceName, String keyLabel) {
      return AccountsImplUtil.getServicePublicKey(serviceName, keyLabel);
   }

   public static KeyFactory getKeyFactory() throws Exception {
      if (keyFactory == null) {
         keyFactory = KeyFactory.getInstance("RSA");
      }

      return keyFactory;
   }

   private static PrivateKey getSystemAuthKey() throws WAFAgentException {
      if (systemAuthKey == null) {
         systemAuthKey = getSystemAuthPrivateKey();
      }

      return systemAuthKey;
   }

   private static PrivateKey getDCAuthKey() throws WAFAgentException {
      if (dcAuthKey == null) {
         dcAuthKey = getDCPrivateKey();
      }

      return dcAuthKey;
   }

   private static PrivateKey getSystemAuthPrivateKey() throws WAFAgentException {
      String privateKeyValue = getSystemAuthPrivateKeyAsString();
      return privateKeyValue != null ? getPrivateKeyInstance(privateKeyValue) : null;
   }

   private static String getSystemAuthPrivateKeyAsString() throws WAFAgentException {
      String iscPrivateKey = (String)SASConfigUtil.getString("internalrequest.privatekey");
      if (WAFCommonUtil.isValid(iscPrivateKey)) {
         LOGGER.log(Level.FINE, "ISC private key loaded from SAS configuration");
         return iscPrivateKey;
      } else {
         File defaultWAFProperties = ConfigLocationUtil.getDefaultWAFPropertiesFile();
         if (defaultWAFProperties.exists()) {
            Properties props = WAFCommonUtil.convertFileAsProperties(defaultWAFProperties);
            String propertyValue = props.getProperty("waf.agent.secret.key");
            if (propertyValue != null) {
               LOGGER.log(Level.FINE, "ISC private key loaded from the {0}", defaultWAFProperties.getPath());
               return propertyValue;
            }
         }

         File file = new File(ConfigLocationUtil.getAppConfDir(), "security-privatekey.xml");
         if (file.exists()) {
            try {
               Document securityDoc = XMLUtil.parse(file);
               Element securityRootElement = securityDoc.getDocumentElement();
               Element propertiesElement = XMLUtil.getFirstChildElementByTagName(securityRootElement, "properties");
               Element propertyElement = XMLUtil.getFirstChildElementByTagName(propertiesElement, "property");
               String propertyValue = XMLUtil.getAttribute(propertyElement, "value");
               if (propertyValue != null) {
                  LOGGER.log(Level.FINE, "ISC private key loaded from security-privatekey.xml \"{0}\"", file);
                  return propertyValue;
               }
            } catch (IOException | SAXException var8) {
               LOGGER.log(Level.SEVERE, "Failed to load SystemAuth Private Key from file: {0}", file);
               throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.SYSTEM_AUTH_KEY_INITIALIZATION_FAILED, var8);
            }
         }

         return null;
      }
   }

   static PrivateKey getPrivateKeyInstance(String privateKeyStr) throws WAFAgentException {
      try {
         if (privateKeyStr != null) {
            byte[] privateKeyBytes = HashUtil.base16Decode(privateKeyStr);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(privateKeyBytes));
         } else {
            return null;
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception Initializing PriVateKey: {0}", new Object[]{var2});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.SYSTEM_AUTH_KEY_INITIALIZATION_FAILED, var2);
      }
   }

   private static PrivateKey getDCPrivateKey() throws WAFAgentException {
      String dcPrivatekey = (String)SASConfigUtil.getString("interdc.privatekey");
      if (WAFCommonUtil.isValid(dcPrivatekey)) {
         LOGGER.log(Level.FINE, "Inter DC private key loaded from SAS configuration");
         return getPrivateKeyInstance(dcPrivatekey);
      } else {
         return null;
      }
   }

   private static String getCurrentDCLocation() {
      if (dcName == null) {
         String currentDCLocation = (String)SASConfigUtil.getString("current.dc.location");
         if (WAFCommonUtil.isValid(currentDCLocation)) {
            dcName = currentDCLocation;
         } else {
            currentDCLocation = (String)SASConfigUtil.getString("region.name");
            if (WAFCommonUtil.isValid(currentDCLocation)) {
               dcName = currentDCLocation;
            } else {
               dcName = System.getProperty("current.dc.location");
            }
         }
      }

      return dcName;
   }

   static void loadConfiguration(Properties properties) {
      if (properties.containsKey("isc.signature.expiry.time")) {
         tokenExpiryTime = Long.parseLong(properties.getProperty("isc.signature.expiry.time"));
      }

      String verifyAlgorithm = (String)SASConfigUtil.getString("signature.verification.algorithm");
      if (WAFCommonUtil.isValid(verifyAlgorithm)) {
         tokenVerificationAlg = verifyAlgorithm;
      } else if (properties.containsKey("signature.verification.algorithm")) {
         tokenVerificationAlg = properties.getProperty("signature.verification.algorithm");
      }

      tokenVerificationAlg = tokenVerificationAlg == null ? "MD5withRSA" : tokenVerificationAlg;
      if (properties.containsKey("enable.jwt.systemauth.token.generation")) {
         jwtSystemAuthGenerationEnabled = "true".equalsIgnoreCase(properties.getProperty("enable.jwt.systemauth.token.generation"));
      }
   }

   public static long getTokenExpiryTime() {
      return tokenExpiryTime;
   }

   public static String getTokenVerificationAlgorithm() {
      return tokenVerificationAlg;
   }
}
