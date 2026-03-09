package com.manageengine.ads.fw.db.changedb.password;

import com.zoho.framework.utils.crypto.CryptoUtil;

public class ADSChangeDBPasswordProvider implements ChangeDBPasswordProvider {
   @Override
   public String getEncryptedPassword(String plainText) throws Exception {
      String encryptedPassword = plainText;
      if (plainText != null && !plainText.equals("")) {
         encryptedPassword = CryptoUtil.encrypt(plainText);
      }

      return encryptedPassword;
   }

   @Override
   public String getDecryptedPassword(String cipherText) throws Exception {
      String decryptedPassword = cipherText;
      if (cipherText != null && !cipherText.equals("")) {
         decryptedPassword = CryptoUtil.decrypt(cipherText);
      }

      return decryptedPassword;
   }
}
