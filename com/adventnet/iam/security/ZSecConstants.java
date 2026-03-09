package com.adventnet.iam.security;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ZSecConstants {
   public static final String ZSEC_REQUEST_PATH = "ZSEC_REQUEST_PATH";
   public static final String ZSEC_URL_UNIQUE_PATH = "ZSEC_URL_UNIQUE_PATH";
   public static final String ZSEC_PROXY_URL_UNIQUE_PATH = "ZSEC_PROXY_URL_UNIQUE_PATH";
   static final String ENC_SHAREDKEY_URL = "/zwaf/encryption/sharedkey";
   static final int ENC_SHAREDKEY_VALIDITY_IN_HOURS = 168;
   static final String ENC_CLIENT_ID = "_zwaf_enc_clientid";
   static final String ENC_SERVER_ID = "_zwaf_enc_serverid";
   static final String ENC_KEY_META_FETCH_URL = "/zwaf/encryption/server/keymeta";
   static final String ENC_HANDSHAKE_URL = "/zwaf/encryption/handshake";
   static final String ENC_SERVERKEY_FETCH_API_URL = "/zwaf/encryption/server/key";
   static final String ENC_SERVERKEY_FETCH_URL = "/zwaf/encryption/server/key/fetch";
   static final String WAF_ENCRYPTION_ID = "Waf-Encryption-Id";
   static final String WAF_ENCRYPTION_KEY = "Waf-Encryption-Key";
   static final String WAF_ENCRYPTION_CLIENT_KEY = "Waf-Encryption-Client-Key";
   static final int ENC_CLIENT_KEY_VALIDITY_IN_HOURS = 24;
   static final int ENC_CLIENT_ID_COOKIE_VALIDITY_IN_SECONDS = 72000;
   static final String WAF_ENCRYPTION_MULTIPART_BOUNDARY = "Waf-Encryption-Multipart-Boundary";
   static final String WAF_ENCRYPTION_MULTIPART_DATA = "Waf-Encryption-Multipart-Data";
   static final List<String> WAF_ENCRYPTION_MULTIPART_PARAMS = new ArrayList<>(
      Arrays.asList("Waf-Encryption-Multipart-Boundary", "Waf-Encryption-Multipart-Data", "Waf-Encryption-Key")
   );
   static final List<String> WAF_URLS = new ArrayList<>(
      Arrays.asList(
         "/zwaf/encryption/server/keymeta",
         "/zwaf/encryption/handshake",
         "/zwaf/encryption/server/key/fetch",
         "/zwaf/encryption/server/key",
         "/zwaf/encryption/sharedkey",
         "/getzsecservicename"
      )
   );
   static final String APP_MONITORING_URL = "/_app/monitoring/status";

   public static enum DESTINATION_TYPE {
      FOLDER,
      ZIP,
      NONE;
   }

   public static enum DataType {
      Vcard("vcardArray"),
      Property("properties"),
      Csv("csv");

      public static Map<String, String> errorcodeMap = new HashMap<>();
      public String value;
      public static List<String> dataTypesList;

      private DataType(String value) {
         this.value = value;
      }

      public static List<String> getDataTypeList() {
         if (dataTypesList == null) {
            dataTypesList = new ArrayList<>();

            for (ZSecConstants.DataType d : values()) {
               dataTypesList.add(d.value);
            }
         }

         return dataTypesList;
      }

      static {
         errorcodeMap.put("vcardArray", "VCARD/VCARDARRAY PARSE ERROR");
         errorcodeMap.put("properties", "PROPERTIES_PARSE_ERROR");
         errorcodeMap.put("csv", "CSV PARSE ERROR");
         errorcodeMap.put("image", "IMAGE_DIMENSIONS_EXCEEDED");
      }
   }

   public static enum ENCRYPTION_TYPE {
      PAYLOAD,
      CLIENT;
   }

   public static enum TRUSTED_FEATURES {
      CORS(0),
      IFRAME(1);

      public int value;

      private TRUSTED_FEATURES(int value) {
         this.value = value;
      }
   }
}
