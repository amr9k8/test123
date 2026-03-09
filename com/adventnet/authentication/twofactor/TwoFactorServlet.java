package com.adventnet.authentication.twofactor;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PAM;
import com.adventnet.authentication.realm.CustomJAASRealm;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.PersistenceInitializer;
import java.io.IOException;
import java.security.Principal;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.login.LoginException;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

public class TwoFactorServlet extends HttpServlet {
   private static Logger logger = Logger.getLogger(TwoFactorServlet.class.getName());
   private static long waitTimeToResendOTP = TimeUnit.SECONDS
      .toMillis(
         PersistenceInitializer.getConfigurationValue("WaitTimeToResendOTP") != null
            ? Integer.parseInt(PersistenceInitializer.getConfigurationValue("WaitTimeToResendOTP"))
            : 30L
      );

   public void service(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String username = request.getParameter("j_username");
      String domainname = request.getParameter(PAM.DOMAINNAME);
      String password = request.getParameter("j_password");
      Principal principal = null;
      HttpSession session = request.getSession();
      Principal principalCreated = (Principal)session.getAttribute("2FactorPrincipal");
      response.setHeader("Cache-Control", "no-cache, no-store");
      response.setHeader("Pragma", "no-cache");
      response.setDateHeader("Expires", 0L);
      if (principalCreated != null) {
         RequestDispatcher rd = null;
         if (username != null && !username.equalsIgnoreCase(principalCreated.getName())) {
            session.setAttribute("2FactorPrincipal", null);
            rd = request.getRequestDispatcher(this.getInitParameter("firstpage").toString());
            rd.forward(request, response);
         }

         Long userId = Long.valueOf(session.getAttribute("userId").toString());
         if (request.getParameter("resendOTP") != null
            && Boolean.valueOf(request.getParameter("resendOTP"))
            && Math.subtractExact(System.currentTimeMillis(), (Long)session.getAttribute("OTPResendTime")) > waitTimeToResendOTP) {
            this.handleTwoFactorAuth(request, response, userId);
         } else {
            long waitTime = Math.subtractExact(System.currentTimeMillis(), (Long)session.getAttribute("OTPResendTime"));
            long currentWaitTime = waitTimeToResendOTP - waitTime;
            session.setAttribute("WaitTimeToResendOTP", TimeUnit.MILLISECONDS.toSeconds(currentWaitTime > 0L ? currentWaitTime : 0L));
         }

         rd = request.getRequestDispatcher(this.getInitParameter("secondpage").toString());
         rd.include(request, response);
      } else {
         if ("true".equals(request.getParameter("ntlmv2"))) {
            try {
               request.setAttribute("IGNORE_TFA", "true");
               String nv2UserName = session.getAttribute("NtlmUserName").toString();
               username = nv2UserName;
               String nv2DomainName = session.getAttribute("NtlmDomainName").toString();
               domainname = nv2DomainName;
               request.setAttribute("domainName", nv2DomainName);
               if ("domain.backslash.username".equals(System.getProperty("ADUserNameSyntax"))) {
                  principal = PAM.login(nv2DomainName + "\\" + nv2UserName, "System", request);
               } else {
                  principal = PAM.login(nv2UserName, "System", request);
               }

               session.setAttribute("2FactorPrincipal", principal);
               session.setAttribute("NTLMAUTH", "success");
               session.setAttribute("username", nv2UserName);
               session.setAttribute("domainname", nv2DomainName);
            } catch (Exception var17) {
               session.setAttribute("NTLMPAMEXCEPTION", "true");
               var17.printStackTrace();
            }
         } else if ("true".equals(request.getParameter("smartcard"))) {
            try {
               request.setAttribute("IGNORE_TFA", "true");
               String smartCardUserName = session.getAttribute("SmartCardUserName").toString();
               username = smartCardUserName;
               principal = PAM.login(smartCardUserName, "System", request);
               session.setAttribute("2FactorPrincipal", principal);
               session.setAttribute("SMARTCARDAUTH", "success");
               session.setAttribute("username", smartCardUserName);
               session.setAttribute("domainname", domainname);
            } catch (Exception var16) {
               session.setAttribute("SMARTCARDPAMEXCEPTION", "true");
               var16.printStackTrace();
            }
         } else {
            try {
               request.setAttribute("IGNORE_TFA", "true");
               session.setAttribute("username", username);
               session.setAttribute("domainname", domainname);
               Subject subject = PAM.login(username, password, "System", request);
               if (subject == null) {
                  throw new LoginException("Login failed for user : " + username + " as subject obtained is null");
               }

               Credential cr = this.getCredential(subject);
               if (cr != null) {
                  logger.log(Level.FINEST, "credential obj set as attribute to request");
                  session.setAttribute("com.adventnet.authentication.Credential", cr);
               }

               principal = this.createPrincipal(username, subject);
               session.setAttribute("2FactorPrincipal", principal);
               session.setAttribute("LOCALAUTH", "success");
               session.setAttribute("org.apache.catalina.session.PASSWORD", password);
            } catch (LoginException var15) {
               var15.printStackTrace();
               session.setAttribute("login_status", var15.getMessage());
               RequestDispatcher reqDisp = request.getRequestDispatcher(this.getInitParameter("firstpage").toString());
               reqDisp.forward(request, response);
               return;
            }
         }

         if (principal == null) {
            session.setAttribute("login_status", "Authentication failure!!");
            RequestDispatcher reqDisp = request.getRequestDispatcher(this.getInitParameter("firstpage").toString());
            reqDisp.forward(request, response);
            return;
         }

         Long userId = null;

         try {
            username = session.getAttribute("username") != null ? (String)session.getAttribute("username") : username;
            domainname = session.getAttribute("domainname") != null ? (String)session.getAttribute("domainname") : domainname;
            if (domainname != null) {
               try {
                  if ("domain.backslash.username".equals(System.getProperty("ADUserNameSyntax")) && !username.contains("\\")) {
                     userId = AuthUtil.getUserId(domainname + "\\" + username, domainname);
                  } else {
                     userId = AuthUtil.getUserId(username, domainname);
                  }
               } catch (Exception var19) {
                  request.setAttribute("ERROR", "Error Occured kindly retry");
                  session.setAttribute("NTLMAUTH", "failed");
                  RequestDispatcher trd = request.getRequestDispatcher(this.getInitParameter("firstpage").toString());
                  trd.forward(request, response);
               }
            } else {
               userId = AuthUtil.getUserId(username);
            }
         } catch (Exception var20) {
            userId = null;
         }

         RequestDispatcher rdx = null;

         try {
            if (username == null || userId == null) {
               request.setAttribute("ERROR", "Error Occured kindly retry");
               session.setAttribute("NTLMAUTH", "failed");
               rdx = request.getRequestDispatcher(this.getInitParameter("firstpage").toString());
               throw new Exception("No account for this user");
            }

            session.setAttribute("userId", userId);
            session.setAttribute("tfaServletPath", request.getServletPath());
            if (AuthUtil.isTwofactorLoginEnabled(userId) && this.handleTwoFactorAuth(request, response, userId)) {
               rdx = request.getRequestDispatcher(this.getInitParameter("secondpage").toString());
               rdx.include(request, response);
               return;
            }

            session.setAttribute("skipTwoFactor", true);
            String url = "j_security_check";
            response.sendRedirect(url);
         } catch (Exception var18) {
            logger.log(Level.SEVERE, "Exception Occured" + var18.getMessage());
            rdx = request.getRequestDispatcher(this.getInitParameter("firstpage").toString());
            rdx.include(request, response);
         }
      }
   }

   private Principal createPrincipal(String username, Subject subject) {
      CustomJAASRealm realm = new CustomJAASRealm();
      Principal principal = realm.createPrincipal(username, subject);
      if (principal == null) {
         logger.log(Level.SEVERE, "authentication failed for user (principal is null) : {0}", username);
         return null;
      } else {
         return principal;
      }
   }

   private Credential getCredential(Subject subject) {
      Set set = subject.getPublicCredentials(Credential.class);
      Credential cr = null;
      if (set != null) {
         Object[] objArr = set.toArray();
         cr = (Credential)(objArr.length > 0 ? objArr[0] : null);
      }

      return cr;
   }

   public boolean handleTwoFactorAuth(HttpServletRequest request, HttpServletResponse response, Long userId) {
      HttpSession session = request.getSession();

      try {
         if (((TwoFactorAuth)AuthUtil.getTwoFactorImpl(userId)).handle(userId, request, response)) {
            session.setAttribute("OTPResendTime", System.currentTimeMillis());
            session.setAttribute("WaitTimeToResendOTP", TimeUnit.MILLISECONDS.toSeconds(waitTimeToResendOTP));
            return true;
         }
      } catch (NullPointerException var6) {
         logger.log(Level.WARNING, "Two factor implementation class is null");
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage());
      }

      return false;
   }

   public void destroy() {
   }
}
