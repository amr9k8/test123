package com.zoho.waf.agent.http;

import com.zoho.waf.api.http.HttpAPIAccess;
import com.zoho.waf.api.http.HttpAPIFileUpload;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import java.util.ArrayList;
import java.util.List;

public class HttpAPIAccessTracker extends AbstractStatusTracker implements HttpAccessTracker {
   private HttpAPIDefinition apiDefinition;
   private HttpResponseDefinition response;
   private long startTime = System.currentTimeMillis();
   private long endTime;
   private WAFAppHttpAPI httpAPIRule;
   private List<HttpAPIFileUpload> fileuploads;

   public HttpAPIAccessTracker(HttpAPIDefinition apiDefinition) {
      this.apiDefinition = apiDefinition;
      this.response = apiDefinition.getResponse();
   }

   public HttpAPIDefinition getApiDefinition() {
      return this.apiDefinition;
   }

   public WAFAppHttpAPI getHttpAPIRule() {
      return this.httpAPIRule;
   }

   public void apiTransactionCompleted() {
      this.endTime = System.currentTimeMillis();
   }

   public void setHttpAPIRule(WAFAppHttpAPI httpAPIRule) {
      this.httpAPIRule = httpAPIRule;
   }

   @Override
   public void trackFileUpload(HttpAPIFileUpload fileUpload) {
      if (this.fileuploads == null) {
         this.fileuploads = new ArrayList<>();
      }

      this.fileuploads.add(fileUpload);
   }

   private long getTimeTaken() {
      return this.endTime - this.startTime;
   }

   public HttpAPIAccess getTrackedHttpAPIAccess() {
      return new HttpAPIAccess(
         this.apiDefinition,
         this.response,
         this.startTime,
         this.getTimeTaken(),
         this.httpAPIRule,
         this.getTrackedStatus(),
         this.getBlockedAttacks(),
         this.getSuspectedAttacks(),
         this.getAlloweddAttacks(),
         this.fileuploads
      );
   }
}
