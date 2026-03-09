package com.zoho.waf.core.parser.geoip;

import com.github.benmanes.caffeine.cache.Cache;
import com.zoho.waf.core.parser.GeoIPParser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.type.GeoIP;
import com.zoho.waf.core.type.def.GeoIPDefinition;
import com.zoho.waf.util.HttpCall;
import com.zoho.waf.util.cache.CacheManager;
import com.zoho.waf.util.json.JSONFactory;
import com.zoho.waf.util.metrics.MetricsManager;
import com.zoho.waf.util.metrics.MonitorMetrics;
import io.micrometer.core.instrument.Timer.Sample;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ZohoGeoIPParser extends GeoIPParser {
   private static final Logger LOGGER = Logger.getLogger(ZohoGeoIPParser.class.getName());
   private static final long SIZE = 1000L;
   private static final long EXPIRE_TIME_IN_MINS = Duration.ofHours(6L).toMinutes();
   private static final Cache<String, GeoIPDefinition> GEO_IP_CACHE = CacheManager.createCache(
      "GeoIpCache", 1000L, EXPIRE_TIME_IN_MINS, TimeUnit.MINUTES, "monitor", "geo_ip_parser"
   );
   private static String geoIpUrl = null;
   private GeoIPDefinition geoIp;

   public static void setGeoIpUrl(String url) {
      geoIpUrl = url;
   }

   public static String getGeoIpUrl() {
      return geoIpUrl;
   }

   public ZohoGeoIPParser(String ipAddress) {
      super(ipAddress);
   }

   @Override
   public Object parse() throws Exception {
      Sample timerSample = MetricsManager.getTimerSample();
      boolean status = true;

      try {
         if (this.ipAddress == null) {
            status = false;
            LOGGER.log(Level.SEVERE, "IP address is null");
            throw new ParseException(ParseErrorCode.ERROR_INVALID_INPUT);
         }

         this.geoIp = (GeoIPDefinition)GEO_IP_CACHE.getIfPresent(this.ipAddress);
         if (this.geoIp == null) {
            if (geoIpUrl == null) {
               status = false;
               LOGGER.log(Level.SEVERE, "GeoIP detail fetch was un-successful, no url present for connection");
               throw new ParseException(ParseErrorCode.ERROR_PARSER_NOT_INTIALIZED);
            }

            String url = geoIpUrl + "?ip=" + this.ipAddress + "&type=json";
            HttpCall httpcall = new HttpCall(url, "GET");
            httpcall.setConnectionTimeout(0);
            String resp = httpcall.getResponse();
            if (!httpcall.isSuccess()) {
               LOGGER.log(Level.SEVERE, "GeoIP details fetch failed with status : {0}", new Object[]{httpcall.getResponseCode()});
               throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED);
            }

            JSONObject jsonObject = JSONFactory.library().desJSONObject(resp);
            String country = jsonObject.getString("COUNTRY_NAME");
            String countryCode = getISOAlpha2Code(jsonObject.getString("COUNTRY_CODE"));
            String region = jsonObject.getString("REGION");
            String city = jsonObject.getString("CITY");
            double lat = jsonObject.getDouble("LATITUDE");
            double lon = jsonObject.getDouble("LONGITUDE");
            this.geoIp = new GeoIP(country, countryCode, region, city, lat, lon);
            GEO_IP_CACHE.put(this.ipAddress, this.geoIp);
         }
      } finally {
         if (status) {
            timerSample.stop(MonitorMetrics.GEO_IP_PRASER_SUCCESS.getTimer());
         } else {
            timerSample.stop(MonitorMetrics.GEO_IP_PRASER_FAILURE.getTimer());
         }
      }

      return this;
   }

   @Override
   public GeoIPDefinition getGeoIP() {
      return this.geoIp;
   }

   private static String getISOAlpha2Code(String code) {
      if (code.equalsIgnoreCase("UK")) {
         code = "GB";
      }

      return code;
   }
}
