package com.manageengine.idmf.fw.util;

import java.net.InetAddress;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IPV4AddressMatcher extends IPAddressMatcher {
   private static Logger logger = Logger.getLogger(IPV4AddressMatcher.class.getName());

   IPV4AddressMatcher(InetAddress addressToBeMatched) {
      super(addressToBeMatched);
   }

   @Override
   public boolean matchesIPRange(String startIP, String endIP) {
      try {
         long lowRangeIP = ipToLong(parseAddress(startIP));
         long highRangeIP = ipToLong(parseAddress(endIP));
         long testIP = ipToLong(this.targetAddress);
         return testIP >= lowRangeIP && testIP <= highRangeIP;
      } catch (Exception var9) {
         logger.log(Level.WARNING, "Exception", (Throwable)var9);
         return false;
      }
   }

   @Override
   public boolean matches(String ipAddressString) {
      String testIP = this.targetAddress.getHostAddress();
      return testIP.equals(ipAddressString) || ipAddressString.contains("*") && checkWildCardAddress(ipAddressString, testIP);
   }

   @Override
   public boolean matches(String[] ipAddressString) {
      for (String ip : ipAddressString) {
         if (this.matches(ip)) {
            return true;
         }
      }

      return false;
   }

   public static long ipToLong(InetAddress ip) {
      byte[] octets = ip.getAddress();
      long result = 0L;

      for (byte octet : octets) {
         result <<= 8;
         result |= octet & 255;
      }

      return result;
   }

   private static boolean checkWildCardAddress(String configuredIP, String testIP) {
      String[] ip = configuredIP.split("\\.");
      String[] checkIP = testIP.split("\\.");

      for (int i = 0; i < 4; i++) {
         if (!ip[i].equals("*") && !ip[i].equals(checkIP[i])) {
            return false;
         }
      }

      return true;
   }
}
