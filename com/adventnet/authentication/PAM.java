package com.adventnet.authentication;

import com.adventnet.authentication.config.AuthConfiguration;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.realm.CustomJAASRealm;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.zoho.mickey.bean.BeanHelper;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.login.Configuration;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import org.apache.catalina.connector.Request;
import org.apache.commons.lang3.StringUtils;
import org.mindrot.jbcrypt.BCrypt;

public abstract class PAM {
   private static Logger logger = Logger.getLogger(PAM.class.getName());
   private static String pamImplClassName = null;
   private static PAM pamImpl = null;
   public static int workload = 12;
   public static final String DOMAINNAME = PersistenceInitializer.getConfigurationValue("domainName");
   public static final String LOGINACTION = "j_security_check";
   public static final String TWOFACTORLOGINACTION = "two_factor_auth";
   public static final String AUTHRULENAME = "AUTHRULE_NAME";
   public static final String ADAUTHENTICATOR = "ADAuthenticator";
   public static final String USERNAME = "j_username";
   public static final String PASSWORD = "j_password";
   public static final String TWOFACTORPASSWORD = "2factor_password";
   private static String defaultAlgorithm = "bcrypt";
   private static boolean isPasswordEncrypted = Boolean.valueOf(PersistenceInitializer.getConfigurationValue("encrypt.user.password"));

   public static void init(String serviceName) throws PAMException {
      Configuration.setConfiguration(new AuthConfiguration(serviceName));
      if (pamImplClassName == null) {
         pamImplClassName = System.getProperty("com.adventnet.authentication.pam.impl", "com.adventnet.authentication.internal.PAMImpl");
         logger.log(Level.FINEST, "pamImpl class to be used is : {0}", pamImplClassName);
      }

      try {
         pamImpl = (PAM)PAM.class.getClassLoader().loadClass(pamImplClassName).newInstance();
         logger.log(Level.FINEST, "pamImpl instance created is : {0}", pamImpl);
      } catch (Exception var3) {
         throw new PAMException("Unable to instantiate pamImpl : " + pamImplClassName, var3);
      }

      try {
         defaultAlgorithm = (String)MetaDataUtil.getTableDefinitionByName("AaaPassword").getColumnDefinitionByName("ALGORITHM").getDefaultValue();
      } catch (MetaDataException var2) {
         throw new PAMException("Exception occurred while getting default value of AAAPASSWORD.ALGORITHM", var2);
      }
   }

   public static void init() throws PAMException {
      init(null);
   }

   public abstract Subject validate(String var1, String var2, String var3, HttpServletRequest var4) throws PAMException, LoginException;

   public abstract void inValidate(Long var1) throws PAMException, LoginException;

   public abstract void inValidate(Object var1) throws PAMException, LoginException;

   public static Subject login(String loginName, String password, String service) throws PAMException, LoginException {
      return login(loginName, password, service, null);
   }

   private static WritableCredential constructWritableCredential(DataObject accountDO, HttpServletRequest request) throws PAMException {
      WritableCredential wcr = new WritableCredential();
      String hostName = request.getRemoteHost();
      wcr.setHostName(hostName);

      try {
         Row temp = null;
         if (accountDO.containsTable("AaaLogin")) {
            temp = accountDO.getFirstRow("AaaLogin");
            wcr.setUserId((Long)temp.get(2));
            wcr.setLoginId((Long)temp.get(1));
            wcr.setLoginName((String)temp.get(3));
            wcr.setDomainName((String)temp.get(4));
         }

         if (accountDO.containsTable("AaaAccount")) {
            temp = accountDO.getFirstRow("AaaAccount");
            wcr.setAccountId((Long)temp.get(1));
         }

         if (accountDO.containsTable("AaaService")) {
            temp = accountDO.getFirstRow("AaaService");
            wcr.setServiceName((String)temp.get(2));
         }

         if (accountDO.containsTable("AaaUserProfile")) {
            temp = accountDO.getFirstRow("AaaUserProfile");
            wcr.setTimeZone((String)temp.get(5));
            wcr.setCountryCode((String)temp.get(7));
            wcr.setLangCode((String)temp.get(6));
         }
      } catch (DataAccessException var7) {
         throw new PAMException("DataAccessException occured while constructing Wr.credential", var7);
      }

      try {
         if ("success".equals(request.getSession().getAttribute("NTLM"))) {
            request.setAttribute("AUTHRULE_NAME", "NTLM");
         }

         if ("true".equals(request.getSession().getAttribute("saml"))) {
            request.setAttribute("AUTHRULE_NAME", "SAML");
         }

         Object sessionId = AuthUtil.auditLoginStatus(
            accountDO.getFirstRow("AaaLogin").getString("NAME"),
            accountDO.getFirstRow("AaaService").getString("NAME"),
            accountDO.getFirstRow("AaaLogin").getString("DOMAINNAME"),
            AuthUtil.LOGIN_STATUS.ACTIVE,
            request,
            null
         );
         wcr.setSessionId(sessionId);
         String authRuleName = request.getParameter("AUTHRULE_NAME");
         wcr.setAuthRuleName(authRuleName);
         request.getSession().setAttribute("AUTHRULE_NAME", authRuleName);
         return wcr;
      } catch (Exception var6) {
         throw new PAMException("Exception occured while creating account session", var6);
      }
   }

   public static Principal login(String loginName, String service, Request hreq) throws PAMException, LoginException, DataAccessException {
      HttpServletRequest request = hreq.getRequest();
      String domainName = request.getParameter(DOMAINNAME);
      if (request.getAttribute("domainName") != null) {
         domainName = request.getAttribute("domainName").toString();
      }

      DataObject accountDO = AuthDBUtil.getAccountDO(loginName, service, domainName);
      List roleList = AuthDBUtil.getAuthorizedRoles(accountDO);
      Subject subject = new Subject();
      subject.getPrincipals().add(new UserPrincipal(loginName));
      WritableCredential wcr = constructWritableCredential(accountDO, request);
      String roleName = null;
      int noOfRoles = roleList.size();

      for (int i = 0; i < noOfRoles; i++) {
         roleName = (String)roleList.get(i);
         subject.getPrincipals().add(new RolePrincipal(roleName));
         wcr.addRole(roleName);
      }

      Credential cr = AuthUtil.transform(wcr);
      logger.log(Level.FINE, "Credential obtained after authentication : {0}", cr);
      if (cr != null) {
         AuthUtil.setUserCredential(cr);
         subject.getPublicCredentials().add(cr);
         logger.log(Level.INFO, "credential obj set as attribute to request");
         request.getSession().setAttribute("com.adventnet.authentication.Credential", cr);
      }

      request.setAttribute("login_status", "Authenticated");
      CustomJAASRealm realm = new CustomJAASRealm();
      Principal principal = realm.createPrincipal(loginName, subject);
      logger.log(Level.INFO, "principal object constructed for user");
      if (principal == null) {
         logger.log(Level.INFO, "authentication failed for user (principal is null) : {0}", loginName);
         return null;
      } else {
         logger.log(Level.INFO, "successfully authenticated user : ***** ");
         String ssoId = (String)hreq.getNote("org.apache.catalina.request.SSOID");
         if (ssoId != null) {
            request.getSession().setAttribute("JSESSIONIDSSO", ssoId);
            AuthDBUtil.associateSsoSession(ssoId, cr);
         }

         return principal;
      }
   }

   public static Principal login(String loginName, String service, HttpServletRequest request) throws PAMException, LoginException, DataAccessException {
      String domainName = request.getParameter(DOMAINNAME);
      if (request.getAttribute("domainName") != null) {
         domainName = request.getAttribute("domainName").toString();
      }

      DataObject accountDO = AuthDBUtil.getAccountDO(loginName, service, domainName);
      List roleList = AuthDBUtil.getAuthorizedRoles(accountDO);
      Subject subject = new Subject();
      subject.getPrincipals().add(new UserPrincipal(loginName));
      WritableCredential wcr = constructWritableCredential(accountDO, request);
      String roleName = null;
      int noOfRoles = roleList.size();

      for (int i = 0; i < noOfRoles; i++) {
         roleName = (String)roleList.get(i);
         subject.getPrincipals().add(new RolePrincipal(roleName));
         wcr.addRole(roleName);
      }

      Credential cr = AuthUtil.transform(wcr);
      logger.log(Level.FINE, "Credential obtained after authentication : {0}", cr);
      if (cr != null) {
         AuthUtil.setUserCredential(cr);
         subject.getPublicCredentials().add(cr);
         logger.log(Level.INFO, "credential obj set as attribute to request");
         request.getSession().setAttribute("com.adventnet.authentication.Credential", cr);
      }

      request.setAttribute("login_status", "Authenticated");
      CustomJAASRealm realm = new CustomJAASRealm();
      Principal principal = realm.createPrincipal(loginName, subject);
      logger.log(Level.INFO, "principal object constructed for user");
      if (principal == null) {
         logger.log(Level.INFO, "authentication failed for user (principal is null) : {0}", loginName);
         return null;
      } else {
         logger.log(Level.INFO, "successfully authenticated user : ***** ");
         if (request instanceof Request) {
            Request hreq = (Request)request;
            String ssoId = (String)hreq.getNote("org.apache.catalina.request.SSOID");
            if (ssoId != null) {
               request.getSession().setAttribute("JSESSIONIDSSO", ssoId);
               AuthDBUtil.associateSsoSession(ssoId, cr);
            }
         }

         return principal;
      }
   }

   public static Subject login(String loginName, String password, String service, HttpServletRequest request) throws PAMException, LoginException {
      Subject subject = null;
      String domainName = request.getParameter(DOMAINNAME);
      Map<String, Object> userMap = AuthUtil.getRememberMeService().hasValidAuthToken(request);
      if (userMap == null) {
         if (StringUtils.isEmpty(loginName)) {
            throw new LoginException("login name cannot be empty");
         }

         if (StringUtils.isEmpty(password)) {
            throw new LoginException("password cannot be empty");
         }

         if (service == null) {
            logger.log(Level.INFO, "service name passed is null, assuming service as 'System'");
            service = "System";
         }

         init(service);
         password = getPlainPassword(password, request);
         subject = pamImpl.validate(loginName, password, service, request);
         if (subject == null) {
            return null;
         }

         logger.log(Level.FINEST, "Subject obtained after authentication is : {0}", subject);
         WritableCredential wcr = getWritableCredential(subject);
         String authRuleName = request.getParameter("AUTHRULE_NAME");
         wcr.setAuthRuleName(authRuleName);
         request.getSession().setAttribute("AUTHRULE_NAME", authRuleName);
         Credential cr = AuthUtil.transform(wcr);
         logger.log(Level.INFO, "Credential obtained after authentication : {0}", cr);
         if (cr != null) {
            AuthUtil.setUserCredential(cr);
            subject.getPublicCredentials().add(cr);
         }

         Object auth_bypass = request.getAttribute("AUTHENTICATE_BYEPASS");
         if (auth_bypass == null || auth_bypass.equals(Boolean.FALSE)) {
            try {
               DataObject accDo = AuthDBUtil.getAccountDO(loginName, service, request.getParameter(DOMAINNAME));
               Row pwdProfileRow = accDo.getFirstRow("AaaPasswordProfile");
               Object workFactor = pwdProfileRow.get("FACTOR");
               if (workFactor != null && Integer.parseInt(workFactor.toString()) > 0) {
                  workload = Integer.parseInt(workFactor.toString());
               }

               String salt = null;
               Row passwordRow = accDo.getFirstRow("AaaPassword");
               String algo = (String)passwordRow.get("ALGORITHM");
               if (!algo.equalsIgnoreCase(defaultAlgorithm)) {
                  if (defaultAlgorithm.equalsIgnoreCase("bcrypt")) {
                     salt = BCrypt.gensalt(workload);
                     passwordRow.set("FACTOR", workload);
                  } else {
                     salt = AuthUtil.getAuthHandler().generateSalt(defaultAlgorithm);
                  }

                  String hashed_password = AuthUtil.getEncryptedPassword(password, salt, defaultAlgorithm);
                  passwordRow.set("ALGORITHM", defaultAlgorithm);
                  passwordRow.set("PASSWORD", hashed_password);
                  passwordRow.set("SALT", salt);
                  passwordRow.set("CREATEDTIME", System.currentTimeMillis());
                  accDo.updateRow(passwordRow);
                  BeanHelper.getPurePersistenceBean().update(accDo);
                  logger.fine("password's algorithm successfully updated");
               } else if (algo.equalsIgnoreCase("bcrypt") && workFactor != null && workFactor != passwordRow.get("FACTOR")) {
                  salt = BCrypt.gensalt(Integer.parseInt(workFactor.toString()));
                  String hashed_password = AuthUtil.getEncryptedPassword(password, salt, algo);
                  logger.info("strength of password hash has been updated ");
                  passwordRow.set("PASSWORD", hashed_password);
                  passwordRow.set("SALT", salt);
                  passwordRow.set("CREATEDTIME", System.currentTimeMillis());
                  passwordRow.set("FACTOR", workFactor);
                  accDo.updateRow(passwordRow);
                  BeanHelper.getPurePersistenceBean().update(accDo);
               }
            } catch (Exception var19) {
               logger.log(Level.WARNING, "Failed to migrate the password's algorithm :: " + var19.getMessage());
               var19.printStackTrace();
            }
         }
      } else {
         loginName = (String)userMap.get("loginName");
         domainName = (String)userMap.get("domainName");
         userMap.put("serviceName", service);
         subject = AuthUtil.getRememberMeService().constructSubject(subject, userMap, request);
      }

      Object isRememberMeEnabled = request.getSession().getAttribute("isRememberMeEnabled");
      if (Objects.equals(isRememberMeEnabled, true)) {
         request.getSession().setAttribute("UpdateRemCookie", true);
         request.getSession().removeAttribute("isRememberMeEnabled");

         try {
            request.getSession().setAttribute("authenticatedUserId", AuthUtil.getUserId(loginName, domainName));
         } catch (DataAccessException var18) {
         }
      }

      return subject;
   }

   private static String getPlainPassword(String password, HttpServletRequest request) throws LoginException {
      if (isPasswordEncrypted) {
         String decryptedPassword = AuthUtil.getAuthHandler().decryptPassword(password, request);
         if (password.equals(decryptedPassword)) {
            logger.log(Level.SEVERE, "Could not able to decrypt the password");
            throw new LoginException("Could not able to decrypt the password");
         } else {
            return decryptedPassword;
         }
      } else {
         return password;
      }
   }

   /** @deprecated */
   public static void logout(Long sessionId) throws PAMException, LoginException {
      logout((Object)sessionId);
   }

   public static void logout(Object sessionId) throws PAMException, LoginException {
      logger.log(Level.FINEST, "logout(sessionId) invoked");
      if (pamImpl == null) {
         init();
      }

      try {
         pamImpl.inValidate(sessionId);
      } finally {
         AuthUtil.flushCredentials();
      }
   }

   public static void logout(String ssoId) throws PAMException, LoginException {
      logger.log(Level.FINEST, "logout(ssoid) invoked");
      if (ssoId == null) {
         logger.log(Level.WARNING, "ssoId obtained is null, could not logout");
      }

      List sessionIds = AuthDBUtil.getSessionIds(ssoId);
      int size = sessionIds.size();
      Object sessionId = null;

      for (int i = 0; i < size; i++) {
         sessionId = sessionIds.get(i);

         try {
            logout(sessionId);
         } catch (Exception var6) {
            logger.log(Level.SEVERE, "Exception occured while logout sessionId : {0}", sessionId);
         }
      }
   }

   private static WritableCredential getWritableCredential(Subject subject) {
      Set set = subject.getPublicCredentials(WritableCredential.class);
      WritableCredential wcr = null;
      if (set != null) {
         Object[] objArr = set.toArray();
         wcr = (WritableCredential)(objArr.length > 0 ? objArr[0] : null);
      }

      return wcr;
   }
}
