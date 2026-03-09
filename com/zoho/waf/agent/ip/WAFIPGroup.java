package com.zoho.waf.agent.ip;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.core.type.IP;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFIPGroup implements DataFormattable {
   private static final Logger LOGGER = Logger.getLogger(WAFIPGroup.class.getName());
   public static final String IP_GROUP_ID = "IP_GROUP_ID";
   public static final String NAME = "NAME";
   public static final String IP_LIST = "IP_LIST";
   private String name;
   private long ipGroupID;
   private WAFIPStore ipStore;

   public WAFIPGroup(DataFormat data) throws WAFAgentException {
      this.ipGroupID = WAFCommonUtil.toLong(data.get("IP_GROUP_ID"));
      this.name = data.getString("NAME");
      Collection<DataFormat> ipData = data.getAllChildAsFormat("IP_LIST");
      if (ipData != null) {
         this.ipStore = new WAFIPStore();
         this.ipStore.add(ipData);
      }
   }

   public void update(DataFormat data) {
      this.name = data.getString("NAME");
   }

   public void add(WAFIP ip) throws WAFAgentException {
      if (this.ipStore == null) {
         this.ipStore = new WAFIPStore();
      }

      this.ipStore.add(ip);
   }

   public void update(WAFIP ip) throws WAFAgentException {
      if (this.ipStore == null) {
         LOGGER.log(Level.SEVERE, "IP group is null {0}", this.name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.IP_CONFIG_UPDATE_FAILED);
      } else {
         this.ipStore.update(ip);
      }
   }

   public void remove(WAFIP ip) throws WAFAgentException {
      if (this.ipStore == null) {
         LOGGER.log(Level.SEVERE, "ip group is null {0}", this.name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.IP_CONFIG_DELETE_FAILED);
      } else {
         this.ipStore.remove(ip);
      }
   }

   public long getIPGroupID() {
      return this.ipGroupID;
   }

   public String getName() {
      return this.name;
   }

   public WAFIPStore getIPData() {
      return this.ipStore;
   }

   public Boolean contains(IP ipAsObj) {
      return this.ipStore != null ? this.ipStore.contains(ipAsObj) : null;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("IP_GROUP_ID", this.getIPGroupID());
      data.put("NAME", this.getName());
      if (this.getIPData() != null) {
         data.putChildViaFormat("IP_LIST", this.getIPData().getData(formatter));
      }

      return data;
   }
}
