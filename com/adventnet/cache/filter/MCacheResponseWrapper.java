package com.adventnet.cache.filter;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletResponseWrapper;

public class MCacheResponseWrapper extends HttpServletResponseWrapper {
   private static final Logger LOGGER = Logger.getLogger(MCacheResponseWrapper.class.getName());
   private PrintWriter writer = null;
   private ServletOutputStream stream = null;
   private int status = 200;
   private String type = null;
   private List<String[]> headers;
   private List<Cookie> cookies;

   public MCacheResponseWrapper(HttpServletResponse response, OutputStream stream) {
      super(response);

      try {
         this.stream = new MCacheResponseStream(stream);
         this.headers = new ArrayList<>();
         this.cookies = new ArrayList<>();
      } catch (IOException var4) {
         LOGGER.log(Level.SEVERE, "Exception at initialization", (Throwable)var4);
      }
   }

   public void setContentType(String type) {
      this.type = type;
      super.setContentType(type);
   }

   public String getContentType() {
      return this.type;
   }

   public void flushBuffer() throws IOException {
      this.flush();
      super.flushBuffer();
   }

   public ServletOutputStream getOutputStream() throws IOException {
      return this.stream;
   }

   public PrintWriter getWriter() throws IOException {
      if (this.writer == null) {
         this.writer = new PrintWriter(new OutputStreamWriter(this.stream, this.getCharacterEncoding()), true);
      }

      return this.writer;
   }

   public void setStatus(int status) {
      super.setStatus(status);
      this.status = status;
   }

   public void sendError(int status, String string) throws IOException {
      super.sendError(status, string);
      this.status = status;
   }

   public void sendError(int status) throws IOException {
      super.sendError(status);
      this.status = status;
   }

   public void setStatus(int status, String string) {
      super.setStatus(status, string);
      this.status = status;
   }

   public void sendRedirect(String location) throws IOException {
      this.status = 302;
      super.sendRedirect(location);
   }

   public int getStatus() {
      return this.status;
   }

   public void addHeader(String name, String value) {
      String[] header = new String[]{name, value};
      this.headers.add(header);
      super.addHeader(name, value);
   }

   public void setHeader(String name, String value) {
      this.addHeader(name, value);
   }

   public List<String[]> getHeaders() {
      return this.headers;
   }

   public void addCookie(Cookie cookie) {
      this.cookies.add(cookie);
      super.addCookie(cookie);
   }

   public List<Cookie> getCookies() {
      return this.cookies;
   }

   public void reset() {
      super.reset();
      this.cookies.clear();
      this.headers.clear();
      this.type = null;
      this.status = 200;
   }

   public void flush() throws IOException {
      if (this.writer != null) {
         this.writer.flush();
      }

      this.stream.flush();
   }
}
