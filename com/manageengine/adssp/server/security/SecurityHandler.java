package com.manageengine.adssp.server.security;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.KeySpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.HashMap;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.xml.bind.DatatypeConverter;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class SecurityHandler {
   private static final Logger LOGGER = Logger.getLogger(SecurityHandler.class.getName());
   public static final int PRIVATE_KEY_ENCRYPTION = 1;
   public static final int PUBLIC_KEY_ENCRYPTION = 0;
   private static final String AES_CIPHER_ALGORITHM = "AES/CBC/PKCS5Padding";
   private static final String AES_SECRET_KEY_ALGORITHM = "PBKDF2WithHmacSHA256";
   private static final int AES_IV_SIZE = 128;
   private static final int AES_KEY_ITER_COUNT = 10;
   private static final int AES_KEY_SIZE = 256;
   private static String sytemEncKey = null;

   public static String decryptMessageUsingPrivateKey(byte[] message, String uniqueId) throws Exception {
      try {
         JSONObject encrypDetails = getEncryptionKeyDetails(uniqueId);
         if (encrypDetails != null && encrypDetails.has("KEY_EXP_TIME") && System.currentTimeMillis() <= encrypDetails.getLong("KEY_EXP_TIME")) {
            PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(Base64.decodeBase64(encrypDetails.optString("PRIVATE_KEY_SALT")));
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            RSAPrivateKey privateKey = (RSAPrivateKey)keyFactory.generatePrivate(keySpec);
            return decryptMessageUsingPrivateKey(privateKey, message);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured in decryptMessageUsingPrivateKey :: " + var6.getMessage(), (Throwable)var6);
      }

      return "";
   }

   public static String decryptMessageUsingPrivateKey(RSAPrivateKey privateKey, byte[] message) throws Exception {
      Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1PADDING");
      cipher.init(2, privateKey);
      return new String(cipher.doFinal(message), "UTF-8");
   }

   public static String getDecryptedPassword(Boolean is_Encrypted, String password, HttpServletRequest request) throws Exception {
      if (MobileUtil.isThisFeatureSupported(request, 145L, 141L) && is_Encrypted && password.length() > 0) {
         byte[] message = Base64.decodeBase64(password);
         password = decryptMessageUsingPrivateKey(message, (String)request.getSession().getAttribute("UNIQUE_ID"));
      }

      return password;
   }

   public static String getDecryptedPassword(Boolean is_Encrypted, String password, JSONObject requestObject) throws Exception {
      if (is_Encrypted && password.length() > 0) {
         byte[] message = Base64.decodeBase64(password);
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         password = decryptMessageUsingPrivateKey(message, (String)session.getAttribute("UNIQUE_ID"));
      }

      return password;
   }

   public static void setEncryptionKeyDetails(HttpSession session, JSONObject responseObj) throws Exception {
      KeyPair pair = generateKeyPair("RSA", 2048);
      RSAPrivateKey privateKey = (RSAPrivateKey)pair.getPrivate();
      RSAPublicKey publicKey = (RSAPublicKey)pair.getPublic();
      String publicKeyString = Base64.encodeBase64String(publicKey.getEncoded());
      String privateKeyString = Base64.encodeBase64String(privateKey.getEncoded());
      String[] keyPairs = new String[]{privateKeyString, publicKeyString};
      Long uniqueId = addSSPSecureMessagingKeysBufferDetail(keyPairs);
      session.setAttribute("UNIQUE_ID", uniqueId.toString());
      responseObj.put("PUBLIC_KEY", publicKeyString);
   }

   public static KeyPair generateKeyPair(String algorithm, int keySize) throws Exception {
      KeyPairGenerator keyGen = KeyPairGenerator.getInstance(algorithm);
      keyGen.initialize(keySize);
      return keyGen.generateKeyPair();
   }

   public static JSONObject generateServerRSAKey() throws Exception {
      JSONObject encryptionDetails = new JSONObject();
      ADSNativeHandler nativeHandler = new ADSNativeHandler();
      String[] keyPairs = nativeHandler.getRSAKeyPair();
      Long uniqueId = addSSPSecureMessagingKeysBufferDetail(keyPairs);
      encryptionDetails.put("UNIQUE_ID", uniqueId);
      encryptionDetails.put("PRIVATE_KEY", keyPairs[0]);
      encryptionDetails.put("PUBLIC_KEY", keyPairs[1]);
      return encryptionDetails;
   }

   public static String decryptSecureHashes(String uniqueId, String secKeyHash, String hData) throws Exception {
      JSONObject encrypDetails = getEncryptionKeyDetails(uniqueId);
      if (System.currentTimeMillis() > encrypDetails.getLong("KEY_EXP_TIME")) {
         return "";
      } else {
         ADSNativeHandler nativeHandler = new ADSNativeHandler();
         String secKey = nativeHandler.getDecryptedTextRSA(secKeyHash, encrypDetails.optString("PRIVATE_KEY_SALT", null), 1);
         String dataHash = nativeHandler.getDecryptedTextRSA(hData, encrypDetails.optString("PRIVATE_KEY_SALT", null), 1);
         int block_length = Integer.parseInt(dataHash.substring(dataHash.lastIndexOf(44) + 1));
         int[] encrypted_bytes = new int[block_length + 1];
         int iterator = 0;

         for (String s : dataHash.split(",")) {
            encrypted_bytes[iterator++] = Integer.parseInt(s);
         }

         return nativeHandler.getDecryptedText(encrypted_bytes, secKey);
      }
   }

   public static String getEncryptedRSAText(String data, String key, int type) throws Exception {
      ADSNativeHandler nativeHandler = new ADSNativeHandler();
      return nativeHandler.getEncryptedTextRSA(data, key, type);
   }

   public static String encryptDataUsingSystemKey(String data) throws Exception {
      if (StringUtil.isEmpty(sytemEncKey)) {
         try {
            Path path = Paths.get(System.getProperty("server.home"), "conf", "system_pub_certificate.pem");
            if (!path.toFile().exists()) {
               throw new FileNotFoundException("Public key file not found: " + path);
            }

            try (BufferedReader reader = new BufferedReader(new FileReader(path.toFile()))) {
               StringBuilder keyBuilder = new StringBuilder();

               String line;
               while ((line = reader.readLine()) != null) {
                  keyBuilder.append(line).append(System.lineSeparator());
               }

               sytemEncKey = keyBuilder.toString().trim();
            }
         } catch (Exception var16) {
            LOGGER.log(Level.SEVERE, "Exception in encryptWithSystemKey :: " + var16.getMessage(), (Throwable)var16);
         }
      }

      return getEncryptedRSAText(data, sytemEncKey, 0);
   }

   public static JSONObject getEncryptionKeyDetails(String uniqueId) {
      JSONObject keyRow = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSecureMessagingKeysBuffer", "UNIQUE_ID"), uniqueId, 0);
         DataObject o = CommonUtil.getPersistence(new boolean[0]).get("SSPSecureMessagingKeysBuffer", crit);
         Row r = null;
         if (!o.isEmpty()) {
            r = o.getFirstRow("SSPSecureMessagingKeysBuffer");
            keyRow.put("PRIVATE_KEY_SALT", (String)r.get("PRIVATE_KEY_SALT"));
            keyRow.put("PUBLIC_KEY_SALT", (String)r.get("PUBLIC_KEY_SALT"));
            keyRow.put("KEY_EXP_TIME", (Long)r.get("KEY_EXP_TIME"));
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getEncryptionKeyDetails :: " + var5.getMessage(), (Throwable)var5);
      }

      return keyRow;
   }

   public static Long addSSPSecureMessagingKeysBufferDetail(String[] keyPairs) {
      Long uniqueId = System.currentTimeMillis();

      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row r = new Row("SSPSecureMessagingKeysBuffer");
         r.set("UNIQUE_ID", uniqueId);
         r.set("PRIVATE_KEY_SALT", keyPairs[0]);
         r.set("PUBLIC_KEY_SALT", keyPairs[1]);
         r.set("KEY_EXP_TIME", uniqueId + 3600000L);
         dObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(dObj);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred in addSSPSecureMessagingKeysBufferDetail :: " + var4.getMessage(), (Throwable)var4);
      }

      return uniqueId;
   }

   public static String getHMACHash(String key, String message, String algorithm) {
      try {
         byte[] hashBytes = getHMACHash(key.getBytes(), message.getBytes(), algorithm);
         return getHexString(hashBytes);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getHMACHash :: " + var5.getMessage(), (Throwable)var5);
         return "";
      }
   }

   public static byte[] getHMACHash(byte[] key, byte[] message, String algorithm) throws Exception {
      Mac hmac = Mac.getInstance(algorithm);
      SecretKeySpec secretKey = new SecretKeySpec(key, "RAW");
      hmac.init(secretKey);
      return hmac.doFinal(message);
   }

   public static String getHexString(byte[] bytes) {
      String result = "";

      for (int i = 0; i < bytes.length; i++) {
         result = result + Integer.toString((bytes[i] & 255) + 256, 16).substring(1);
      }

      return result;
   }

   public static String decryptAESCipher(String passPhrase, String cipherText) {
      try {
         int saltLength = 64;
         int ivLength = 32;
         String salt = cipherText.substring(0, saltLength);
         String iv = cipherText.substring(saltLength, saltLength + ivLength);
         cipherText = cipherText.substring(saltLength + ivLength);
         SecretKey key = generateKey(salt, passPhrase);
         byte[] encrypted = DatatypeConverter.parseBase64Binary(cipherText);
         byte[] decrypted = doFinal(2, key, iv, encrypted);
         return new String(Objects.requireNonNull(decrypted), StandardCharsets.UTF_8);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in decryptAESCipher :: " + var9.getMessage(), (Throwable)var9);
         return null;
      }
   }

   private static byte[] doFinal(int mode, SecretKey secretKey, String iv, byte[] bytes) {
      try {
         Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
         cipher.init(mode, secretKey, new IvParameterSpec(DatatypeConverter.parseHexBinary(iv)));
         return cipher.doFinal(bytes);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in doFinal :: " + var5.getMessage(), (Throwable)var5);
         return null;
      }
   }

   private static SecretKey generateKey(String salt, String passPhrase) {
      try {
         SecretKeyFactory secretKeyFactory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
         KeySpec keySpec = new PBEKeySpec(passPhrase.toCharArray(), DatatypeConverter.parseHexBinary(salt), 10, 256);
         return new SecretKeySpec(secretKeyFactory.generateSecret(keySpec).getEncoded(), "AES");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in generateKey :: " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static byte[] generateRandom(int length) {
      SecureRandom random = new SecureRandom();
      byte[] randomBytes = new byte[length];
      random.nextBytes(randomBytes);
      return randomBytes;
   }

   public static String decryptPassword(HttpServletRequest request, String encryptedPassword) {
      String password = "";

      try {
         if (MobileUtil.isNativeApp(request)) {
            password = getDecryptedPassword(Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), encryptedPassword, request);
         } else {
            password = ClientEncryptionHandler.getPlainText(encryptedPassword);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred while decryptPassword api :: " + var4.getMessage(), (Throwable)var4);
      }

      return password;
   }

   public static String decryptPassword(JSONObject requestObject, String encryptedPassword) {
      String password = "";

      try {
         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            password = getDecryptedPassword(Boolean.parseBoolean(requestObject.optString("IS_ENCRYPTED")), encryptedPassword, requestObject);
         } else {
            password = ClientEncryptionHandler.getPlainText(encryptedPassword);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred while decryptPassword api :: " + var4.getMessage(), (Throwable)var4);
      }

      return password;
   }

   public static String getSHA512Hash(String input) throws Exception {
      MessageDigest md = MessageDigest.getInstance("SHA-512");
      byte[] messageDigest = md.digest(input.getBytes());
      BigInteger no = new BigInteger(1, messageDigest);
      String hashtext = no.toString(16);
      StringBuilder hashStringBuilder = new StringBuilder(hashtext);

      while (hashStringBuilder.length() < 2) {
         hashStringBuilder.insert(0, "0");
      }

      return hashStringBuilder.toString();
   }

   public static String getHmacSHA256Hash(String message, String key) throws Exception {
      Mac sha256HMAC = Mac.getInstance("HmacSHA256");
      SecretKeySpec secret_key = new SecretKeySpec(key.getBytes("UTF-8"), "HmacSHA256");
      sha256HMAC.init(secret_key);
      return Base64.encodeBase64String(sha256HMAC.doFinal(message.getBytes("UTF-8")));
   }

   public static HashMap getCustomThrottling() {
      try {
         HashMap<String, JSONObject> customThrottling = new HashMap<>();
         NodeList urlList = FileUtil.getNodeListFromXml(
            ".."
               + File.separator
               + "webapps"
               + File.separator
               + "adssp"
               + File.separator
               + "WEB-INF"
               + File.separator
               + "security"
               + File.separator
               + "security-overwrite.xml",
            "url"
         );
         if (urlList != null) {
            for (int i = 0; i < urlList.getLength(); i++) {
               Node url = urlList.item(i);
               NamedNodeMap attribute = url.getAttributes();
               JSONObject urlConfiguration = new JSONObject();
               urlConfiguration.put("threshold", attribute.getNamedItem("threshold").getTextContent());
               urlConfiguration.put("duration", attribute.getNamedItem("duration").getTextContent());
               urlConfiguration.put("lock-period", attribute.getNamedItem("lock-period").getTextContent());
               customThrottling.put(attribute.getNamedItem("path").getTextContent(), urlConfiguration);
            }

            return customThrottling;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getCustomThrottling method :: " + var6.getMessage(), (Throwable)var6);
      }

      return null;
   }
}
