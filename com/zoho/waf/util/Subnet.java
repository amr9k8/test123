package com.zoho.waf.util;

public class Subnet {
   private final byte[] cidrAddress;
   private final int nMaskFullBytes;
   private final byte lastByte;
   private int cidr;

   public Subnet(long ipAddress, int cidr) {
      this.cidr = cidr;
      this.nMaskFullBytes = cidr / 8;
      this.lastByte = (byte)(65280 >> (cidr & 7));
      this.cidrAddress = IPUtil.ipv4LongToByteArray(ipAddress);
      if (this.cidrAddress.length * 8 < cidr) {
         throw new IllegalArgumentException(String.format("IP address %s is too short for bitmask of length %d", ipAddress, cidr));
      }
   }

   public boolean isInRange(long address) {
      byte[] remAddr = IPUtil.ipv4LongToByteArray(address);
      return IPUtil.isSubnetMatches(this.cidrAddress, remAddr, this.nMaskFullBytes, this.lastByte);
   }

   public int getCIDR() {
      return this.cidr;
   }
}
