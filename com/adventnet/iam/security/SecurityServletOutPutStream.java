package com.adventnet.iam.security;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletOutputStream;
import javax.servlet.WriteListener;

public class SecurityServletOutPutStream extends ServletOutputStream {
   private StringBuilder response = new StringBuilder();
   ServletOutputStream servletOutputStream = null;
   private Boolean encryptResponsePayload = null;
   private boolean closed = false;
   ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
   private static final Logger LOGGER = Logger.getLogger(SecurityServletOutPutStream.class.getName());

   SecurityServletOutPutStream(ServletOutputStream servletOutputStream) {
      this.servletOutputStream = servletOutputStream;
   }

   private boolean isCopyResponseNeeded() {
      if (this.encryptResponsePayload == null) {
         this.encryptResponsePayload = !this.closed && ResponseUtil.isResponsePayloadEncryptionEnabled();
      }

      return this.encryptResponsePayload;
   }

   public byte[] getResponseAsByteArray() {
      return this.byteArrayOutputStream.toByteArray();
   }

   public void write(int b) throws IOException {
      if (this.isCopyResponseNeeded()) {
         this.byteArrayOutputStream.write(b);
      } else {
         this.servletOutputStream.write(b);
      }
   }

   public void write(byte[] buf) throws IOException {
      if (this.isCopyResponseNeeded()) {
         this.byteArrayOutputStream.write(buf);
      } else {
         this.servletOutputStream.write(buf);
      }
   }

   public void write(byte[] buf, int off, int len) throws IOException {
      if (this.isCopyResponseNeeded()) {
         this.byteArrayOutputStream.write(buf, off, len);
      } else {
         this.servletOutputStream.write(buf, off, len);
      }
   }

   public void close() throws IOException {
      this.closed = true;
      if (!this.isCopyResponseNeeded()) {
         this.servletOutputStream.close();
      }
   }

   public void flush() throws IOException {
      if (!this.isCopyResponseNeeded()) {
         this.servletOutputStream.flush();
      }
   }

   public void setWriteListener(WriteListener listener) {
      this.servletOutputStream.setWriteListener(listener);
   }

   public boolean isReady() {
      return this.servletOutputStream.isReady();
   }

   public void writeToSuper(byte[] value) {
      try {
         this.servletOutputStream.write(value, 0, value.length);
      } catch (IOException var11) {
         LOGGER.log(Level.SEVERE, "Payload Encryption :: Error writing encrypted data to response OutputStream :: {0}", var11.getMessage());
      } finally {
         try {
            this.servletOutputStream.flush();
            this.servletOutputStream.close();
         } catch (IOException var10) {
            LOGGER.log(Level.SEVERE, "Error closing ServletOutputStream : {0}", var10.getMessage());
         }
      }
   }
}
