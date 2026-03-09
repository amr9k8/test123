package com.zoho.waf.core.parser.useragent;

import com.github.benmanes.caffeine.cache.Cache;
import com.zoho.waf.core.parser.UseragentParser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.type.Useragent;
import com.zoho.waf.core.type.def.UseragentDefinition;
import com.zoho.waf.util.HashUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.cache.CacheManager;
import com.zoho.waf.util.metrics.MetricsManager;
import com.zoho.waf.util.metrics.MonitorMetrics;
import io.micrometer.core.instrument.Timer.Sample;
import java.io.FileInputStream;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import ua_parser.Client;
import ua_parser.Parser;

public class UAUseragentParser extends UseragentParser {
   private static Parser uaParser;
   private static final Logger LOGGER = Logger.getLogger(UAUseragentParser.class.getName());
   private static final String OTHER = "Other";
   private static final long SIZE = 1000L;
   private static final long EXPIRE_TIME_IN_MINS = Duration.ofHours(6L).toMinutes();
   private static final Cache<String, UseragentDefinition> USERAGENT_CACHE = CacheManager.createCache(
      "UseragentCache", 1000L, EXPIRE_TIME_IN_MINS, TimeUnit.MINUTES, "monitor", "useragent_parser"
   );
   private UseragentDefinition useragent;
   private static boolean loadUAParser = true;

   public UAUseragentParser(String useragentStr) {
      super(useragentStr);
   }

   @Override
   public Object parse() throws Exception {
      Sample timerSample = MetricsManager.getTimerSample();
      boolean status = false;

      try {
         if (this.useragentStr == null) {
            LOGGER.log(Level.SEVERE, "useragent is null");
            throw new ParseException(ParseErrorCode.ERROR_INVALID_INPUT);
         }

         String useragentHash = HashUtil.getHash(this.useragentStr, HashUtil.HashType.SHA256);
         this.useragent = (UseragentDefinition)USERAGENT_CACHE.getIfPresent(useragentHash);
         if (this.useragent == null) {
            Client c = getUaParser().parse(this.useragentStr);
            this.useragent = new Useragent(
               c.device.family,
               this.getDeviceType(this.useragentStr, c.device.family),
               c.os.family,
               this.getVersion(c.os.major),
               this.getVersion(c.os.minor),
               c.userAgent.family,
               this.getVersion(c.userAgent.major),
               this.getVersion(c.userAgent.minor)
            );
            USERAGENT_CACHE.put(useragentHash, this.useragent);
            status = true;
         }
      } finally {
         if (status) {
            timerSample.stop(MonitorMetrics.USERAGENT_PRASER_SUCCESS.getTimer());
         } else {
            timerSample.stop(MonitorMetrics.USERAGENT_PRASER_FAILURE.getTimer());
         }
      }

      return this;
   }

   @Override
   public UseragentDefinition getUseragent() {
      return this.useragent;
   }

   private int getVersion(String val) {
      int version = -1;

      try {
         version = Integer.valueOf(val);
      } catch (NumberFormatException var4) {
         LOGGER.log(Level.SEVERE, "Invalid number : {0} Reason : {1}", new Object[]{val, var4.getMessage()});
      }

      return version;
   }

   private String getDeviceType(String uaString, String deviceName) {
      DeviceType[] deviceTypes = DeviceType.values();

      for (DeviceType deviceType : deviceTypes) {
         Pattern deviceTypePattern = DeviceType.getPattern(deviceType);
         if (deviceTypePattern != null && deviceTypePattern.matcher(StringUtil.toLowerCase(deviceName)).matches()) {
            return deviceType.getKey();
         }
      }

      if (uaString.contains("Android")) {
         return uaString.contains("Mobile") ? DeviceType.MOBILE.getKey() : DeviceType.TABLET.getKey();
      } else {
         return "Other";
      }
   }

   public static Parser getUaParser() throws Exception {
      if (loadUAParser) {
         loadUAParser = false;
         String userAgentRegexFilePath = WAFCommonUtil.getConfigurationDir(true) + "regexes.yaml";
         uaParser = new Parser(new FileInputStream(userAgentRegexFilePath));
      } else if (uaParser == null) {
         LOGGER.log(Level.WARNING, "UAParser is not initialised");
         throw new ParseException(ParseErrorCode.ERROR_PARSER_NOT_INTIALIZED);
      }

      return uaParser;
   }
}
