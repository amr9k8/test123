package com.zoho.waf.util;

import com.google.common.io.ByteStreams;
import java.io.Closeable;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.Socket;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.charset.Charset;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IOUtil {
   private static final Logger LOGGER = Logger.getLogger(IOUtil.class.getName());
   public static PrintStream originalSystemOut = new PrintStream(new FileOutputStream(FileDescriptor.out));

   public static void close(Closeable closeable) throws IOException {
      if (closeable != null) {
         closeable.close();
      }
   }

   public static void closeSilently(Closeable closeable) {
      try {
         close(closeable);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while closing " + closeable, (Throwable)var2);
      }
   }

   public static void closeSocket(Socket sock, String debugInfo) {
      if (sock != null) {
         try {
            sock.close();
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception while closing the socket for " + debugInfo, (Throwable)var3);
         }
      }
   }

   public static void closeChannelAndSelector(Selector selector, String debugInfo) {
      if (selector != null && selector.isOpen()) {
         try {
            SelectionKey key = selector.keys().iterator().next();
            if (key != null) {
               key.channel().close();
            }

            selector.close();
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception while closing the socket for " + debugInfo, (Throwable)var3);
         }
      }
   }

   public static void cancelSelectionKey(SelectionKey sk) {
      if (sk != null) {
         sk.cancel();
      }
   }

   public static boolean isIdentical(InputStream inputStream1, InputStream inputStream2) throws IOException {
      Objects.requireNonNull(inputStream1, "InputStream1 cannot be null");
      Objects.requireNonNull(inputStream1, "InputStream2 cannot be null");
      String inputStream1FileHash = HashUtil.getHash(inputStream1, HashUtil.HashType.SHA256);
      String inputStream2FileHash = HashUtil.getHash(inputStream2, HashUtil.HashType.SHA256);
      return inputStream1FileHash.equals(inputStream2FileHash);
   }

   public static String readAsString(InputStream inputStream) throws IOException {
      if (inputStream == null) {
         return null;
      } else {
         String var1;
         try {
            var1 = new String(ByteStreams.toByteArray(inputStream));
         } finally {
            close(inputStream);
         }

         return var1;
      }
   }

   public static String readAsString(InputStream inputStream, Charset charset) throws IOException {
      if (inputStream == null) {
         return null;
      } else {
         String var2;
         try {
            var2 = new String(ByteStreams.toByteArray(inputStream), charset);
         } finally {
            close(inputStream);
         }

         return var2;
      }
   }

   public static void copyStream(InputStream from, OutputStream to) throws IOException {
      ByteStreams.copy(from, to);
   }
}
