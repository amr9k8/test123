package com.sun.activation.registries;

public class MimeTypeEntry {
   private String type;
   private String extension;

   public MimeTypeEntry(String var1, String var2) {
      this.type = var1;
      this.extension = var2;
   }

   public String getFileExtension() {
      return this.extension;
   }

   public String getMIMEType() {
      return this.type;
   }

   public String toString() {
      return "MIMETypeEntry: " + this.type + ", " + this.extension;
   }
}
