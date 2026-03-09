package com.zoho.waf.util.wrapper;

import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class TimeLimitRegexCharSequence implements CharSequence {
   private static final Logger LOGGER = Logger.getLogger(TimeLimitRegexCharSequence.class.getName());
   private static final int TIME_CHECK_ITERATION_LIMIT = 1000;
   private final Pattern pattern;
   private final CharSequence charSequence;
   private final long timeOutDurationInMillis;
   private final long iterationLimit;
   private final boolean isSensitiveValue;
   private final long timeOutTime;
   private final long startTime;
   private MutableLong iterationCounter;
   private int tempCounter = 0;
   private boolean limitReached = false;

   public TimeLimitRegexCharSequence(Pattern pattern, CharSequence input, long timeOutDurationInMillis, long iterationLimit, boolean isSensitiveValue) {
      this.pattern = pattern;
      this.charSequence = input;
      this.timeOutDurationInMillis = timeOutDurationInMillis;
      this.iterationLimit = iterationLimit;
      this.isSensitiveValue = isSensitiveValue;
      this.iterationCounter = new MutableLong();
      this.startTime = System.currentTimeMillis();
      this.timeOutTime = this.startTime + timeOutDurationInMillis;
   }

   private TimeLimitRegexCharSequence(TimeLimitRegexCharSequence timeLimitRegxcharSequence, CharSequence charSequence) {
      this.pattern = timeLimitRegxcharSequence.pattern;
      this.charSequence = charSequence;
      this.timeOutDurationInMillis = timeLimitRegxcharSequence.timeOutDurationInMillis;
      this.iterationLimit = timeLimitRegxcharSequence.iterationLimit;
      this.isSensitiveValue = timeLimitRegxcharSequence.isSensitiveValue;
      this.startTime = timeLimitRegxcharSequence.startTime;
      this.timeOutTime = timeLimitRegxcharSequence.timeOutTime;
      this.iterationCounter = timeLimitRegxcharSequence.iterationCounter;
   }

   @Override
   public int length() {
      return this.charSequence.length();
   }

   @Override
   public char charAt(int index) {
      this.iterationCounter.increment();
      if (!this.limitReached) {
         this.tempCounter++;
         if (this.tempCounter >= 1000) {
            this.tempCounter = 0;
            if (System.currentTimeMillis() > this.timeOutTime) {
               this.limitReached = true;
               LOGGER.log(
                  Level.SEVERE,
                  "REGEX PATTTERN MATCHER - TIMED OUT :: Pattern : \"{0}\", Value : \"{1}\", TimeoutTime in Millis : \"{2}\", No. of iterations taken : \"{3}\"",
                  new Object[]{this.pattern, this.isSensitiveValue ? "*****" : this.charSequence, this.timeOutDurationInMillis, this.iterationCounter}
               );
               throw new RuntimeException("PATTERN_MATCHER_TIMEDOUT");
            }
         }

         if (this.iterationCounter.longValue() > this.iterationLimit) {
            this.limitReached = true;
            long timeTaken = System.currentTimeMillis() - this.startTime;
            LOGGER.log(
               Level.SEVERE,
               "REGEX PATTTERN MATCHER - ITERATION LIMIT EXCEEDED :: Pattern : \"{0}\", Value : \"{1}\", MaxAllowedIterations : \"{2}\", TimeTaken : \"{3}\"",
               new Object[]{this.pattern, this.isSensitiveValue ? "*****" : this.charSequence, this.iterationLimit, timeTaken}
            );
            throw new RuntimeException("PATTERN_MATCHER_ITERATION_LIMIT_EXCEEDED");
         }
      }

      return this.charSequence.charAt(index);
   }

   @Override
   public CharSequence subSequence(int start, int end) {
      return new TimeLimitRegexCharSequence(this, this.charSequence.subSequence(start, end));
   }

   @Override
   public String toString() {
      return this.charSequence.toString();
   }
}
