package com.adventnet.mfw.logging;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.FieldPosition;
import java.text.Format;
import java.text.MessageFormat;
import java.text.ParsePosition;
import java.util.HashMap;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.logging.LogRecord;
import org.apache.commons.text.ExtendedMessageFormat;
import org.apache.commons.text.FormatFactory;

public class MaskingFormatter extends DefaultFormatter {
   protected static final MessageDigest SHA256;
   protected static final ThreadLocal<MessageFormat> MASK_THREAD_LOCAL;

   protected static void hashMessage(String msg, StringBuffer sb) {
      byte[] digest = SHA256.digest(msg.getBytes(StandardCharsets.UTF_8));
      sb.append(new String(digest));
   }

   protected static void obfuscateMessage(String msg, StringBuffer sb) {
      int length = msg.length();
      if (length >= 12) {
         sb.append(msg, 0, 3);

         for (int i = 0; i < length - 6; i++) {
            sb.append('X');
         }

         sb.append(msg, length - 3, length);
      } else if (length >= 6) {
         sb.append(msg, 0, 1);

         for (int i = 0; i < length - 2; i++) {
            sb.append('X');
         }

         sb.append(msg, length - 1, length);
      } else {
         sb.append("XXXXXX");
      }
   }

   protected static FormatFactory newMaskingFormatFactory(final BiConsumer<String, StringBuffer> consumer) {
      Format maskingFormat = new Format() {
         @Override
         public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos) {
            consumer.accept(String.valueOf(obj), toAppendTo);
            return toAppendTo;
         }

         @Override
         public Object parseObject(String source, ParsePosition pos) {
            throw new UnsupportedOperationException();
         }
      };
      return (name, arguments, locale) -> {
         return maskingFormat;
      };
   }

   protected static FormatFactory newObfuscatedFormatFactory() {
      Format maskingFormat = new Format() {
         @Override
         public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos) {
            if (obj instanceof ObfuscatedMessage) {
               try {
                  toAppendTo.append(((ObfuscatedMessage)obj).obfuscatedString());
                  return toAppendTo;
               } catch (Exception var5) {
               }
            }

            MaskingFormatter.obfuscateMessage(String.valueOf(obj), toAppendTo);
            return toAppendTo;
         }

         @Override
         public Object parseObject(String source, ParsePosition pos) {
            throw new UnsupportedOperationException();
         }
      };
      return (name, arguments, locale) -> {
         return maskingFormat;
      };
   }

   protected static MessageFormat newMaskingMessageFormat() {
      Map<String, FormatFactory> registry = new HashMap<>();
      registry.put("#", newMaskingFormatFactory(MaskingFormatter::hashMessage));
      registry.put("x", newObfuscatedFormatFactory());
      return new ExtendedMessageFormat("", registry);
   }

   @Override
   public String formatMessage(LogRecord record) {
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
         MessageFormat format = MASK_THREAD_LOCAL.get();
         format.applyPattern(message);
         return format.format(parameters);
      } catch (Exception var4) {
         return message;
      }
   }

   static {
      try {
         SHA256 = MessageDigest.getInstance("SHA-256");
      } catch (NoSuchAlgorithmException var1) {
         throw new RuntimeException(var1);
      }

      MASK_THREAD_LOCAL = ThreadLocal.withInitial(MaskingFormatter::newMaskingMessageFormat);
   }
}
