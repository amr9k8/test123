package com.manageengine.ads.fw.common.api.jsonapi;

import org.json.JSONObject;

public class JSONAPIError {
   private final String id;
   private final JSONObject links;
   private final String status;
   private final String code;
   private final String title;
   private final String detail;
   private final JSONObject source;
   private final JSONObject meta;

   private JSONAPIError(JSONAPIError.Builder builder) {
      this.id = builder.id;
      this.links = builder.links;
      this.status = builder.status;
      this.code = builder.code;
      this.title = builder.title;
      this.detail = builder.detail;
      this.source = builder.source;
      this.meta = builder.meta;
   }

   public String getId() {
      return this.id;
   }

   public JSONObject getLinks() {
      return this.links;
   }

   public String getStatus() {
      return this.status;
   }

   public String getCode() {
      return this.code;
   }

   public String getTitle() {
      return this.title;
   }

   public String getDetail() {
      return this.detail;
   }

   public JSONObject getSource() {
      return this.source;
   }

   public JSONObject getMeta() {
      return this.meta;
   }

   @Override
   public String toString() {
      JSONObject error = new JSONObject();
      if (this.id != null) {
         error.put("id", this.id);
      }

      if (this.links != null) {
         error.put("links", this.links);
      }

      if (this.status != null) {
         error.put("status", this.status);
      }

      if (this.code != null) {
         error.put("code", this.code);
      }

      if (this.title != null) {
         error.put("title", this.title);
      }

      if (this.detail != null) {
         error.put("detail", this.detail);
      }

      if (this.source != null) {
         error.put("source", this.source);
      }

      if (this.meta != null) {
         error.put("meta", this.meta);
      }

      return error.toString();
   }

   public static class Builder {
      private String id;
      private JSONObject links;
      private String status;
      private String code;
      private String title;
      private String detail;
      private JSONObject source;
      private JSONObject meta;

      public JSONAPIError.Builder setId(String id) {
         this.id = id;
         return this;
      }

      public JSONAPIError.Builder setLinks(JSONObject links) {
         this.links = links;
         return this;
      }

      public JSONAPIError.Builder setStatus(String status) {
         this.status = status;
         return this;
      }

      public JSONAPIError.Builder setCode(String code) {
         this.code = code;
         return this;
      }

      public JSONAPIError.Builder setTitle(String title) {
         this.title = title;
         return this;
      }

      public JSONAPIError.Builder setDetail(String detail) {
         this.detail = detail;
         return this;
      }

      public JSONAPIError.Builder setSource(JSONObject source) {
         this.source = source;
         return this;
      }

      public JSONAPIError.Builder setSource(String attributeKeyName) {
         this.source = new JSONObject().put("pointer", JSONAPIConstants.DATA_ATTRIBUTES_PATH + attributeKeyName);
         return this;
      }

      public JSONAPIError.Builder setMeta(JSONObject meta) {
         this.meta = meta;
         return this;
      }

      public JSONAPIError build() {
         return new JSONAPIError(this);
      }
   }
}
