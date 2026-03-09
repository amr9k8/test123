package com.zoho.waf.util.json;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import java.io.IOException;
import java.time.Duration;

public class DurationSerializer extends JsonSerializer<Duration> {
   public void serialize(Duration value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
      long milliseconds = value.toMillis();
      gen.writeNumber(milliseconds);
   }

   // $VF: synthetic method
   // $VF: bridge method
   public void serialize(Object var1, JsonGenerator var2, SerializerProvider var3) throws IOException {
      this.serialize((Duration)var1, var2, var3);
   }
}
