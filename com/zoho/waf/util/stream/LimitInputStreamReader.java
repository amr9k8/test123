package com.zoho.waf.util.stream;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class LimitInputStreamReader {
   private static final String LIMIT_EXCEEDED = "INPUT_STREAM_LENGTH_LIMIT_EXCEEDED";
   private InputStream stream;
   private OutputStream out;
   private long limit = -1L;
   private long length = 0L;

   public LimitInputStreamReader(InputStream is, OutputStream out, long limit) {
      this.stream = is;
      this.out = out;
      this.limit = limit;
   }

   public void read() throws IOException {
      BufferedInputStream in = null;

      try {
         in = new BufferedInputStream(this.stream);
         byte[] buf = new byte[8192];

         int len;
         while ((len = in.read(buf)) > 0) {
            this.out.write(buf, 0, len);
            this.length += len;
            if (this.isLimitExceeded()) {
               throw new IOException("INPUT_STREAM_LENGTH_LIMIT_EXCEEDED");
            }
         }
      } finally {
         if (in != null) {
            in.close();
         }

         if (this.out != null) {
            this.out.close();
         }
      }
   }

   private boolean isLimitExceeded() {
      return this.limit != -1L && this.length > this.limit;
   }

   public long getLength() {
      return this.length;
   }

   public OutputStream getOutput() {
      return this.out;
   }
}
