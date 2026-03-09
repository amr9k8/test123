package com.zoho.security.policy;

public class IPRange {
   private long fromIP = -1L;
   private long toIP = -1L;

   public IPRange(String ip) {
      if (ip.contains("-")) {
         String[] ips = ip.split("-");
         if (ips.length != 2) {
            throw new SecurityPolicyException("INVALID_IP_FORMAT");
         }

         String fromIP = ips[0];
         IPUtil.checkIP(fromIP);
         this.fromIP = IPUtil.ipV42Long(fromIP);
         String toIP = ips[1];
         IPUtil.checkIP(toIP);
         this.toIP = IPUtil.ipV42Long(toIP);
      }
   }

   public IPRange(String fromIP, String toIP) {
      this.fromIP = IPUtil.ipV42Long(fromIP);
      this.toIP = IPUtil.ipV42Long(toIP);
   }

   public long getFromIP() {
      return this.fromIP;
   }

   public long getToIP() {
      return this.toIP;
   }

   public boolean isIPInRange(String ip) {
      return this.isIPInRange(IPUtil.ipV42Long(ip));
   }

   public boolean isIPInRange(long ip) {
      return ip <= this.toIP && ip >= this.fromIP;
   }
}
