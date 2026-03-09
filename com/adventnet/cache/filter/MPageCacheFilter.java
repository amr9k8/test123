package com.adventnet.cache.filter;

import com.adventnet.cache.Cache;
import com.adventnet.cache.dataobject.CacheObject;
import com.adventnet.cache.dataobject.PageDetailsObject;
import com.adventnet.cache.exception.CacheException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletOutputStream;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public abstract class MPageCacheFilter implements Filter {
   private boolean cacheEnabled = true;
   private FilterConfig filterConfig;
   private static final Logger LOGGER = Logger.getLogger(MPageCacheFilter.class.getName());

   public void destroy() {
   }

   public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
      long stime = System.currentTimeMillis();
      HttpServletRequest hreq = (HttpServletRequest)req;
      if (this.cacheEnabled && this.canBeCached(hreq)) {
         LOGGER.log(Level.FINE, " Yes URI is in the list");

         try {
            PageDetailsObject pdo = this.getPageDetails(hreq, res, chain);
            if (pdo == null) {
               LOGGER.log(Level.INFO, "calling chian.doFilter since page details object is null");
               chain.doFilter(req, res);
               return;
            }

            int status = pdo.getStatus();
            if (status != 200) {
               return;
            }

            this.writeContent(hreq, res, pdo);
         } catch (Exception var9) {
            LOGGER.log(Level.SEVERE, "Exception while calling doFilter", (Throwable)var9);
            chain.doFilter(req, res);
         }
      } else {
         LOGGER.log(Level.FINE, " calling chain.dofilter.........: ");
         chain.doFilter(req, res);
      }

      LOGGER.log(Level.INFO, "Time taken to fetch this page = " + (System.currentTimeMillis() - stime));
   }

   protected PageDetailsObject getPageDetails(HttpServletRequest hreq, ServletResponse res, FilterChain chain) throws ServletException, CacheException {
      String cacheKey = this.getKey(hreq);
      LOGGER.log(Level.INFO, "key: " + cacheKey);
      CacheObject cacheValue = (CacheObject)this.getCache().get(cacheKey);
      PageDetailsObject pdo = null;

      try {
         if (cacheValue != null) {
            Object validityObject = cacheValue.getSourceDetails();
            LOGGER.log(Level.INFO, "validityObject = " + validityObject);
            boolean bool = this.isCacheValid(hreq, validityObject, this.getCacheObjectType());
            LOGGER.log(Level.INFO, "isCacheValid = " + bool);
            if (bool) {
               pdo = (PageDetailsObject)cacheValue.getValue();
               LOGGER.log(Level.SEVERE, "Page is generated from Cache : " + cacheKey);
            } else {
               pdo = this.constructPageDetails(hreq, res, chain, cacheKey, true);
            }
         } else {
            pdo = this.constructPageDetails(hreq, res, chain, cacheKey, false);
         }

         return pdo;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while fetching page details", (Throwable)var9);
         throw new ServletException(var9.getMessage(), var9);
      }
   }

   protected PageDetailsObject constructPageDetails(HttpServletRequest hreq, ServletResponse res, FilterChain chain, String cacheKey, boolean isExist) throws ServletException {
      LOGGER.log(Level.FINE, " Inside constructPageDetails : ");
      ByteArrayOutputStream baos = null;

      PageDetailsObject pdo;
      try {
         baos = new ByteArrayOutputStream();
         MCacheResponseWrapper wrapper = new MCacheResponseWrapper((HttpServletResponse)res, baos);
         chain.doFilter(hreq, wrapper);
         wrapper.flush();
         Object validityObject = this.getValidityObject(hreq, this.getCacheObjectType());
         if (validityObject != null) {
            pdo = new PageDetailsObject(wrapper.getHeaders(), wrapper.getCookies(), wrapper.getContentType(), wrapper.getStatus(), baos.toByteArray());
            String canBeCached = (String)hreq.getAttribute("canBeCached");
            LOGGER.log(Level.FINE, " canBeCached attribute: " + canBeCached);
            if (canBeCached == null || !canBeCached.equals("false")) {
               CacheObject co = new CacheObject(validityObject, pdo);

               try {
                  long duration = this.getDuration();
                  if (duration <= 0L) {
                     this.getCache().put(cacheKey, co);
                  } else {
                     this.getCache().put(cacheKey, co, duration);
                  }
               } catch (CacheException var23) {
                  LOGGER.log(Level.SEVERE, "Exception while constructing page details", (Throwable)var23);
               }
            } else if (isExist) {
               LOGGER.log(Level.FINE, " removing cache       : ");
               this.getCache().remove(cacheKey);
            }

            return pdo;
         }

         LOGGER.log(Level.FINE, "ValidityObject is null");
         pdo = null;
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "Exception while constructing page details", (Throwable)var24);
         throw new ServletException(var24.getMessage(), var24);
      } finally {
         if (baos != null) {
            try {
               baos.close();
            } catch (Exception var22) {
               LOGGER.log(Level.SEVERE, "Exception while constructing page details", (Throwable)var22);
            }
         }
      }

      return pdo;
   }

   protected void writeContent(HttpServletRequest hreq, ServletResponse res, PageDetailsObject pdo) throws IOException {
      HttpServletResponse hres = (HttpServletResponse)res;
      boolean supportsGZip = false;
      String acceptEncoding = hreq.getHeader("accept-encoding");
      if (acceptEncoding != null) {
         supportsGZip = acceptEncoding.indexOf("gzip") > -1;
      }

      LOGGER.log(Level.INFO, "acceptEncoding " + acceptEncoding);
      LOGGER.log(Level.INFO, "supportsGZip " + supportsGZip);
      hres.setStatus(pdo.getStatus());
      hres.setContentType(pdo.getType());
      this.setHeaders(hres, pdo.getHeaderList());
      this.setCookies(hres, pdo.getCookieList());
      this.writeBodyContent(hreq, hres, pdo, supportsGZip);
   }

   protected void writeBodyContent(HttpServletRequest hreq, HttpServletResponse hres, PageDetailsObject pdo, boolean supportsGZip) throws IOException {
      ServletOutputStream sos = null;
      sos = hres.getOutputStream();
      if (supportsGZip) {
         hres.addHeader("Content-Encoding", "gzip");
         sos.write(pdo.getCompressedBodyContent());
      } else {
         sos.write(pdo.getUnCompressedBodyContent());
      }
   }

   private void setHeaders(HttpServletResponse hres, List<String[]> headers) {
      if (headers != null) {
         for (String[] headerValue : headers) {
            hres.addHeader(headerValue[0], headerValue[1]);
         }
      }
   }

   private void setCookies(HttpServletResponse hres, List<Cookie> cookies) {
      if (cookies != null) {
         for (Cookie c : cookies) {
            hres.addCookie(c);
         }
      }
   }

   public void init(FilterConfig filterConfig) throws ServletException {
      this.filterConfig = filterConfig;
      String cacheEnabledStr = filterConfig.getInitParameter("isCacheEnabled");
      if (cacheEnabledStr != null) {
         this.cacheEnabled = Boolean.valueOf(cacheEnabledStr);
      }
   }

   public abstract boolean canBeCached(HttpServletRequest var1);

   public abstract String getKey(HttpServletRequest var1) throws CacheException;

   public abstract Cache getCache() throws CacheException;

   public abstract String getCacheObjectType() throws CacheException;

   public abstract Object getValidityObject(HttpServletRequest var1, String var2) throws CacheException;

   public abstract boolean isCacheValid(HttpServletRequest var1, Object var2, String var3) throws CacheException;

   public FilterConfig getFilterConfig() {
      return this.filterConfig;
   }

   protected long getDuration() {
      return -1L;
   }
}
