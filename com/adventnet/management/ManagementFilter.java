package com.adventnet.management;

import com.zoho.conf.Configuration;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class ManagementFilter implements Filter {
   private FilterConfig filterConfig = null;
   private static HashMap<String, List> urlVsHitsAndRespTimes = new HashMap<>();
   private HashMap<String, Long> urlVsRespStartTime = new HashMap<>();
   private int respTimeLimit = 20;
   private long leastRespTime = 0L;
   private String leastRespTimeUrl = null;

   private void doBeforeProcessing(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
      String url = request.getRequestURI();
      this.urlVsRespStartTime.put(url, new Long(System.currentTimeMillis()));
   }

   private void doAfterProcessing(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
      String url = request.getRequestURI();
      long respTime = System.currentTimeMillis() - this.urlVsRespStartTime.get(url);
      this.urlVsRespStartTime.remove(url);
      List<Long> hitsAndRespTimes = urlVsHitsAndRespTimes.get(url);
      if (hitsAndRespTimes == null) {
         List<Long> var13 = new ArrayList(2);
         var13.add(new Long(1L));
         var13.add(new Long(respTime));
         if (urlVsHitsAndRespTimes.size() < this.respTimeLimit) {
            if (this.leastRespTime == 0L) {
               this.leastRespTimeUrl = url;
               this.leastRespTime = respTime;
            } else if (respTime < this.leastRespTime) {
               this.leastRespTimeUrl = url;
               this.leastRespTime = respTime;
            }

            urlVsHitsAndRespTimes.put(url, var13);
         } else if (respTime > this.leastRespTime) {
            urlVsHitsAndRespTimes.put(url, var13);
            urlVsHitsAndRespTimes.remove(this.leastRespTimeUrl);
            this.leastRespTime = respTime;
            this.leastRespTimeUrl = url;

            for (String key : urlVsHitsAndRespTimes.keySet()) {
               List<Long> tempHitsAndRespTimes = urlVsHitsAndRespTimes.get(key);
               long tmpRespTime = tempHitsAndRespTimes.get(1);
               if (tmpRespTime < this.leastRespTime) {
                  this.leastRespTime = tmpRespTime;
                  this.leastRespTimeUrl = key;
               }
            }
         }
      } else {
         long count = hitsAndRespTimes.get(0);
         long lastRespTime = hitsAndRespTimes.get(1);
         respTime = (lastRespTime * count + respTime) / (count + 1L);
         hitsAndRespTimes.set(0, new Long(count + 1L));
         hitsAndRespTimes.set(1, new Long(respTime));
      }
   }

   public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
      if (Configuration.getBoolean("DOURISTATS", "true")) {
         HttpServletRequest httpRequest = (HttpServletRequest)request;
         HttpServletResponse httpResponse = (HttpServletResponse)response;
         this.doBeforeProcessing(httpRequest, httpResponse);
         chain.doFilter(httpRequest, httpResponse);
         this.doAfterProcessing(httpRequest, httpResponse);
      } else {
         chain.doFilter(request, response);
      }
   }

   public FilterConfig getFilterConfig() {
      return this.filterConfig;
   }

   public void setFilterConfig(FilterConfig filterConfig) {
      this.filterConfig = filterConfig;
   }

   public void destroy() {
   }

   public void init(FilterConfig filterConfig) {
      this.filterConfig = filterConfig;
   }

   public static HashMap getURLResponseTime() {
      return urlVsHitsAndRespTimes;
   }
}
