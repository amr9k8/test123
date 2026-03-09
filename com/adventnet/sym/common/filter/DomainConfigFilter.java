package com.adventnet.sym.common.filter;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;

public class DomainConfigFilter implements Filter {
   private static Logger logger = Logger.getLogger(DomainConfigFilter.class.getName());
   private RequestDispatcher root = null;
   private FilterConfig config = null;
   private String forward = null;

   public void destroy() {
      this.root = null;
   }

   public void init(FilterConfig filterconfig) {
      this.config = filterconfig;
      this.forward = filterconfig.getInitParameter("forward");
   }

   public void doFilter(ServletRequest servletrequest, ServletResponse servletresponse, FilterChain filterchain) throws IOException, ServletException {
      logger.log(Level.FINE, "DomainConfigFilter :: doFilter");
      String context = "";
      String path = "";

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", (Row)null);
         int size = dataObject.size("ADSMDomainConfiguration");
         context = ((HttpServletRequest)servletrequest).getContextPath();
         path = ((HttpServletRequest)servletrequest).getServletPath();
         boolean allow = false;
         Credential cred = AuthUtil.getUserCredential();
         String forwardPage = null;
         if (path.equals("/login.do")
            || path.equals("/logout.do")
            || path.equals("/errorPage.do")
            || path.equals("/authorization.do")
            || path.equals("/JumpToAction.do")
            || path.equals("/SSOutAction.do")
            || path.equals("/AppsHome.do")
            || path.equals("/AppsPane.do")) {
            allow = true;
         } else if (cred != null) {
            logger.log(Level.FINE, "DomainConfigFilter :: Credential Not Null");
            if (path.equals("/errorPage.do") || path.equals("/authorization.do") || size > 0) {
               allow = true;
            } else if (size <= 0) {
               forwardPage = this.forward;
               logger.log(Level.INFO, "No Domain is discoved yet:: FORWARD URL " + forwardPage);
            }
         } else if (size > 0) {
            allow = true;
         } else {
            forwardPage = this.forward;
         }

         if (!allow && !this.forward.contains(path)) {
            logger.log(Level.INFO, "Not an Authorized URL :: " + path + ":: Forwarding To :: " + forwardPage);
            Map<String, String[]> extraParams = new TreeMap<>();
            extraParams.put("methodToCall", new String[]{"save"});
            DomainConfigFilter.CustomRequestWrapper newReq = new DomainConfigFilter.CustomRequestWrapper((HttpServletRequest)servletrequest, extraParams);
            if (this.root == null) {
               this.root = this.config.getServletContext().getRequestDispatcher(forwardPage);
            }

            if (servletresponse.isCommitted()) {
               this.root.include(servletrequest, servletresponse);
            } else {
               this.root.forward(newReq, servletresponse);
            }
         } else {
            filterchain.doFilter(servletrequest, servletresponse);
         }
      } catch (IAMSecurityException var13) {
         throw var13;
      } catch (ADSSPException var14) {
         throw var14;
      } catch (Exception var15) {
         logger.log(Level.SEVERE, var15.getMessage());
         throw new ServletException(var15);
      }
   }

   class CustomRequestWrapper extends HttpServletRequestWrapper {
      private final Map<String, String[]> modifiableParameters;
      private Map<String, String[]> allParameters = null;

      public CustomRequestWrapper(HttpServletRequest request, Map<String, String[]> additionalParams) {
         super(request);
         this.modifiableParameters = new TreeMap<>();
         this.modifiableParameters.putAll(additionalParams);
      }

      public String getParameter(String name) {
         String[] strings = this.getParameterMap().get(name);
         return strings != null ? strings[0] : super.getParameter(name);
      }

      public Map<String, String[]> getParameterMap() {
         if (this.allParameters == null) {
            this.allParameters = new TreeMap<>();
            this.allParameters.putAll(super.getParameterMap());
            this.allParameters.putAll(this.modifiableParameters);
         }

         return Collections.unmodifiableMap(this.allParameters);
      }

      public Enumeration<String> getParameterNames() {
         return Collections.enumeration(this.getParameterMap().keySet());
      }

      public String[] getParameterValues(String name) {
         return this.getParameterMap().get(name);
      }
   }
}
