package com.manageengine.ads.fw.common.api.jsonapi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class JSONAPIRelationship {
   private String relationshipName;
   private boolean isToOneRelationship;
   private boolean isToManyRelationship;
   private List<JSONAPIResourceIdentifier> data;

   private JSONAPIRelationship(JSONAPIRelationship.Builder builder) {
      this.relationshipName = builder.relationshipName;
      this.isToOneRelationship = builder.isToOneRelationship;
      this.isToManyRelationship = builder.isToManyRelationship;
      this.data = builder.data;
   }

   public String getRelationshipName() {
      return this.relationshipName;
   }

   public JSONAPIResourceIdentifier getToOneResourceIdentifier() {
      return this.isToOneRelationship ? this.data.get(0) : null;
   }

   public List<JSONAPIResourceIdentifier> getToManyResourceIdentifier() {
      return this.isToManyRelationship ? this.data : null;
   }

   public boolean isToOneRelationship() {
      return this.isToOneRelationship;
   }

   public boolean isToManyRelationship() {
      return this.isToManyRelationship;
   }

   @Override
   public String toString() {
      JSONObject data = new JSONObject();
      if (this.isToOneRelationship) {
         if (this.getToOneResourceIdentifier() != null) {
            data.put("data", new JSONObject(this.getToOneResourceIdentifier().toString()));
         }
      } else if (this.isToManyRelationship && this.getToManyResourceIdentifier() != null) {
         data.put("data", new JSONArray(this.getToManyResourceIdentifier().toString()));
      }

      return data.toString();
   }

   public static class Builder {
      private String relationshipName;
      private boolean isToOneRelationship;
      private boolean isToManyRelationship;
      private List<JSONAPIResourceIdentifier> data;

      public JSONAPIRelationship.Builder setToOneRelationship(String relationshipName, JSONAPIResourceIdentifier resourceIdentifier) {
         this.isToOneRelationship = true;
         this.relationshipName = relationshipName;
         this.data = new ArrayList<>(Arrays.asList(resourceIdentifier));
         return this;
      }

      public JSONAPIRelationship.Builder setToManyRelationship(String relationshipName, List<JSONAPIResourceIdentifier> resourceIdentifiers) {
         this.isToManyRelationship = true;
         this.relationshipName = relationshipName;
         this.data = resourceIdentifiers;
         return this;
      }

      public JSONAPIRelationship build() {
         return new JSONAPIRelationship(this);
      }
   }
}
