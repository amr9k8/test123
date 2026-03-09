package com.zoho.waf.util.wrapper;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TimedPatternMatcherFactory {
   private static final long TIMEOUT_DURATION_IN_MILLIS = Duration.ofSeconds(2L).toMillis();
   private static final long MAX_ITERATION_LIMIT = 1000000L;

   public static Matcher matcher(String regex, CharSequence charSequence) {
      return matcher(regex, charSequence, TIMEOUT_DURATION_IN_MILLIS, 1000000L, false);
   }

   public static Matcher matcher(String regex, CharSequence charSequence, long timeOutDurationInMillis) {
      return matcher(regex, charSequence, timeOutDurationInMillis, 1000000L, false);
   }

   public static Matcher matcher(String regex, CharSequence charSequence, long timeOutDurationInMillis, long maxIterationLimit) {
      return matcher(regex, charSequence, timeOutDurationInMillis, maxIterationLimit, false);
   }

   public static Matcher matcher(Pattern pattern, CharSequence charSequence) {
      return matcher(pattern, charSequence, TIMEOUT_DURATION_IN_MILLIS, 1000000L, false);
   }

   public static Matcher matcher(Pattern pattern, CharSequence charSequence, long timeOutDurationInMillis) {
      return matcher(pattern, charSequence, timeOutDurationInMillis, 1000000L, false);
   }

   public static Matcher matcher(Pattern pattern, CharSequence charSequence, long timeOutDurationInMillis, long maxIterationLimit) {
      return matcher(pattern, charSequence, timeOutDurationInMillis, maxIterationLimit, false);
   }

   public static Matcher matcher(String regex, CharSequence charSequence, long timeOutDurationInMillis, long maxIterationLimit, boolean isSensitiveValue) {
      Pattern pattern = Pattern.compile(regex);
      return matcher(pattern, charSequence, timeOutDurationInMillis, maxIterationLimit, isSensitiveValue);
   }

   public static Matcher matcher(Pattern pattern, CharSequence charSequence, long timeOutDurationInMillis, long maxIterationLimit, boolean isSensitiveValue) {
      TimeLimitRegexCharSequence regexCharSequence = new TimeLimitRegexCharSequence(
         pattern, charSequence, timeOutDurationInMillis, maxIterationLimit, isSensitiveValue
      );
      return pattern.matcher(regexCharSequence);
   }
}
