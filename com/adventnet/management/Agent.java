package com.adventnet.management;

import com.adventnet.persistence.PersistenceInitializer;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class Agent extends HttpServlet {
   public void destroy() {
   }

   private Properties getResquestURIStats() {
      Properties urlVsRespTime = new Properties();
      HashMap<String, List> map = ManagementFilter.getURLResponseTime();

      for (String key : map.keySet()) {
         List<Long> hitAndRespTime = map.get(key);
         Long respTime = hitAndRespTime.get(1);
         urlVsRespTime.setProperty("respTime." + key, respTime.toString());
      }

      return urlVsRespTime;
   }

   protected void processRequest(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         String className = PersistenceInitializer.getConfigurationValue("ManagementInfoImplementation");
         if (className == null) {
            className = "com.adventnet.management.ManagementInfoImpl";
         }

         ManagementInfo minfo = (ManagementInfo)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
         Properties stats = minfo.getStatistics();
         stats.putAll(this.getResquestURIStats());
         stats.store(response.getOutputStream(), null);
      } catch (Exception var6) {
         throw new ServletException("Probelm while processing the request.", var6);
      }
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processRequest(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processRequest(request, response);
   }

   public String getServletInfo() {
      return "Short description";
   }
}
