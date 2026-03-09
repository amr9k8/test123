package com.zoho.waf.util;

import com.google.common.base.Splitter;
import com.google.common.net.InetAddresses;
import java.math.BigInteger;
import java.net.InetAddress;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.validator.routines.InetAddressValidator;

public class IPUtil {
   private static final Logger LOGGER = Logger.getLogger(IPUtil.class.getName());

   public static boolean isValidIPv6(String ipAddress) {
      ipAddress = normalizeIpv6Address(ipAddress);
      return InetAddressValidator.getInstance().isValidInet6Address(ipAddress);
   }

   public static boolean isValidIP(String ipAddress) {
      return isValidIPv4(ipAddress) || isValidIPv6(ipAddress);
   }

   public static String getIPv6FromByteArray(byte[] arr) {
      try {
         return InetAddresses.fromIPv6BigInteger(ipv6ToBigint(arr)).getHostAddress();
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, "Exception : ", (Throwable)var2);
         return null;
      }
   }

   public static boolean isValidIPv4(String ipAddress) {
      List<String> tokens = Splitter.on(".").splitToList(ipAddress);
      if (tokens.size() != 4) {
         return false;
      } else {
         try {
            for (String token : tokens) {
               int i = Integer.parseInt(token);
               if (i < 0 || i > 255) {
                  return false;
               }
            }

            return true;
         } catch (NumberFormatException var5) {
            return false;
         }
      }
   }

   static String normalizeIpv6Address(String ipaddress) {
      return ipaddress.startsWith("[") && ipaddress.endsWith("]") ? ipaddress.substring(1, ipaddress.length() - 1) : ipaddress;
   }

   public static boolean isPrivateIP(String remoteIP) {
      if (remoteIP == null) {
         return false;
      } else {
         InetAddress inetAddress = parseAddress(remoteIP);
         return inetAddress == null ? false : isPrivateIP(inetAddress);
      }
   }

   public static boolean isPrivateIP(InetAddress inetAddress) {
      return inetAddress.isSiteLocalAddress() || inetAddress.isLinkLocalAddress() || inetAddress.isLoopbackAddress();
   }

   public static boolean isTrustedIP(String remoteIP) {
      return remoteIP == null ? false : false;
   }

   public static boolean isIPInRange(String ipAddr, String startAddr, String endAddr) {
      long ip = ipToLong(ipAddr);
      long start = ipToLong(startAddr);
      long end = ipToLong(endAddr);
      return isIPInRange(ip, start, end);
   }

   public static boolean isIPInRange(long ip, long start, long end) {
      return ip >= start && ip <= end;
   }

   public static String longToIp(long ipAddress) {
      return (ipAddress >> 24 & 255L) + "." + (ipAddress >> 16 & 255L) + "." + (ipAddress >> 8 & 255L) + "." + (ipAddress & 255L);
   }

   public static long ipToLong(String ipAddress) {
      long address = 0L;
      List<String> parts = Splitter.on('.').splitToList(ipAddress);
      if (parts.size() != 4) {
         throw new IllegalArgumentException("Invalid IP address: " + ipAddress);
      } else {
         for (int i = 3; i >= 0; i--) {
            long ip = Long.parseLong(parts.get(3 - i));
            address |= ip << i * 8;
         }

         return address;
      }
   }

   public static long ipv4ToLong(byte[] addr) {
      long address = 0L;
      address = address << 8 | addr[0] & 255;
      address = address << 8 | addr[1] & 255;
      address = address << 8 | addr[2] & 255;
      return address << 8 | addr[3] & 255;
   }

   public static byte[] ipv4LongToByteArray(long ipAddress) {
      byte[] result = new byte[4];

      for (int i = 3; i >= 0; i--) {
         result[i] = (byte)(ipAddress & 255L);
         ipAddress >>= 8;
      }

      return result;
   }

   public static BigInteger ipv6ToBigint(byte[] addr) {
      return new BigInteger(1, addr);
   }

   public static InetAddress parseAddress(String address) {
      try {
         return InetAddresses.forString(address);
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, "Exception : ", (Throwable)var2);
         return null;
      }
   }

   public static InetAddress parseIPv4Address(String ipAddress) {
      Iterable<String> split = Splitter.on('.').split(ipAddress);
      StringBuilder builder = new StringBuilder(17);

      for (String str : split) {
         int num = Integer.parseInt(str);
         builder.append(num).append(".");
      }

      builder.setLength(builder.length() - 1);
      return parseAddress(builder.toString());
   }

   public static int GET_CIDR_VALUE(String ipAddress) {
      return ipAddress.indexOf(47) == -1 ? 32 : Integer.parseInt(ipAddress.substring(ipAddress.indexOf(47) + 1).trim());
   }

   public static String REMOVE_CIDR(String ipAddress) {
      return ipAddress.indexOf(47) == -1 ? ipAddress : ipAddress.substring(0, ipAddress.indexOf(47)).trim();
   }

   public static boolean isIPv4SubnetMatches(long configuredAddress, long remoteAddress, int cidr) {
      return isSubnetMatches(ipv4LongToByteArray(configuredAddress), ipv4LongToByteArray(remoteAddress), cidr);
   }

   public static boolean isSubnetMatches(byte[] configuredAddress, byte[] remoteAddress, int cidr) {
      int nMaskFullBytes = cidr / 8;
      byte lastByte = (byte)(65280 >> (cidr & 7));
      return isSubnetMatches(configuredAddress, remoteAddress, nMaskFullBytes, lastByte);
   }

   public static boolean isSubnetMatches(byte[] configuredAddress, byte[] remoteAddress, int nMaskFullBytes, byte lastByte) {
      if (configuredAddress.length != remoteAddress.length) {
         return false;
      } else {
         for (int i = 0; i < nMaskFullBytes; i++) {
            if (remoteAddress[i] != configuredAddress[i]) {
               return false;
            }
         }

         return lastByte != 0 ? (remoteAddress[nMaskFullBytes] & lastByte) == (configuredAddress[nMaskFullBytes] & lastByte) : true;
      }
   }

   public static enum IP_CATEGORY {
      PRIVATE,
      PUBLIC,
      TOR,
      BOT,
      PROXY,
      MALICIOUS;

      // $VF: synthetic method
      private static IPUtil.IP_CATEGORY[] $values() {
         return new IPUtil.IP_CATEGORY[]{PRIVATE, PUBLIC, TOR, BOT, PROXY, MALICIOUS};
      }
   }
}
