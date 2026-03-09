package com.manageengine.ads.fw.common.api.jsonapi;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public abstract class JSONAPIResourceHandler {
   private String resourceIdentifier;
   private JSONObject queryParams;
   private JSONAPIPayload jsonAPIRequestPayload;
   private HttpServletRequest httpServletRequest;

   public JSONAPIResourceHandler(String resourceIdentifier, JSONObject queryParams, JSONAPIPayload jsonAPIRequestPayload, HttpServletRequest httpServletRequest) {
      this.resourceIdentifier = resourceIdentifier;
      this.queryParams = queryParams;
      this.jsonAPIRequestPayload = jsonAPIRequestPayload;
      this.httpServletRequest = httpServletRequest;
   }

   public String getResourceIdentifier() {
      return this.resourceIdentifier;
   }

   public JSONObject getQueryParams() {
      return this.queryParams;
   }

   public JSONAPIPayload getJSONAPIRequestPayload() {
      return this.jsonAPIRequestPayload;
   }

   public HttpServletRequest getHttpServletRequest() {
      return this.httpServletRequest;
   }

   public abstract JSONAPIPayload handleGET();

   public abstract JSONAPIPayload handlePOST();

   public abstract JSONAPIPayload handlePATCH();

   public abstract JSONAPIPayload handleDELETE();
}
