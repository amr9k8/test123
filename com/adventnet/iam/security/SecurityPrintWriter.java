package com.adventnet.iam.security;

import java.io.CharArrayWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SecurityPrintWriter extends PrintWriter {
   ResponseLogRule logRule = null;
   private Boolean encryptResponsePayload = null;
   private boolean closed = false;
   CharArrayWriter charArrayWriter = new CharArrayWriter();
   private static final Logger LOGGER = Logger.getLogger(SecurityPrintWriter.class.getName());

   private boolean isCopyResponseNeeded() {
      if (this.encryptResponsePayload == null) {
         this.encryptResponsePayload = !this.closed && ResponseUtil.isResponsePayloadEncryptionEnabled();
      }

      return this.encryptResponsePayload;
   }

   public SecurityPrintWriter(PrintWriter out) {
      super(out);
   }

   public SecurityPrintWriter(PrintWriter out, ResponseLogRule logRule) {
      super(out);
      this.logRule = logRule;
   }

   public byte[] getResponseAsByteArray() {
      return new String(this.charArrayWriter.toCharArray()).getBytes(StandardCharsets.UTF_8);
   }

   @Override
   public void write(int c) {
      if (this.isCopyResponseNeeded()) {
         this.charArrayWriter.write(c);
      } else {
         super.write(c);
      }
   }

   @Override
   public void write(char[] buf, int off, int len) {
      if (this.isCopyResponseNeeded()) {
         this.charArrayWriter.write(buf, off, len);
      } else {
         super.write(buf, off, len);
      }
   }

   @Override
   public void write(String s, int off, int len) {
      if (this.isCopyResponseNeeded()) {
         this.charArrayWriter.write(s, off, len);
      } else {
         super.write(s, off, len);
      }
   }

   @Override
   public void println() {
      if (this.isCopyResponseNeeded()) {
         try {
            this.charArrayWriter.write(System.lineSeparator());
         } catch (Exception var2) {
            LOGGER.log(Level.SEVERE, "Payload Encryption :: Error while writing new line : {0}", var2.getMessage());
         }
      } else {
         super.println();
      }
   }

   @Override
   public void close() {
      this.closed = true;
      if (!this.isCopyResponseNeeded()) {
         super.close();
      }
   }

   @Override
   public void flush() {
      if (ResponseUtil.isResponsePayloadEncryptionEnabled()) {
         LOGGER.log(Level.WARNING, "Payload Encryption :: Response data will be encrypted and flushed all at once at the end of request..");
      } else {
         super.flush();
      }
   }

   public void writeToSuper(String value) {
      try {
         super.write(value, 0, value.length());
      } finally {
         super.flush();
         super.close();
      }
   }
}
