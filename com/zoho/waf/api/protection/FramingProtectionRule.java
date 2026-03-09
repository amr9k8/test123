package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class FramingProtectionRule extends HttpAPIProtectionRule {
   private static final String ORIGIN_COOKIE_NAME = "ORIGIN_COOKIE_NAME";
   private static final String ORIGIN_PARAM_NAME = "ORIGIN_PARAM_NAME";
   private static final String DEFAULT_VALUE = "DEFAULT_VALUE";
   private static final String FRAME_SCOPE = "FRAME_SCOPE";
   private static final String SAME_ORIGIN = "SAME_ORIGIN";
   private String originCookieName = "_zxor";
   private String originParamName = "frame_origin";
   private String defaultValue = "none";
   private String frameScope = "/";
   private boolean sameOrigin = true;

   public FramingProtectionRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      this.originCookieName = data.getString("ORIGIN_COOKIE_NAME");
      this.originParamName = data.getString("ORIGIN_PARAM_NAME");
      this.defaultValue = data.getString("DEFAULT_VALUE");
      this.frameScope = data.getString("FRAME_SCOPE");
      this.sameOrigin = WAFCommonUtil.toBoolean(this.sameOrigin, data.get("SAME_ORIGIN"));
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      this.originCookieName = data.getString("ORIGIN_COOKIE_NAME");
      this.originParamName = data.getString("ORIGIN_PARAM_NAME");
      this.defaultValue = data.getString("DEFAULT_VALUE");
      this.frameScope = data.getString("FRAME_SCOPE");
      this.sameOrigin = WAFCommonUtil.toBoolean(true, data.get("SAME_ORIGIN"));
   }

   public String getOriginCookieName() {
      return this.originCookieName;
   }

   public String getOriginParamName() {
      return this.originParamName;
   }

   public String getDefaultValue() {
      return this.defaultValue;
   }

   public String getFrameScope() {
      return this.frameScope;
   }

   public boolean isSameOrigin() {
      return this.sameOrigin;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = super.getData(formatter);
      dataFormat.put("ORIGIN_COOKIE_NAME", this.getOriginCookieName());
      dataFormat.put("ORIGIN_PARAM_NAME", this.getOriginParamName());
      dataFormat.put("DEFAULT_VALUE", this.getDefaultValue());
      dataFormat.put("FRAME_SCOPE", this.getFrameScope());
      if (!this.isSameOrigin()) {
         dataFormat.put("SAME_ORIGIN", this.isSameOrigin());
      }

      return dataFormat;
   }
}
