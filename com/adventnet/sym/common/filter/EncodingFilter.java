package com.adventnet.sym.common.filter;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.security.SecurityManager;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.util.CommonUtil;
import java.io.File;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class EncodingFilter implements Filter {
   private static final Logger LOGGER = Logger.getLogger(EncodingFilter.class.getName());

   public void destroy() {
   }

   public void init(FilterConfig filterconfig) {
   }

   public void doFilter(ServletRequest servletrequest, ServletResponse servletresponse, FilterChain filterchain) throws IOException, ServletException {
      try {
         servletrequest.setCharacterEncoding(System.getProperty("file.encoding"));
         servletresponse.setCharacterEncoding(System.getProperty("file.encoding"));
         HttpServletRequest request = (HttpServletRequest)servletrequest;
         HttpServletResponse response = (HttpServletResponse)servletresponse;
         SecurityManager.getInstance().setHeader(response);
         CommonUtil.setSamesite(request, response, "adscsrf", CommonUtil.getSameSiteValue());
         CommonUtil.setSamesite(request, response, "_zcsr_tmp", CommonUtil.getSameSiteValue());
         String requestURI = request.getRequestURI();
         if (!requestURI.contains(".ico") || request.getSession(false) != null) {
            if (!requestURI.contains("/styles") && !requestURI.contains("/cewolf") && !requestURI.contains("/js") && !requestURI.contains("/images")) {
               ResourceBundleMgr.getInstance().setLocale(request, response);
            }

            filterchain.doFilter(request, servletresponse);

            try {
               if (requestURI.contains("/images") && !requestURI.contains("/styles")) {
                  String resourceFileName = request.getRealPath(request.getServletPath());
                  File propFile = new File(resourceFileName);
                  if (propFile.exists() && propFile.isFile()) {
                     String fileContentType = SecurityUtil.getMimeTypeUsingTika(propFile, resourceFileName);
                     response.setContentType(fileContentType);
                  }
               }
            } catch (Exception var10) {
               LOGGER.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
            }
         }
      } catch (ADSSPException | IAMSecurityException var11) {
         throw var11;
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, var12.getMessage());
         throw new ServletException(var12);
      }
   }
}
