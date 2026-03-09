package com.zoho.waf.agent.ip;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFIP {
   public static final String IP = "IP";
   public static final String TO_IP = "TO_IP";
   public static final String SUBNET = "SUBNET";
   public static final String IP_AUTO_ID = "IP_AUTO_ID";
   public static final String IS_BOT = "IS_BOT";
   public static final String IS_TOR = "IS_TOR";
   public static final String IS_PROXY = "IS_PROXY";
   public static final String IP_GROUP_AUTO_ID = "IP_GROUP_AUTO_ID";
   private long id;
   private long ip;
   private long toIP;
   private int subnet;
   private boolean isBOT;
   private boolean isTOR;
   private boolean isProxy;
   private long groupID;

   public WAFIP(DataFormat data) {
      this.id = WAFCommonUtil.toLong(data.get("IP_AUTO_ID"));
      this.ip = WAFCommonUtil.toLong(data.get("IP"));
      this.toIP = WAFCommonUtil.toLong(data.get("TO_IP"));
      this.subnet = WAFCommonUtil.toInt(data.get("SUBNET"));
      this.groupID = WAFCommonUtil.toLong(data.get("IP_GROUP_AUTO_ID"));
      this.isBOT = WAFCommonUtil.toBoolean(data.get("IS_BOT"));
      this.isProxy = WAFCommonUtil.toBoolean(data.get("IS_PROXY"));
      this.isTOR = WAFCommonUtil.toBoolean(data.get("IS_TOR"));
   }

   public long getID() {
      return this.id;
   }

   public long getIP() {
      return this.ip;
   }

   public long getToIP() {
      return this.toIP;
   }

   public int getSubnet() {
      return this.subnet;
   }

   public long getGroupID() {
      return this.groupID;
   }

   public boolean isBOT() {
      return this.isBOT;
   }

   public boolean isTOR() {
      return this.isTOR;
   }

   public boolean isProxy() {
      return this.isProxy;
   }

   public boolean isRange() {
      return this.toIP != -1L;
   }

   public boolean isSubnet() {
      return this.subnet != -1;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("IP_AUTO_ID", this.getID());
      data.put("IP", this.getIP());
      if (this.getToIP() != -1L) {
         data.put("TO_IP", this.getToIP());
      }

      if (this.getSubnet() != -1) {
         data.put("SUBNET", this.getSubnet());
      }

      if (this.getGroupID() != -1L) {
         data.put("IP_GROUP_AUTO_ID", this.getGroupID());
      }

      if (this.isBOT()) {
         data.put("IS_BOT", this.isBOT());
      }

      if (this.isProxy()) {
         data.put("IS_PROXY", this.isProxy());
      }

      if (this.isTOR()) {
         data.put("IS_TOR", this.isTOR());
      }

      return data;
   }
}
