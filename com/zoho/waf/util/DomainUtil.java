package com.zoho.waf.util;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public final class DomainUtil {
   private static final Logger LOGGER = Logger.getLogger(DomainUtil.class.getName());
   private static final Pattern DOMAIN_NAME_PATTERN = Pattern.compile(
      "^(?:\\p{Alnum}([\\p{Alnum}-]{0,61}\\p{Alnum})?\\.)+(\\p{Alpha}([\\p{Alnum}-]{0,22}\\p{Alpha}))$"
   );

   public static boolean isFQDN(String domainName) {
      return !WAFCommonUtil.isValid(domainName) || domainName.length() > 255
         ? false
         : domainName.indexOf(".") > 0 && DOMAIN_NAME_PATTERN.matcher(domainName).matches();
   }

   public static boolean isInternal(String ipaddress) throws UnknownHostException {
      if (ipaddress == null) {
         return false;
      } else {
         InetAddress inetAddress = getInetAddress(ipaddress);
         return inetAddress.isSiteLocalAddress() || inetAddress.isLinkLocalAddress() || inetAddress.isLoopbackAddress() || inetAddress.isAnyLocalAddress();
      }
   }

   public static boolean isLoopBackOrAnyLocalAddress(String ipaddress) throws UnknownHostException {
      InetAddress inetAddress = getInetAddress(ipaddress);
      return inetAddress.isLoopbackAddress() || inetAddress.isAnyLocalAddress();
   }

   private static InetAddress getInetAddress(String ipaddress) throws UnknownHostException {
      ipaddress = IPUtil.normalizeIpv6Address(ipaddress);
      return InetAddress.getByName(ipaddress);
   }

   public static enum DNS_RECORD_TYPE {
      A,
      AAAA,
      CNAME,
      NS,
      PTR,
      MX,
      TXT,
      SRV;

      // $VF: synthetic method
      private static DomainUtil.DNS_RECORD_TYPE[] $values() {
         return new DomainUtil.DNS_RECORD_TYPE[]{A, AAAA, CNAME, NS, PTR, MX, TXT, SRV};
      }
   }
}
