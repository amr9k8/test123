package com.zoho.waf.agent;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;

public abstract class WAFThreatActor implements DataFormattable {
   public static final String THREAT_TYPE = "THREAT_TYPE";
   public static final String STATUS = "STATUS";
   public static final String ACTION = "ACTION";
   public static final String SOURCE = "SOURCE";
   public static final String EXPIRY_TIME = "EXPIRY_TIME";
   public static final String REASON = "REASON";
   public static final String THREAT_ID = "THREAT_ID";
   private long threatId;
   private String threatType;
   private boolean status;
   private long expiryTime;
   private String action;

   public WAFThreatActor(DataFormat data) {
      this.threatType = data.getString("THREAT_TYPE");
      this.status = WAFCommonUtil.toBoolean(data.get("STATUS"));
      this.expiryTime = WAFCommonUtil.toLong(data.get("EXPIRY_TIME"));
      this.threatId = WAFCommonUtil.toLong(data.get("THREAT_ID"));
      this.action = data.getString("ACTION");
   }

   public long getThreatId() {
      return this.threatId;
   }

   public String getThreatType() {
      return this.threatType;
   }

   public boolean getStatus() {
      return this.status;
   }

   public long getExpiryTime() {
      return this.expiryTime;
   }

   public String getAction() {
      return this.action;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("THREAT_TYPE", this.getThreatType());
      data.put("STATUS", this.getStatus());
      data.put("EXPIRY_TIME", this.getExpiryTime());
      data.put("ACTION", this.getAction());
      data.put("THREAT_ID", this.getThreatId());
      return data;
   }
}
