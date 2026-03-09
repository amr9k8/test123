package com.adventnet.iam.security;

import com.adventnet.iam.xss.XSSUtil;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class MatcherUtil {
   public static final Logger LOGGER = Logger.getLogger(MatcherUtil.class.getName());
   private ExecutorService executor = null;
   public static final int MATCHES = 1;
   public static final int FIND = 2;
   private long timeOutInMillis = 30000L;

   public MatcherUtil() {
      this.executor = Executors.newFixedThreadPool(5);
   }

   public MatcherUtil(int threadCount, long timeOutInMillis) {
      this.executor = Executors.newFixedThreadPool(threadCount);
      this.timeOutInMillis = timeOutInMillis;
      LOGGER.log(Level.FINE, "Initialized MatcherUtil ThreadCount : {0} TimeoutInMillis: {1} ", new Object[]{threadCount, timeOutInMillis});
   }

   public boolean matches(Pattern pattern, String value) throws TimeoutException, Exception {
      return this.checkPattern(pattern, value, 1, this.timeOutInMillis);
   }

   public boolean find(Pattern pattern, String value) throws TimeoutException, Exception {
      return this.checkPattern(pattern, value, 2, this.timeOutInMillis);
   }

   public boolean checkPattern(Pattern pattern, String value, int operation, long timeInMillis) throws TimeoutException, Exception {
      if (pattern != null && value != null) {
         StringBuffer stringBuffer = new StringBuffer(value);
         FutureTask<Boolean> future = new FutureTask<>(new MatcherUtil.Helper(pattern, stringBuffer, operation));
         this.executor.execute(future);

         try {
            return future.get(timeInMillis, TimeUnit.MILLISECONDS);
         } catch (TimeoutException var9) {
            stringBuffer.delete(0, stringBuffer.length());
            throw new Exception("PATTERN MATCHER INFINITE LOOPING TIMED OUT - PATTERN:" + pattern + " - VALUE : " + XSSUtil.getLogString(value));
         } catch (Exception var10) {
            stringBuffer.delete(0, stringBuffer.length());
            throw new Exception(
               "PATTERN MATCHER INTERNAL EXCEPTION : " + var10.getMessage() + " - PATTERN:" + pattern + " - VALUE : " + XSSUtil.getLogString(value)
            );
         }
      } else {
         return false;
      }
   }

   public void cleanup() {
      if (this.executor != null) {
         this.executor.shutdown();
      }
   }

   private static class Helper implements Callable<Boolean> {
      StringBuffer target = null;
      Pattern pattern = null;
      int operation = -1;

      Helper(Pattern pattern, StringBuffer t, int operation) {
         this.target = t;
         this.pattern = pattern;
         this.operation = operation;
      }

      public Boolean call() {
         if (this.operation == 1) {
            return this.pattern.matcher(this.target).matches();
         } else if (this.operation == 2) {
            return this.pattern.matcher(this.target).find();
         } else {
            throw new RuntimeException("PATTERN MATCHER INTERNAL EXCEPTION : INVALID_OPEARATION");
         }
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object call() throws Exception {
         return this.call();
      }
   }
}
