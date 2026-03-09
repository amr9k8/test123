package com.zoho.security.api.wrapper;

import com.adventnet.iam.security.IAMSecurityException;
import com.zoho.security.eventfw.pojos.log.ZSEC_REGEX_MATCH_THRESHOLD_EXCEEDED;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PatternMatcherWrapper implements PatternMatcher {
   private static final Logger LOGGER = Logger.getLogger(PatternMatcherWrapper.class.getName());
   private Pattern pattern;
   private int timeOutInMillis = 5000;
   private int timeOutConditionForEvent = -1;
   private int maxIterationCount;
   private PatternMatcherWrapper.PatternMatcherMode mode = PatternMatcherWrapper.PatternMatcherMode.ERROR;
   private boolean isSensitiveValue;

   public PatternMatcherWrapper(String regex) {
      this(Pattern.compile(regex));
   }

   public PatternMatcherWrapper(Pattern regexPattern) {
      this(regexPattern, -1, -1);
   }

   public PatternMatcherWrapper(String regex, int timeoutInMillis, int iterationCount) {
      this(Pattern.compile(regex), timeoutInMillis, iterationCount);
   }

   public PatternMatcherWrapper(Pattern regexPattern, int timeoutInMillis, int iterationCount) {
      this.pattern = regexPattern;
      if (timeoutInMillis > 0) {
         this.timeOutInMillis = timeoutInMillis;
      }

      this.maxIterationCount = iterationCount;
   }

   @Override
   public boolean matches(CharSequence input) {
      PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeq = this.getCharSequenceWrapper(input);
      boolean result = this.getMatcherForWrappedCharSequence(wrappedCharSeq).matches();
      this.pushLog(wrappedCharSeq);
      return result;
   }

   @Override
   public boolean find(CharSequence input) {
      PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeq = this.getCharSequenceWrapper(input);
      boolean result = this.getMatcherForWrappedCharSequence(wrappedCharSeq).find();
      this.pushLog(wrappedCharSeq);
      return result;
   }

   @Override
   public boolean find(CharSequence input, int start) {
      PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeq = this.getCharSequenceWrapper(input);
      boolean result = this.getMatcherForWrappedCharSequence(wrappedCharSeq).find(start);
      this.pushLog(wrappedCharSeq);
      return result;
   }

   @Override
   public String replaceFirst(CharSequence input, String replacement) {
      PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeq = this.getCharSequenceWrapper(input);
      String value = this.getMatcherForWrappedCharSequence(wrappedCharSeq).replaceFirst(replacement);
      this.pushLog(wrappedCharSeq);
      return value;
   }

   @Override
   public String replaceAll(CharSequence input, String replacement) {
      PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeq = this.getCharSequenceWrapper(input);
      String value = this.getMatcherForWrappedCharSequence(wrappedCharSeq).replaceAll(replacement);
      this.pushLog(wrappedCharSeq);
      return value;
   }

   @Override
   public String[] split(String input) {
      return this.pattern.split(input, 0);
   }

   @Override
   public String[] split(String input, int limit) {
      PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeq = this.getCharSequenceWrapper(input);
      String[] values = this.pattern.split(wrappedCharSeq, limit);
      this.pushLog(wrappedCharSeq);
      return values;
   }

   public Matcher getMatcher(CharSequence input) {
      PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeq = this.getCharSequenceWrapper(input);
      return this.pattern.matcher(wrappedCharSeq);
   }

   private Matcher getMatcherForWrappedCharSequence(PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeqInput) {
      return this.pattern.matcher(wrappedCharSeqInput);
   }

   private PatternMatcherWrapper.TimeLimitedRegexCharSequence getCharSequenceWrapper(CharSequence input) {
      return new PatternMatcherWrapper.TimeLimitedRegexCharSequence(input);
   }

   @Override
   public String getPattern() {
      return this.pattern.pattern();
   }

   public int getMaxIterationCount() {
      return this.maxIterationCount;
   }

   public int getTimeOut() {
      return this.timeOutInMillis;
   }

   public void setMode(PatternMatcherWrapper.PatternMatcherMode mode) {
      this.mode = mode;
   }

   public void sensitiveValue(boolean isSensitive) {
      this.isSensitiveValue = isSensitive;
   }

   public void triggerEvent(int timeOut) {
      this.timeOutConditionForEvent = timeOut;
   }

   private void pushLog(PatternMatcherWrapper.TimeLimitedRegexCharSequence wrappedCharSeq) {
      if (this.mode != PatternMatcherWrapper.PatternMatcherMode.DISABLE) {
         if (this.mode == PatternMatcherWrapper.PatternMatcherMode.LOGGING) {
            this.triggerEvent(this.timeOutInMillis);
         }

         if (this.timeOutConditionForEvent > -1) {
            wrappedCharSeq.pushLog();
         }
      }
   }

   public static enum PatternMatcherMode {
      LOGGING("logging"),
      ERROR("error"),
      DISABLE("disable");

      private String mode = null;

      private PatternMatcherMode(String mode) {
         this.mode = mode;
      }

      public String getMode() {
         return this.mode;
      }
   }

   class TimeLimitedRegexCharSequence implements CharSequence {
      private CharSequence charSequence;
      private long timeOutTime;
      private long iterationCounter = 0L;
      private int tempCounter = 0;
      private int checkTimeForEach = 1000;
      private long startTime;

      public TimeLimitedRegexCharSequence(CharSequence input) {
         this.charSequence = input;
         this.startTime = System.currentTimeMillis();
         this.timeOutTime = this.startTime + PatternMatcherWrapper.this.timeOutInMillis;
      }

      public TimeLimitedRegexCharSequence(PatternMatcherWrapper.TimeLimitedRegexCharSequence timeLimitedRegexCharSequence, CharSequence input) {
         this.charSequence = input;
         this.startTime = timeLimitedRegexCharSequence.startTime;
         this.timeOutTime = timeLimitedRegexCharSequence.timeOutTime;
         this.iterationCounter = timeLimitedRegexCharSequence.iterationCounter;
      }

      @Override
      public int length() {
         return this.charSequence.length();
      }

      @Override
      public char charAt(int index) {
         if (PatternMatcherWrapper.this.mode == PatternMatcherWrapper.PatternMatcherMode.DISABLE) {
            return this.charSequence.charAt(index);
         } else {
            this.iterationCounter++;
            if (PatternMatcherWrapper.this.mode == PatternMatcherWrapper.PatternMatcherMode.ERROR) {
               this.tempCounter++;
               if (this.tempCounter >= this.checkTimeForEach) {
                  this.tempCounter = 0;
                  if (System.currentTimeMillis() > this.timeOutTime) {
                     PatternMatcherWrapper.LOGGER
                        .log(
                           Level.SEVERE,
                           "REGEX PATTTERN MATCHER - TIMED OUT :: Pattern : \"{0}\", Value : \"{1}\", TimeoutTime in Millis : \"{2}\", No. of iterations taken : \"{3}\"",
                           new Object[]{
                              PatternMatcherWrapper.this.getPattern(),
                              PatternMatcherWrapper.this.isSensitiveValue ? "*****" : this.charSequence,
                              PatternMatcherWrapper.this.timeOutInMillis,
                              this.iterationCounter
                           }
                        );
                     throw new IAMSecurityException("PATTERN_MATCHER_TIMEDOUT");
                  }
               }

               if (PatternMatcherWrapper.this.maxIterationCount > 0 && this.iterationCounter > PatternMatcherWrapper.this.maxIterationCount) {
                  long timeTaken = System.currentTimeMillis() - this.startTime;
                  PatternMatcherWrapper.LOGGER
                     .log(
                        Level.SEVERE,
                        "REGEX PATTTERN MATCHER - ITERATION LIMIT EXCEEDED :: Pattern : \"{0}\", Value : \"{1}\", MaxAllowedIterations : \"{2}\", TimeTaken in Millis : \"{3}\"",
                        new Object[]{
                           PatternMatcherWrapper.this.getPattern(),
                           PatternMatcherWrapper.this.isSensitiveValue ? "*****" : this.charSequence,
                           PatternMatcherWrapper.this.maxIterationCount,
                           timeTaken
                        }
                     );
                  throw new IAMSecurityException("PATTERN_MATCHER_ITERATION_LIMIT_EXCEEDED");
               }
            }

            return this.charSequence.charAt(index);
         }
      }

      @Override
      public CharSequence subSequence(int start, int end) {
         return PatternMatcherWrapper.this.new TimeLimitedRegexCharSequence(this, this.charSequence.subSequence(start, end));
      }

      @Override
      public String toString() {
         return this.charSequence.toString();
      }

      void pushLog() {
         long timeTaken = System.currentTimeMillis() - this.startTime;
         String violationType = null;
         if (timeTaken > PatternMatcherWrapper.this.timeOutConditionForEvent) {
            violationType = "TIME_EXCEEDED";
         }

         if (PatternMatcherWrapper.this.maxIterationCount > 0 && this.iterationCounter > PatternMatcherWrapper.this.maxIterationCount) {
            violationType = violationType == null ? "ITER_EXCEEDED" : "TIME_AND_ITER_EXCEEDED";
         }

         if (violationType != null) {
            if (PatternMatcherWrapper.this.mode == PatternMatcherWrapper.PatternMatcherMode.ERROR) {
               ZSEC_REGEX_MATCH_THRESHOLD_EXCEEDED.pushInfo(
                  PatternMatcherWrapper.this.getPattern(),
                  (CharSequence)(PatternMatcherWrapper.this.isSensitiveValue ? "*****" : this.charSequence),
                  violationType,
                  PatternMatcherWrapper.this.timeOutConditionForEvent,
                  PatternMatcherWrapper.this.maxIterationCount,
                  timeTaken,
                  this.iterationCounter,
                  null
               );
            } else {
               PatternMatcherWrapper.LOGGER
                  .log(
                     Level.SEVERE,
                     "REGEX PATTTERN MATCHER - {0} :: Pattern : \"{1}\", Value : \"{2}\", Configured timeout : \"{3}\" ms,Configured iteration count : \"{4}\", Actual time taken : \"{5}\" ms, No. of iterations taken : \"{6}\"",
                     new Object[]{
                        violationType,
                        PatternMatcherWrapper.this.getPattern(),
                        PatternMatcherWrapper.this.isSensitiveValue ? "*****" : this.charSequence,
                        PatternMatcherWrapper.this.timeOutConditionForEvent,
                        PatternMatcherWrapper.this.maxIterationCount,
                        timeTaken,
                        this.iterationCounter
                     }
                  );
            }
         }
      }
   }
}
