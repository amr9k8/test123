package com.manageengine.ads.fw.common.api.jsonapi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONObject;

public class JSONAPIResource {
   private String id;
   private String type;
   private JSONObject attributes;
   private List<JSONAPIRelationship> relationships;
   private JSONObject meta;

   public JSONAPIResource(String type, JSONObject attributes) {
      this.type = type;
      this.attributes = attributes;
   }

   public JSONAPIResource(String id, String type, JSONObject attributes) {
      this.id = id;
      this.type = type;
      this.attributes = attributes;
   }

   public void setId(String id) {
      this.id = id;
   }

   public String getId() {
      return this.id;
   }

   public JSONObject getAttributes() {
      return this.attributes;
   }

   public List<JSONAPIRelationship> getRelationships() {
      return this.relationships;
   }

   public JSONAPIRelationship getRelationships(String relationshipName) {
      for (JSONAPIRelationship relationship : this.relationships) {
         if (relationship.getRelationshipName().equals(relationshipName)) {
            return relationship;
         }
      }

      return null;
   }

   public void setRelationships(List<JSONAPIRelationship> relationships) {
      this.relationships = relationships;
   }

   public void setRelationships(JSONAPIRelationship relationships) {
      this.relationships = new ArrayList<>(Arrays.asList(relationships));
   }

   public JSONObject getMeta() {
      return this.meta;
   }

   public void setMeta(JSONObject meta) {
      this.meta = meta;
   }

   @Override
   public String toString() {
      JSONObject resource = new JSONObject();
      if (this.id != null && !this.id.isEmpty()) {
         resource.put("id", this.id);
      }

      if (this.type != null && !this.type.isEmpty()) {
         resource.put("type", this.type);
      }

      if (this.attributes != null && !this.attributes.isEmpty()) {
         resource.put("attributes", this.attributes);
      }

      if (this.relationships != null && !this.relationships.isEmpty()) {
         JSONObject relationships = new JSONObject();

         for (JSONAPIRelationship relationship : this.relationships) {
            relationships.put(relationship.getRelationshipName(), new JSONObject(relationship.toString()));
         }

         resource.put("relationships", relationships);
      }

      if (this.meta != null && !this.meta.isEmpty()) {
         resource.put("meta", this.meta);
      }

      return resource.toString();
   }
}
