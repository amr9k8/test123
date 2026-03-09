package com.manageengine.ads.fw.common.technicianaudit.filter;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.Writer;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletResponseWrapper;

public class CustomResponseWrapper extends HttpServletResponseWrapper {
   private CustomResponseWrapper.CustomPrintWriter printWriter;

   public CustomResponseWrapper(HttpServletResponse response) {
      super(response);
   }

   public PrintWriter getWriter() throws IOException {
      if (this.printWriter == null) {
         this.printWriter = new CustomResponseWrapper.CustomPrintWriter(super.getWriter());
      }

      return this.printWriter;
   }

   public void flushBuffer() throws IOException {
      super.flushBuffer();
      this.printWriter.flush();
   }

   public String getResponseString() {
      return this.printWriter == null ? null : this.printWriter.getResponseString();
   }

   public class CustomPrintWriter extends PrintWriter {
      private StringBuilder responseString = new StringBuilder();

      public CustomPrintWriter(Writer writer) {
         super(writer);
      }

      @Override
      public void write(int c) {
         this.responseString.append((char)c);
         super.write(c);
      }

      @Override
      public void write(char[] chars, int offset, int length) {
         this.responseString.append(chars, offset, length);
         super.write(chars, offset, length);
      }

      @Override
      public void write(String string, int offset, int length) {
         this.responseString.append(string, offset, length);
         super.write(string, offset, length);
      }

      public String getResponseString() {
         return this.responseString.toString();
      }
   }
}
