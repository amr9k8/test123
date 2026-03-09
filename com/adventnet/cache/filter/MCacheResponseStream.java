package com.adventnet.cache.filter;

import java.io.IOException;
import java.io.OutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletOutputStream;
import javax.servlet.WriteListener;

public class MCacheResponseStream extends ServletOutputStream {
   private OutputStream stream = null;
   private static final Logger LOG = Logger.getLogger(MCacheResponseStream.class.getName());

   public MCacheResponseStream(OutputStream stream) throws IOException {
      this.stream = stream;
   }

   public void write(int b) throws IOException {
      this.stream.write(b);
   }

   public void write(byte[] b) throws IOException {
      this.stream.write(b);
   }

   public void write(byte[] b, int off, int len) throws IOException {
      this.stream.write(b, off, len);
   }

   public void close() throws IOException {
      LOG.log(Level.INFO, "close is called");
      super.close();
   }

   public boolean isReady() {
      return false;
   }

   public void setWriteListener(WriteListener arg0) {
   }
}
