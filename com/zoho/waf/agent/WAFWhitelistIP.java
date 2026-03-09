package com.zoho.waf.agent;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;

public class WAFWhitelistIP implements DataFormattable {
   public static final String IP = "IP";
   public static final String TO_IP = "TO_IP";
   public static final String STATUS = "STATUS";
   public static final String SUBNET = "SUBNET";
   public static final String REFERENCE_GROUP_AUTO_ID = "REFERENCE_GROUP_AUTO_ID";
   public static final String WHITELIST_IP_ID = "WHITELIST_IP_ID";
   private long listId;
   private long ip;
   private long toIp;
   private int subnet;
   private long referenceGroupAutoId;
   private boolean status;

   public WAFWhitelistIP(DataFormat data) {
      this.listId = WAFCommonUtil.toLong(data.get("WHITELIST_IP_ID"));
      this.ip = WAFCommonUtil.toLong(data.get("IP"));
      this.toIp = WAFCommonUtil.toLong(data.get("TO_IP"));
      this.subnet = WAFCommonUtil.toInt(data.get("SUBNET"));
      this.status = WAFCommonUtil.toBoolean(data.get("STATUS"));
      this.referenceGroupAutoId = WAFCommonUtil.toLong(data.get("REFERENCE_GROUP_AUTO_ID"));
   }

   public long getIP() {
      return this.ip;
   }

   public long getToIP() {
      return this.toIp;
   }

   public int getSubnet() {
      return this.subnet;
   }

   public long getReferenceGroupAutoId() {
      return this.referenceGroupAutoId;
   }

   public long getID() {
      return this.listId;
   }

   public boolean getStatus() {
      return this.status;
   }

   public boolean isRange() {
      return this.toIp != -1L;
   }

   public boolean isSubnet() {
      return this.subnet != -1;
   }

   public boolean isReference() {
      return this.referenceGroupAutoId != -1L;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getIP() != -1L) {
         data.put("IP", this.getIP());
      }

      if (this.getToIP() != -1L) {
         data.put("TO_IP", this.getToIP());
      }

      if (this.getSubnet() != -1) {
         data.put("SUBNET", this.getSubnet());
      }

      if (this.getReferenceGroupAutoId() != -1L) {
         data.put("REFERENCE_GROUP_AUTO_ID", this.getReferenceGroupAutoId());
      }

      data.put("STATUS", this.getStatus());
      data.put("WHITELIST_IP_ID", this.getID());
      return data;
   }
}
