package com.adventnet.mfw.logging;

public abstract class ObfuscatedMessage {
   public abstract String originalString();

   public abstract String obfuscatedString();

   @Override
   public String toString() {
      return this.originalString();
   }
}
