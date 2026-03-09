package com.zoho.waf.core.util;

import com.zoho.waf.util.WAFCommonUtil;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StreamUtil {
   private static final Logger LOGGER = Logger.getLogger(StreamUtil.class.getName());
   private static final int BUFFER_SIZE = 1024;

   public static int copy(InputStream input, OutputStream output) throws IOException {
      long count = copyLarge(input, output);
      return count > 2147483647L ? -1 : (int)count;
   }

   public static long copyLarge(InputStream input, OutputStream output) throws IOException {
      byte[] buffer = new byte[1024];
      long count = 0L;

      int n;
      while ((n = input.read(buffer)) != -1) {
         output.write(buffer, 0, n);
         count += n;
      }

      return count;
   }

   public static long transferTo(InputStream inputStream, OutputStream outputStream) throws IOException {
      byte[] buffer = new byte[1024];
      return copy(inputStream, outputStream, true, buffer);
   }

   public static long copy(InputStream inputStream, OutputStream outputStream, boolean closeOutputStream, byte[] buffer) throws IOException {
      OutputStream out = outputStream;

      long var14;
      try {
         InputStream in = inputStream;

         try {
            long total = 0L;

            while (true) {
               int res = in.read(buffer);
               if (res == -1) {
                  if (out != null) {
                     if (closeOutputStream) {
                        out.close();
                     } else {
                        out.flush();
                     }
                  }

                  in.close();
                  var14 = total;
                  break;
               }

               if (res > 0) {
                  total += res;
                  if (out != null) {
                     out.write(buffer, 0, res);
                  }
               }
            }
         } catch (Throwable var12) {
            if (in != null) {
               try {
                  in.close();
               } catch (Throwable var11) {
                  var12.addSuppressed(var11);
               }
            }

            throw var12;
         }

         if (in != null) {
            in.close();
         }
      } catch (Throwable var13) {
         if (out != null) {
            try {
               out.close();
            } catch (Throwable var10) {
               var13.addSuppressed(var10);
            }
         }

         throw var13;
      }

      if (out != null) {
         out.close();
      }

      return var14;
   }

   public static String getCharsetFromContentType(String contentType) {
      if (contentType == null) {
         return null;
      } else {
         int start = contentType.indexOf("charset=");
         if (start < 0) {
            return null;
         } else {
            String encoding = contentType.substring(start + 8);
            int end = encoding.indexOf(59);
            if (end >= 0) {
               encoding = encoding.substring(0, end);
            }

            encoding = encoding.trim();
            if (encoding.length() > 2 && encoding.startsWith("\"") && encoding.endsWith("\"")) {
               encoding = encoding.substring(1, encoding.length() - 1);
            }

            return encoding.trim();
         }
      }
   }

   public static String convertInputStreamAsStringWithTrim(InputStream in) {
      return convertInputStreamAsString(in, null).trim();
   }

   public static String convertInputStreamAsString(InputStream in, Charset charset) {
      int length = 0;
      StringBuilder content = new StringBuilder();
      char[] buffer = new char[1024];
      Reader reader = null;

      try {
         if (charset == null) {
            reader = new InputStreamReader(in);
         } else {
            reader = new InputStreamReader(in, charset);
         }

         do {
            length = reader.read(buffer, 0, 1024);
            if (length > 0) {
               content.append(buffer, 0, length);
            }
         } while (length >= 0);
      } catch (IOException var10) {
         LOGGER.log(Level.SEVERE, "Exception occured while reading input stream -  {0}", var10.getMessage());
      } finally {
         WAFCommonUtil.safeClose(reader);
         WAFCommonUtil.safeClose(in);
      }

      return content.toString();
   }
}
