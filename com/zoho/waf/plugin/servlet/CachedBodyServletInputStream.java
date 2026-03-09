package com.zoho.waf.plugin.servlet;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ReadListener;
import javax.servlet.ServletInputStream;

public class CachedBodyServletInputStream extends ServletInputStream {
   private static final Logger LOGGER = Logger.getLogger(CachedBodyServletInputStream.class.getName());
   private InputStream cachedBodyInputStream;
   private byte[] data = null;

   public CachedBodyServletInputStream(byte[] cachedBody) {
      this.data = cachedBody;
      this.cachedBodyInputStream = new ByteArrayInputStream(this.data);
   }

   public CachedBodyServletInputStream(InputStream inputStream) {
      this.cachedBodyInputStream = inputStream;
   }

   public CachedBodyServletInputStream(String content, String charset) {
      try {
         if (charset != null) {
            this.cachedBodyInputStream = new ByteArrayInputStream(content.getBytes(charset));
         } else {
            this.cachedBodyInputStream = new ByteArrayInputStream(content.getBytes());
         }
      } catch (Exception var4) {
         LOGGER.log(Level.WARNING, null, var4);
      }
   }

   public boolean isFinished() {
      try {
         return this.cachedBodyInputStream.available() == 0;
      } catch (IOException var2) {
         return false;
      }
   }

   public boolean isReady() {
      return true;
   }

   public void setReadListener(ReadListener readListener) {
      throw new UnsupportedOperationException();
   }

   public int read() throws IOException {
      return this.cachedBodyInputStream.read();
   }

   public byte[] getInMemoryDataAsBytes() {
      return this.data;
   }

   public String getInMemoryDataAsString(String charset) {
      if (this.data != null) {
         return charset != null ? new String(this.data, Charset.forName(charset)) : new String(this.data);
      } else {
         return null;
      }
   }
}
