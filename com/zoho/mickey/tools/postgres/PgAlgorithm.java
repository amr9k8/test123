package com.zoho.mickey.tools.postgres;

import com.zoho.framework.utils.FileUtils;
import java.io.UnsupportedEncodingException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import org.postgresql.shaded.com.ongres.scram.common.ScramFunctions;
import org.postgresql.shaded.com.ongres.scram.common.ScramMechanisms;
import org.postgresql.shaded.com.ongres.scram.common.stringprep.StringPreparations;

public final class PgAlgorithm {
   public static final String MD5 = "md5";
   public static final String SCRAM = "scram-sha-256";

   public static String getScramPassword(String plainPassword) {
      ThreadLocal<SecureRandom> RANDOM = ThreadLocal.withInitial(SecureRandom::new);
      int iterations = 4096;
      byte[] bytes = new byte[16];
      RANDOM.get().nextBytes(bytes);
      byte[] saltedPassword = ScramFunctions.saltedPassword(ScramMechanisms.SCRAM_SHA_256, StringPreparations.NO_PREPARATION, plainPassword, bytes, iterations);
      byte[] client_key = ScramFunctions.clientKey(ScramMechanisms.SCRAM_SHA_256, saltedPassword);
      byte[] storedKey = ScramFunctions.storedKey(ScramMechanisms.SCRAM_SHA_256, client_key);
      byte[] server_key = ScramFunctions.serverKey(ScramMechanisms.SCRAM_SHA_256, saltedPassword);
      return "SCRAM-SHA-256$"
         + iterations
         + ":"
         + Base64.getEncoder().encodeToString(bytes)
         + "$"
         + Base64.getEncoder().encodeToString(storedKey)
         + ":"
         + Base64.getEncoder().encodeToString(server_key);
   }

   public static String getMD5Password(String userName, String password) throws NoSuchAlgorithmException, UnsupportedEncodingException {
      MessageDigest md = MessageDigest.getInstance("MD5");
      md.update(password.getBytes("UTF-8"));
      md.update(userName.getBytes("UTF-8"));
      return "md5" + FileUtils.bytesToHex(md.digest()).toLowerCase();
   }
}
