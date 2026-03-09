package com.zoho.toolkit.commons.crypto;

import java.util.function.Supplier;
import org.jetbrains.annotations.ApiStatus.Internal;

public class AES256EnDecrypt extends AESEnDecrypt {
   public AES256EnDecrypt(char[] key) {
      super(key, 256);
   }

   @Internal
   public AES256EnDecrypt(Supplier<char[]> keySupplier) {
      super(keySupplier, 256);
   }
}
