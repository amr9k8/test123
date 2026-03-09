package com.zoho.security.policy;

import com.adventnet.iam.security.SecurityUtil;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.http.HttpServletRequest;

public class IPPolicy extends SecurityPolicyHandler {
   private List<String> ipList = null;
   private List<IPRange> ipRanges = null;

   public IPPolicy(String ip) {
      super(SecurityPolicyHandler.POLICY.IP.name());
      this.setIPs(ip);
   }

   private void setIPs(String ipInput) {
      if (ipInput.contains(",")) {
         String[] ips = ipInput.split(",");

         for (String ip : ips) {
            this.addIP(ip);
         }
      } else {
         this.addIP(ipInput);
      }
   }

   private void addIP(String ip) {
      if (ip.contains("-")) {
         if (this.ipRanges == null) {
            this.ipRanges = new ArrayList<>();
         }

         this.ipRanges.add(new IPRange(ip));
      } else {
         if (this.ipList == null) {
            this.ipList = new ArrayList<>();
         }

         IPUtil.checkIP(ip);
         this.ipList.add(ip);
      }
   }

   @Override
   public boolean isAccessAllowed(HttpServletRequest request) {
      String remoteIP = SecurityUtil.getRemoteUserIPAddr(request);
      if (remoteIP == null) {
         return false;
      } else if (this.ipList != null && this.ipList.contains(remoteIP)) {
         return true;
      } else {
         long ip = IPUtil.ipV42Long(remoteIP);
         if (this.ipRanges != null) {
            for (IPRange range : this.ipRanges) {
               if (range.isIPInRange(ip)) {
                  return true;
               }
            }
         }

         return false;
      }
   }
}
