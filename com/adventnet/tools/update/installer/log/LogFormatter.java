package com.adventnet.tools.update.installer.log;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.MessageFormat;
import java.util.Date;
import java.util.logging.Formatter;
import java.util.logging.LogRecord;

public class LogFormatter extends Formatter {
   Date dat = new Date();
   private static final String FORMAT = "{0,date} {0,time}";
   private MessageFormat formatter;
   private Object[] args = new Object[1];
   private String lineSeparator = System.getProperty("line.separator");

   @Override
   public synchronized String format(LogRecord record) {
      StringBuffer sb = new StringBuffer();
      this.dat.setTime(record.getMillis());
      this.args[0] = this.dat;
      StringBuffer text = new StringBuffer();
      if (this.formatter == null) {
         this.formatter = new MessageFormat("{0,date} {0,time}");
      }

      this.formatter.format(this.args, text, null);
      sb.append(text);
      sb.append(" ");
      sb.append(" [");
      sb.append(record.getLoggerName());
      sb.append("] ");
      String message = this.formatMessage(record);
      sb.append(" [");
      sb.append(record.getLevel().getLocalizedName());
      sb.append("] ");
      sb.append(": ");
      sb.append(message);
      if (record.getThrown() != null) {
         try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            record.getThrown().printStackTrace(pw);
            pw.close();
            sb.append(sw.toString());
         } catch (Exception var7) {
         }
      }

      sb.append(this.lineSeparator);
      return sb.toString();
   }
}
