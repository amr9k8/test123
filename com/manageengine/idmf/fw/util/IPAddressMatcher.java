package com.manageengine.idmf.fw.util;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;

public abstract class IPAddressMatcher {
   protected final InetAddress targetAddress;

   IPAddressMatcher(InetAddress targetAddress) {
      this.targetAddress = targetAddress;
   }

   public static InetAddress parseAddress(String ipAddress) {
      try {
         return InetAddress.getByName(ipAddress);
      } catch (UnknownHostException var2) {
         throw new RuntimeException("Failed to parse the given IP address " + ipAddress, var2);
      }
   }

   public static IPAddressMatcher getMatcherByName(String ipOrHostName) throws Exception {
      return getMatcherByAddress(parseAddress(ipOrHostName));
   }

   public static IPAddressMatcher getMatcherByAddress(InetAddress ipAddress) throws Exception {
      if (ipAddress instanceof Inet4Address) {
         return new IPV4AddressMatcher(ipAddress);
      } else {
         throw new Exception("INVALID_IP");
      }
   }

   public InetAddress getAddress() {
      return this.targetAddress;
   }

   public abstract boolean matchesIPRange(String var1, String var2);

   public abstract boolean matches(String var1);

   public abstract boolean matches(String[] var1);
}
