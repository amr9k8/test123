package com.manageengine.ads.fw.common.threat.util;

import com.manageengine.ads.fw.common.threat.Configuration;
import com.manageengine.ads.fw.common.threat.data.ThreatSourceValue;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

public class ThreatLogParser {
   public static final Pattern IP_ADDRESS = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");

   public static String getTimeFromLog(Map log) {
      return String.valueOf(log.get("TIME"));
   }

   public static String getUUIDFromLog(Map log) {
      return String.valueOf(log.get("UUID"));
   }

   public static String getTimeFromLog(JSONObject log) throws JSONException {
      return String.valueOf(log.get("TIME"));
   }

   public static String getUUIDFromLog(JSONObject log) throws JSONException {
      return String.valueOf(log.get("UUID"));
   }

   public static Set<ThreatSourceValue> getThreatSourcesFromLog(Map log) {
      HashSet<ThreatSourceValue> threatSourceValues = new HashSet<>();

      for (String IP_KEY_NAME : Configuration.IP_KEYS) {
         if (log.containsKey(IP_KEY_NAME)) {
            String threatValue = log.get(IP_KEY_NAME).toString().trim();
            if (!"-".equals(threatValue)) {
               threatSourceValues.add(new ThreatSourceValue(Configuration.ThreatFeedType.IP, threatValue));
            }
         }
      }

      for (String URL_KEY_NAME : Configuration.URL_KEYS) {
         for (String PROTOCOL_KEY_NAME : Configuration.PROTOCOL_KEYS) {
            if (log.containsKey(URL_KEY_NAME) && log.containsKey(PROTOCOL_KEY_NAME)) {
               StringBuilder url = new StringBuilder(log.get(PROTOCOL_KEY_NAME).toString()).append("://").append(log.get(URL_KEY_NAME).toString());
               if (log.containsKey("URL_ARG")) {
                  String urlArg = log.get("URL_ARG").toString();
                  url.append(urlArg);
               }

               threatSourceValues.add(new ThreatSourceValue(Configuration.ThreatFeedType.URL, url.toString().trim()));
            }
         }
      }

      for (String DOMAIN_KEY_NAME : Configuration.DOMAIN_KEYS) {
         if (log.containsKey(DOMAIN_KEY_NAME)) {
            threatSourceValues.add(new ThreatSourceValue(Configuration.ThreatFeedType.DOMAIN, log.get(DOMAIN_KEY_NAME).toString().trim().toLowerCase()));
         }
      }

      return threatSourceValues;
   }

   public static Set<ThreatSourceValue> getThreatSourcesFromLog(JSONObject log) throws JSONException {
      HashSet<ThreatSourceValue> threatSourceValues = new HashSet<>();

      for (String IP_KEY_NAME : Configuration.IP_KEYS) {
         if (log.has(IP_KEY_NAME)) {
            String threatValue = log.get(IP_KEY_NAME).toString().trim();
            Matcher matcher = IP_ADDRESS.matcher(threatValue);
            if (!"-".equals(threatValue) && matcher.find()) {
               threatSourceValues.add(new ThreatSourceValue(Configuration.ThreatFeedType.IP, threatValue));
            }
         }
      }

      for (String URL_KEY_NAME : Configuration.URL_KEYS) {
         for (String PROTOCOL_KEY_NAME : Configuration.PROTOCOL_KEYS) {
            if (log.has(URL_KEY_NAME) && log.has(PROTOCOL_KEY_NAME)) {
               StringBuilder url = new StringBuilder(log.get(PROTOCOL_KEY_NAME).toString()).append("://").append(log.get(URL_KEY_NAME).toString());
               if (log.has("URL_ARG")) {
                  String urlArg = log.get("URL_ARG").toString();
                  url.append(urlArg);
               }

               threatSourceValues.add(new ThreatSourceValue(Configuration.ThreatFeedType.URL, url.toString().trim()));
            }
         }
      }

      for (String DOMAIN_KEY_NAME : Configuration.DOMAIN_KEYS) {
         if (log.has(DOMAIN_KEY_NAME)) {
            String threatValue = log.get(DOMAIN_KEY_NAME).toString().trim();
            Matcher matcher = IP_ADDRESS.matcher(threatValue);
            if (!matcher.find()) {
               threatSourceValues.add(new ThreatSourceValue(Configuration.ThreatFeedType.DOMAIN, threatValue.trim().toLowerCase()));
            } else {
               threatSourceValues.add(new ThreatSourceValue(Configuration.ThreatFeedType.IP, threatValue));
            }
         }
      }

      return threatSourceValues;
   }
}
