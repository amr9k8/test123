package com.zoho.waf.util.json;

import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.datatype.jsonorg.JSONObjectDeserializer;
import java.io.IOException;
import org.json.JSONObject;

public class WAFJSONObjectDeserializer extends JSONObjectDeserializer {
   public JSONObject deserialize(JsonParser jp, DeserializationContext ctxt) throws IOException, JsonProcessingException {
      JsonToken t = jp.getCurrentToken();
      if (t != JsonToken.START_OBJECT) {
         throw JsonMappingException.from(ctxt, "Not valid JSON Object");
      } else {
         return super.deserialize(jp, ctxt);
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   public Object deserialize(JsonParser var1, DeserializationContext var2) throws IOException, JacksonException {
      return this.deserialize(var1, var2);
   }
}
