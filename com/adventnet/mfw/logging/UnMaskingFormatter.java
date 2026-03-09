package com.adventnet.mfw.logging;

import java.text.FieldPosition;
import java.text.Format;
import java.text.MessageFormat;
import java.text.ParsePosition;
import java.util.HashMap;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.logging.LogRecord;
import org.apache.commons.text.ExtendedMessageFormat;
import org.apache.commons.text.FormatFactory;

public class UnMaskingFormatter extends DefaultFormatter {
   protected static final ThreadLocal<MessageFormat> UNMASK_THREAD_LOCAL = ThreadLocal.withInitial(UnMaskingFormatter::newUnMaskingMessageFormat);

   protected static MessageFormat newUnMaskingMessageFormat() {
      FormatFactory formatFactory = newUnMaskingFormatFactory();
      Map<String, FormatFactory> registry = new HashMap<>();
      registry.put("e", formatFactory);
      registry.put("#", formatFactory);
      registry.put("x", formatFactory);
      return new ExtendedMessageFormat("", registry);
   }

   protected static FormatFactory newUnMaskingFormatFactory() {
      Format unMaskingFormat = new Format() {
         @Override
         public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos) {
            return toAppendTo.append(obj);
         }

         @Override
         public Object parseObject(String source, ParsePosition pos) {
            throw new UnsupportedOperationException();
         }
      };
      return (name, arguments, locale) -> {
         return unMaskingFormat;
      };
   }

   @Override
   public synchronized String formatMessage(LogRecord record) {
      String message = record.getMessage();
      ResourceBundle catalog = record.getResourceBundle();
      if (catalog != null) {
         try {
            message = catalog.getString(message);
         } catch (MissingResourceException var5) {
         }
      }

      Object[] parameters = record.getParameters();
      if (parameters != null && parameters.length != 0) {
         if (message.contains("{0") || message.contains("{1") || message.contains("{2") || message.contains("{3")) {
            message = this.maskingMessageFormat(message, parameters);
         }

         return message;
      } else {
         return message;
      }
   }

   protected synchronized String maskingMessageFormat(String message, Object[] parameters) {
      try {
         MessageFormat format = UNMASK_THREAD_LOCAL.get();
         format.applyPattern(message);
         return format.format(parameters);
      } catch (Exception var4) {
         return message;
      }
   }
}
