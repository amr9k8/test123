package com.manageengine.ads.fw.common.api.rest;

public interface ADSRestConstants {
   String CONTENT_TYPE = "Content-Type";
   String UTF_8 = "UTF-8";
   String ERROR = "error";
   String ERROR_CODE = "code";
   String ERROR_MESSAGE = "message";
   String ERROR_DETAIL = "detail";
   String ERROR_HELP = "help";
   String URI_SEPERATOR = "/";
   String ARRAY_SEPERATOR = ",";
   String JSON_TYPE = "application/json";
   String TYPE_SEPERATOR = ";";
   String CHARSET = "charset";
   String EQUAL_TO = "=";
   String ERROR_TITLE = "title";
   String DATA = "data";
   String EMPTY_STRING = "";
   String META = "meta";
   String LINKS = "links";
   String START_INDEX = "start_index";
   String LIMIT = "limit";
   String TOTAL_NO_OF_OBJS = "total_no_of_objects";
   String ADS_PATH_RESOURCE_MAP = "adsPathResourceMap";
   String NEXT_CURSOR = "next_cursor";
   String CURSOR = "cursor";
   String IS_LAST = "is_last";
   char REQUEST_SORT_MODIFIER = '-';
   String REQUEST_SORT = "sort";

   public static enum ContentType {
      JSON(new String("application/json")),
      FORM(new String("application/x-www-form-urlencoded")),
      MULTI_PART_FORM(new String("multipart/form-data")),
      PLAIN_TEXT(new String("text/plain")),
      OCTET_STREAM("application/octet-stream"),
      XML("application/xml"),
      PDF("application/pdf"),
      ZIP("application/zip"),
      CSV("application/csv"),
      WILDCARD("*/*");

      private final String contentType;

      private ContentType(String contentType) {
         this.contentType = contentType;
      }

      public String getValue() {
         return this.contentType;
      }
   }

   public interface TABLE {
      String FROM = "from";
      String LIMIT = "limit";
      String SORTBY = "sortBy";
      String FIELDS = "fields";
      String CURSOR = "cursor";
   }
}
