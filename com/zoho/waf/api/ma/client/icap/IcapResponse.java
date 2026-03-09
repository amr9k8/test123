package com.zoho.waf.api.ma.client.icap;

import java.util.Map;

public class IcapResponse {
   private IcapResponseStatus status;
   private Map<String, String> headers;

   public IcapResponse(String status, Map<String, String> responseMap) {
      this.status = IcapResponseStatus.fromCode(status);
      this.headers = responseMap;
   }

   public IcapResponseStatus getStatus() {
      return this.status;
   }

   public String getHeader(String key) {
      return this.headers != null ? this.headers.get(key) : null;
   }
}
