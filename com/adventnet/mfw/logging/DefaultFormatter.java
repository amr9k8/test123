package com.adventnet.mfw.logging;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.logging.Formatter;
import java.util.logging.LogManager;
import java.util.logging.LogRecord;

public class DefaultFormatter extends Formatter {
   private String pattern = null;
   protected static final String LINE_SEPARATOR = System.getProperty("line.separator");
   protected static final ThreadLocal<SimpleDateFormat> DATE_FORMATTER = ThreadLocal.withInitial(() -> {
      return new SimpleDateFormat("[HH:mm:ss:SSS]|[MM-dd-yyyy]");
   });
   public static final String DEFAULT_PATTERN = "[%T]|[%D]|[%N]|[%L]|[%mth]|[%Th]:%M|";
   String resourceBundleKey;
   protected static final ThreadLocal<StringBuilder> STRING_BUILDER = new ThreadLocal<StringBuilder>() {
      protected StringBuilder initialValue() {
         return new StringBuilder(250);
      }

      public StringBuilder get() {
         StringBuilder sb = (StringBuilder)super.get();
         sb.setLength(0);
         return sb;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object get() {
         return this.get();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      protected Object initialValue() {
         return this.initialValue();
      }
   };

   public DefaultFormatter() {
      this.pattern = LogManager.getLogManager().getProperty("com.adventnet.logging.DefaultFormatter.pattern");
      if (this.pattern == null) {
         this.pattern = "[%T]|[%D]|[%N]|[%L]|[%mth]|[%Th]:%M|";
      }
   }

   public void setPattern(String pattern) {
      this.pattern = pattern;
   }

   @Override
   public String format(LogRecord record) {
      String name = record.getLoggerName();
      long time = record.getMillis();
      String message = this.formatMessage(record);
      Throwable thrown = record.getThrown();
      StringBuilder buf = STRING_BUILDER.get();
      buf.append(DATE_FORMATTER.get().format(time));
      buf.append("|[");
      buf.append(name);
      buf.append("]|[");
      buf.append(record.getLevel().toString());
      buf.append("]|[");
      buf.append(record.getThreadID());
      buf.append("]: ");
      buf.append(message);
      buf.append('|');
      if (thrown != null) {
         buf.append(' ').append(LINE_SEPARATOR);
         StringWriter sw = new StringWriter(1024);
         PrintWriter pw = new PrintWriter(sw);
         thrown.printStackTrace(pw);
         pw.close();
         buf.append(sw.toString());
      }

      buf.append(LINE_SEPARATOR);
      return buf.toString();
   }

   public void setResourceBundleKey(String resKey) {
      this.resourceBundleKey = resKey;
   }

   public String getResourceBundleKey() {
      return this.resourceBundleKey;
   }
}
