package com.zoho.waf.agent.ip;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.core.type.IP;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;

public class WAFUnsafeIP {
   WAFIPStore unsafeIPs = new WAFIPStore();
   WAFIPStore unsafeBOTIPs = new WAFIPStore();
   WAFIPStore torIPs = new WAFIPStore();
   WAFIPStore unsafeProxyIPs = new WAFIPStore();

   public WAFUnsafeIP(Collection<DataFormat> ipDataCollection) throws WAFAgentException {
      for (DataFormat ipData : ipDataCollection) {
         WAFIP ip = new WAFIP(ipData);
         this.unsafeIPs.add(ip);
         if (ip.isBOT()) {
            this.unsafeBOTIPs.add(ip);
         }

         if (ip.isTOR()) {
            this.torIPs.add(ip);
         }

         if (ip.isProxy()) {
            this.unsafeProxyIPs.add(ip);
         }
      }
   }

   public boolean isUnsafeBOT(IP ip) {
      return !this.unsafeBOTIPs.isEmpty() ? this.unsafeBOTIPs.contains(ip) : false;
   }

   public boolean isUnsafeProxy(IP ip) {
      return !this.unsafeProxyIPs.isEmpty() ? this.unsafeProxyIPs.contains(ip) : false;
   }

   public boolean isTOR(IP ip) {
      return !this.torIPs.isEmpty() ? this.torIPs.contains(ip) : false;
   }

   public boolean isAnonymous(IP ip) {
      return this.isUnsafeProxy(ip) ? true : this.isTOR(ip);
   }

   public boolean contains(IP ip) {
      return !this.unsafeIPs.isEmpty() ? this.unsafeIPs.contains(ip) : false;
   }

   public Collection<DataFormat> getData(FormatFactory formatter) {
      return this.unsafeIPs.getData(formatter);
   }
}
