package com.zoho.waf.util.stream;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LimitedInputStream extends FilterInputStream {
   private static final Logger LOGGER = Logger.getLogger(LimitedInputStream.class.getName());
   private static final String LIMIT_EXCEEDED = "INPUT_STREAM_LENGTH_LIMIT_EXCEEDED";
   private final long sizeMax;
   private long size;

   public LimitedInputStream(InputStream inputStream, long sizeMax) {
      super(inputStream);
      this.sizeMax = sizeMax;
   }

   private void checkLimit() throws IOException {
      if (this.size > this.sizeMax) {
         LOGGER.log(Level.SEVERE, "Inputstream size exceeded the limit. Size: {0}, Limit: {1}", new Object[]{this.size, this.sizeMax});
         throw new IOException("INPUT_STREAM_LENGTH_LIMIT_EXCEEDED");
      }
   }

   @Override
   public int read() throws IOException {
      int res = super.read();
      if (res != -1) {
         this.size++;
         this.checkLimit();
      }

      return res;
   }

   @Override
   public int read(byte[] b, int off, int len) throws IOException {
      int res = super.read(b, off, len);
      if (res > 0) {
         this.size += res;
         this.checkLimit();
      }

      return res;
   }
}
