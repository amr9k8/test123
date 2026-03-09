package com.manageengine.ads.fw.common.api.rest.response;

import org.json.JSONObject;

public class APIResponseSuccess<T> extends APIResponse {
   private T responseMessage;
   private JSONObject links;
   private JSONObject meta;

   public APIResponseSuccess() {
      this(null);
   }

   public APIResponseSuccess(T responseMessage) {
      this(200, responseMessage);
   }

   public APIResponseSuccess(Integer statusCode, T responseMessage) {
      this.setStatus(statusCode);
      this.setContentType("application/json");
      this.setCharacterEncoding("UTF-8");
      this.responseMessage = responseMessage;
   }

   @Override
   public String getContent() {
      JSONObject data = new JSONObject();
      data.put("data", this.responseMessage == null ? "" : this.responseMessage);
      if (this.links != null) {
         data.put("links", this.links);
      }

      if (this.meta != null) {
         data.put("meta", this.meta);
      }

      return data.toString();
   }

   public T getResponseMessage() {
      return this.responseMessage;
   }

   public void setResponseMessage(T responseMessage) {
      this.responseMessage = responseMessage;
   }

   public JSONObject getLinks() {
      return this.links;
   }

   public String getLink(String linkName) {
      return this.links == null ? null : this.links.getString(linkName);
   }

   public void setLinks(JSONObject links) {
      this.links = links;
   }

   public void addLink(String linkName, String link) {
      if (this.links == null) {
         this.links = new JSONObject();
      }

      this.links.put(linkName, link);
   }

   public JSONObject getMetaData() {
      return this.meta;
   }

   public void setMetaData(JSONObject meta) {
      this.meta = meta;
   }

   public void addMetaData(String metaKey, Object metaData) {
      if (metaKey == null) {
         throw new NullPointerException("metaKey is null");
      } else {
         if (this.meta == null) {
            this.meta = new JSONObject();
         }

         if (metaData == null) {
            metaData = JSONObject.NULL;
         }

         this.meta.put(metaKey, metaData);
      }
   }

   public void removeMetaData(String metaKey) {
      this.meta.remove(metaKey);
   }
}
