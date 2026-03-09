package com.adventnet.persistence.json;

import com.adventnet.persistence.EnDecryptionValueHandler;
import com.zoho.framework.utils.crypto.CryptoUtil;

public class JsonEnDecryptionValueHandler implements EnDecryptionValueHandler {
   @Override
   public String encrypt(String value) {
      return CryptoUtil.encrypt(value);
   }

   @Override
   public String decrypt(String value) {
      return CryptoUtil.decrypt(value);
   }
}
