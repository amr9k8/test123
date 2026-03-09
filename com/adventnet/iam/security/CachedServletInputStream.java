package com.adventnet.iam.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ReadListener;
import javax.servlet.ServletInputStream;

class CachedServletInputStream extends ServletInputStream {
   private static final Logger LOGGER = Logger.getLogger(CachedServletInputStream.class.getName());
   private InputStream inputStream;

   public CachedServletInputStream(String content, String charset) {
      try {
         this.inputStream = new ByteArrayInputStream(content.getBytes(charset));
      } catch (Exception var4) {
         LOGGER.log(Level.WARNING, null, var4);
      }
   }

   public CachedServletInputStream(byte[] cachedContent) {
      this.inputStream = new ByteArrayInputStream(cachedContent);
   }

   public CachedServletInputStream(InputStream inputStream) {
      this.inputStream = inputStream;
   }

   public int read() throws IOException {
      return this.inputStream.read();
   }

   public int read(byte[] b) throws IOException {
      return this.read(b, 0, b.length);
   }

   public int read(byte[] b, int off, int len) throws IOException {
      return this.inputStream.read(b, off, len);
   }

   public int available() throws IOException {
      return this.inputStream.available();
   }

   public boolean isFinished() {
      return false;
   }

   public boolean isReady() {
      return false;
   }

   public void setReadListener(ReadListener arg0) {
   }
}
