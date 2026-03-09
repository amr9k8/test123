package com.adventnet.iam.security;

import java.math.BigInteger;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.validator.routines.InetAddressValidator;

public class IPUtil {
   static final Logger LOGGER = Logger.getLogger(IPUtil.class.getName());
   public static final long ALL_ONES = 4294967295L;
   public static final long[] NON_ROUTABLE_IP_SUFFIX = new long[]{4503599626321920L, 281474976645120L, 72057594021150720L};
   public static final long[] NON_ROUTABLE_NWS = new long[]{2886729728L, 3232235520L, 167772160L};

   public static boolean isPrivateIP(String ipaddress) {
      try {
         if (ipaddress == null) {
            return false;
         } else {
            ipaddress = normalizeIpv6Address(ipaddress);
            InetAddress inetAddress = InetAddress.getByName(ipaddress);
            return inetAddress.isSiteLocalAddress() || inetAddress.isLinkLocalAddress() || inetAddress.isLoopbackAddress() || inetAddress.isAnyLocalAddress();
         }
      } catch (UnknownHostException var2) {
         LOGGER.log(Level.SEVERE, "Unknown host :: {0}", ipaddress);
         throw new IAMSecurityException("UNKNOWN_HOST");
      }
   }

   private static String normalizeIpv6Address(String ipaddress) {
      return ipaddress.startsWith("[") && ipaddress.endsWith("]") ? ipaddress.substring(1, ipaddress.length() - 1) : ipaddress;
   }

   public static boolean isValidIPv4(String ipAddress) {
      String[] tokens = ipAddress.split("\\.");
      if (tokens.length != 4) {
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
         } catch (NumberFormatException var7) {
            return false;
         }
      }
   }

   public static boolean isValidIPv6(String ipAddress) {
      ipAddress = normalizeIpv6Address(ipAddress);
      return InetAddressValidator.getInstance().isValidInet6Address(ipAddress);
   }

   public static boolean isValidIP(String ipAddress) {
      return isValidIPv4(ipAddress) || isValidIPv6(ipAddress);
   }

   public static long IP_LONG(String address) {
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

   public static BigInteger IPv6_TO_BIGINT(String ipv6Address) {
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

   public static String IP_STRING(long ipL) {
      byte[] dword = new byte[]{(byte)(ipL >> 24 & 255L), (byte)(ipL >> 16 & 255L), (byte)(ipL >> 8 & 255L), (byte)(ipL & 255L)};

      try {
         return InetAddress.getByAddress(dword).getHostAddress();
      } catch (Exception var4) {
         return null;
      }
   }

   public static boolean IS_IP_IN_RANGE(long ip, long start, long end) {
      return ip <= end && ip >= start;
   }

   public static boolean IS_IP_IN_RANGE(String ipStr, String startStr, String endStr) {
      return ipStr.contains(":") ? IS_IPv6_IN_RANGE(ipStr, startStr, endStr) : IS_IP_IN_RANGE(IP_LONG(ipStr), IP_LONG(startStr), IP_LONG(endStr));
   }

   public static boolean IS_IPv6_IN_RANGE(String ipAddress, String startRange, String endRange) {
      String formatIp = toIpv6FormattedAddress(ipAddress);
      String formatStrt = toIpv6FormattedAddress(startRange);
      String formatEnd = toIpv6FormattedAddress(endRange);
      return compareIpv6Address(formatStrt, formatIp) && compareIpv6Address(formatIp, formatEnd);
   }

   public static String toIpv6FormattedAddress(String ipAddress) {
      String[] parts = ipAddress.split(":");
      String[] ipv6Address = new String[8];
      int index = 0;
      if (!ipAddress.startsWith("::") && !ipAddress.endsWith("::")) {
         if (parts.length != 8) {
            for (String part : parts) {
               if (part.length() == 0) {
                  for (int temp = 0; temp < 9 - parts.length; temp++) {
                     ipv6Address[index++] = "0000";
                  }
               } else {
                  for (int temp = part.length(); 0 < temp && temp < 4; temp++) {
                     part = "0" + part;
                  }

                  ipv6Address[index++] = part;
               }
            }
         } else {
            for (String partx : parts) {
               if (partx.length() < 4) {
                  for (int temp = partx.length(); 0 < temp && temp < 4; temp++) {
                     partx = "0" + partx;
                  }
               }

               ipv6Address[index++] = partx;
            }
         }
      } else {
         int max = ipAddress.startsWith("::") ? 10 : 8;

         for (int temp = parts.length; temp < max; temp++) {
            if (max == 10) {
               ipv6Address[index++] = "0000";
            } else {
               ipv6Address[temp] = "0000";
            }
         }

         for (String partx : parts) {
            for (int tempx = partx.length(); 0 < tempx && tempx < 4; tempx++) {
               partx = "0" + partx;
            }

            if (partx.length() > 0) {
               ipv6Address[index++] = partx;
            }
         }
      }

      String ipv6CompleteAddress = "";
      int i = 0;

      for (String partx : ipv6Address) {
         if (i == 0) {
            ipv6CompleteAddress = ipv6CompleteAddress + partx;
            i = 1;
         } else {
            ipv6CompleteAddress = ipv6CompleteAddress + ":" + partx;
         }
      }

      return ipv6CompleteAddress;
   }

   public static boolean compareIpv6Address(String lowIp, String highIP) {
      String[] low = lowIp.split(":");
      String[] high = highIP.split(":");

      for (int index = 0; index < low.length; index++) {
         int result = low[index].compareToIgnoreCase(high[index]);
         if (result >= 1) {
            return false;
         }

         if (result != 0) {
            break;
         }
      }

      return true;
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

   public static int GET_CIDR_VALUE(String ipAddress) {
      return ipAddress.indexOf(47) == -1 ? 32 : Integer.parseInt(ipAddress.substring(ipAddress.indexOf(47) + 1).trim());
   }

   public static String REMOVE_CIDR(String ipAddress) {
      return ipAddress.indexOf(47) == -1 ? ipAddress : ipAddress.substring(0, ipAddress.indexOf(47)).trim();
   }

   public static long IPv4_TO_LONG(byte[] addr) {
      long address = 0L;
      address = address << 8 | addr[0] & 255;
      address = address << 8 | addr[1] & 255;
      address = address << 8 | addr[2] & 255;
      return address << 8 | addr[3] & 255;
   }

   public static BigInteger IPv6_TO_BIGINT(byte[] addr) {
      return new BigInteger(1, addr);
   }

   public static InetAddress parseAddress(String address) {
      try {
         return InetAddress.getByName(address);
      } catch (UnknownHostException var2) {
         LOGGER.log(Level.SEVERE, "Unknown host :: {0}", address);
         throw new IAMSecurityException("UNKNOWN_HOST");
      }
   }

   static String getIPAddress(String hostName) {
      try {
         return InetAddress.getByName(hostName).getHostAddress();
      } catch (UnknownHostException var2) {
         LOGGER.log(Level.SEVERE, "Unknown host :: {0}", hostName);
         return hostName;
      }
   }
}
