package com.manageengine.idmf.fw.conditionalaccess.filter;

import com.adventnet.iam.security.SecurityUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPAnalyzer;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPDataProviderInterface;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureUtil;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.io.IOException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class CAPFilter implements Filter {
   private String excludeURLs;
   private static CAPDataProviderInterface capDataProvider = IDMAPIFactory.getInstance().getCAPDataProvider();

   public void init(FilterConfig filterConfig) throws ServletException {
      this.excludeURLs = filterConfig.getInitParameter("exclude");
   }

   public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
      try {
         HttpServletRequest request = (HttpServletRequest)servletRequest;
         IDMThreadLocal.initialize(request);
         if (!CAPUtil.isCondtionalAccessEnabled()) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
         }

         String accessURI = IDMCommonUtil.getNormalizedURI(IDMCommonUtil.getRequestURI((HttpServletRequest)servletRequest));
         if (SecurityUtil.isMatches(this.excludeURLs, accessURI)) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
         }

         Integer featureId = CAPFeatureUtil.getFeatureId(request);
         if (featureId == null) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
         }

         if (!capDataProvider.isPermissionCheckNeeded(request, featureId, accessURI) || new CAPAnalyzer(featureId).checkPermission()) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
         }

         capDataProvider.handleErrorResponse(request, (HttpServletResponse)servletResponse, featureId, accessURI);
      } finally {
         CAPUtil.clearThreadLocal();
         IDMThreadLocal.clean();
      }
   }

   public void destroy() {
   }
}
