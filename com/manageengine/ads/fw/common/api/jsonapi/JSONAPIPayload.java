package com.manageengine.ads.fw.common.api.jsonapi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class JSONAPIPayload {
   private JSONAPIResource data;
   private List<JSONAPIResource> dataCollection;
   private List<JSONAPIError> errors;
   private JSONObject meta;
   private List<JSONAPIResource> included;

   private JSONAPIPayload() {
   }

   private JSONAPIPayload(JSONAPIPayload.Builder builder) {
      if ((builder.data != null || builder.dataCollection != null) && builder.errors != null) {
         throw new IllegalArgumentException("The members data and errors MUST NOT coexist in a JSONAPI Payload.");
      } else if (builder.data == null && builder.dataCollection == null && builder.included != null) {
         throw new IllegalArgumentException("If a JSONAPI Payload does not contain a top-level data key, the included member MUST NOT be present either.");
      } else {
         this.data = builder.data;
         this.dataCollection = builder.dataCollection;
         this.errors = builder.errors;
         this.meta = builder.meta;
         this.included = builder.included;
      }
   }

   public JSONAPIResource getData() {
      return this.data;
   }

   public List<JSONAPIResource> getDataCollection() {
      return this.dataCollection;
   }

   public boolean hasErrors() {
      return this.errors != null && !this.errors.isEmpty();
   }

   public List<JSONAPIError> getErrors() {
      return this.errors;
   }

   public JSONAPIError getFirstErrorObject() {
      return this.errors != null && !this.errors.isEmpty() ? this.errors.get(0) : null;
   }

   public JSONObject getMeta() {
      return this.meta;
   }

   public List<JSONAPIResource> getIncluded() {
      return this.included;
   }

   @Override
   public String toString() {
      JSONObject payload = new JSONObject();
      if (this.data != null || this.dataCollection != null) {
         if (this.data != null) {
            payload.put("data", new JSONObject(this.data.toString()));
         } else {
            payload.put("data", new JSONArray(this.dataCollection.toString()));
         }
      }

      if (this.errors != null) {
         payload.put("errors", new JSONArray(this.errors.toString()));
      }

      if (this.meta != null) {
         payload.put("meta", new JSONObject(this.meta.toString()));
      }

      if (this.included != null) {
         payload.put("included", new JSONArray(this.included.toString()));
      }

      return payload.toString();
   }

   public JSONObject getAsJsonObject() {
      JSONObject payload = new JSONObject();
      if (this.data != null || this.dataCollection != null) {
         if (this.data != null) {
            payload.put("data", new JSONObject(this.data.toString()));
         } else {
            payload.put("data", new JSONArray(this.dataCollection.toString()));
         }
      }

      if (this.errors != null) {
         payload.put("errors", new JSONArray(this.errors.toString()));
      }

      if (this.meta != null) {
         payload.put("meta", new JSONObject(this.meta.toString()));
      }

      if (this.included != null) {
         payload.put("included", new JSONArray(this.included.toString()));
      }

      return payload;
   }

   public static class Builder {
      private JSONAPIResource data;
      private List<JSONAPIResource> dataCollection;
      private List<JSONAPIError> errors;
      private JSONObject meta;
      private List<JSONAPIResource> included;

      public JSONAPIPayload.Builder setData(JSONAPIResource data) {
         this.data = data;
         return this;
      }

      public JSONAPIPayload.Builder setData(List<JSONAPIResource> dataCollection) {
         this.dataCollection = dataCollection;
         return this;
      }

      public JSONAPIPayload.Builder setData(JSONObject request) {
         if (request.has("data")) {
            JSONObject data = request.getJSONObject("data");
            JSONAPIResource resource = null;
            if (data.has("id")) {
               resource = new JSONAPIResource(data.getString("id"), data.optString("type"), data.optJSONObject("attributes"));
            } else {
               resource = new JSONAPIResource(data.optString("type"), data.optJSONObject("attributes"));
            }

            if (data.has("relationships")) {
               List<JSONAPIRelationship> relationshipList = new ArrayList<>();
               JSONObject relationships = data.getJSONObject("relationships");
               Iterator<String> relationshipsNames = relationships.keys();

               while (relationshipsNames.hasNext()) {
                  String relationshipName = relationshipsNames.next();
                  Object relationshipInstance = relationships.getJSONObject(relationshipName).get("data");
                  if (relationshipInstance instanceof JSONObject) {
                     JSONObject relationshipObject = (JSONObject)relationshipInstance;
                     JSONAPIResourceIdentifier JSONAPIResourceIdentifier = new JSONAPIResourceIdentifier(
                        relationshipObject.getString("id"), relationshipObject.getString("type")
                     );
                     JSONAPIRelationship relationship = new JSONAPIRelationship.Builder()
                        .setToOneRelationship(relationshipName, JSONAPIResourceIdentifier)
                        .build();
                     relationshipList.add(relationship);
                  } else {
                     JSONArray relationshipArray = (JSONArray)relationshipInstance;
                     List<JSONAPIResourceIdentifier> relationshipIdentifiers = new ArrayList<>();

                     for (int i = 0; i < relationshipArray.length(); i++) {
                        JSONObject relationshipObject = relationshipArray.getJSONObject(i);
                        JSONAPIResourceIdentifier JSONAPIResourceIdentifier = new JSONAPIResourceIdentifier(
                           relationshipObject.getString("id"), relationshipObject.getString("type")
                        );
                        relationshipIdentifiers.add(JSONAPIResourceIdentifier);
                     }

                     if (!relationshipIdentifiers.isEmpty()) {
                        JSONAPIRelationship relationship = new JSONAPIRelationship.Builder()
                           .setToManyRelationship(relationshipName, relationshipIdentifiers)
                           .build();
                        relationshipList.add(relationship);
                     }
                  }
               }

               resource.setRelationships(relationshipList);
            }

            this.data = resource;
         }

         return this;
      }

      public JSONAPIPayload.Builder setError(String detail) {
         return this.setError(detail, null, null, null, null);
      }

      public JSONAPIPayload.Builder setError(String detail, String status) {
         return this.setError(detail, status, null, null, null);
      }

      public JSONAPIPayload.Builder setError(String detail, String status, String code) {
         return this.setError(detail, status, null, null, code);
      }

      public JSONAPIPayload.Builder setError(String detail, String status, String title, String sourceAttributeKeyName, String code) {
         JSONAPIError error = new JSONAPIError.Builder()
            .setDetail(detail)
            .setStatus(status)
            .setTitle(title)
            .setSource(sourceAttributeKeyName)
            .setCode(code)
            .build();
         return this.setError(error);
      }

      public JSONAPIPayload.Builder setError(JSONAPIError error) {
         this.errors = new ArrayList<>(Arrays.asList(error));
         return this;
      }

      public JSONAPIPayload.Builder setErrors(List<JSONAPIError> errors) {
         this.errors = errors;
         return this;
      }

      public JSONAPIPayload.Builder setMeta(JSONObject meta) {
         this.meta = meta;
         return this;
      }

      public JSONAPIPayload.Builder setIncluded(List<JSONAPIResource> included) {
         this.included = included;
         return this;
      }

      public JSONAPIPayload build() throws IllegalArgumentException {
         return new JSONAPIPayload(this);
      }
   }
}
