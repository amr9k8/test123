package com.zoho.toolkit.commons.crypto;

import java.util.function.Supplier;

public class AES128EnDecrypt extends AESEnDecrypt {
   public AES128EnDecrypt(char[] key) {
      super(key, 128);
   }

   public AES128EnDecrypt(Supplier<char[]> keySupplier) {
      super(keySupplier, 128);
   }
}
