package com.manageengine.ads.fw.sso.ntlm;

import com.adventnet.authentication.PAM;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.sso.CustomSSOConstants;
import java.io.IOException;
import java.io.PrintWriter;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import jcifs.ntlmssp.Type1Message;
import jcifs.ntlmssp.Type2Message;
import jcifs.ntlmssp.Type3Message;
import jcifs.util.Base64;
import jespa.http.HttpSecurityService;
import jespa.http.HttpSecurityServletRequest;
import jespa.security.SecurityPrincipal;
import org.json.JSONObject;
import sun.misc.BASE64Decoder;

public class NTLMSSOFilter implements CustomSSOConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static boolean authenticateIE(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String auth = request.getHeader("Authorization");
      if (auth.startsWith("NTLM ")) {
         byte[] msg = new BASE64Decoder().decodeBuffer(auth.substring(5));
         if (msg[8] == 1) {
            Type1Message type1 = new Type1Message(msg);
            byte[] challenge = new byte[8];
            SecureRandom secureRandom = new SecureRandom();
            secureRandom.nextBytes(challenge);
            Type2Message type2 = new Type2Message(type1, challenge, null);
            type2.setFlags(type2.getFlags() | 524288);
            auth = Base64.encode(type2.toByteArray());
            response.setHeader("WWW-Authenticate", "NTLM " + auth);
            response.sendError(401);
            return false;
         }

         if (msg[8] == 3) {
            return true;
         }
      }

      return true;
   }

   public static boolean doAction(ServletRequest request, ServletResponse response, FilterChain chain, JSONObject config) throws ServletException, IOException {
      try {
         String method = ((HttpServletRequest)request).getMethod();
         if (method.equalsIgnoreCase("OPTIONS")) {
            ((HttpServletResponse)response).sendError(405);
         }

         request.setCharacterEncoding(System.getProperty("file.encoding"));
         response.setCharacterEncoding(System.getProperty("file.encoding"));
         HttpServletRequest hreq = (HttpServletRequest)request;
         HttpServletResponse hres = (HttpServletResponse)response;
         HttpSession sess = hreq.getSession();
         String reqURI = hreq.getServletPath();
         String logout = request.getParameter("LogoutFromSSO");
         String redirectionURL = null;
         if (sess.getAttribute("initialURL") != null && sess.getAttribute("initialParams") != null) {
            redirectionURL = sess.getAttribute("initialURL") + "?" + sess.getAttribute("initialParams");
         } else {
            redirectionURL = config.optString("NTLM_REDIRECT_URL", null);
         }

         logger.log(Level.FINE, "reqURI : " + reqURI + " | logout : " + logout);
         if (hreq.getUserPrincipal() != null && hreq.getHeader("Authorization") != null) {
            logger.log(Level.FINE, "authenticate IE");
            if (!authenticateIE(hreq, hres)) {
               return false;
            }
         }

         boolean removeJespaState = false;
         if (!reqURI.equals("/") && config.optString("LOGOUT_URL").indexOf(reqURI) != -1 && sess.getAttribute("DOMAIN_NAME") != null) {
            removeJespaState = true;
         }

         if (hreq.getUserPrincipal() == null && logout == null && request.getAttribute("NTLM_ERROR_STATUS") == null || removeJespaState) {
            String sso = sess.getAttribute("ADS_SSO_STATUS") != null ? (String)sess.getAttribute("ADS_SSO_STATUS") : String.valueOf(NTLMSSOUtil.isSSOEnabled());
            String ssoAuthClass = config.optString("CUSTOM_SSO_AUTH_CLASS", null);
            sess.setAttribute("CUSTOM_SSO_AUTH_CLASS", ssoAuthClass);
            sess.setAttribute("ADS_SSO_STATUS", sso);
            if ("true".equalsIgnoreCase(sso)) {
               String domain = (String)sess.getAttribute("DOMAIN_NAME");
               logger.log(Level.FINE, "Domain name from HttpSession : " + domain);
               String domainStatus = (String)hreq.getSession().getAttribute("type3");
               if ((domain == null || domain.equals("")) && !"failed".equalsIgnoreCase(domainStatus)) {
                  hreq.setAttribute("REDIRECT_URL", redirectionURL);
                  String fallbackLocation = config.optString("NTLM_FALL_BACK_LOCATION", null);
                  getDomain(hreq, hres, fallbackLocation);
                  return false;
               }

               HttpSecurityService service = null;
               if (domain != null && !domain.equals("")) {
                  service = initService(domain, config);
                  if (service != null) {
                     logger.log(Level.INFO, "Calling cached service for the domain : " + domain);
                     NTLMSSOFilter ssoFilter = new NTLMSSOFilter();
                     if (removeJespaState) {
                        NTLMSSOFilter.CustomRequestWrapper wrappedRequest = ssoFilter.new CustomRequestWrapper(hreq);
                        wrappedRequest.addParameter("logout", "1");
                        service.doFilter(wrappedRequest, response, chain);
                        return true;
                     }

                     String auth = hreq.getHeader("Authorization");
                     logger.log(Level.FINE, "Jespa Authorization header : " + auth);
                     if (auth == null) {
                        hres.setHeader("WWW-Authenticate", "NTLM");
                        hres.sendError(401);
                        hreq.setAttribute("NTLMCOMM", "true");
                        return false;
                     }

                     service.doFilter(request, response, ssoFilter.new InnerFilterChain(chain));
                     return false;
                  }
               }
            }
         }

         return true;
      } catch (Exception var19) {
         var19.printStackTrace();
         throw new ServletException(var19);
      }
   }

   public void destroy() {
   }

   private static HttpSecurityService initService(String domainName, JSONObject config) {
      HttpSecurityService service = null;

      try {
         JSONObject domainDetails = ADSDomainHandler.getDomainDetails(domainName);
         if (domainDetails.has("DOMAIN_DNS_NAME")) {
            String domDnsName = domainDetails.optString("DOMAIN_DNS_NAME", null);
            service = NTLMSSOSettings.getNTLMService(domDnsName);
            if (service != null) {
               return service;
            }

            logger.log(Level.INFO, "No cached service");
            Hashtable<String, String> hash = new Hashtable<>();
            hash.put("FALL_BACK_LOCATION", config.optString("NTLM_FALL_BACK_LOCATION", ""));
            hash.put("JESPA_EXCLUDE_URL", config.optString("NTLM_EXCLUDE_URL", ""));
            Properties props = NTLMSSOSettings.getSSOProps(domDnsName, hash);
            if (!props.isEmpty()) {
               service = new HttpSecurityService();
               service.init(props);
               NTLMSSOSettings.setNTLMService(domDnsName, service);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         service = null;
      }

      return service;
   }

   public static void getDomain(HttpServletRequest hreq, HttpServletResponse hres, String fallbackLocation) throws Exception {
      String domain = (String)hreq.getSession().getAttribute("DOMAIN_NAME");
      if (domain == null || domain.equals("")) {
         String auth = hreq.getHeader("Authorization");
         logger.log(Level.FINE, "Authorization header : " + auth);
         if (auth == null) {
            hres.setStatus(401);
            hres.setHeader("WWW-Authenticate", "NTLM");
            hres.setContentType("text/html");
            PrintWriter out = hres.getWriter();
            out.println("<script>window.parent.location='" + fallbackLocation + "'</script>");
            hres.flushBuffer();
            hreq.setAttribute("NTLMCOMM", "true");
            return;
         }

         if (auth.startsWith("NTLM ")) {
            byte[] msg = new BASE64Decoder().decodeBuffer(auth.substring(5));
            logger.log(Level.FINE, "material : " + new String(msg));
            int off = 0;
            if (msg[8] == 1) {
               Type1Message type1 = new Type1Message(msg);
               logger.log(Level.FINE, "Type1Message : " + type1.toString() + " | Domain name from Type1Message : " + domain);
               byte[] clientChallenge = new byte[8];
               SecureRandom secureRandom = new SecureRandom();
               secureRandom.nextBytes(clientChallenge);
               Type2Message type2 = new Type2Message(type1, clientChallenge, null);
               type2.setFlags(type2.getFlags() | 524288);
               auth = Base64.encode(type2.toByteArray());
               hres.setHeader("WWW-Authenticate", "NTLM " + auth);
               hres.sendError(401);
               hreq.setAttribute("NTLMCOMM", "true");
               return;
            }

            if (msg[8] == 3) {
               Type3Message type3 = new Type3Message(msg);
               domain = type3.getDomain();
               logger.log(Level.FINE, "Type3Message : " + type3.toString() + " | Domain name from Type3Message : " + domain);
               if (domain != null && !domain.equals("")) {
                  hres.reset();
                  hres.setHeader("Connection", "close");
                  hreq.getSession().invalidate();
                  hreq.getSession(true).setAttribute("DOMAIN_NAME", domain);
                  hreq.getSession().setAttribute("NTLM_SHOW_LOGIN_PAGE", true);
                  hreq.getSession().setAttribute("type3", "success");
                  if (hreq.getAttribute("REDIRECT_URL") != null) {
                     hres.sendRedirect((String)hreq.getAttribute("REDIRECT_URL"));
                  } else {
                     hres.sendRedirect("/");
                  }

                  return;
               }

               hreq.getSession().setAttribute("type3", "failed");
               hres.setContentType("text/html");
               PrintWriter out = hres.getWriter();
               out.println("<script>window.parent.location='" + fallbackLocation + "'</script>");
               hres.flushBuffer();
               return;
            }
         }
      }
   }

   class CustomRequestWrapper extends HttpServletRequestWrapper {
      private HttpServletRequest wrapped;
      private Map<String, String[]> parameterMap;

      public CustomRequestWrapper(HttpServletRequest wrapped) {
         super(wrapped);
         this.wrapped = wrapped;
      }

      public void addParameter(String name, String value) {
         if (this.parameterMap == null) {
            this.parameterMap = new HashMap<>();
            this.parameterMap.putAll(this.wrapped.getParameterMap());
         }

         String[] values = this.parameterMap.get(name);
         if (values == null) {
            values = new String[0];
         }

         List<String> list = new ArrayList<>(values.length + 1);
         list.addAll(Arrays.asList(values));
         list.add(value);
         this.parameterMap.put(name, list.toArray(new String[0]));
      }

      public String getParameter(String name) {
         if (this.parameterMap == null) {
            return this.wrapped.getParameter(name);
         } else {
            String[] strings = this.parameterMap.get(name);
            return strings != null ? strings[0] : null;
         }
      }
   }

   class InnerFilterChain implements FilterChain {
      FilterChain inner;

      InnerFilterChain(FilterChain inner) {
         this.inner = inner;
      }

      public void doFilter(ServletRequest request, ServletResponse response) throws IOException, ServletException {
         try {
            if (request instanceof HttpSecurityServletRequest) {
               HttpSecurityServletRequest jespaReq = (HttpSecurityServletRequest)request;
               SecurityPrincipal jespaPrincipal = (SecurityPrincipal)jespaReq.getUserPrincipal();
               String username = jespaPrincipal.getUsername();
               String domain = jespaPrincipal.getDomain();
               HttpServletRequest hreq = (HttpServletRequest)request;
               HttpServletResponse hssres = (HttpServletResponse)response;
               if (username != null && domain != null) {
                  NTLMSSOFilter.logger.log(Level.INFO, "Successfully authenticated user : " + username + "\t| domain : " + domain);
                  hreq.getSession().setAttribute("ntlm", "success");
                  hreq.getSession().setAttribute("sso_type", "ntlm");
                  hreq.getSession().setAttribute("ADS_SSO_AUTH", "true");
                  hreq.getSession().setAttribute("JESPA_REQUEST", jespaReq);
                  request.setAttribute("j_username", username);
                  request.setAttribute("j_password", "******");
                  request.setAttribute("AUTHRULE_NAME", "NTLMSSOAuthenticator");
                  request.setAttribute(PAM.DOMAINNAME, domain);
                  request.getRequestDispatcher("/adsf/jsp/common/LoginFormSubmit.jsp").forward(request, response);
                  return;
               }
            }

            this.inner.doFilter(request, response);
         } catch (Exception var9) {
            var9.printStackTrace();
            throw new ServletException(var9);
         }
      }
   }
}
