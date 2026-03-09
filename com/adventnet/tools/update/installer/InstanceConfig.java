package com.adventnet.tools.update.installer;

import com.zoho.tools.AES256Util;
import java.io.Externalizable;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectInputStream;
import java.io.ObjectOutput;
import java.io.ObjectOutputStream;
import java.security.SecureRandom;

public class InstanceConfig implements Externalizable {
   private static final long serialVersionUID = 1443274800971737285L;
   private static final char[] SYMBOLS = "ABCDEFGJKLMNPRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray();
   private String keyStorePassword;
   private String encryptionKey;

   public String getKeyStorePassword() {
      return this.keyStorePassword;
   }

   public String getEncryptionKey() {
      return this.encryptionKey;
   }

   public void setEncryptionKey(String encryptionKey) {
      this.encryptionKey = encryptionKey;
   }

   public void setKeyStorePassword(String keyStorePassword) {
      this.keyStorePassword = keyStorePassword;
   }

   @Override
   public void writeExternal(ObjectOutput out) throws IOException {
      out.writeObject(this.encryptionKey);
      out.writeObject(AES256Util.encrypt(this.keyStorePassword, this.encryptionKey));
   }

   @Override
   public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
      this.encryptionKey = (String)in.readObject();
      this.keyStorePassword = AES256Util.decrypt((String)in.readObject(), this.encryptionKey);
   }

   public static InstanceConfig getNewInstance() {
      StringBuilder password = new StringBuilder();
      SecureRandom random = new SecureRandom();

      for (int i = 0; i < 20; i++) {
         password.append(SYMBOLS[random.nextInt(SYMBOLS.length)]);
      }

      InstanceConfig instanceConfig = new InstanceConfig();
      instanceConfig.setEncryptionKey(password.toString());
      password = new StringBuilder();

      for (int i = 0; i < 20; i++) {
         password.append(SYMBOLS[random.nextInt(SYMBOLS.length)]);
      }

      instanceConfig.setKeyStorePassword(password.toString());
      return instanceConfig;
   }

   public static InstanceConfig read(String filePath) throws Exception {
      InstanceConfig instanceConfig;
      try (
         FileInputStream fi = new FileInputStream(filePath);
         ObjectInputStream oi = new ObjectInputStream(fi);
      ) {
         instanceConfig = (InstanceConfig)oi.readObject();
      }

      return instanceConfig;
   }

   public static void write(String filePath, InstanceConfig instanceConfig) throws Exception {
      try (
         FileOutputStream fOut = new FileOutputStream(filePath);
         ObjectOutputStream out = new ObjectOutputStream(fOut);
      ) {
         out.writeObject(instanceConfig);
      }
   }
}
