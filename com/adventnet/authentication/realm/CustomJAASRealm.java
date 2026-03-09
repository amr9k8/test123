package com.adventnet.authentication.realm;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.LoginHandler;
import com.adventnet.authentication.PAM;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import java.security.Principal;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.login.AccountExpiredException;
import javax.security.auth.login.CredentialExpiredException;
import javax.security.auth.login.FailedLoginException;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import org.apache.catalina.Wrapper;
import org.apache.catalina.realm.JAASRealm;

public class CustomJAASRealm extends JAASRealm {
   private static Logger logger = Logger.getLogger(CustomJAASRealm.class.getName());
   protected static final String info = "com.adventnet.authentication.realm.CustomJAASRealm";
   protected static final String name = "CustomJAASRealm";
   private static ThreadLocal<HttpServletRequest> threadLocal = new ThreadLocal<>();

   public CustomJAASRealm() {
      this.userClasses.add("com.adventnet.authentication.UserPrincipal");
      this.roleClasses.add("com.adventnet.authentication.RolePrincipal");
   }

   public Principal authenticate(String loginName, String password) {
      long startTime = System.currentTimeMillis();
      HttpServletRequest request = threadLocal.get();
      logger.log(Level.FINEST, "httpServletReq obtained from threadLocal is : {0}", request);
      if (request == null) {
         logger.log(Level.SEVERE, "request object not set in thread local and hence unable to authenticate");
         return null;
      } else if (loginName == null || loginName.equals("")) {
         logger.log(Level.INFO, "loginName cannot be null");
         request.setAttribute("login_status", "Login name cannot be null");
         return null;
      } else if (password != null && !password.equals("")) {
         Subject subject = null;
         String service = null;

         try {
            String contextPath = request.getContextPath();
            if (contextPath != null) {
               service = AuthDBUtil.getServiceNameForContext(contextPath);
               logger.log(Level.FINEST, "service name obtained for contextPath : {0} is {1}", new String[]{contextPath, service});
               if (service == null) {
                  logger.log(Level.WARNING, "service name obtained for context is null, using System as service name");
                  service = "System";
               }
            } else {
               logger.log(Level.FINEST, "contextpath obtained from request is null. using default service System");
               service = "System";
            }

            try {
               subject = PAM.login(loginName, password, service, request);
               if (subject == null) {
                  logger.log(Level.INFO, "login failed for user : {0}", loginName);
                  request.setAttribute("login_status", "Authentication failed");
                  return null;
               }
            } catch (AccountExpiredException var11) {
               logger.log(Level.FINEST, "AccountExpired for user : {0} with msg : {1}", new Object[]{loginName, var11.getMessage()});
               request.setAttribute("login_status", var11.getMessage());
               return null;
            } catch (CredentialExpiredException var12) {
               logger.log(Level.FINEST, "CredentialExpired for user : {0} with msg : {1}", new Object[]{loginName, var12.getMessage()});
               request.setAttribute("login_status", var12.getMessage());
               return null;
            } catch (FailedLoginException var13) {
               logger.log(Level.FINEST, "FailedLogin for user : {0} with msg : {1}", new Object[]{loginName, var13.getMessage()});
               request.setAttribute("login_status", var13.getMessage());
               return null;
            } catch (LoginException var14) {
               logger.log(Level.FINEST, "LoginException occured for user : {0} with msg : {1}", new Object[]{loginName, var14.getMessage()});
               request.setAttribute("login_status", var14.getMessage());
               return null;
            } catch (Exception var15) {
               logger.log(Level.SEVERE, "Unexpected error occured while login : ", (Throwable)var15);
               request.setAttribute("login_status", var15.getMessage());
               return null;
            }

            Credential credential = this.getCredential(subject);
            logger.log(Level.FINEST, "Credential obtained after authenticating : {0}", credential);
            if (credential != null) {
               logger.log(Level.FINEST, "credential obj set as attribute to request");
               request.getSession().setAttribute("com.adventnet.authentication.Credential", credential);
            }

            request.setAttribute("login_status", "Authenticated");
            Principal principal = this.createPrincipal(loginName, subject, null);
            logger.log(Level.FINEST, "principal object constructed for loginName : {0} is : {1}", new Object[]{"*****", principal});
            if (principal == null) {
               logger.log(Level.FINEST, "authentication failed for user : {0}", loginName);
               return null;
            } else {
               logger.log(
                  Level.INFO, "successfully authenticated user : {0} in : {1}ms", new Object[]{"*****", new Long(System.currentTimeMillis() - startTime)}
               );
               this.getLoginHandler(request).authenticate(request, subject, this.getCredential(subject));
               return principal;
            }
         } catch (Exception var16) {
            logger.log(Level.SEVERE, "Exception occured while login : ", (Throwable)var16);
            request.setAttribute("login_status", var16.getMessage());
            return null;
         }
      } else {
         logger.log(Level.INFO, "password cannot be null");
         request.setAttribute("login_status", "password cannot be null");
         return null;
      }
   }

   public Principal createPrincipal(String loginName, Subject subject) {
      return super.createPrincipal(loginName, subject, null);
   }

   public static void setRequestInThreadLocal(HttpServletRequest hreq) {
      logger.log(Level.FINEST, "httpServletReq object set in thread local variable is : {0}", hreq);
      threadLocal.set(hreq);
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

   private LoginHandler getLoginHandler(HttpServletRequest request) throws Exception {
      String handler = request.getSession().getServletContext().getInitParameter("LOGIN_HANDLER");
      if (handler == null) {
         handler = "com.adventnet.authentication.LoginHandlerImpl";
      }

      return (LoginHandler)Thread.currentThread().getContextClassLoader().loadClass(handler).newInstance();
   }

   public boolean hasRole(Wrapper wrapper, Principal principal, String role) {
      Credential cr = AuthUtil.getUserCredential();
      if (cr != null) {
         logger.log(Level.FINEST, "Credential obtained from the thread context is {0}", cr);
         return cr.getRoles().contains(role);
      } else {
         logger.log(Level.FINEST, "Couldn't get the associated credential. So, returning false.");
         return false;
      }
   }
}
