package com.zoho.waf.util.date;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.util.TimeZone;

public enum DateFormat {
   IMF_FIX_DATE("EEE, dd MMM yyyy HH:mm:ss z"),
   ISO_DATE_TIME("yyyy-MM-dd'T'HH:mm:ss.SSSZZZZZ"),
   ISO_LOCAL_DATE_TIME("yyyy-MM-dd'T'HH:mm:ss.SSS"),
   ISO_DATE_TIME_WITH_OPTIONAL_MILLI_SECONDS_WITHOUT_COLON_IN_OFFSET("yyyy-MM-dd'T'HH:mm:ss[.[SSSSSS][SSSSS][SSSS][SSS][SS][S]]Z"),
   ISO_DATE_TIME_RFC_3339("yyyy-MM-dd'T'HH:mm:ss.SSSSSSZZZZZ"),
   RFC_3339_EXTENDED("yyyy-MM-dd'T'HH:mm:ss.SSSSSS'['VV']'"),
   mm("mm"),
   HH("HH"),
   dd("dd"),
   EEE("EEE"),
   MM("MM"),
   MMM("MMM"),
   yyyy("yyyy"),
   ss_SSS("ss_SSS"),
   yyyy_MM("yyyy_MM"),
   yyyy_bracket_MMM_hyphen("yyyy(MMM-"),
   yyyy_MM_W("yyyy_MM_W"),
   yyyy_Q("yyyy_Q"),
   yyyy_QQQ("yyyy QQQ"),
   yyyy_MM_dd("yyyy_MM_dd"),
   yyyy_MM_dd_HH("yyyy_MM_dd_HH"),
   yyyy_MM_dd_HH_mm("yyyy_MM_dd_HH_mm"),
   yyyy_MM_dd_HH_mm_ss("yyyy_MM_dd_HH_mm_ss"),
   MMM_space_dd_space_yyyy_space_HH_colon_mm_colon_ss("MMM dd yyyy HH:mm:ss"),
   MMM_space_dd_space_HH_colon_mm("MMM dd HH:mm"),
   yyyy_slash_MM("yyyy/MM"),
   yyyy_slash_MM_slash_dd("yyyy/MM/dd"),
   dd_slash_MM_slash_yyyy("dd/MM/yyyy"),
   yyyy_slash_MM_slash_dd_slash_HH("yyyy/MM/dd/HH"),
   yyyy_slash_MM_slash_dd_slash_HH_slash_mm("yyyy/MM/dd/HH/mm"),
   MM_hyphen_yyyy("MM-yyyy"),
   MMM_hyphen_yyyy("MMM-yyyy"),
   MMM_space_yyyy("MMM yyyy"),
   MMM_hyphen_dd_hyphen_yyyy("MMM-dd-yyy"),
   yyyy_hyphen_MM_hyphen_dd("yyyy-MM-dd"),
   dd_hyphen_MM_hyphen_yyyy("dd-MM-yyyy"),
   HH_colon_mm("HH:mm"),
   HH_colon_mm_colon_ss_colon_SSS("HH:mm:ss:SSS"),
   E_space_M_slash_dd_slash_yyyy("E M/dd/yyyy"),
   MMM_space_dd_space_Bracket_EEE_Bracket("MMM dd (EEE)"),
   yyyy_hyphen_MM_hyphen_dd_space_HH("yyyy-MM-dd HH"),
   dd_slash_MM_slash_yyyy_space_HH_colon_mm("dd/MM/yyyy HH:mm"),
   yyyy_hyphen_MM_hyphen_dd_space_HH_colon_mm("yyyy-MM-dd HH:mm"),
   yyyy_hyphen_MM_hyphen_dd_space_HH_colon_mm_colon_ss("yyyy-MM-dd HH:mm:ss"),
   yyyy_hyphen_MM_hyphen_dd_space_HH_colon_mm_colon_ss_dot_S("yyyy-MM-dd HH:mm:ss.S"),
   dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm("dd-MM-yyyy HH:mm"),
   dd_space_MMM_space_yyyy("dd MMM yyyy"),
   EEE_comma_space_dd_space_MMM_space_yyyy("EEE, dd MMM yyyy"),
   EEE_comma_space_dd_space_MMM_space_yyyy_space_HH("EEE, dd MMM yyyy HH"),
   EEE_comma_space_dd_space_MMM_space_yyyy_space_HH_colon_mm("EEE, dd MMM yyyy HH:mm"),
   EEE_comma_space_dd_space_MMM_space_yyyy_space_HH_colon_mm_colon_ss("EEE, dd MMM yyyy HH:mm:ss"),
   dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss("dd-MM-yyyy HH:mm:ss"),
   dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_space_Z("dd-MM-yyyy HH:mm:ss Z"),
   dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_space_z("dd-MM-yyyy HH:mm:ss z"),
   dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_colon_SSS("dd-MM-yyyy HH:mm:ss:SSS"),
   dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_colon_SSS_space_Z("dd-MM-yyyy HH:mm:ss:SSS Z"),
   dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_colon_SSS_space_z("dd-MM-yyyy HH:mm:ss:SSS z"),
   dd_slash_MM_slash_yyyy_space_HH_colon_mm_colon_ss("dd/MM/yyyy HH:mm:ss"),
   yyyyMMdd("yyyyMMdd"),
   HHmmssSSS("HHmmssSSS"),
   dd_slash_MM_slash_yyyy_space_HH_colon_mm_colon_ss_dot_SSS("dd/MM/yyyy HH:mm:ss.SSS"),
   MM_dd("MM_dd"),
   yyyy_hyphe_MM_hyphen_dd_apostrophe_T_apostrophe_HH_colon_mm_colon_ss_optional_SSSSSS_optional_SSS_optional_Z("yyyy-MM-dd'T'HH:mm:ss[.SSSSSS][.SSS][Z]"),
   ISO_DATE_TIME_WITHOUT_MS("yyyy-MM-dd'T'HH:mm:ssXXX");

   private final DateTimeFormatter formatter;
   public final String pattern;

   private DateFormat(String dateTimePattern) {
      this.pattern = dateTimePattern;
      this.formatter = getFormatter(dateTimePattern);
   }

   public long parse(String dateTimeString) {
      return getEpochMilli(this.formatter, dateTimeString);
   }

   public String format() {
      return this.formatter.format(Instant.now());
   }

   public String format(long epochMilli) {
      return getFormatted(this.formatter, epochMilli);
   }

   public String format(long epochMilli, TimeZone timeZone) {
      return timeZone == null ? this.format(epochMilli) : getFormatted(this.formatter, epochMilli, timeZone);
   }

   public static String getReadableTimeWithTimeZone(long value) {
      return value == 0L ? "-" : getFormatted("dd-MM-yyyy HH:mm:ss z", value);
   }

   public static DateTimeFormatter getFormatter(String format) {
      DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder();
      builder.appendPattern(format);
      builder.parseDefaulting(ChronoField.YEAR_OF_ERA, 1970L).parseDefaulting(ChronoField.MONTH_OF_YEAR, 1L).parseDefaulting(ChronoField.DAY_OF_MONTH, 1L);
      builder.parseDefaulting(ChronoField.HOUR_OF_DAY, 0L).parseDefaulting(ChronoField.MINUTE_OF_HOUR, 0L).parseDefaulting(ChronoField.SECOND_OF_MINUTE, 0L);
      return builder.toFormatter().withZone(getZoneId());
   }

   private static ZoneId getZoneId() {
      return ZoneId.systemDefault();
   }

   public static long getEpochMilli(DateTimeFormatter dateTimeFormatter, String str) {
      TemporalAccessor accessor = dateTimeFormatter.parse(str);
      return Instant.from(accessor).toEpochMilli();
   }

   public static String getFormatted(DateTimeFormatter dateTimeFormatter, long epochMilli) {
      return dateTimeFormatter.format(Instant.ofEpochMilli(epochMilli));
   }

   public static String getFormatted(DateTimeFormatter dateTimeFormatter, long epochMilli, TimeZone timeZone) {
      return getFormatted(dateTimeFormatter.withZone(timeZone.toZoneId()), epochMilli);
   }

   public static String getFormatted(String pattern, long epochMilli) {
      DateTimeFormatter formatter = getFormatter(pattern);
      return getFormatted(formatter, epochMilli);
   }

   public static String getFormatted(String pattern, long epochMilli, TimeZone timeZone) {
      DateTimeFormatter formatter = getFormatter(pattern);
      return getFormatted(formatter, epochMilli, timeZone);
   }

   // $VF: synthetic method
   private static DateFormat[] $values() {
      return new DateFormat[]{
         IMF_FIX_DATE,
         ISO_DATE_TIME,
         ISO_LOCAL_DATE_TIME,
         ISO_DATE_TIME_WITH_OPTIONAL_MILLI_SECONDS_WITHOUT_COLON_IN_OFFSET,
         ISO_DATE_TIME_RFC_3339,
         RFC_3339_EXTENDED,
         mm,
         HH,
         dd,
         EEE,
         MM,
         MMM,
         yyyy,
         ss_SSS,
         yyyy_MM,
         yyyy_bracket_MMM_hyphen,
         yyyy_MM_W,
         yyyy_Q,
         yyyy_QQQ,
         yyyy_MM_dd,
         yyyy_MM_dd_HH,
         yyyy_MM_dd_HH_mm,
         yyyy_MM_dd_HH_mm_ss,
         MMM_space_dd_space_yyyy_space_HH_colon_mm_colon_ss,
         MMM_space_dd_space_HH_colon_mm,
         yyyy_slash_MM,
         yyyy_slash_MM_slash_dd,
         dd_slash_MM_slash_yyyy,
         yyyy_slash_MM_slash_dd_slash_HH,
         yyyy_slash_MM_slash_dd_slash_HH_slash_mm,
         MM_hyphen_yyyy,
         MMM_hyphen_yyyy,
         MMM_space_yyyy,
         MMM_hyphen_dd_hyphen_yyyy,
         yyyy_hyphen_MM_hyphen_dd,
         dd_hyphen_MM_hyphen_yyyy,
         HH_colon_mm,
         HH_colon_mm_colon_ss_colon_SSS,
         E_space_M_slash_dd_slash_yyyy,
         MMM_space_dd_space_Bracket_EEE_Bracket,
         yyyy_hyphen_MM_hyphen_dd_space_HH,
         dd_slash_MM_slash_yyyy_space_HH_colon_mm,
         yyyy_hyphen_MM_hyphen_dd_space_HH_colon_mm,
         yyyy_hyphen_MM_hyphen_dd_space_HH_colon_mm_colon_ss,
         yyyy_hyphen_MM_hyphen_dd_space_HH_colon_mm_colon_ss_dot_S,
         dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm,
         dd_space_MMM_space_yyyy,
         EEE_comma_space_dd_space_MMM_space_yyyy,
         EEE_comma_space_dd_space_MMM_space_yyyy_space_HH,
         EEE_comma_space_dd_space_MMM_space_yyyy_space_HH_colon_mm,
         EEE_comma_space_dd_space_MMM_space_yyyy_space_HH_colon_mm_colon_ss,
         dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss,
         dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_space_Z,
         dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_space_z,
         dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_colon_SSS,
         dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_colon_SSS_space_Z,
         dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_colon_SSS_space_z,
         dd_slash_MM_slash_yyyy_space_HH_colon_mm_colon_ss,
         yyyyMMdd,
         HHmmssSSS,
         dd_slash_MM_slash_yyyy_space_HH_colon_mm_colon_ss_dot_SSS,
         MM_dd,
         yyyy_hyphe_MM_hyphen_dd_apostrophe_T_apostrophe_HH_colon_mm_colon_ss_optional_SSSSSS_optional_SSS_optional_Z,
         ISO_DATE_TIME_WITHOUT_MS
      };
   }
}
