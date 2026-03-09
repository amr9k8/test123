package com.zoho.waf.core.type;

import com.zoho.waf.agent.ip.WAFIP;
import com.zoho.waf.util.format.DataFormat;
import java.util.Collection;
import org.roaringbitmap.longlong.Roaring64NavigableMap;

public class IPStore {
   public static final String IP_LIST = "IP_LIST";
   private Roaring64NavigableMap ips = null;

   public void add(Collection<DataFormat> ipList) {
      if (ipList != null) {
         for (DataFormat ipData : ipList) {
            WAFIP ip = new WAFIP(ipData);
            this.add(ip);
         }
      }
   }

   public void add(WAFIP ip) {
      if (!ip.isRange() && !ip.isSubnet()) {
         this.addToMap(ip);
      }
   }

   private void addToMap(WAFIP ip) {
      if (this.ips == null) {
         this.ips = new Roaring64NavigableMap();
      }

      this.ips.add(new long[]{ip.getIP()});
   }

   public Boolean contains(IP ipAsObj) {
      long ipAsLong = ipAsObj.getIPv4AsLong();
      boolean isEmpty = true;
      if (this.ips != null && !this.ips.isEmpty()) {
         if (this.ips.contains(ipAsLong)) {
            return true;
         }

         isEmpty = false;
      }

      return !isEmpty ? false : null;
   }
}
