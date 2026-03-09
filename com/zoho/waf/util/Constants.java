package com.zoho.waf.util;

import java.io.File;

public class Constants {
   public static final String SECURITY_ADMIN = "SecurityAdmin";
   public static final String CONTENT_TYPE_SERIALIZED_OBJECT = "application/java-serialized-object";
   public static final String CONTENT_TYPE_JSON = "application/json";
   public static final String CONTENT_TYPE_XML = "application/xml";
   public static final String CONTENT_TYPE_TEXT = "application/octet-stream";
   public static final String CONTENT_TYPE_ZIP = "application/zip";
   public static final String CONTENT_TYPE_CSV = "application/csv";
   public static final String CONTENT_TYPE_IMG = "image/png";
   public static final String SERVER_DIR = "AS.SERVER.DIR";
   public static final String CONTENT_TYPE_HEADER = "Content-Type";
   public static final int SUCCESS_STATUS_CODE = 200;
   public static final int ERROR_STATUS_CODE = 456;
   public static final String MESSAGE_KEY = "MESSAGE";
   public static final String SUCCESS_KEY = "SUCCESS";
   public static final String ERROR_KEY = "ERROR";
   public static final String STATUS_KEY = "STATUS";
   public static final String TOTAL_COUNT_KEY = "TOTAL_COUNT";
   public static final String DATA_KEY = "DATA";
   public static final String CURRENT_PAGE_KEY = "CURRENT_PAGE";
   public static final String PER_PAGE_KEY = "PER_PAGE";
   public static final String DOWNLOAD_HOME = System.getProperty("user.home") + File.separator + "appsense_download_home";
   public static final String IPV4_REGEX = "^(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$";
   public static final String IPV6_REGEX = "(?:^|(?<=\\s))(([0-9a-fA-F]{1,4}:){7,7}[0-9a-fA-F]{1,4}|([0-9a-fA-F]{1,4}:){1,7}:|([0-9a-fA-F]{1,4}:){1,6}:[0-9a-fA-F]{1,4}|([0-9a-fA-F]{1,4}:){1,5}(:[0-9a-fA-F]{1,4}){1,2}|([0-9a-fA-F]{1,4}:){1,4}(:[0-9a-fA-F]{1,4}){1,3}|([0-9a-fA-F]{1,4}:){1,3}(:[0-9a-fA-F]{1,4}){1,4}|([0-9a-fA-F]{1,4}:){1,2}(:[0-9a-fA-F]{1,4}){1,5}|[0-9a-fA-F]{1,4}:((:[0-9a-fA-F]{1,4}){1,6})|:((:[0-9a-fA-F]{1,4}){1,7}|:)|fe80:(:[0-9a-fA-F]{0,4}){0,4}%[0-9a-zA-Z]{1,}|::(ffff(:0{1,4}){0,1}:){0,1}((25[0-5]|(2[0-4]|1{0,1}[0-9]){0,1}[0-9])\\.){3,3}(25[0-5]|(2[0-4]|1{0,1}[0-9]){0,1}[0-9])|([0-9a-fA-F]{1,4}:){1,4}:((25[0-5]|(2[0-4]|1{0,1}[0-9]){0,1}[0-9])\\.){3,3}(25[0-5]|(2[0-4]|1{0,1}[0-9]){0,1}[0-9]))(?=\\s|$)";
   public static final String TEMP_DIR_PATH = System.getProperty("java.io.tmpdir");
}
