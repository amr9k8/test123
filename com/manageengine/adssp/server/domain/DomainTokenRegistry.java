package com.manageengine.adssp.server.domain;

import com.adventnet.persistence.PersistenceUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class DomainTokenRegistry {
   private static final ConcurrentHashMap<String, String> DOMAIN_NAME_VS_TOKEN = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, String> TOKEN_VS_DOMAIN_NAME = new ConcurrentHashMap<>();
   private static final String HMAC_ALGO = "HmacSHA256";
   private static final String DOMAIN_HASH_SECRET = PersistenceUtil.generateRandomValue(20);

   private static String hashDropdownValue(String input) {
      if (StringUtil.isEmpty(input)) {
         return input;
      } else {
         try {
            SecretKeySpec keySpec = new SecretKeySpec(DOMAIN_HASH_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(keySpec);
            byte[] rawHmac = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
         } catch (Exception var4) {
            throw new RuntimeException("Error generating HMAC hash", var4);
         }
      }
   }

   public static String getTokenForDomain(String domainName) {
      return StringUtil.isEmpty(domainName) ? domainName : DOMAIN_NAME_VS_TOKEN.computeIfAbsent(domainName, dn -> {
         String token = hashDropdownValue(dn);
         TOKEN_VS_DOMAIN_NAME.put(token, dn);
         return token;
      });
   }

   public static String getDomainNameForToken(String token) {
      return StringUtil.isEmpty(token) ? token : TOKEN_VS_DOMAIN_NAME.getOrDefault(token, token);
   }
}
