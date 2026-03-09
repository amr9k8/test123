package com.manageengine.ads.fw.common.ssl;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.Buffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.EncryptedPrivateKeyInfo;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.security.auth.x500.X500Principal;
import org.apache.commons.codec.binary.Base64;

public final class PemReader {
   private static final Pattern CERT_PATTERN = Pattern.compile(
      "-+BEGIN\\s+.*CERTIFICATE[^-]*-+(?:\\s|\\r|\\n)+([a-z0-9+/=\\r\\n]+)-+END\\s+.*CERTIFICATE[^-]*-+", 2
   );
   private static final Pattern KEY_PATTERN = Pattern.compile(
      "-+BEGIN\\s+.*PRIVATE\\s+KEY[^-]*-+(?:\\s|\\r|\\n)+([a-z0-9+/=\\r\\n]+)-+END\\s+.*PRIVATE\\s+KEY[^-]*-+", 2
   );

   private PemReader() {
   }

   public static KeyStore loadTrustStore(File certificateChainFile) throws IOException, GeneralSecurityException {
      KeyStore keyStore = KeyStore.getInstance("JKS");
      keyStore.load(null, null);

      for (X509Certificate certificate : readCertificateChain(certificateChainFile)) {
         X500Principal principal = certificate.getSubjectX500Principal();
         keyStore.setCertificateEntry(principal.getName("RFC2253"), certificate);
      }

      return keyStore;
   }

   public static KeyStore loadKeyStore(File certificateChainFile, File privateKeyFile, String keyPassword) throws IOException, GeneralSecurityException {
      PKCS8EncodedKeySpec encodedKeySpec = readPrivateKey(privateKeyFile, keyPassword);

      PrivateKey key;
      try {
         KeyFactory keyFactory = KeyFactory.getInstance("RSA");
         key = keyFactory.generatePrivate(encodedKeySpec);
      } catch (InvalidKeySpecException var7) {
         KeyFactory keyFactoryx = KeyFactory.getInstance("DSA");
         key = keyFactoryx.generatePrivate(encodedKeySpec);
      }

      List<X509Certificate> certificateChain = readCertificateChain(certificateChainFile);
      if (certificateChain.isEmpty()) {
         throw new CertificateException("Certificate file does not contain any certificates: " + certificateChainFile);
      } else {
         KeyStore keyStore = KeyStore.getInstance("JKS");
         keyStore.load(null, null);
         keyStore.setKeyEntry("key", key, keyPassword == null ? "".toCharArray() : keyPassword.toCharArray(), certificateChain.toArray(new Certificate[0]));
         return keyStore;
      }
   }

   private static List<X509Certificate> readCertificateChain(File certificateChainFile) throws IOException, GeneralSecurityException {
      String contents = readFile(certificateChainFile);
      Matcher matcher = CERT_PATTERN.matcher(contents);
      CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
      List<X509Certificate> certificates = new ArrayList<>();

      for (int start = 0; matcher.find(start); start = matcher.end()) {
         byte[] buffer = base64Decode(matcher.group(1));
         certificates.add((X509Certificate)certificateFactory.generateCertificate(new ByteArrayInputStream(buffer)));
      }

      return certificates;
   }

   private static PKCS8EncodedKeySpec readPrivateKey(File keyFile, String keyPassword) throws IOException, GeneralSecurityException {
      String content = readFile(keyFile);
      Matcher matcher = KEY_PATTERN.matcher(content);
      if (!matcher.find()) {
         throw new KeyStoreException("found no private key: " + keyFile);
      } else {
         byte[] encodedKey = base64Decode(matcher.group(1));
         if (keyPassword == null) {
            return new PKCS8EncodedKeySpec(encodedKey);
         } else {
            EncryptedPrivateKeyInfo encryptedPrivateKeyInfo = new EncryptedPrivateKeyInfo(encodedKey);
            SecretKeyFactory keyFactory = SecretKeyFactory.getInstance(encryptedPrivateKeyInfo.getAlgName());
            SecretKey secretKey = keyFactory.generateSecret(new PBEKeySpec(keyPassword.toCharArray()));
            Cipher cipher = Cipher.getInstance(encryptedPrivateKeyInfo.getAlgName());
            cipher.init(2, secretKey, encryptedPrivateKeyInfo.getAlgParameters());
            return encryptedPrivateKeyInfo.getKeySpec(cipher);
         }
      }
   }

   private static byte[] base64Decode(String base64) {
      return Base64.decodeBase64(base64.getBytes(StandardCharsets.US_ASCII));
   }

   private static String readFile(File file) throws IOException {
      String var5;
      try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.US_ASCII)) {
         StringBuilder stringBuilder = new StringBuilder();
         CharBuffer buffer = CharBuffer.allocate(2048);

         while (reader.read(buffer) != -1) {
            ((Buffer)buffer).flip();
            stringBuilder.append((CharSequence)buffer);
            ((Buffer)buffer).clear();
         }

         var5 = stringBuilder.toString();
      }

      return var5;
   }
}
