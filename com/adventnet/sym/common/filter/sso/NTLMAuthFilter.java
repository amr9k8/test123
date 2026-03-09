package com.adventnet.sym.common.filter.sso;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.sym.adsm.common.server.admin.FilterHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.manageengine.adssp.server.api.idmf.IDMCAPDataProviderImpl.FEATURES;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.sso.NTLMHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPAnalyzer;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessSpecifier;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.io.IOException;
import java.io.PrintWriter;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Properties;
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
import javax.servlet.http.HttpSession;
import jcifs.ntlmssp.Type1Message;
import jcifs.ntlmssp.Type2Message;
import jcifs.ntlmssp.Type3Message;
import jespa.http.HttpSecurityService;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class NTLMAuthFilter implements Filter {
   private static final Logger LOGGER = Logger.getLogger(NTLMAuthFilter.class.getName());
   private static ArrayList<String> allowURIs = new ArrayList<>(Arrays.asList(FilterHandler.getInstance().defaultAllowedURLs));
   private FilterConfig config;

   public void init(FilterConfig filterConfig) {
      this.config = filterConfig;
   }

   private boolean needJespaNegotiation(HttpServletRequest hreq) {
      HttpSession sess = hreq.getSession();
      String action = hreq.getParameter("action") == null ? "" : hreq.getParameter("action");
      Boolean showDomainUserLogin = sess.getAttribute("showDomainUserLogin") != null && Boolean.parseBoolean((String)sess.getAttribute("showDomainUserLogin"));
      String sspSSOAuth = sess.getAttribute("SSP_SSO_AUTH") != null ? (String)sess.getAttribute("SSP_SSO_AUTH") : "false";
      String logout = hreq.getParameter("logout");
      String ua = hreq.getHeader("User-Agent");
      LOGGER.log(
         Level.FINE,
         "showDomainUserLogin : "
            + showDomainUserLogin
            + " | action : "
            + action
            + " | sspSSOAuth : "
            + sspSSOAuth
            + " | logout : "
            + logout
            + " | method : "
            + hreq.getMethod()
      );
      return hreq.getUserPrincipal() == null && showDomainUserLogin && action.equals("authenticationRequired") && logout == null
         || (hreq.getUserPrincipal() != null || hreq.getUserPrincipal() == null && hreq.getServletPath().contains("twofactor.cc"))
            && sspSSOAuth.equals("true")
            && hreq.getMethod().equalsIgnoreCase("POST")
            && ua != null
            && ua.contains("MSIE")
            && hreq.getAttribute("isReqFromServlet") == null
         || logout != null && action.equals("");
   }

   public static boolean authenticateIE(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String auth = request.getHeader("Authorization");
      if (auth.startsWith("NTLM ")) {
         byte[] msg = Base64.decodeBase64(auth.substring(5));
         if (msg[8] == 1) {
            Type1Message type1 = new Type1Message(msg);
            byte[] challenge = new byte[8];
            SecureRandom secureRandom = new SecureRandom();
            secureRandom.nextBytes(challenge);
            Type2Message type2 = new Type2Message(type1, challenge, null);
            type2.setFlags(type2.getFlags() | 524288);
            auth = jcifs.util.Base64.encode(type2.toByteArray());
            response.setHeader("WWW-Authenticate", "NTLM " + auth);
            response.sendError(401);
            return false;
         } else {
            return msg[8] == 3;
         }
      } else {
         return false;
      }
   }

   public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws ServletException, IOException {
      try {
         HttpServletRequest hreq = (HttpServletRequest)request;
         HttpServletResponse hres = (HttpServletResponse)response;
         LOGGER.log(Level.INFO, "URL :: " + hreq.getServletPath() + "\tMethod : " + hreq.getMethod());
         request.setCharacterEncoding(System.getProperty("file.encoding"));
         response.setCharacterEncoding(System.getProperty("file.encoding"));
         HttpSession sess = hreq.getSession();
         String reqURI = hreq.getServletPath();
         String logout = request.getParameter("logout");
         String ua = hreq.getHeader("User-Agent") != null ? hreq.getHeader("User-Agent").toLowerCase() : "";
         boolean isSafariBrowser = ua.toUpperCase().contains("SAFARI") && !ua.toUpperCase().contains("CHROME");
         boolean isChromeOs = ua.contains(" cros ");
         LOGGER.log(Level.FINE, "reqURI : " + reqURI + " | logout : " + logout);
         if ((
               reqURI.contains("/ServletAPI")
                  || reqURI.contains("/CheckEnrollment")
                  || reqURI.contains("/accounts")
                  || reqURI.contains("/LanguageList.cc")
                  || reqURI.contains("/samlLogin")
                  || hreq.getUserPrincipal() != null
                  || reqURI.contains("/OrgChartLink.cc")
                  || reqURI.contains("/UnAuthAction.cc")
                  || reqURI.contains("/UserMustChangePwd.cc")
                  || hreq.getMethod().equalsIgnoreCase("POST") && reqURI.contains("/showLogin.cc")
            )
            && hreq.getHeader("Authorization") != null
            && hreq.getHeader("Authorization").startsWith("NTLM ")) {
            LOGGER.log(Level.FINE, "authenticate IE");
            if (!authenticateIE(hreq, hres)) {
               return;
            }
         }

         if ((reqURI.contains("showLogin.cc") && !LicenseUtil.isFreeToolModule() || reqURI == null || !allowURIs.contains(reqURI))
            && !FilterHandler.getInstance().isAuthorizedURLBL(reqURI, (HttpServletRequest)request)) {
            if (this.needJespaNegotiation(hreq)) {
               String ssoAuthType = ADSSPPersUtil.getSyMParameter("SSOAuthType");
               String singleSignOn = ADSSPPersUtil.getSyMParameter("SingleSignOn");
               String sso = sess.getAttribute("SSP_SSO_STATUS") != null
                  ? (String)sess.getAttribute("SSP_SSO_STATUS")
                  : String.valueOf("true".equals(singleSignOn) && "NTLM".equals(ssoAuthType));
               if ("NTLM".equals(ssoAuthType) && !this.checkConditionalAccessPermission(hreq)) {
                  chain.doFilter(request, response);
                  return;
               }

               if ("true".equalsIgnoreCase(sso) && (MobileUtil.isUserAgentMobile(ua) || isSafariBrowser || isChromeOs)) {
                  chain.doFilter(request, response);
               }

               sess.setAttribute("SSP_SSO_STATUS", sso);
               String domainAuthentication = request.getParameter("domainAuthen");
               if (sso != null
                  && sso.equals("true")
                  && (!"true".equalsIgnoreCase(domainAuthentication) || logout != null)
                  && !Boolean.valueOf(String.valueOf(request.getParameter("logoutFromSSO")))
                  && NTLMHandler.isJespaJarExist()) {
                  String domain = (String)sess.getAttribute("DOMAIN_NAME");
                  LOGGER.log(Level.FINE, "Domain name from HttpSession : " + domain);
                  if (StringUtil.isEmpty(domain)) {
                     String auth = hreq.getHeader("Authorization");
                     LOGGER.log(Level.FINE, "Authorization header : " + auth);
                     if (auth == null) {
                        hres.setStatus(401);
                        hres.setHeader("WWW-Authenticate", "NTLM");
                        hres.setContentType("text/html");
                        PrintWriter out = response.getWriter();
                        String redURL = "showLogin.cc?logoutFromSSO=true";
                        out.println("<script>window.parent.location='" + redURL + "'</script>");
                        hres.flushBuffer();
                        hreq.setAttribute("NTLMCOMM", "true");
                        return;
                     }

                     if (auth.startsWith("NTLM ")) {
                        byte[] msg = Base64.decodeBase64(auth.substring(5));
                        LOGGER.log(Level.FINE, "material : " + new String(msg));
                        if (msg[8] == 1) {
                           Type1Message type1 = new Type1Message(msg);
                           LOGGER.log(Level.FINE, "Type1Message : " + type1.toString() + " | Domain name from Type1Message : " + domain);
                           byte[] clientChallenge = new byte[8];
                           SecureRandom secureRandom = new SecureRandom();
                           secureRandom.nextBytes(clientChallenge);
                           Type2Message type2 = new Type2Message(type1, clientChallenge, null);
                           type2.setFlags(type2.getFlags() | 524288);
                           auth = jcifs.util.Base64.encode(type2.toByteArray());
                           hres.setHeader("WWW-Authenticate", "NTLM " + auth);
                           hreq.setAttribute("NTLMCOMM", "true");
                           hres.sendError(401);
                           return;
                        }

                        if (msg[8] == 3) {
                           Type3Message type3 = new Type3Message(msg);
                           domain = type3.getDomain();
                           LOGGER.log(Level.FINE, "Type3Message : " + type3 + " | Domain name from Type3Message : " + domain);
                           if (!StringUtil.isEmpty(domain)) {
                              hres.reset();
                              hres.setHeader("Connection", "close");
                              sess.invalidate();
                              hreq.getSession(true).setAttribute("DOMAIN_NAME", domain);
                              hreq.getSession().setAttribute("showDomainUserLogin", "true");
                              hreq.getSession().setAttribute("SSP_SSO_STATUS", sso);
                              String redURL = "authorization.do";
                              hres.sendRedirect(redURL);
                              return;
                           }

                           hres.setContentType("text/html");
                           PrintWriter out = response.getWriter();
                           String redURL = "showLogin.cc?logoutFromSSO=true";
                           out.println("<script>window.parent.location='" + redURL + "'</script>");
                           hres.flushBuffer();
                           return;
                        }
                     }
                  }

                  HttpSecurityService service = null;
                  if (!StringUtil.isEmpty(domain)) {
                     service = this.initService(domain);
                     if (service != null) {
                        LOGGER.log(Level.INFO, "Calling cached service for the domain : " + domain);
                        if (logout != null) {
                           service.doFilter(request, response, chain);
                           sess.removeAttribute("SSP_SSO_AUTH");
                           sess.removeAttribute("DOMAIN_NAME");
                           chain.doFilter(request, response);
                        } else {
                           String authx = hreq.getHeader("Authorization");
                           LOGGER.log(Level.FINE, "Jespa Authorization header : " + authx);
                           if (authx == null) {
                              hres.setHeader("WWW-Authenticate", "NTLM");
                              hreq.setAttribute("NTLMCOMM", "true");
                              hres.sendError(401);
                              return;
                           }

                           service.doFilter(request, response, chain);
                        }

                        return;
                     }

                     hres.setContentType("text/html");
                     PrintWriter out = response.getWriter();
                     String redURL = "showLogin.cc?logoutFromSSO=true";
                     out.println("<script>window.parent.location='" + redURL + "'</script>");
                     hres.flushBuffer();
                     return;
                  }
               }
            }

            chain.doFilter(request, response);
         } else {
            chain.doFilter(request, response);
         }
      } catch (ADSSPException | IAMSecurityException var23) {
         throw var23;
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, var24.getMessage());
         throw new ServletException(var24);
      }
   }

   public void destroy() {
   }

   private HttpSecurityService initService(String domainName) {
      HttpSecurityService service = null;

      try {
         service = FilterHandler.getInstance().getNTLMService(domainName);
         if (service != null) {
            return service;
         }

         LOGGER.log(Level.INFO, "No cached service");
         String domName = DomainHandler.getDomainData("DOMAIN_FLAT_NAME", domainName, "DOMAIN_NAME");
         if (StringUtil.isEmpty(domName)) {
            domName = DomainHandler.getDomainData("DOMAIN_DNS_NAME", domainName, "DOMAIN_NAME");
         }

         JSONObject domainSSOProps = NTLMHandler.getSSOProps(new ArrayList<>(Arrays.asList(domName)), true);
         Properties props = new Properties();
         if (domainSSOProps.has(domName)) {
            props = (Properties)domainSSOProps.get(domName);
         }

         if (!props.isEmpty()) {
            service = new HttpSecurityService();
            service.init(domName + "_JespaService", this.config.getServletContext(), props);
            FilterHandler.getInstance().setNTLMService(domainName, service);
         }
      } catch (Exception var6) {
         service = null;
         LOGGER.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return service;
   }

   private boolean checkConditionalAccessPermission(HttpServletRequest request) {
      boolean var4;
      try {
         IDMThreadLocal.initialize(request);
         CAPAnalyzer analyzer = new CAPAnalyzer(FEATURES.NTLM_AUTH.toString());
         ConditionalAccessSpecifier accessSpecifier = analyzer.getAccessToken();
         if (accessSpecifier == null) {
            return true;
         }

         var4 = accessSpecifier.checkPermission();
      } finally {
         IDMThreadLocal.clean();
      }

      return var4;
   }
}
