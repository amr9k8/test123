package com.zoho.waf.agent;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFUserThreatActor extends WAFThreatActor {
   public static final String USER = "USER_ID";
   public static final String TO_USER = "TO_USER_ID";
   private long user;

   public WAFUserThreatActor(DataFormat data) {
      super(data);
      this.user = WAFCommonUtil.toLong(data.get("USER_ID"));
   }

   public long getUser() {
      return this.user;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getUser() != -1L) {
         data.put("USER_ID", this.getUser());
      }

      return data;
   }
}
