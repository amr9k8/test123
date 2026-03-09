package com.adventnet.webclient.util;

import java.util.Enumeration;
import java.util.Iterator;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.jsp.PageContext;

public class ValueRetriever {
   private HttpServletRequest request = null;
   private PageContext pageContext = null;
   private Properties properties = null;
   public static final String REQUEST = "request";
   public static final String SESSION = "session";
   public static final String DATAMODEL = "dataModel";
   public static final String APPLICATION = "application";
   public static final String PAGE = "page";

   public ValueRetriever(PageContext pageContext, Properties properties) {
      this.pageContext = pageContext;
      this.request = (HttpServletRequest)pageContext.getRequest();
      this.properties = properties;
   }

   public ValueRetriever(PageContext pageContext) {
      this.pageContext = pageContext;
      this.request = (HttpServletRequest)pageContext.getRequest();
   }

   public void setDataModel(Properties properties) {
      this.properties = properties;
   }

   public Object getValue(String paramName, String scope) {
      Object value = null;
      if (scope.equals("request")) {
         value = this.request.getParameter(paramName);
         if (value == null) {
            value = this.request.getAttribute(paramName);
         }
      } else if (scope.equals("session")) {
         value = this.pageContext.getAttribute(paramName, 3);
      } else if (scope.equals("application")) {
         value = this.pageContext.getAttribute(paramName, 4);
      } else if (scope.equals("page")) {
         value = this.pageContext.getAttribute(paramName, 1);
      } else if (scope.equals("dataModel") && this.properties != null) {
         value = this.properties.getProperty(paramName);
      }

      return value;
   }

   public Properties getAllProperties(Properties prop, String scope) {
      Iterator iterator = null;
      Enumeration enum = null;
      if (scope.equals("dataModel")) {
         iterator = this.properties.keySet().iterator();
         if (iterator != null) {
            while (iterator.hasNext()) {
               String paramName = (String)iterator.next();
               Object paramValue = this.properties.get(paramName);
               prop.put(paramName, paramValue);
            }
         }
      } else {
         int scopeNum = 1;
         if (scope.equals("session")) {
            scopeNum = 3;
         } else if (scope.equals("application")) {
            scopeNum = 4;
         } else if (scope.equals("request")) {
            scopeNum = 2;
         }

         if (scope.equalsIgnoreCase("request")) {
            enum = this.request.getParameterNames();

            while (enum.hasMoreElements()) {
               String paramName = (String)enum.nextElement();
               String paramValue = this.request.getParameter(paramName);
               if (paramValue != null) {
                  prop.put(paramName, paramValue);
               }
            }
         }

         enum = this.pageContext.getAttributeNamesInScope(scopeNum);

         while (enum.hasMoreElements()) {
            String paramName = (String)enum.nextElement();
            Object paramValue = this.pageContext.getAttribute(paramName, scopeNum);
            if (paramValue != null) {
               prop.put(paramName, paramValue);
            }
         }
      }

      return prop;
   }

   public PageContext getPageContext() {
      return this.pageContext;
   }
}
