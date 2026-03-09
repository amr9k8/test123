package com.manageengine.ads.fw.common.api.jsonapi;

import org.json.JSONObject;

public class JSONAPIResourceIdentifier {
   private String id;
   private String type;

   public JSONAPIResourceIdentifier(String id, String type) {
      this.id = id;
      this.type = type;
   }

   public String getId() {
      return this.id;
   }

   public void setId(String id) {
      this.id = id;
   }

   public String getType() {
      return this.type;
   }

   public void setType(String type) {
      this.type = type;
   }

   @Override
   public String toString() {
      return new JSONObject().put("id", this.id).put("type", this.type).toString();
   }
}
