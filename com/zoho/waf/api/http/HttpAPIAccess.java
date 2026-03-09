package com.zoho.waf.api.http;

import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import java.util.Collection;
import java.util.List;

public class HttpAPIAccess {
   private final HttpAPIDefinition apiDefinition;
   private final HttpResponseDefinition response;
   private final long startTime;
   private final long timeTaken;
   private final WAFAppHttpAPI httpAPIRule;
   private final WAFStatus status;
   private final Collection<AttackMeta> blockedAttacks;
   private final Collection<AttackMeta> suspectedAttacks;
   private final Collection<AttackMeta> allowedAttacks;
   private final List<HttpAPIFileUpload> fileUploads;

   public HttpAPIAccess(
      HttpAPIDefinition apiDefinition,
      HttpResponseDefinition response,
      long startTime,
      long timeTaken,
      WAFAppHttpAPI httpAPIRule,
      WAFStatus status,
      Collection<AttackMeta> blockedAttacks,
      Collection<AttackMeta> suspectedAttacks,
      Collection<AttackMeta> allowedAttacks,
      List<HttpAPIFileUpload> fileUploads
   ) {
      this.apiDefinition = apiDefinition;
      this.response = response;
      this.startTime = startTime;
      this.timeTaken = timeTaken;
      this.httpAPIRule = httpAPIRule;
      this.status = status;
      this.blockedAttacks = blockedAttacks;
      this.suspectedAttacks = suspectedAttacks;
      this.allowedAttacks = allowedAttacks;
      this.fileUploads = fileUploads;
   }

   public HttpAPIDefinition getHttpAPI() {
      return this.apiDefinition;
   }

   public HttpRequestDefinition getRequest() {
      return this.apiDefinition;
   }

   public HttpResponseDefinition getResponse() {
      return this.response;
   }

   public long getStartTime() {
      return this.startTime;
   }

   public long getTimeTaken() {
      return this.timeTaken;
   }

   public WAFAppHttpAPI getHttpAPIRule() {
      return this.httpAPIRule;
   }

   public WAFStatus getStatus() {
      return this.status;
   }

   public Collection<AttackMeta> getBlockedAttacks() {
      return this.blockedAttacks;
   }

   public Collection<AttackMeta> getSuspectedAttacks() {
      return this.suspectedAttacks;
   }

   public Collection<AttackMeta> getAllowedAttacks() {
      return this.allowedAttacks;
   }

   public List<HttpAPIFileUpload> getFileUploads() {
      return this.fileUploads;
   }
}
