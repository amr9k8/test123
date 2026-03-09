package com.manageengine.ads.fw.util;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class ConnectionUtil {
   private static final Pattern IPV4_PATTERN = Pattern.compile("^(([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])$");
   private static final Pattern IPV4_DOMAIN_PATTERN = Pattern.compile("^((([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5]))\\.(.+)");
   private static final Logger LOGGER = Logger.getLogger(ConnectionUtil.class.getName());
   private static final int MAX_BYTE = 128;
   private static final int MAX_UNSIGNED_SHORT = 65535;
   private static final int BASE_16 = 16;
   private static final int IPV6_MAX_HEX_GROUPS = 8;
   private static final int IPV6_MAX_HEX_DIGITS_PER_GROUP = 4;

   public static String getFQDURL(String host, String protocol, int port, String context) {
      String url = null;

      try {
         InetAddress addr = InetAddress.getByName(host);
         String hostnameCanonical = addr.getCanonicalHostName();
         url = CommonUtil.constructURL(protocol, hostnameCanonical, port, context).toString();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return url;
   }

   public static String getFQDURL(String host, String protocol, int port) {
      return getFQDURL(host, protocol, port, null);
   }

   public static HashSet<String> getAllHostName(String hostName) {
      HashSet<String> hostNameSet = new HashSet<>();

      try {
         for (InetAddress hostAddress : InetAddress.getAllByName(hostName)) {
            hostNameSet.add(hostAddress.getHostName());
            String fullyQualifiedDomainName = hostAddress.getCanonicalHostName();
            if (fullyQualifiedDomainName.endsWith(".")) {
               fullyQualifiedDomainName = fullyQualifiedDomainName.substring(0, fullyQualifiedDomainName.length() - 1);
            }

            hostNameSet.add(fullyQualifiedDomainName);
            if (hostAddress instanceof Inet6Address) {
               hostNameSet.add("[" + hostAddress.getHostAddress().split("%")[0] + "]");
            } else {
               hostNameSet.add(hostAddress.getHostAddress());
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return hostNameSet;
   }

   public static String getIPURL(String host, String protocol, int port, String context) {
      String url = null;

      try {
         InetAddress addr = InetAddress.getByName(host);
         String ipAddress = addr.getHostAddress();
         url = CommonUtil.constructURL(protocol, ipAddress, port, context).toString();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return url;
   }

   public static String getIPURL(String host, String protocol, int port) {
      return getIPURL(host, protocol, port, null);
   }

   public static String getHostNameURL(String host, String protocol, int port, String context) {
      String url = null;

      try {
         InetAddress addr = InetAddress.getByName(host);
         String ipAddress = addr.getHostName();
         url = CommonUtil.constructURL(protocol, ipAddress, port, context).toString();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return url;
   }

   public static String getHostNameURL(String host, String protocol, int port) {
      return getHostNameURL(host, protocol, port, null);
   }

   public static ArrayList<String> getLocalHostURLList(String protocol, int port, String context) {
      ArrayList<String> urlList = new ArrayList<>();
      String localHostName = "localhost";
      urlList.add(CommonUtil.constructURL(protocol, localHostName, port, context).toString());

      try {
         InetAddress addr = InetAddress.getByName(localHostName);
         String ipAddress = addr.getHostAddress();
         urlList.add(CommonUtil.constructURL(protocol, ipAddress, port, context).toString());
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return urlList;
   }

   public static ArrayList<String> getLocalHostURLList(String protocol, int port) {
      return getLocalHostURLList(protocol, port, null);
   }

   public static boolean isValidIPV4(String ip, boolean isWildcardAllowed) {
      if (!isWildcardAllowed && !Pattern.matches("^\\d+(\\.\\d+)*$", ip)) {
         return false;
      } else if (Pattern.matches("0*", ip.substring(0, ip.indexOf(".")))) {
         return false;
      } else {
         String ipPattern = null;
         if (isWildcardAllowed) {
            ipPattern = "^(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)(\\.((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)|(\\*))){3}$";
         } else {
            ipPattern = "^(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)(\\.(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)){3}$";
         }

         return Pattern.matches(ipPattern, ip);
      }
   }

   public static InetAddress getLocalHost() {
      try {
         return InetAddress.getLocalHost();
      } catch (Exception var1) {
         LOGGER.info("Hostname can not be resolved");
         return null;
      }
   }

   public static List<InetAddress> getAllLocalIPAddress() throws SocketException {
      List<InetAddress> deviceList = new ArrayList<>();
      Enumeration<NetworkInterface> allAvailableInterface = NetworkInterface.getNetworkInterfaces();

      while (allAvailableInterface.hasMoreElements()) {
         NetworkInterface netWorkIntrfce = allAvailableInterface.nextElement();
         Enumeration<InetAddress> address = netWorkIntrfce.getInetAddresses();

         while (address.hasMoreElements()) {
            InetAddress addr = address.nextElement();
            if (addr instanceof Inet4Address) {
               deviceList.add(addr);
            }
         }
      }

      return deviceList;
   }

   public static InetAddress[] getAllByName(String identity) {
      try {
         return InetAddress.getAllByName(identity);
      } catch (Exception var2) {
         LOGGER.fine("Device can not be resolved");
         return null;
      }
   }

   public static boolean isValidInet4Address(String inet4Address) {
      return inet4Address == null ? false : IPV4_PATTERN.matcher(inet4Address).matches();
   }

   public static boolean isIPDomainFormat(String name) {
      return name == null ? false : IPV4_DOMAIN_PATTERN.matcher(name).matches();
   }

   public static String getNameFromFQDN(String name) {
      try {
         if (name != null && name.indexOf(".") > -1 && !isValidInet4Address(name)) {
            if (isIPDomainFormat(name)) {
               name = IPV4_DOMAIN_PATTERN.matcher(name).group(1);
            } else {
               name = name.substring(0, name.indexOf("."));
            }
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return name;
   }

   public static boolean verifyHostname(InetAddress addr, String hostname) {
      boolean result = false;
      if (addr == null) {
         return false;
      } else {
         String address = addr.getHostAddress();
         String name = addr.getHostName();
         String dnsName = addr.getCanonicalHostName();
         if (address.equalsIgnoreCase(hostname)
            || name.equalsIgnoreCase(hostname)
            || dnsName.equalsIgnoreCase(hostname)
            || getNameFromFQDN(dnsName).equals(hostname)) {
            result = true;
         }

         return result;
      }
   }

   public static boolean isValidIP(String ip) {
      return isValidIPV4(ip, false) ? true : isValidIPV6(ip);
   }

   public static boolean isValidIPV6(String inet6Address) {
      String[] parts = inet6Address.split("/", -1);
      if (parts.length > 2) {
         return false;
      } else {
         if (parts.length == 2) {
            if (!parts[1].matches("\\d{1,3}")) {
               return false;
            }

            int bits = Integer.parseInt(parts[1]);
            if (bits < 0 || bits > 128) {
               return false;
            }
         }

         parts = parts[0].split("%", -1);
         if (parts.length > 2) {
            return false;
         } else if (parts.length == 2 && !parts[1].matches("[^\\s/%]+")) {
            return false;
         } else {
            inet6Address = parts[0];
            boolean containsCompressedZeroes = inet6Address.contains("::");
            if (containsCompressedZeroes && inet6Address.indexOf("::") != inet6Address.lastIndexOf("::")) {
               return false;
            } else if ((!inet6Address.startsWith(":") || inet6Address.startsWith("::")) && (!inet6Address.endsWith(":") || inet6Address.endsWith("::"))) {
               String[] octets = inet6Address.split(":");
               if (containsCompressedZeroes) {
                  List<String> octetList = new ArrayList<>(Arrays.asList(octets));
                  if (inet6Address.endsWith("::")) {
                     octetList.add("");
                  } else if (inet6Address.startsWith("::") && !octetList.isEmpty()) {
                     octetList.remove(0);
                  }

                  octets = octetList.toArray(new String[0]);
               }

               if (octets.length > 8) {
                  return false;
               } else {
                  int validOctets = 0;
                  int emptyOctets = 0;

                  for (int index = 0; index < octets.length; index++) {
                     String octet = octets[index];
                     if (octet.isEmpty()) {
                        if (++emptyOctets > 1) {
                           return false;
                        }
                     } else {
                        emptyOctets = 0;
                        if (index == octets.length - 1 && octet.contains(".")) {
                           if (!isValidInet4Address(octet)) {
                              return false;
                           }

                           validOctets += 2;
                           continue;
                        }

                        if (octet.length() > 4) {
                           return false;
                        }

                        int octetInt = 0;

                        try {
                           octetInt = Integer.parseInt(octet, 16);
                        } catch (NumberFormatException var10) {
                           return false;
                        }

                        if (octetInt < 0 || octetInt > 65535) {
                           return false;
                        }
                     }

                     validOctets++;
                  }

                  return validOctets <= 8 && (validOctets >= 8 || containsCompressedZeroes);
               }
            } else {
               return false;
            }
         }
      }
   }

   public static boolean hasSameHostAddress(String address1, String address2) throws UnknownHostException {
      for (InetAddress addressIterator1 : InetAddress.getAllByName(address1)) {
         for (InetAddress addressIterator2 : InetAddress.getAllByName(address2)) {
            if (addressIterator1.getHostAddress().equalsIgnoreCase(addressIterator2.getHostAddress())) {
               return true;
            }
         }
      }

      return false;
   }
}
