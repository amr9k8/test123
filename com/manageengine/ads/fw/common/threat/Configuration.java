package com.manageengine.ads.fw.common.threat;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.List;

public class Configuration {
   public static final String THREAT_STORE_IMPL_CLASS = "THREAT_STORE_IMPL_CLASS";
   public static final String THREAT_DATA_STORE_IMPL_CLASS = "THREAT_DATA_STORE_IMPL_CLASS";
   public static final Long THREAT_DEFAULT_SERVER_ID = 1L;
   public static final Long THREAT_ANALYTICS_SERVER_ID = -1L;
   public static final DateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MMM-dd HH:mm:ss");
   public static final int THREAT_LEVEL = 1;
   public static final String[][] FILE_NAME = new String[][]{
      {"L1ip", "L1sub", "SansHigh", "STIXip4", "STIXsub", "STIXurl", "STIXdn"},
      {"L2ip", "L2sub", "SansMedium"},
      {"L3ip", "L3sub", "PhishURL"},
      {"L4ip", "L4sub", "PhishIP", "SansLow"}
   };
   public static final String[][] IP_FILES = new String[][]{{"L1ip", "STIXip4"}, {"L2ip"}, {"L3ip"}, {"L4ip", "PhishIP"}};
   public static final String[][] SUBNET_FILES = new String[][]{{"L1sub", "STIXsub"}, {"L2sub"}, {"L3sub"}, {"L4sub"}};
   public static final String[][] DOMAIN_FILES = new String[][]{{"SansHigh", "STIXdn"}, {"SansMedium"}, new String[0], {"SansLow"}};
   public static final String[][] URL_FILES = new String[][]{{"STIXurl"}, new String[0], {"PhishURL"}, new String[0]};
   public static final String LOG_KEY_THREAT_SOURCE = "THREAT_SOURCE";
   public static final String LOG_KEY_THREAT_REPUTATION = "THREAT_REPUTATION";
   public static final String LOG_KEY_THREAT_CATEGORIES = "THREAT_CATEGORIES";
   public static final List<String> IP_KEYS = Arrays.asList(
      "REMOTEIP",
      "SOURCE_IP",
      "REMOTEHOST",
      "c_ip",
      "s_ip",
      "ip_address",
      "DESTINATION_IP",
      "DEST_IP",
      "HOSTIP",
      "DEVICENAME",
      "IPADDRESS",
      "DOMAIN",
      "BACKENDIP",
      "CLIENTIP",
      "WS_HOST"
   );
   public static final List<String> URL_KEYS = Arrays.asList("URL_SITE", "REQUEST_URI");
   public static final List<String> DOMAIN_KEYS = Arrays.asList("URL_SITE", "REMOTEHOST", "DOMAIN", "IPADDRESS", "WS_HOST");
   public static final List<String> PROTOCOL_KEYS = Arrays.asList("SERVICENAME", "PROTOCOL_APP", "PROTOCOL");
   public static final String URL_ARG = "URL_ARG";

   public static enum MapDBMapName {
      IP("IP"),
      IP_RANGE("IP_RANGE"),
      URLHASH("URLHASH");

      private final String value;

      private MapDBMapName(String value) {
         this.value = value;
      }

      public static Configuration.MapDBMapName valueOff(String value) {
         switch (value) {
            case "L1ip":
            case "STIXip4":
            case "L2ip":
            case "L3ip":
            case "L4ip":
            case "PhishIP":
               return IP;
            case "L1sub":
            case "STIXsub":
            case "L2sub":
            case "L3sub":
            case "L4sub":
               return IP_RANGE;
            case "SansHigh":
            case "STIXdn":
            case "SansMedium":
            case "SansLow":
               return URLHASH;
            case "STIXurl":
            case "PhishURL":
               return URLHASH;
            default:
               return valueOf(value);
         }
      }

      @Override
      public String toString() {
         return this.value;
      }
   }

   public static enum ThreatFeedType {
      IP,
      URL,
      DOMAIN;
   }

   public static enum ThreatServerStatus {
      IDLE,
      POLLING,
      DISCOVERY_FAILED,
      DISCOVERY_RUNNING,
      POLLING_FAILED,
      DISCOVERY_FAILED_FAILURE,
      DISCOVERY_FAILED_BAD_MESSAGE,
      DISCOVERY_FAILED_UNAUTHORIZED,
      DISCOVERY_FAILED_UNSUPPORTED_MESSAGE,
      POLLING_FAILED_FAILURE,
      POLLING_FAILED_BAD_MESSAGE,
      POLLING_FAILED_UNAUTHORIZED,
      POLLING_FAILED_UNSUPPORTED_MESSAGE,
      DISABLED;
   }
}
