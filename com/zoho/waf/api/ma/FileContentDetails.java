package com.zoho.waf.api.ma;

import org.json.JSONObject;

public class FileContentDetails {
   private String contentHashMD5;
   private String contentHashSHA256;
   private String contentType;
   private long contentSize;

   public FileContentDetails(String contentHashMD5, String contentHashSHA256, String contentType, long contentSize) {
      this.contentHashMD5 = contentHashMD5;
      this.contentHashSHA256 = contentHashSHA256;
      this.contentType = contentType;
      this.contentSize = contentSize;
   }

   public FileContentDetails(JSONObject contentJsonObject) {
      this.contentHashMD5 = contentJsonObject.getString("MD5");
      this.contentHashSHA256 = contentJsonObject.getString("SHA256");
      this.contentType = contentJsonObject.getString("TYPE");
      this.contentSize = Integer.parseInt(contentJsonObject.getString("SIZE"));
   }

   public String getContentHashMD5() {
      return this.contentHashMD5;
   }

   public String getContentHashSHA256() {
      return this.contentHashSHA256;
   }

   public String getContentType() {
      return this.contentType;
   }

   public long getContentSize() {
      return this.contentSize;
   }

   @Override
   public String toString() {
      return "MD5 Hash : "
         + this.getContentHashMD5()
         + "\tSHA256 : "
         + this.getContentHashSHA256()
         + "\tTYPE : "
         + this.getContentType()
         + "\tSIZE : "
         + this.getContentSize();
   }

   public JSONObject toJson() {
      return new JSONObject()
         .put(FileContentDetails.JsonKeys.MD5.name(), this.getContentHashMD5())
         .put(FileContentDetails.JsonKeys.SHA256.name(), this.getContentHashSHA256())
         .put(FileContentDetails.JsonKeys.TYPE.name(), this.getContentSize())
         .put(FileContentDetails.JsonKeys.SIZE.name(), this.getContentSize());
   }

   public static enum JsonKeys {
      MD5,
      SHA256,
      TYPE,
      SIZE;

      // $VF: synthetic method
      private static FileContentDetails.JsonKeys[] $values() {
         return new FileContentDetails.JsonKeys[]{MD5, SHA256, TYPE, SIZE};
      }
   }
}
