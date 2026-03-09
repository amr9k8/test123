package com.zoho.waf.util;

import com.google.common.base.Splitter;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class StringUtil {
   public static final String SLASH = "/";
   public static final String HYPHEN = "-";
   public static final String DOT = ".";
   public static final String COLON = ":";
   public static final String ASTERISK = "*";
   public static final String EMPTY_STRING = "";
   public static final char DEFAULT_SPLIT_DELIMITER_CHAR = ',';
   public static final String DEFAULT_SPLIT_DELIMITER_STRING = ",";
   public static final String SQUARE_BRACKET_OPEN = "[";
   public static final String SQUARE_BRACKET_CLOSE = "]";
   private static final Pattern IPV4_PATTERN = Pattern.compile("^(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$");
   private static final Pattern IPV6_PATTERN = Pattern.compile(
      "(?:^|(?<=\\s))(([0-9a-fA-F]{1,4}:){7,7}[0-9a-fA-F]{1,4}|([0-9a-fA-F]{1,4}:){1,7}:|([0-9a-fA-F]{1,4}:){1,6}:[0-9a-fA-F]{1,4}|([0-9a-fA-F]{1,4}:){1,5}(:[0-9a-fA-F]{1,4}){1,2}|([0-9a-fA-F]{1,4}:){1,4}(:[0-9a-fA-F]{1,4}){1,3}|([0-9a-fA-F]{1,4}:){1,3}(:[0-9a-fA-F]{1,4}){1,4}|([0-9a-fA-F]{1,4}:){1,2}(:[0-9a-fA-F]{1,4}){1,5}|[0-9a-fA-F]{1,4}:((:[0-9a-fA-F]{1,4}){1,6})|:((:[0-9a-fA-F]{1,4}){1,7}|:)|fe80:(:[0-9a-fA-F]{0,4}){0,4}%[0-9a-zA-Z]{1,}|::(ffff(:0{1,4}){0,1}:){0,1}((25[0-5]|(2[0-4]|1{0,1}[0-9]){0,1}[0-9])\\.){3,3}(25[0-5]|(2[0-4]|1{0,1}[0-9]){0,1}[0-9])|([0-9a-fA-F]{1,4}:){1,4}:((25[0-5]|(2[0-4]|1{0,1}[0-9]){0,1}[0-9])\\.){3,3}(25[0-5]|(2[0-4]|1{0,1}[0-9]){0,1}[0-9]))(?=\\s|$)"
   );
   public static final String FALSE = "false";
   public static final String TRUE = "true";

   public static StringBuilder combineStrings(String combiner, Collection<?> strings) {
      return combineStrings(new StringBuilder(), combiner, strings);
   }

   public static String combineStrings(String combiner, Object... strings) {
      return combineStrings(new StringBuilder(), combiner, strings).toString();
   }

   public static StringBuilder combineStrings(StringBuilder sb, String combiner, Collection<?> strings) {
      for (Object s : strings) {
         sb.append(s).append(combiner);
      }

      sb.setLength(sb.length() - combiner.length());
      return sb;
   }

   public static StringBuilder combineStrings(StringBuilder sb, String combiner, Object... strings) {
      for (Object s : strings) {
         sb.append(s).append(combiner);
      }

      sb.setLength(sb.length() - combiner.length());
      return sb;
   }

   public static String ensureTrailingSlash(String uri) {
      return !uri.endsWith("/") ? uri + "/" : uri;
   }

   public static boolean equals(String s1, String s2) {
      return s1 == null ? s2 == null : s1.equals(s2);
   }

   public static String getEnclosed(String str) {
      return str.substring(1, str.length() - 1);
   }

   public static String getFirstNCharacters(String text, int size) {
      return text.substring(0, Math.min(size, text.length()));
   }

   public static String getLastPart(String str, int index) {
      if (index == -1) {
         return str;
      } else {
         return index == str.length() - 1 ? "" : str.substring(index + 1);
      }
   }

   public static String getLastPart(String str, String delimiter) {
      return getLastPart(str, str.lastIndexOf(delimiter));
   }

   public static String getSuffix(String str, String prefixString) {
      int index = str.indexOf(prefixString);
      return index < 0 ? str : str.substring(index + prefixString.length());
   }

   public static String humanReadableAbsoluteNumber(long number) {
      int unit = 1000;
      long absoluteNumber = number;
      boolean isNegative = false;
      if (number < 0L) {
         absoluteNumber = Math.abs(number);
         isNegative = true;
      }

      if (absoluteNumber < 1000L) {
         return (isNegative ? "-" : "") + absoluteNumber + "";
      } else {
         int exp = (int)(Math.log(absoluteNumber) / Math.log(1000.0));
         String pre = "kmbtq".charAt(exp - 1) + "";
         return String.format((isNegative ? "-" : "") + "%d %s", Double.valueOf(Math.abs(absoluteNumber / Math.pow(1000.0, exp))).longValue(), pre);
      }
   }

   public static String humanReadableByteCount(long bytes) {
      int unit = 1024;
      if (bytes < 1024L) {
         return bytes + " B";
      } else {
         int exp = (int)(Math.log(bytes) / Math.log(1024.0));
         String pre = "KMGTPE".charAt(exp - 1) + "";
         return String.format("%.2f %sB", bytes / Math.pow(1024.0, exp), pre);
      }
   }

   public static String humanReadableNumber(long number) {
      return humanReadableNumber(number, 2);
   }

   public static String humanReadableNumber(long number, int precision) {
      int unit = 1000;
      long absoluteNumber = number;
      boolean isNagative = false;
      if (number < 0L) {
         absoluteNumber = Math.abs(number);
         isNagative = true;
      }

      if (absoluteNumber < 1000L) {
         return (isNagative ? "-" : "") + absoluteNumber + "";
      } else {
         int exp = (int)(Math.log(absoluteNumber) / Math.log(1000.0));
         String pre = "kmbtq".charAt(exp - 1) + "";
         String format = (isNagative ? "-" : "") + "%." + precision + "f %s";
         return String.format(format, absoluteNumber / Math.pow(1000.0, exp), pre);
      }
   }

   public static boolean ignoreCaseContains(List<String> headerList, String containsValue) {
      return headerList.stream().anyMatch(containsValue::equalsIgnoreCase);
   }

   public static boolean isBlank(String str) {
      return str.trim().isEmpty();
   }

   public static boolean isEmpty(String str) {
      return str == null || str.length() == 0 || str.trim().isEmpty();
   }

   public static boolean isEmpty(String[] strs) {
      return strs == null || strs.length == 0;
   }

   public static boolean isNotEmpty(String str) {
      return !isEmpty(str);
   }

   public static boolean isNull(String str) {
      return str.equalsIgnoreCase("null");
   }

   public static boolean isNullOrEmpty(String str) {
      return isEmpty(str) || str.equalsIgnoreCase("null");
   }

   public static String removeTrailingSlash(String uri) {
      return uri.endsWith("/") ? uri.substring(0, uri.length() - 1) : uri;
   }

   public static String stripProtocol(String input) {
      int idx = input.indexOf("//");
      return idx == -1 ? input : input.substring(idx + 2);
   }

   public static String[] toArray(Collection<String> collection) {
      return collection.toArray(new String[0]);
   }

   public static String trimUrl(String url) {
      int idx = url.indexOf("/");
      return idx == -1 ? url : url.substring(0, idx);
   }

   public static boolean isJSONObject(String str) {
      return str.startsWith("{") && str.endsWith("}");
   }

   public static boolean isIP(String ipAddress) {
      Objects.requireNonNull(ipAddress, "IP address cannot be null");
      return IPV4_PATTERN.matcher(ipAddress).matches() || IPV6_PATTERN.matcher(ipAddress).matches();
   }

   public static List<String> splitToList(char delimiter, String value) {
      return Splitter.on(delimiter).trimResults().splitToList(value);
   }

   public static List<String> splitToList(String delimiter, String value) {
      return Splitter.on(delimiter).trimResults().splitToList(value);
   }

   public static Object joinToString(List reference) {
      return joinToString(",", reference);
   }

   public static Object joinToString(String delimiter, List reference) {
      return reference.stream().map(Object::toString).collect(Collectors.joining(delimiter));
   }

   public static String toLowerCase(String source) {
      return source == null ? null : source.toLowerCase(Locale.ROOT);
   }

   public static String toUpperCase(String source) {
      return source == null ? null : source.toUpperCase(Locale.ROOT);
   }
}
