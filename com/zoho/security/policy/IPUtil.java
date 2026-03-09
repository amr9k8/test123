package com.zoho.security.policy;

import java.math.BigInteger;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IPUtil {
   private static final Logger LOGGER = Logger.getLogger(IPUtil.class.getName());

   public static long ipV42Long(String address) {
      long laddr = 0L;
      String[] st = address.split("\\.");
      int[] addr = new int[4];

      for (int i = 0; i < 4; i++) {
         addr[i] = Integer.parseInt(st[i]);
      }

      for (int i = 0; i < 4; i++) {
         laddr |= (long)addr[i] << 8 * (3 - i);
      }

      return laddr;
   }

   public static BigInteger ipV62BigInt(String ipv6Address) {
      String[] str = ipv6Address.split(":");
      int[] addr = new int[8];

      for (int i = 0; i < 8; i++) {
         addr[i] = Integer.parseInt(str[i], 16);
      }

      BigInteger bigInt = new BigInteger(String.valueOf(0));

      for (int i = 0; i < 8; i++) {
         bigInt = bigInt.or(new BigInteger(String.valueOf(addr[i])).shiftLeft(16 * (7 - i)));
      }

      return bigInt;
   }

   public static String long2IPV4(long ipL) {
      byte[] dword = new byte[]{(byte)(ipL >> 24 & 255L), (byte)(ipL >> 16 & 255L), (byte)(ipL >> 8 & 255L), (byte)(ipL & 255L)};

      try {
         return InetAddress.getByAddress(dword).getHostAddress();
      } catch (Exception var4) {
         return null;
      }
   }

   public static void checkIP(String ipaddress) {
      if (isPrivateIP(ipaddress)) {
         throw new SecurityPolicyException("INTERNAL_IP");
      }
   }

   public static boolean isPrivateIP(String ipaddress) {
      try {
         if (ipaddress == null) {
            return false;
         } else {
            InetAddress inetAddress = InetAddress.getByName(ipaddress);
            return inetAddress.isSiteLocalAddress() || inetAddress.isLinkLocalAddress() || inetAddress.isLoopbackAddress();
         }
      } catch (UnknownHostException var2) {
         LOGGER.log(Level.SEVERE, "Unknown host :: {0}", ipaddress);
         return true;
      }
   }
}
