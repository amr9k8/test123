package com.zoho.mickey.server.readonly;

import net.openhft.chronicle.wire.SelfDescribingMarshallable;
import org.jetbrains.annotations.NotNull;

public class DataMarshall extends SelfDescribingMarshallable {
   private String key;
   private String value;

   @NotNull
   public String toString() {
      return "MyData{key=" + this.key + ", value='" + this.value + '\'' + '}';
   }

   public String getKey() {
      return this.key;
   }

   public String getValue() {
      return this.value;
   }

   public void setKey(String key) {
      this.key = key;
   }

   public void setValue(String value) {
      this.value = value;
   }
}
