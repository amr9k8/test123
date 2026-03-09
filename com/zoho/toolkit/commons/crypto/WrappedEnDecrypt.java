package com.zoho.toolkit.commons.crypto;

import java.util.function.Function;
import java.util.function.Supplier;
import org.jetbrains.annotations.ApiStatus.Internal;

class WrappedEnDecrypt extends DefaultEnDecrypt {
   private final Supplier<char[]> keySupplier;

   protected WrappedEnDecrypt(char[] key, int saltSize, Function<byte[], String> encoder, Function<String, byte[]> decoder, CipherGenerator cipherGenerator) {
      super(key, saltSize, encoder, decoder, cipherGenerator);
      this.keySupplier = null;
   }

   @Internal
   protected WrappedEnDecrypt(
      Supplier<char[]> keySupplier, int saltSize, Function<byte[], String> encoder, Function<String, byte[]> decoder, CipherGenerator cipherGenerator
   ) {
      super(null, saltSize, encoder, decoder, cipherGenerator);
      this.keySupplier = keySupplier;
   }

   @Override
   protected char[] getKey(String key) {
      if (key != null) {
         return key.toCharArray();
      } else {
         return this.keySupplier == null ? this.key() : this.keySupplier.get();
      }
   }

   @Override
   protected char[] getKey(char[] key) {
      if (key != null) {
         return key;
      } else {
         return this.keySupplier == null ? this.key() : this.keySupplier.get();
      }
   }
}
