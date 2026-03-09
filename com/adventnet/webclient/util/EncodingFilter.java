package com.adventnet.webclient.util;

import java.io.IOException;
import java.util.Locale;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;

public class EncodingFilter implements Filter {
   private String className = this.getClass().getName();
   private FilterConfig config = null;
   private String encoding = null;
   private String contentType = null;

   public EncodingFilter() {
      this.log("Within the constructor of EncodingFilter");
      this.init();
   }

   public void init(FilterConfig config) throws ServletException {
      this.log("Entering init() method");
      this.config = config;
      String _encoding = config.getInitParameter("encoding");
      if (_encoding != null) {
         this.log("Character encoding specified in deployment descriptor is " + _encoding);
         this.encoding = _encoding;
      }

      String _contentType = config.getInitParameter("contentType");
      if (_contentType != null) {
         this.log("ContentType specified in deployment descriptor is " + _contentType);
         this.contentType = _contentType + ";charset=" + _encoding;
      }

      this.log("Exiting init() method");
   }

   public void destroy() {
      this.log("Entering destroy() method");
      this.init();
      this.log("Exiting destroy() method");
   }

   public void doFilter(ServletRequest srequest, ServletResponse sresponse, FilterChain chain) throws IOException, ServletException {
      this.log("Entering doFilter() method");
      Locale locale = this.getLocale(srequest);
      srequest.setCharacterEncoding(this.encoding);
      this.log("Successfully set the character encoding " + this.encoding);
      this.log("Calling the next resource on the filter chain");
      chain.doFilter(srequest, sresponse);
      sresponse.setContentType(this.contentType);
      this.log("Successfully set the content type " + this.contentType);
      sresponse.setLocale(locale);
      this.log("Successfully set the locale " + locale);
   }

   protected void init() {
      this.config = null;
      this.encoding = "UTF-8";
      this.contentType = "text/html;charset=" + this.encoding;
   }

   protected void log(String msg) {
      System.out.println(this.className + " : " + msg);
   }

   protected Locale getLocale(ServletRequest srequest) {
      Locale locale = srequest.getLocale();
      if (locale == null) {
         this.log("The locale information from the browser is null, trying to get the System properties user.language and user.country");
         String language = System.getProperty("user.language");
         if (language == null || language.trim().equals("")) {
            language = "en";
         }

         String country = System.getProperty("user.country");
         if (country == null || country.trim().equals("")) {
            country = "US";
         }

         locale = new Locale(language, country);
      } else {
         this.log("The locale got from the browser is " + locale);
      }

      return locale;
   }
}
