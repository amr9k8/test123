package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

public class CORSAPIProtectionRule extends HttpAPIProtectionRule {
   private static final String COMMIT_PREFLIGHT = "COMMIT_PREFLIGHT";
   private static final String RESPONSE_HEADER = "RESPONSE_HEADER";
   private static final String RESPONSE_HEADER_RESOURCE_NAME = "CORSAPIResponseHeader";
   private static final String RESPONSE_HEADER_NAME = "NAME";
   private static final String RESPONSE_HEADER_VALUE = "VALUE";
   private boolean commitPreFlight = true;
   private Map<String, String> responseHeaders;

   public CORSAPIProtectionRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      this.commitPreFlight = WAFCommonUtil.toBoolean(this.commitPreFlight, data.get("COMMIT_PREFLIGHT"));
      Collection<DataFormat> responseHeaderDatas = data.getAllChildAsFormat("RESPONSE_HEADER");
      if (responseHeaderDatas != null) {
         this.responseHeaders = new HashMap<>();

         for (DataFormat responseHeaderData : responseHeaderDatas) {
            this.responseHeaders.put(responseHeaderData.getString("NAME"), responseHeaderData.getString("VALUE"));
         }
      }
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      this.commitPreFlight = WAFCommonUtil.toBoolean(true, data.get("COMMIT_PREFLIGHT"));
      Collection<DataFormat> responseHeaderDatas = data.getAllChildAsFormat("RESPONSE_HEADER");
      if (responseHeaderDatas != null) {
         this.responseHeaders = new HashMap<>();

         for (DataFormat responseHeaderData : responseHeaderDatas) {
            this.responseHeaders.put(responseHeaderData.getString("NAME"), responseHeaderData.getString("VALUE"));
         }
      } else {
         this.responseHeaders = null;
      }
   }

   public boolean isCommitPreFlight() {
      return this.commitPreFlight;
   }

   public Map<String, String> getResponseHeaders() {
      return this.responseHeaders;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = super.getData(formatter);
      if (this.isCommitPreFlight()) {
         dataFormat.put("COMMIT_PREFLIGHT", this.isCommitPreFlight());
      }

      if (this.getResponseHeaders() != null) {
         Collection<DataFormat> responseHeaderDatas = new ArrayList<>();

         for (Entry<String, String> headerEntry : this.getResponseHeaders().entrySet()) {
            DataFormat responseHeaderData = formatter.newInstance("CORSAPIResponseHeader");
            responseHeaderData.put("NAME", headerEntry.getKey());
            responseHeaderData.put("VALUE", headerEntry.getValue());
            responseHeaderDatas.add(responseHeaderData);
         }

         dataFormat.putChildViaFormat("RESPONSE_HEADER", responseHeaderDatas);
      }

      return dataFormat;
   }
}
