package com.manageengine.ads.fw.common.util;

public class IPAddressFormat {
   private long ip;

   public IPAddressFormat(String dottedNotation) {
      String[] ipAddressInArray = dottedNotation.split("\\.");

      for (int x = 3; x >= 0; x--) {
         long ipPart = Long.parseLong(ipAddressInArray[3 - x]);
         this.ip |= ipPart << (x << 3);
      }
   }

   public IPAddressFormat(long decimalValue) {
      this.ip = decimalValue;
   }

   public long getDecimal() {
      return this.ip;
   }

   public String getDottedNotation() {
      return String.format(
         "%s.%s.%s.%s",
         String.valueOf(this.ip >>> 24),
         String.valueOf((this.ip & 16777215L) >>> 16),
         String.valueOf((this.ip & 65535L) >>> 8),
         String.valueOf(this.ip & 255L)
      );
   }
}
