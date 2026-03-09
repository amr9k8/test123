package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.concurrent.TimeUnit;

public class HttpCacheProtectionRule extends HttpAPIProtectionRule {
   private static final String ENABLE_PRAGMA = "ENABLE_PRAGMA";
   private static final String EXPIRES_VALUE = "EXPIRES_VALUE";
   private static final String CACHE_CONTROL_VALUE = "CACHE_CONTROL_VALUE";
   private static final String CACHE_CONTROL_DEFAULT_VALUE = "private,no-cache,no-store,max-age=0,must-revalidate";
   private boolean enablePragmaHeader;
   private long expiresValue = 0L;
   private String cacheControlValue = "private,no-cache,no-store,max-age=0,must-revalidate";

   public HttpCacheProtectionRule(WAFApp app, DataFormat dataFormat) throws RuleException, APIException {
      super(app, dataFormat);
      this.enablePragmaHeader = WAFCommonUtil.toBoolean(true, dataFormat.get("ENABLE_PRAGMA"));
      if (dataFormat.getString("CACHE_CONTROL_VALUE") != null) {
         this.cacheControlValue = dataFormat.getString("CACHE_CONTROL_VALUE");
      }

      if (WAFCommonUtil.toLong(dataFormat.get("EXPIRES_VALUE")) != -1L) {
         this.expiresValue = WAFCommonUtil.toLong(dataFormat.get("EXPIRES_VALUE"));
      }

      if (this.cacheControlValue == null) {
         if (this.expiresValue == 0L) {
            this.cacheControlValue = "private,no-cache,no-store,max-age=0,must-revalidate";
         } else {
            long expiresValueAsSeconds = TimeUnit.MILLISECONDS.toSeconds(this.expiresValue);
            this.cacheControlValue = "private,no-cache,no-store,max-age=" + expiresValueAsSeconds + ",must-revalidate";
         }
      }
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      this.enablePragmaHeader = WAFCommonUtil.toBoolean(true, data.get("ENABLE_PRAGMA"));
      if (data.getString("CACHE_CONTROL_VALUE") != null) {
         this.cacheControlValue = data.getString("CACHE_CONTROL_VALUE");
      } else {
         this.cacheControlValue = null;
      }

      if (WAFCommonUtil.toLong(data.get("EXPIRES_VALUE")) != -1L) {
         this.expiresValue = WAFCommonUtil.toLong(data.get("EXPIRES_VALUE"));
      } else {
         this.expiresValue = 0L;
      }

      if (this.cacheControlValue == null) {
         if (this.expiresValue == 0L) {
            this.cacheControlValue = "private,no-cache,no-store,max-age=0,must-revalidate";
         } else {
            long expiresValueAsSeconds = TimeUnit.MILLISECONDS.toSeconds(this.expiresValue);
            this.cacheControlValue = "private,no-cache,no-store,max-age=" + expiresValueAsSeconds + ",must-revalidate";
         }
      }
   }

   public boolean enablePragmaHeader() {
      return this.enablePragmaHeader;
   }

   public long getExpiresValue() {
      return this.expiresValue;
   }

   public String getCacheControlValue() {
      return this.cacheControlValue;
   }

   public String getCacheControlDefaultValue() {
      return "private,no-cache,no-store,max-age=0,must-revalidate";
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = super.getData(formatter);
      if (!this.enablePragmaHeader()) {
         dataFormat.put("ENABLE_PRAGMA", this.enablePragmaHeader());
      }

      if (!this.getCacheControlValue().equals("private,no-cache,no-store,max-age=0,must-revalidate")) {
         dataFormat.put("CACHE_CONTROL_VALUE", this.getCacheControlValue());
      }

      if (this.getExpiresValue() != 0L) {
         dataFormat.put("EXPIRES_VALUE", this.getExpiresValue());
      }

      return dataFormat;
   }
}
