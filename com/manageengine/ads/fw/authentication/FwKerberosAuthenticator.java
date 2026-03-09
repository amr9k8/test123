package com.manageengine.ads.fw.authentication;

import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.BindRequest;
import com.unboundid.ldap.sdk.BindResult;
import com.unboundid.ldap.sdk.Control;
import com.unboundid.ldap.sdk.GSSAPIBindRequest;
import com.unboundid.ldap.sdk.GSSAPIBindRequestProperties;
import com.unboundid.ldap.sdk.LDAPConnection;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.ResultCode;
import com.unboundid.ldap.sdk.RootDSE;
import com.unboundid.ldap.sdk.SASLQualityOfProtection;
import com.unboundid.util.ssl.SSLUtil;
import java.security.KeyStore;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.logging.Level;
import javax.net.SocketFactory;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import javax.security.auth.login.LoginException;
import org.json.JSONObject;

public class FwKerberosAuthenticator extends ADSDefaultAuthenticator {
   private static SSLSocketFactory sslSocketFactory = null;

   @Override
   protected boolean activeDirectoryAuthenticate() throws LoginException {
      try {
         this.tryADAuthentication();
      } catch (LoginException var4) {
         logger.log(Level.INFO, "NTLM Failed, Attempting kerberos");

         try {
            doKerberosAuthentication(this.domainName, this.loginName, this.password);
         } catch (LoginException var3) {
            ADSAuthenticatorUtil.updateLoginStatus(this.loginName, this.domainName, this.request, "failure");
            throw var3;
         }
      }

      ADSAuthenticatorUtil.updateLoginStatus(this.loginName, this.domainName, this.request, "success");
      return true;
   }

   public static void doKerberosAuthentication(String domainName, String loginName, String password) throws LoginException {
      String statusMessage = "ads.login.common.error.kerb_error";

      try {
         JSONObject domainDetails = ADSDomainHandler.getDomainDetails(domainName);

         for (String dc : (List)domainDetails.get("DC_LIST")) {
            LDAPConnection ldapConnection = null;

            try {
               SSLSocketFactory sslSocketFactory = getSSLSocketFactoryWindowsTrustStore();
               if (domainDetails.getBoolean("IS_LDAP_SSL_ENABLED") && sslSocketFactory != null) {
                  ldapConnection = new LDAPConnection(sslSocketFactory, dc, 636);
               } else {
                  ldapConnection = new LDAPConnection((SocketFactory)null, dc, 389);
               }

               if (isGSSAPISupported(ldapConnection)) {
                  BindResult bindResult = ldapConnection.bind(getKerberosBindRequest(loginName, password, ldapConnection));
                  if (Objects.equals(bindResult.getResultCode(), ResultCode.SUCCESS)) {
                     statusMessage = "success";
                     break;
                  }

                  if (Objects.equals(bindResult.getResultCode(), ResultCode.INVALID_CREDENTIALS)) {
                     statusMessage = "ads.login.common.error.invalid_login";
                  }
               }
            } catch (LDAPException var16) {
               logger.log(Level.INFO, "", (Throwable)var16);
               ResultCode resultCode = var16.getResultCode();
               logger.log(Level.INFO, "LDAPException : " + var16.getDiagnosticMessage() + " Result Code : " + resultCode.getName());
               if (var16.getCause() != null) {
                  logger.log(Level.INFO, "LDAPException cause : " + var16.getCause().getMessage());
               }

               if (var16.getCause() instanceof LoginException) {
                  LoginException loginException = (LoginException)var16.getCause();
                  statusMessage = getErrorMessage(loginException);
               }

               if (resultCode.intValue() == 91) {
                  statusMessage = "ads.login.common.error.connection_error";
               }
            } finally {
               if (ldapConnection != null) {
                  ldapConnection.close();
               }
            }
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, "", (Throwable)var18);
      }

      if (!Objects.equals("success", statusMessage)) {
         throw new LoginException(statusMessage);
      }
   }

   private static String getErrorMessage(LoginException loginException) {
      String errorMessage = loginException.getMessage();
      logger.log(Level.INFO, "LoginException : ", errorMessage);
      return !errorMessage.contains("Pre-authentication information was invalid (24)") && !errorMessage.contains("Checksum failed")
         ? "ads.login.common.error.invalid_login"
         : "ads.login.common.error.invalid_login";
   }

   private void tryADAuthentication() throws LoginException {
      String statusMessage = null;
      logger.log(Level.INFO, "Domain Authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName});

      try {
         Properties statusProp = ADSNativeHandler.DomainUserADAuth(null, this.domainName, this.loginName, this.password, null);
         statusMessage = statusProp.getProperty("Status");
         statusMessage = statusMessage == null ? "ads.login.common.error.invalid_login" : statusMessage;
      } catch (ADSADException var3) {
         statusMessage = var3.getExceptionMsg();
      } catch (Exception var4) {
         statusMessage = "ads.login.common.error.invalid_login";
      }

      if (!statusMessage.equalsIgnoreCase("success")) {
         throw new LoginException(statusMessage);
      }
   }

   private static BindRequest getKerberosBindRequest(String userName, String password, LDAPConnection ldapConnection) throws LDAPException {
      GSSAPIBindRequest bindRequest = null;
      String dnsHostName = ldapConnection.getRootDSE().getAttribute("dnsHostName").getValue();
      String fqdn = dnsHostName.substring(dnsHostName.indexOf(".") + 1);
      GSSAPIBindRequestProperties gssapiProperties = new GSSAPIBindRequestProperties(userName, password);
      gssapiProperties.setKDCAddress(dnsHostName);
      gssapiProperties.setRealm(fqdn.toUpperCase());
      gssapiProperties.setAllowedQoP(new SASLQualityOfProtection[]{SASLQualityOfProtection.AUTH_INT});
      gssapiProperties.setRefreshKrb5Config(true);
      return new GSSAPIBindRequest(gssapiProperties, new Control[0]);
   }

   private static SSLSocketFactory getSSLSocketFactoryWindowsTrustStore() {
      try {
         if (sslSocketFactory != null) {
            return sslSocketFactory;
         }

         TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
         KeyStore windowsKeystore = KeyStore.getInstance("WINDOWS-ROOT");
         windowsKeystore.load(null, null);
         trust.init(windowsKeystore);
         SSLUtil sslUtil = new SSLUtil(trust.getTrustManagers());
         sslSocketFactory = sslUtil.createSSLSocketFactory();
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return sslSocketFactory;
   }

   private static boolean isGSSAPISupported(LDAPConnection ldapConnection) throws LDAPException {
      RootDSE rootDSE = ldapConnection.getRootDSE();
      if (rootDSE == null) {
         return false;
      } else {
         Attribute attribute = rootDSE.getAttribute("supportedSASLMechanisms");
         return attribute != null && attribute.hasValue("GSSAPI");
      }
   }
}
