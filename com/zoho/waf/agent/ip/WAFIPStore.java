package com.zoho.waf.agent.ip;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.core.type.IP;
import com.zoho.waf.core.type.IPStore;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFIPStore extends IPStore {
   private static final Logger LOGGER = Logger.getLogger(WAFIPStore.class.getName());
   private Map<Long, WAFIP> ipMap = null;
   private Map<Long, Long> ips = null;

   @Override
   public void add(Collection<DataFormat> data) {
      for (DataFormat ipData : data) {
         WAFIP ip = new WAFIP(ipData);
         this.add(ip);
      }
   }

   @Override
   public void add(WAFIP ip) {
      if (this.ipMap == null) {
         this.ipMap = new HashMap<>();
      }

      this.ipMap.put(ip.getID(), ip);
      this.addToMap(ip);
   }

   private void addToMap(WAFIP ip) {
      if (this.ips == null) {
         this.ips = new HashMap<>();
      }

      this.ips.put(ip.getID(), ip.getIP());
   }

   public void update(WAFIP ip) throws WAFAgentException {
      long ipID = ip.getID();
      if (this.ipMap == null) {
         LOGGER.log(Level.SEVERE, "IP is null so cannot update");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.WHITELIST_IP_MODIFY_FAILED);
      } else {
         WAFIP storedIP = this.ipMap.get(ipID);
         if (storedIP == null) {
            LOGGER.log(Level.SEVERE, "ip doesnot contain an entry for the ip : {0}", ipID);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.WHITELIST_IP_MODIFY_FAILED);
         } else {
            if (this.ips != null && this.ips.containsKey(ipID)) {
               this.ips.remove(ipID);
            }

            this.add(ip);
         }
      }
   }

   public void remove(WAFIP ip) throws WAFAgentException {
      long ipID = ip.getID();
      if (this.ipMap == null) {
         LOGGER.log(Level.SEVERE, "IP is null");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.WHITELIST_IP_DELETE_FAILED);
      } else {
         WAFIP storedIP = this.ipMap.get(ipID);
         if (storedIP == null) {
            LOGGER.log(Level.SEVERE, "ip doesnot contain an entry for the ip : {0}", ipID);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.WHITELIST_IP_DELETE_FAILED);
         } else {
            this.ipMap.remove(ipID);
            if (this.ips != null && this.ips.containsKey(ipID)) {
               this.ips.remove(ipID);
            }
         }
      }
   }

   @Override
   public Boolean contains(IP ipAsObj) {
      long ipAsLong = ipAsObj.getIPv4AsLong();
      boolean isEmpty = true;
      if (this.ips != null && !this.ips.isEmpty()) {
         if (this.ips.values().contains(ipAsLong)) {
            return true;
         }

         isEmpty = false;
      }

      return !isEmpty ? false : null;
   }

   public boolean isEmpty() {
      return this.ipMap == null || this.ipMap.isEmpty();
   }

   public Collection<DataFormat> getData(FormatFactory formatter) {
      Collection<DataFormat> data = new ArrayList<>();
      if (this.ipMap != null) {
         for (Entry<Long, WAFIP> ipEntry : this.ipMap.entrySet()) {
            data.add(ipEntry.getValue().getData(formatter));
         }
      }

      return data;
   }
}
