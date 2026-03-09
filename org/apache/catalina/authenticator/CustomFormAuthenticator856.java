package org.apache.catalina.authenticator;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PAM;
import com.adventnet.authentication.realm.CustomJAASRealm;
import com.adventnet.authentication.twofactor.TwoFactorAuth;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.DataAccessException;
import java.io.IOException;
import java.io.PrintWriter;
import java.security.Principal;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.catalina.Realm;
import org.apache.catalina.Session;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.commons.lang3.StringUtils;
import org.apache.tomcat.util.buf.CharChunk;
import org.apache.tomcat.util.buf.MessageBytes;
import org.apache.tomcat.util.descriptor.web.LoginConfig;

public class CustomFormAuthenticator856 extends FormAuthenticator {
   private static final Logger LOGGER = Logger.getLogger(CustomFormAuthenticator856.class.getName());

   public static void handleNtlmRedirect(HttpServletResponse hres, String requestURI, boolean success) {
      String url = hres.encodeRedirectURL(requestURI);

      try {
         hres.setStatus(401);
         PrintWriter out = hres.getWriter();
         out.println("<html>");
         out.println("<head>");
         if (success) {
            out.println("<title>NTLM Success you are authenticated.</title>");
         } else {
            out.println("<title>NTLM Failure you are being redirected.</title>");
         }

         out.println("<script language=\"javascript\">");
         out.println("<!--");
         out.println("location.replace(\"" + url + "\");");
         out.println("//-->");
         out.println("</script>");
         out.println("<noscript>");
         out.println("<meta http-equiv=\"Refresh\" content=\"0; URL=" + url.toString() + "\">");
         out.println("</noscript>");
         out.println("</head>");
         out.println("<body>");
         if (success) {
            out.println("You were logged in successfully.  Click <a href=\"" + url.toString() + "\">here</a> to continue.");
         } else {
            out.println("NTLM failed.  Click <a href=\"" + url.toString() + "\">here</a> to continue.");
         }

         out.println("</body>");
         out.println("</html>");
         hres.flushBuffer();
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   private void setRequestInThreadLocal(HttpServletRequest httpServletRequest) {
      try {
         LOGGER.log(Level.FINEST, "invoking method setRequestInThreadLocal with params");
         CustomJAASRealm.setRequestInThreadLocal(httpServletRequest);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occured while setting request in threadLocal : ", (Throwable)var3);
      }
   }

   private void associateSsoSession(String old_ssoID, String ssoId, Credential credential) {
      LOGGER.log(Level.FINEST, "associateCredential invoked with Key : {0} and value : {1}", new Object[]{ssoId, credential});

      try {
         AuthDBUtil.associateSsoSession(old_ssoID, ssoId, credential);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception caught while tring to associateSsoId : {0}", (Throwable)var5);
      }
   }

   protected void associate(String ssoId, Session session) {
      super.associate(ssoId, session);
      session.getSession().setAttribute("JSESSIONIDSSO", ssoId);
   }

   protected boolean doAuthenticate(Request request, HttpServletResponse response) throws IOException {
      HttpServletRequest hreq = request.getRequest();
      Session session = null;
      boolean principalCreated = false;
      Principal twoFactorNtlmCachedPrincipal = null;
      Principal principal = request.getUserPrincipal();
      response.setHeader("Cache-Control", "no-cache, no-store");
      response.setHeader("Pragma", "no-cache");
      response.setDateHeader("Expires", 0L);
      String ssoId = (String)request.getNote("org.apache.catalina.request.SSOID");
      if (this.matchRequest(request)) {
         session = request.getSessionInternal(true);
         LOGGER.log(Level.FINE, "Restore request from session '" + session.getIdInternal() + "'");
         if (ssoId != null) {
            this.associate(ssoId, session);
            Credential credential = (Credential)hreq.getSession().getAttribute("com.adventnet.authentication.Credential");
            this.associateSsoSession(null, ssoId, credential);
         }

         if (this.restoreRequest(request, session)) {
            LOGGER.log(Level.FINE, "Proceed to restored request");
            return true;
         } else {
            LOGGER.log(Level.FINE, "Restore of original request failed");
            response.sendError(400);
            return false;
         }
      } else if (this.checkForCachedAuthentication(request, response, true)) {
         if (ssoId == null) {
            session = request.getSessionInternal(true);
            String username = (String)session.getNote("org.apache.catalina.session.USERNAME");
            String password = (String)session.getNote("org.apache.catalina.session.PASSWORD");
            Credential cred = (Credential)session.getSession().getAttribute("com.adventnet.authentication.Credential");
            if (cred != null && username != null && password != null) {
               String oldSSOID = (String)request.getSession().getAttribute("JSESSIONIDSSO");
               this.register(request, response, principal, "FORM", username, password);
               ssoId = (String)request.getNote("org.apache.catalina.request.SSOID");
               LOGGER.log(Level.FINEST, "credential obtained for ssoid : {0} is : {1}", new Object[]{ssoId, cred});
               if (ssoId != null) {
                  this.associateSsoSession(oldSSOID, ssoId, cred);
                  this.associate(ssoId, session);
               }
            }
         }

         hreq.getSession().setAttribute("JSESSIONIDSSO", ssoId);
         return true;
      } else {
         MessageBytes uriMB = MessageBytes.newInstance();
         CharChunk uriCC = uriMB.getCharChunk();
         uriCC.setLimit(-1);
         String contextPath = request.getContextPath();
         String requestURI = request.getDecodedRequestURI();
         boolean loginAction = requestURI.startsWith(contextPath) && requestURI.endsWith("/j_security_check");
         LoginConfig config = this.context.getLoginConfig();
         if (!loginAction) {
            if (request.getServletPath().length() == 0 && request.getPathInfo() == null) {
               StringBuilder location = new StringBuilder(requestURI);
               location.append('/');
               if (request.getQueryString() != null) {
                  location.append('?');
                  location.append(request.getQueryString());
               }

               response.sendRedirect(response.encodeRedirectURL(location.toString()));
               return false;
            } else {
               session = request.getSessionInternal(true);
               LOGGER.log(Level.FINE, "Save request in session '" + session.getIdInternal() + "'");

               try {
                  this.saveRequest(request, session);
               } catch (IOException var20) {
                  LOGGER.log(Level.INFO, "Request body too big to save during authentication");
                  response.sendError(403, sm.getString("authenticator.requestBodyTooBig"));
                  return false;
               }

               this.forwardToLoginPage(request, response, config);
               return false;
            }
         } else {
            request.getResponse().sendAcknowledgement();
            Realm realm = this.context.getRealm();
            if (this.characterEncoding != null) {
               request.setCharacterEncoding(this.characterEncoding);
            } else {
               request.setCharacterEncoding("UTF-8");
            }

            if ("UTF-8".equals(hreq.getSession().getServletContext().getInitParameter("PARAMETER-ENCODING"))) {
               hreq.setCharacterEncoding("UTF-8");
               response.setCharacterEncoding("UTF-8");
               response.setContentType("text/html; charset=utf-8; encoding=UTF-8");
            }

            String username = request.getParameter("j_username");
            String password = request.getParameter("j_password");
            if (principal == null && hreq.getSession().getAttribute("2FactorPrincipal") != null) {
               twoFactorNtlmCachedPrincipal = (Principal)hreq.getSession().getAttribute("2FactorPrincipal");
               username = (String)hreq.getSession().getAttribute("username");
               if (username == null) {
                  throw new IOException("UserName cannot be null");
               }

               if (hreq.getSession().getAttribute("skipTwoFactor") != null && "true".equals(hreq.getSession().getAttribute("skipTwoFactor").toString())) {
                  LOGGER.log(Level.SEVERE, "skiptwofactor", "");
               } else if (!this.validateTwoFactorAuth(username, hreq, response)) {
                  AuthUtil.updateBadLoginCount(
                     (String)hreq.getSession().getAttribute("username"),
                     ((Credential)hreq.getSession().getAttribute("com.adventnet.authentication.Credential")).getServiceName(),
                     (String)hreq.getSession().getAttribute("domainname"),
                     request,
                     null
                  );
                  if (request.getAttribute("account_status").equals("BADLOGIN")) {
                     this.redirectToHomePage(request, response);
                     return false;
                  }

                  try {
                     RequestDispatcher rd = request.getRequestDispatcher((String)request.getSession().getAttribute("tfaServletPath"));
                     rd.include(request, response);
                  } catch (IOException | ServletException var21) {
                     LOGGER.log(Level.WARNING, "Exception occurred while forwarding request", (Throwable)var21);
                     this.redirectToHomePage(request, response);
                  }

                  return false;
               }

               try {
                  AuthUtil.removeBadLoginStatus(((Credential)hreq.getSession().getAttribute("com.adventnet.authentication.Credential")).getAccountId());
               } catch (DataAccessException var25) {
                  LOGGER.log(Level.WARNING, "Exception occurred while removing bad login count", (Throwable)var25);
               }

               principalCreated = true;
            }

            LOGGER.log(Level.FINE, "Authenticating username ***** ");
            this.setRequestInThreadLocal(hreq);
            if (principal == null && "redirect".equals(hreq.getParameter("ntlm"))) {
               twoFactorNtlmCachedPrincipal = (Principal)hreq.getSession().getAttribute("2FactorPrincipalRedirect");
               principal = twoFactorNtlmCachedPrincipal;
               principalCreated = true;
            }

            if ("true".equals(hreq.getParameter("ntlmv2"))) {
               try {
                  String nv2UserName = hreq.getSession().getAttribute("NtlmUserName").toString();
                  String nv2DomainName = hreq.getSession().getAttribute("NtlmDomainName").toString();
                  hreq.setAttribute("domainName", nv2DomainName);
                  this.validateCredentials(username, request.getParameter(PAM.DOMAINNAME), nv2UserName, nv2DomainName);
                  if ("domain.backslash.username".equals(System.getProperty("ADUserNameSyntax"))) {
                     principal = PAM.login(nv2DomainName + "\\" + nv2UserName, "System", hreq);
                  } else {
                     principal = PAM.login(nv2UserName, "System", hreq);
                  }

                  request.setUserPrincipal(principal);
                  request.setAuthType("NTLM");
                  principalCreated = true;
               } catch (Exception var24) {
                  hreq.setAttribute("NTLMAUTHEN", "false");
                  hreq.getSession().setAttribute("NTLMFAILED", "true");
                  hreq.getSession().setAttribute("nv2login", "false");
                  var24.printStackTrace();
               }
            } else if ("true".equals(hreq.getParameter("smartcard"))) {
               try {
                  String smartcardusername = (String)hreq.getSession().getAttribute("SmartCardUserName");
                  if (smartcardusername != null) {
                     this.validateCredentials(username, null, smartcardusername, null);
                     principal = PAM.login(smartcardusername, "System", hreq);
                     request.setUserPrincipal(principal);
                     request.setAuthType("SMARTCARD");
                     principalCreated = true;
                  }
               } catch (Exception var23) {
                  hreq.getSession().setAttribute("SMARTCARDFAILED", "true");
                  hreq.getSession().setAttribute("SMARTCARDLOGIN", "failed");
                  var23.printStackTrace();
               }
            } else if ("true".equals(hreq.getSession(false).getAttribute("saml"))) {
               try {
                  String userInSession = (String)hreq.getSession(false).getAttribute("j_username");
                  String domainInSession = (String)hreq.getSession(false).getAttribute(PAM.DOMAINNAME);
                  this.validateCredentials(username, request.getParameter(PAM.DOMAINNAME), userInSession, domainInSession);
                  if (domainInSession != null) {
                     request.setAttribute("domainName", domainInSession);
                  }

                  principal = PAM.login(userInSession, "System", hreq);
                  request.setUserPrincipal(principal);
                  request.setAuthType("SAML");
                  principalCreated = true;
               } catch (Exception var22) {
                  hreq.setAttribute("SAMLAUTH", "false");
                  hreq.getSession().setAttribute("SAMLAUTH", "false");
                  var22.printStackTrace();
               }
            } else if (!principalCreated) {
               principal = realm.authenticate(username, password);
            } else {
               principal = twoFactorNtlmCachedPrincipal;
            }

            if (principal == null) {
               if ("false".equals(hreq.getAttribute("NTLMAUTHEN"))) {
                  String url = config.getLoginPage();
                  if (hreq.getSession().getAttribute("nv2loginpage") != null) {
                     url = hreq.getSession().getAttribute("nv2loginpage").toString();
                  }

                  handleNtlmRedirect(response, url, false);
               } else {
                  this.forwardToErrorPage(request, response, config);
               }

               return false;
            } else {
               LOGGER.log(Level.FINE, "Authentication of ***** was successful");
               if (session == null) {
                  session = request.getSessionInternal(false);
               }

               if (session == null) {
                  LOGGER.log(Level.INFO, "User took so long to log on the session expired");
                  if (this.landingPage == null) {
                     response.sendError(408, sm.getString("authenticator.sessionExpired"));
                  } else {
                     String uri = request.getContextPath() + this.landingPage;
                     SavedRequest saved = new SavedRequest();
                     saved.setMethod("GET");
                     saved.setRequestURI(uri);
                     saved.setDecodedRequestURI(uri);
                     request.getSessionInternal(true).setNote("org.apache.catalina.authenticator.REQUEST", saved);
                     response.sendRedirect(response.encodeRedirectURL(uri));
                  }

                  return false;
               } else {
                  this.register(request, response, principal, "FORM", username, password);
                  if (this.landingPage == null || this.landingPage.isEmpty()) {
                     LOGGER.info("Setting landing page to home page if requested page could not be retreived or null");
                     this.setLandingPage("/");
                  }

                  requestURI = this.savedRequestURL(session);
                  LOGGER.log(Level.FINE, "Redirecting to original '" + requestURI + "'");
                  LOGGER.log(Level.FINE, "Flushing creds");
                  AuthUtil.flushCredentials();
                  if (requestURI != null && !requestURI.isEmpty()) {
                     hreq.getSession().setAttribute("2FactorPrincipal", null);
                     if (hreq.getAttribute("NTLMAUTHEN") != null) {
                        if (hreq.getAttribute("NTLMAUTHEN").equals("false")) {
                           handleNtlmRedirect(response, requestURI, false);
                           return true;
                        }

                        handleNtlmRedirect(response, requestURI, true);
                        return true;
                     }

                     Response internalResponse = request.getResponse();
                     String location = response.encodeRedirectURL(requestURI);
                     if ("HTTP/1.1".equals(request.getProtocol())) {
                        internalResponse.sendRedirect(location, 303);
                     } else {
                        internalResponse.sendRedirect(location, 302);
                     }
                  } else if (this.landingPage == null) {
                     response.sendError(400, sm.getString("authenticator.formlogin"));
                  } else {
                     String uri = request.getContextPath() + this.landingPage;
                     SavedRequest saved = new SavedRequest();
                     saved.setMethod("GET");
                     saved.setRequestURI(uri);
                     saved.setDecodedRequestURI(uri);
                     saved.addHeader("contextPath", request.getContextPath());
                     session.setNote("org.apache.catalina.authenticator.REQUEST", saved);
                     response.sendRedirect(response.encodeRedirectURL(uri));
                  }

                  return false;
               }
            }
         }
      }
   }

   private void redirectToHomePage(HttpServletRequest request, HttpServletResponse response) throws IOException {
      AuthUtil.updateAuditSession(
         0L,
         System.currentTimeMillis(),
         AuthUtil.LOGIN_STATUS.FAILED,
         ((Credential)request.getSession().getAttribute("com.adventnet.authentication.Credential")).getSessionId()
      );
      request.getSession().invalidate();
      String reqURI = request.getContextPath();
      response.sendRedirect(StringUtils.isEmpty(reqURI) ? "/" : reqURI);
   }

   public void validateCredentials(String userInRequest, String domainInRequest, String userInSession, String domainInSession) {
      if (StringUtils.isNotEmpty(userInRequest) && !Objects.equals(userInRequest, userInSession)) {
         LOGGER.log(Level.SEVERE, "UserName differs in SESSION and REQUEST");
      }

      if (StringUtils.isNotEmpty(domainInRequest) && !Objects.equals(domainInRequest, domainInSession)) {
         LOGGER.log(Level.SEVERE, "domainName differs in SESSION and REQUEST");
      }
   }

   public boolean validateTwoFactorAuth(String loginName, HttpServletRequest request, HttpServletResponse response) {
      Long userId = request.getSession(false).getAttribute("userId") != null ? Long.valueOf(request.getSession().getAttribute("userId").toString()) : null;

      try {
         if (userId == null) {
            String domainName = (String)request.getSession().getAttribute("domainname");
            if (domainName != null) {
               if ("domain.backslash.username".equals(System.getProperty("ADUserNameSyntax")) && !loginName.contains("\\")) {
                  userId = AuthUtil.getUserId(domainName + "\\" + loginName, domainName);
               } else {
                  userId = AuthUtil.getUserId(loginName, domainName);
               }
            } else {
               userId = AuthUtil.getUserId(loginName);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
         return false;
      }

      try {
         if (System.getProperty("2factor.auth") == null && !AuthUtil.isTwofactorLoginEnabled(userId)) {
            return true;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "No details for AaaUserTwoFactorDetails table for user " + loginName);
         return true;
      }

      boolean ret = false;

      try {
         var userAuthImpl = (TwoFactorAuth & TwoFactorAuth)AuthUtil.getTwoFactorImpl(userId);
         return userAuthImpl.validate(userId, request, response);
      } catch (Exception var7) {
         LOGGER.log(
            Level.SEVERE, "Exception while instantiating Two Factor implementation class or No details for AaaUserTwoFactorDetails table for user " + loginName
         );
         return ret;
      }
   }

   protected boolean matchRequest(Request request) {
      Session session = request.getSessionInternal(false);
      if (session == null) {
         return false;
      } else {
         SavedRequest sreq = (SavedRequest)session.getNote("org.apache.catalina.authenticator.REQUEST");
         if (sreq == null) {
            return false;
         } else if ((!this.cache || session.getPrincipal() != null) && (this.cache || request.getPrincipal() != null)) {
            String decodedRequestURI = request.getDecodedRequestURI();
            if (decodedRequestURI == null) {
               return false;
            } else {
               String cpath = sreq.getHeaderValues("contextPath").hasNext() ? (String)sreq.getHeaderValues("contextPath").next() : null;
               return decodedRequestURI.equals(sreq.getDecodedRequestURI()) || request.getContextPath().equals(cpath);
            }
         } else {
            return false;
         }
      }
   }
}
