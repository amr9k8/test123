package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base64;
import org.jgroups.protocols.SYM_ENCRYPT;

public class JGEncrypt extends SYM_ENCRYPT {
   protected void readSecretKeyFromKeystore() throws Exception {
      SecretKey tempKey = null;

      try {
         if (this.secret_key == null) {
            tempKey = getSecretKey();
            if (tempKey == null) {
               throw new Exception("Unable to retrieve key '" + this.alias + "' from keystore " + this.keystore_name);
            }

            this.secret_key = tempKey;
            if (this.sym_algorithm.equals("AES")) {
               this.sym_algorithm = tempKey.getAlgorithm();
            }
         }
      } catch (Exception var3) {
         Logger.getLogger("ADSLogger").log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static SecretKey getSecretKey() {
      SecretKey secret_key = null;

      try {
         String key = ClusterUtil.getClusterParam("JGRP_SECRET_KEY");
         if (key != null) {
            secret_key = new SecretKeySpec(Base64.decodeBase64(key), "AES");
         } else {
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");
            keyGen.init(128);
            secret_key = keyGen.generateKey();
            byte[] bytes = secret_key.getEncoded();
            if (bytes != null) {
               key = Base64.encodeBase64String(bytes);
               ClusterUtil.setClusterParam("JGRP_SECRET_KEY", key);
            }
         }
      } catch (Exception var4) {
         Logger.getLogger("ADSLogger").log(Level.INFO, "", (Throwable)var4);
      }

      return secret_key;
   }
}
